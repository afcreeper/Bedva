package dev.bedva.core.install;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Reads Mojang's official Java Edition version manifest and downloads a
 * selected version's client JAR with SHA-1 verification.
 *
 * <p>This class intentionally uses HttpURLConnection and Java NIO rather
 * than desktop UI APIs, so it can be used by desktop and Android-facing
 * installer front ends. It does not authenticate Microsoft accounts, install
 * libraries/assets, or launch Minecraft.</p>
 */
public final class MinecraftVersionService {
    public static final String VERSION_MANIFEST_URL =
            "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json";

    private static final int CONNECT_TIMEOUT_MILLIS = 15_000;
    private static final int READ_TIMEOUT_MILLIS = 60_000;
    private static final int MAX_MANIFEST_BYTES = 16 * 1024 * 1024;
    private static final long MAX_CLIENT_JAR_BYTES = 1024L * 1024L * 1024L;

    /**
     * Fetches the official version list.
     */
    public List<VersionEntry> fetchVersions() throws IOException {
        JsonObject manifest = fetchJson(VERSION_MANIFEST_URL);
        JsonArray versions = manifest.getAsJsonArray("versions");
        if (versions == null) {
            throw new IOException("Minecraft version manifest has no versions array");
        }

        List<VersionEntry> result = new ArrayList<>();
        for (JsonElement element : versions) {
            if (!element.isJsonObject()) {
                continue;
            }
            JsonObject version = element.getAsJsonObject();
            String id = stringValue(version, "id");
            String type = stringValue(version, "type");
            String url = stringValue(version, "url");
            if (id == null || type == null || url == null) {
                continue;
            }
            validateOfficialUrl(url);
            result.add(new VersionEntry(id, type, url,
                    stringValue(version, "releaseTime")));
        }
        return Collections.unmodifiableList(result);
    }

    /**
     * Fetches metadata for a version entry returned by {@link #fetchVersions()}.
     */
    public VersionMetadata fetchVersionMetadata(VersionEntry version) throws IOException {
        Objects.requireNonNull(version, "version");
        validateOfficialUrl(version.getMetadataUrl());

        JsonObject metadata = fetchJson(version.getMetadataUrl());
        String id = stringValue(metadata, "id");
        if (!version.getId().equals(id)) {
            throw new IOException("Version metadata ID did not match the selected version");
        }

        JsonObject downloads = metadata.getAsJsonObject("downloads");
        JsonObject client = downloads == null ? null : downloads.getAsJsonObject("client");
        if (client == null) {
            throw new IOException("Selected Minecraft version has no client download");
        }

        String clientUrl = stringValue(client, "url");
        String sha1 = stringValue(client, "sha1");
        long size = client.has("size") ? client.get("size").getAsLong() : -1L;
        if (clientUrl == null || sha1 == null || !sha1.matches("[a-fA-F0-9]{40}")
                || size < 0 || size > MAX_CLIENT_JAR_BYTES) {
            throw new IOException("Minecraft client download metadata is invalid or exceeds the size limit");
        }
        validateOfficialUrl(clientUrl);

        return new VersionMetadata(id, stringValue(metadata, "type"),
                stringValue(metadata, "mainClass"), clientUrl, sha1.toLowerCase(Locale.ROOT), size);
    }

    /**
     * Fetches the full official version metadata and builds a download plan.
     * The plan describes candidate libraries and assets; platform rule
     * evaluation and downloading are performed by later installer stages.
     */
    public MinecraftInstallationPlan fetchInstallationPlan(VersionEntry version)
            throws IOException {
        Objects.requireNonNull(version, "version");
        validateOfficialUrl(version.getMetadataUrl());
        JsonObject metadata = fetchJson(version.getMetadataUrl());
        if (!version.getId().equals(stringValue(metadata, "id"))) {
            throw new IOException("Version metadata ID did not match the selected version");
        }
        return MinecraftInstallationPlan.fromMetadata(metadata);
    }

