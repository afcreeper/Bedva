package dev.bedva.core.resourcepack;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.bedva.api.ResourcePackFormat;
import dev.bedva.api.ResourcePackInfo;
import dev.bedva.api.ResourcePackManager;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Scans a BEDVA resource-pack directory for Bedrock resource packs.
 *
 * <p>Supported sources are unpacked directories containing a root
 * {@code manifest.json} and {@code .mcpack} ZIP archives containing the same
 * file. Archives are inspected in place; their contents are never extracted.
 * Malformed packs are skipped and described by {@link #getScanErrors()}.</p>
 */
public final class BedrockResourcePackScanner implements ResourcePackManager {
    private static final int MAX_MANIFEST_BYTES = 1024 * 1024;

    private final Path resourcePackDirectory;
    private volatile List<ResourcePackInfo> discovered = Collections.emptyList();
    private volatile List<String> scanErrors = Collections.emptyList();

    /**
     * @param resourcePackDirectory directory containing resource packs
     */
    public BedrockResourcePackScanner(Path resourcePackDirectory) {
        if (resourcePackDirectory == null) {
            throw new IllegalArgumentException("resourcePackDirectory must not be null");
        }
        this.resourcePackDirectory = resourcePackDirectory.toAbsolutePath().normalize();
    }

    @Override
    public Path getResourcePackDirectory() {
        return resourcePackDirectory;
    }

    @Override
    public List<ResourcePackInfo> getDiscoveredResourcePacks() {
        return discovered;
    }

    /**
     * @return immutable messages for packs skipped during the most recent scan
     */
    public List<String> getScanErrors() {
        return scanErrors;
    }

    /**
     * Creates the resource-pack directory if necessary and scans its immediate
     * children. A pack directory must contain {@code manifest.json} at its root.
     *
     * @return immutable snapshot of successfully parsed resource packs
     * @throws IOException if the pack directory cannot be created or listed
     */
    public synchronized List<ResourcePackInfo> scan() throws IOException {
        Files.createDirectories(resourcePackDirectory);

        List<ResourcePackInfo> found = new ArrayList<ResourcePackInfo>();
        List<String> errors = new ArrayList<String>();

        try (DirectoryStream<Path> entries = Files.newDirectoryStream(resourcePackDirectory)) {
            for (Path entry : entries) {
                try {
                    if (Files.isDirectory(entry)) {
                        Path manifest = entry.resolve("manifest.json");
                        if (Files.isRegularFile(manifest)) {
                            found.add(parseManifest(readLimited(Files.newInputStream(manifest)),
                                    entry, ResourcePackFormat.DIRECTORY));
                        }
                    } else if (Files.isRegularFile(entry)
                            && entry.getFileName().toString().toLowerCase(java.util.Locale.ROOT)
                                    .endsWith(".mcpack")) {
                        found.add(parseArchive(entry));
                    }
                } catch (Exception exception) {
                    errors.add(entry.getFileName() + ": " + safeMessage(exception));
                }
            }
        }

        discovered = Collections.unmodifiableList(found);
        scanErrors = Collections.unmodifiableList(errors);
        return discovered;
    }

    private ResourcePackInfo parseArchive(Path archive) throws IOException {
        try (ZipFile zip = new ZipFile(archive.toFile())) {
            ZipEntry manifest = zip.getEntry("manifest.json");
            if (manifest == null || manifest.isDirectory()) {
                throw new IOException("archive has no root manifest.json");
            }
            if (manifest.getSize() > MAX_MANIFEST_BYTES) {
                throw new IOException("manifest.json exceeds the 1 MiB limit");
            }
            return parseManifest(readLimited(zip.getInputStream(manifest)),
                    archive, ResourcePackFormat.MCPACK);
        }
    }

    private ResourcePackInfo parseManifest(InputStream input, Path source,
                                           ResourcePackFormat format) throws IOException {
        String json;
        try (InputStream stream = input) {
            json = new String(readLimited(stream), StandardCharsets.UTF_8);
        }

        JsonObject root = JsonParser.parseString(json).getAsJsonObject();
        JsonObject header = requiredObject(root, "header");
        String name = readText(header.get("name"), "header.name");
        String description = readText(header.get("description"), "header.description");
        UUID uuid;
        try {
            uuid = UUID.fromString(requiredString(header, "uuid"));
        } catch (IllegalArgumentException exception) {
            throw new IOException("header.uuid is not a valid UUID", exception);
        }

        JsonArray versionArray = requiredArray(header, "version");
        if (versionArray.size() != 3) {
            throw new IOException("header.version must contain three numbers");
        }
        List<Integer> version = new ArrayList<Integer>(3);
        for (JsonElement component : versionArray) {
            if (!component.isJsonPrimitive() || !component.getAsJsonPrimitive().isNumber()) {
                throw new IOException("header.version components must be integers");
            }
            int value = component.getAsInt();
            if (value < 0 || component.getAsDouble() != value) {
                throw new IOException("header.version components must be non-negative integers");
            }
            version.add(Integer.valueOf(value));
        }

        return new ResourcePackInfo(name, description, uuid, version,
                source.toAbsolutePath().normalize(), format);
    }

    private static byte[] readLimited(InputStream input) throws IOException {
        try (InputStream stream = input;
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[8192];
            int total = 0;
            int read;
            while ((read = stream.read(buffer)) != -1) {
                total += read;
                if (total > MAX_MANIFEST_BYTES) {
                    throw new IOException("manifest.json exceeds the 1 MiB limit");
                }
                output.write(buffer, 0, read);
            }
            return output.toByteArray();
        }
    }

    private static JsonObject requiredObject(JsonObject parent, String key) throws IOException {
        JsonElement value = parent.get(key);
        if (value == null || !value.isJsonObject()) {
            throw new IOException("manifest is missing object '" + key + "'");
        }
        return value.getAsJsonObject();
    }

    private static JsonArray requiredArray(JsonObject parent, String key) throws IOException {
        JsonElement value = parent.get(key);
        if (value == null || !value.isJsonArray()) {
            throw new IOException("manifest is missing array '" + key + "'");
        }
        return value.getAsJsonArray();
    }

    private static String requiredString(JsonObject parent, String key) throws IOException {
        JsonElement value = parent.get(key);
        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString()) {
            throw new IOException("manifest is missing string '" + key + "'");
        }
        return value.getAsString();
    }

    private static String readText(JsonElement value, String field) throws IOException {
        if (value == null) {
            throw new IOException("manifest is missing '" + field + "'");
        }
        if (value.isJsonPrimitive() && value.getAsJsonPrimitive().isString()) {
            return value.getAsString();
        }
        // Bedrock manifests may also encode localized text as {"value":"..."}.
        if (value.isJsonObject()) {
            JsonElement localized = value.getAsJsonObject().get("value");
            if (localized != null && localized.isJsonPrimitive()
                    && localized.getAsJsonPrimitive().isString()) {
                return localized.getAsString();
            }
        }
        throw new IOException("'" + field + "' must be a string or localized text object");
    }

    private static String safeMessage(Exception exception) {
        String message = exception.getMessage();
        return message == null || message.trim().isEmpty()
                ? exception.getClass().getSimpleName() : message;
    }
}
