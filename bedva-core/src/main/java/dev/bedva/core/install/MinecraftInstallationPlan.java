package dev.bedva.core.install;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.io.IOException;
import java.net.URL;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Immutable description of the files referenced by an official Minecraft
 * version manifest entry. It is a planning model, not a downloader.
 *
 * <p>Library rules are retained as raw JSON because selecting native and
 * platform-specific artifacts must be done by a platform adapter. Every
 * candidate URL is restricted to HTTPS Mojang/Minecraft distribution hosts.
 * Asset objects are described by the asset-index metadata; their individual
 * hashes are not expanded into download tasks by this class.</p>
 */
public final class MinecraftInstallationPlan {
    private static final long MAX_ARTIFACT_BYTES = 2L * 1024L * 1024L * 1024L;
    private static final int MAX_LIBRARIES = 20_000;

    private final String versionId;
    private final String mainClass;
    private final DownloadArtifact client;
    private final DownloadArtifact assetIndex;
    private final DownloadArtifact loggingConfig;
    private final List<DownloadArtifact> libraryCandidates;

    private MinecraftInstallationPlan(String versionId, String mainClass,
            DownloadArtifact client, DownloadArtifact assetIndex,
            DownloadArtifact loggingConfig, List<DownloadArtifact> libraries) {
        this.versionId = versionId;
        this.mainClass = mainClass;
        this.client = client;
        this.assetIndex = assetIndex;
        this.loggingConfig = loggingConfig;
        this.libraryCandidates = Collections.unmodifiableList(new ArrayList<>(libraries));
    }

    public static MinecraftInstallationPlan fromMetadata(JsonObject metadata)
            throws IOException {
        if (metadata == null) throw new IOException("Minecraft version metadata is missing");
        String id = string(metadata, "id");
        if (id == null || !id.matches("[A-Za-z0-9._-]{1,128}")
                || id.equals(".") || id.equals("..")) {
            throw new IOException("Minecraft version metadata has an invalid ID");
        }

        JsonObject downloads = object(metadata, "downloads");
        DownloadArtifact client = artifact(object(downloads, "client"), "client",
                "versions/" + id + "/" + id + ".jar", true);

        JsonObject assetIndexJson = object(metadata, "assetIndex");
        DownloadArtifact assetIndex = assetIndexJson == null ? null
                : artifact(assetIndexJson, "asset-index",
                "assets/indexes/" + safeFileName(string(assetIndexJson, "id"), "asset index")
                        + ".json", false);

        JsonObject logging = object(metadata, "logging");
        JsonObject clientLogging = object(logging, "client");
        JsonObject loggingFile = object(clientLogging, "file");
        DownloadArtifact loggingConfig = loggingFile == null ? null
                : artifact(loggingFile, "logging-config",
                "assets/log_configs/" + safeFileName(string(loggingFile, "id"), "logging config"),
                false);

        List<DownloadArtifact> libraries = new ArrayList<>();
        JsonArray libraryArray = array(metadata, "libraries");
        if (libraryArray != null) {
            if (libraryArray.size() > MAX_LIBRARIES) {
                throw new IOException("Minecraft metadata contains too many libraries");
            }
            for (JsonElement element : libraryArray) {
                if (!element.isJsonObject()) continue;
                JsonObject library = element.getAsJsonObject();
                JsonObject libraryDownloads = object(library, "downloads");
                JsonObject mainArtifact = object(libraryDownloads, "artifact");
                if (mainArtifact != null) {
                    DownloadArtifact parsed = artifact(mainArtifact, "library",
                            safeRelativePath(string(mainArtifact, "path")), false);
                    if (parsed != null) libraries.add(parsed);
                }

                JsonObject classifiers = object(libraryDownloads, "classifiers");
                if (classifiers != null) {
                    for (String classifier : classifiers.keySet()) {
                        JsonElement candidate = classifiers.get(classifier);
                        if (!candidate.isJsonObject()) continue;
                        DownloadArtifact parsed = artifact(candidate.getAsJsonObject(),
                                "native-candidate:" + classifier,
                                safeRelativePath(string(candidate.getAsJsonObject(), "path")), false);
                        if (parsed != null) libraries.add(parsed);
                    }
                }
            }
        }

        return new MinecraftInstallationPlan(id, string(metadata, "mainClass"),
                client, assetIndex, loggingConfig, libraries);
    }