    /**
     * Downloads the selected Minecraft client JAR to versions/<id>/<id>.jar.
     * Existing files are reused only when their size and SHA-1 match Mojang's
     * metadata. A failed or interrupted download never replaces a good file.
     */
    public Path downloadClientJar(Path gameDirectory, VersionMetadata metadata)
            throws IOException {
        Objects.requireNonNull(gameDirectory, "gameDirectory");
        Objects.requireNonNull(metadata, "metadata");

        String versionId = metadata.getId();
        if (!versionId.matches("[A-Za-z0-9._-]{1,128}")
                || versionId.equals(".") || versionId.equals("..")) {
            throw new IOException("Invalid Minecraft version ID");
        }

        Path versionDirectory = gameDirectory.toAbsolutePath().normalize()
                .resolve("versions").resolve(versionId);
        Files.createDirectories(versionDirectory);
        Path destination = versionDirectory.resolve(versionId + ".jar");

        if (isVerified(destination, metadata)) {
            return destination;
        }

        Path temporary = Files.createTempFile(versionDirectory, "minecraft-client-", ".jar.part");
        try {
            HttpURLConnection connection = openConnection(metadata.getClientUrl());
            try {
                int status = connection.getResponseCode();
                if (status < 200 || status >= 300) {
                    throw new IOException("Minecraft client download returned HTTP " + status);
                }
                long declaredLength = connection.getContentLengthLong();
                if (declaredLength > MAX_CLIENT_JAR_BYTES
                        || (declaredLength >= 0 && declaredLength != metadata.getClientSize())) {
                    throw new IOException("Minecraft client download size did not match its metadata");
                }

                long copied = 0;
                try (InputStream input = connection.getInputStream();
                     OutputStream output = Files.newOutputStream(temporary)) {
                    byte[] buffer = new byte[64 * 1024];
                    int count;
                    while ((count = input.read(buffer)) != -1) {
                        copied += count;
                        if (copied > metadata.getClientSize()
                                || copied > MAX_CLIENT_JAR_BYTES) {
                            throw new IOException("Minecraft client download exceeded its expected size");
                        }
                        output.write(buffer, 0, count);
                    }
                }
                if (copied != metadata.getClientSize()
                        || !metadata.getClientSha1().equals(sha1(temporary))) {
                    throw new IOException("Downloaded Minecraft client failed size or SHA-1 verification");
                }
            } finally {
                connection.disconnect();
            }

            try {
                Files.move(temporary, destination, StandardCopyOption.REPLACE_EXISTING,
                        StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException exception) {
                Files.move(temporary, destination, StandardCopyOption.REPLACE_EXISTING);
            }
            return destination;
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    private static boolean isVerified(Path file, VersionMetadata metadata) throws IOException {
        return Files.isRegularFile(file)
                && Files.size(file) == metadata.getClientSize()
                && metadata.getClientSha1().equals(sha1(file));
    }

    private static JsonObject fetchJson(String address) throws IOException {
        HttpURLConnection connection = openConnection(address);
        try {
            int status = connection.getResponseCode();
            if (status < 200 || status >= 300) {
                throw new IOException("Minecraft metadata request returned HTTP " + status);
            }
            long contentLength = connection.getContentLengthLong();
            if (contentLength > MAX_MANIFEST_BYTES) {
                throw new IOException("Minecraft metadata response exceeded the size limit");
            }
            try (InputStream input = connection.getInputStream();
                 ByteArrayOutputStream output = new ByteArrayOutputStream()) {
                byte[] buffer = new byte[8192];
                int count;
                while ((count = input.read(buffer)) != -1) {
                    if (output.size() + count > MAX_MANIFEST_BYTES) {
                        throw new IOException("Minecraft metadata response exceeded the size limit");
                    }
                    output.write(buffer, 0, count);
                }
                return JsonParser.parseString(output.toString("UTF-8")).getAsJsonObject();
            } catch (RuntimeException exception) {
                throw new IOException("Minecraft metadata was not valid JSON", exception);
            }
        } finally {
            connection.disconnect();
        }
    }

    private static HttpURLConnection openConnection(String address) throws IOException {
        String currentAddress = address;
        for (int redirects = 0; redirects <= 5; redirects++) {
            validateOfficialUrl(currentAddress);
            HttpURLConnection connection =
                    (HttpURLConnection) new URL(currentAddress).openConnection();
            connection.setConnectTimeout(CONNECT_TIMEOUT_MILLIS);
            connection.setReadTimeout(READ_TIMEOUT_MILLIS);
            connection.setInstanceFollowRedirects(false);
            connection.setRequestProperty("User-Agent", "BEDVA-Installer/0.1");

            int status = connection.getResponseCode();
            if (status == HttpURLConnection.HTTP_MOVED_PERM
                    || status == HttpURLConnection.HTTP_MOVED_TEMP
                    || status == HttpURLConnection.HTTP_SEE_OTHER
                    || status == 307 || status == 308) {
                String location = connection.getHeaderField("Location");
                connection.disconnect();
                if (location == null || redirects == 5) {
                    throw new IOException("Minecraft download exceeded the safe redirect limit");
                }
                currentAddress = new URL(new URL(currentAddress), location).toString();
                // Validate each redirect target before making another request.
                validateOfficialUrl(currentAddress);
                continue;
            }
            return connection;
        }
        throw new IOException("Minecraft download exceeded the safe redirect limit");
    }

    private static void validateOfficialUrl(String address) throws IOException {
        URL url = new URL(address);
        String host = url.getHost().toLowerCase(Locale.ROOT);
        if (!"https".equalsIgnoreCase(url.getProtocol())
                || !(host.equals("mojang.com") || host.endsWith(".mojang.com"))) {
            throw new IOException("Refusing non-official Minecraft download URL: " + address);
        }
    }

    private static String stringValue(JsonObject object, String key) {
        return object.has(key) && object.get(key).isJsonPrimitive()
                ? object.get(key).getAsString() : null;
    }

    private static String sha1(Path file) throws IOException {
        final MessageDigest digest;
        try {
            digest = MessageDigest.getInstance("SHA-1");
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-1 is required by the Java runtime", exception);
        }

        try (InputStream input = Files.newInputStream(file)) {
            byte[] buffer = new byte[64 * 1024];
            int count;
            while ((count = input.read(buffer)) != -1) {
                digest.update(buffer, 0, count);
            }
        }

        StringBuilder result = new StringBuilder(40);
        for (byte value : digest.digest()) {
            result.append(String.format(Locale.ROOT, "%02x", value & 0xff));
        }
        return result.toString();
    }

    public static final class VersionEntry {
        private final String id;
        private final String type;
        private final String metadataUrl;
        private final String releaseTime;

        private VersionEntry(String id, String type, String metadataUrl, String releaseTime) {
            this.id = id;
            this.type = type;
            this.metadataUrl = metadataUrl;
            this.releaseTime = releaseTime;
        }

        public String getId() { return id; }
        public String getType() { return type; }
        public String getMetadataUrl() { return metadataUrl; }
        public String getReleaseTime() { return releaseTime; }
    }

    public static final class VersionMetadata {
        private final String id;
        private final String type;
        private final String mainClass;
        private final String clientUrl;
        private final String clientSha1;
        private final long clientSize;

        private VersionMetadata(String id, String type, String mainClass,
                                String clientUrl, String clientSha1, long clientSize) {
            this.id = id;
            this.type = type;
            this.mainClass = mainClass;
            this.clientUrl = clientUrl;
            this.clientSha1 = clientSha1;
            this.clientSize = clientSize;
        }

        public String getId() { return id; }
        public String getType() { return type; }
        public String getMainClass() { return mainClass; }
        public String getClientUrl() { return clientUrl; }
        public String getClientSha1() { return clientSha1; }
        public long getClientSize() { return clientSize; }
    }
}