    private static DownloadArtifact artifact(JsonObject json, String role,
            String defaultPath, boolean required) throws IOException {
        if (json == null) {
            if (required) throw new IOException("Minecraft metadata is missing the client artifact");
            return null;
        }
        String url = string(json, "url");
        String path = string(json, "path");
        if (path == null) path = defaultPath;
        String sha1 = string(json, "sha1");
        long size = number(json, "size", -1L);
        if (url == null || path == null || sha1 == null
                || !sha1.matches("[a-fA-F0-9]{40}")
                || size < 0 || size > MAX_ARTIFACT_BYTES) {
            throw new IOException("Invalid Minecraft download metadata for " + role);
        }
        validateUrl(url);
        return new DownloadArtifact(role, url, path, sha1.toLowerCase(Locale.ROOT), size);
    }

    private static void validateUrl(String address) throws IOException {
        URL url = new URL(address);
        String host = url.getHost().toLowerCase(Locale.ROOT);
        boolean allowed = host.equals("mojang.com") || host.endsWith(".mojang.com")
                || host.equals("minecraft.net") || host.endsWith(".minecraft.net");
        if (!"https".equalsIgnoreCase(url.getProtocol()) || !allowed) {
            throw new IOException("Refusing non-official Minecraft artifact URL");
        }
    }

    private static String safeRelativePath(String value) throws IOException {
        if (value == null || value.isEmpty() || value.startsWith("/")
                || value.indexOf('\\') >= 0) {
            throw new IOException("Minecraft artifact has an invalid relative path");
        }
        String[] parts = value.split("/");
        for (String part : parts) {
            if (part.isEmpty() || part.equals(".") || part.equals("..")) {
                throw new IOException("Minecraft artifact path traversal was rejected");
            }
        }
        return value;
    }

    private static String safeFileName(String value, String label) throws IOException {
        if (value == null || !value.matches("[A-Za-z0-9._-]{1,160}")
                || value.equals(".") || value.equals("..")) {
            throw new IOException("Minecraft " + label + " identifier is invalid");
        }
        return value;
    }

    private static JsonObject object(JsonObject parent, String key) {
        return parent != null && parent.has(key) && parent.get(key).isJsonObject()
                ? parent.getAsJsonObject(key) : null;
    }
    private static JsonArray array(JsonObject parent, String key) {
        return parent != null && parent.has(key) && parent.get(key).isJsonArray()
                ? parent.getAsJsonArray(key) : null;
    }
    private static String string(JsonObject parent, String key) {
        return parent != null && parent.has(key) && parent.get(key).isJsonPrimitive()
                ? parent.get(key).getAsString() : null;
    }
    private static long number(JsonObject parent, String key, long fallback) {
        try { return parent != null && parent.has(key) ? parent.get(key).getAsLong() : fallback; }
        catch (RuntimeException ignored) { return fallback; }
    }

    public String getVersionId() { return versionId; }
    public String getMainClass() { return mainClass; }
    public DownloadArtifact getClient() { return client; }
    public DownloadArtifact getAssetIndex() { return assetIndex; }
    public DownloadArtifact getLoggingConfig() { return loggingConfig; }
    public List<DownloadArtifact> getLibraryCandidates() { return libraryCandidates; }

    public static final class DownloadArtifact {
        private final String role;
        private final String url;
        private final String path;
        private final String sha1;
        private final long size;

        private DownloadArtifact(String role, String url, String path, String sha1, long size) {
            this.role = role; this.url = url; this.path = path; this.sha1 = sha1; this.size = size;
        }
        public String getRole() { return role; }
        public String getUrl() { return url; }
        public String getPath() { return path; }
        public String getSha1() { return sha1; }
        public long getSize() { return size; }
    }
}
