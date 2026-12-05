package dev.bedva.core.addon;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipInputStream;

/**
 * Read-only index of the packs bundled inside a Bedrock .mcaddon archive.
 *
 * <p>A .mcaddon is a container, commonly holding one or more .mcpack files.
 * This class indexes the embedded pack manifests without extracting or
 * rewriting the source archive. It does not execute scripts or resolve pack
 * dependencies.</p>
 */
public final class BedrockAddonArchive implements AutoCloseable {
    private static final int MAX_PACKS = 128;
    private static final int MAX_MANIFEST_BYTES = 1024 * 1024;
    private static final long MAX_NESTED_SCAN_BYTES = 16L * 1024L * 1024L;
    private static final long MAX_EMBEDDED_PACK_BYTES = 256L * 1024L * 1024L;
    private static final int MAX_NESTED_ENTRIES = 4096;

    private final Path source;
    private final ZipFile archive;
    private final List<EmbeddedPack> packs;
    private boolean closed;

    private BedrockAddonArchive(Path source, ZipFile archive, List<EmbeddedPack> packs) {
        this.source = source;
        this.archive = archive;
        this.packs = Collections.unmodifiableList(new ArrayList<EmbeddedPack>(packs));
    }

    public static BedrockAddonArchive open(Path source) throws IOException {
        if (source == null) throw new IllegalArgumentException("source must not be null");
        Path normalized = source.toAbsolutePath().normalize();
        if (!normalized.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".mcaddon")) {
            throw new IOException("expected a .mcaddon archive");
        }

        ZipFile zip = new ZipFile(normalized.toFile());
        boolean success = false;
        try {
            List<EmbeddedPack> found = new ArrayList<EmbeddedPack>();
            Enumeration<? extends ZipEntry> entries = zip.entries();
            while (entries.hasMoreElements()) {
                ZipEntry entry = entries.nextElement();
                String name = normalize(entry.getName());
                if (entry.isDirectory() || name == null || !name.toLowerCase(Locale.ROOT).endsWith(".mcpack")) {
                    continue;
                }
                if (found.size() >= MAX_PACKS) {
                    throw new IOException("add-on contains more than " + MAX_PACKS + " embedded packs");
                }
                if (entry.getSize() > MAX_EMBEDDED_PACK_BYTES) {
                    throw new IOException("embedded pack exceeds the 256 MiB scan limit: " + name);
                }
                try (InputStream input = zip.getInputStream(entry)) {
                    found.add(readPackManifest(name, input));
                }
            }
            if (found.isEmpty()) {
                throw new IOException("add-on archive contains no embedded .mcpack files");
            }
            BedrockAddonArchive result = new BedrockAddonArchive(normalized, zip, found);
            success = true;
            return result;
        } finally {
            if (!success) zip.close();
        }
    }

    public Path getSource() {
        return source;
    }

    /** Embedded packs in archive order. */
    public List<EmbeddedPack> getPacks() throws IOException {
        ensureOpen();
        return packs;
    }

    /**
     * Opens an original file inside an embedded .mcpack. The entry is read
     * without extraction; the returned stream is independent of this archive.
     */
    public InputStream openPackFile(String embeddedPackPath, String packFilePath) throws IOException {
        ensureOpen();
        String packName = normalize(embeddedPackPath);
        String fileName = normalize(packFilePath);
        if (packName == null || fileName == null) throw new IOException("unsafe pack path");

        ZipEntry nested = archive.getEntry(packName);
        if (nested == null || nested.isDirectory()) return null;
        try (InputStream raw = archive.getInputStream(nested);
             ZipInputStream zip = new ZipInputStream(raw)) {
            long scanned = 0L;
            int count = 0;
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                if (++count > MAX_NESTED_ENTRIES) {
                    throw new IOException("embedded pack has too many entries");
                }
                String name = normalize(entry.getName());
                if (name == null) throw new IOException("embedded pack contains an unsafe path");
                if (!entry.isDirectory() && name.equals(fileName)) {
                    byte[] bytes = readLimited(zip, MAX_NESTED_SCAN_BYTES);
                    return new java.io.ByteArrayInputStream(bytes);
                }
                scanned += drain(zip, MAX_NESTED_SCAN_BYTES - scanned);
                if (scanned > MAX_NESTED_SCAN_BYTES) {
                    throw new IOException("embedded pack scan exceeds the 16 MiB limit");
                }
                zip.closeEntry();
            }
        }
        return null;
    }

    private static EmbeddedPack readPackManifest(String path, InputStream input) throws IOException {
        try (ZipInputStream zip = new ZipInputStream(input)) {
            long scanned = 0L;
            int count = 0;
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                if (++count > MAX_NESTED_ENTRIES) throw new IOException("embedded pack has too many entries");
                String name = normalize(entry.getName());
                if (name == null) throw new IOException("embedded pack contains an unsafe path");
                if (!entry.isDirectory() && "manifest.json".equals(name)) {
                    byte[] bytes = readLimited(zip, MAX_MANIFEST_BYTES);
                    return parseManifest(path, new String(bytes, StandardCharsets.UTF_8));
                }
                scanned += drain(zip, MAX_NESTED_SCAN_BYTES - scanned);
                if (scanned > MAX_NESTED_SCAN_BYTES) {
                    throw new IOException("embedded pack manifest scan exceeds the 16 MiB limit");
                }
                zip.closeEntry();
            }
        }
        throw new IOException("embedded pack has no root manifest.json: " + path);
    }

    private static EmbeddedPack parseManifest(String path, String json) throws IOException {
        try {
            JsonObject root = JsonParser.parseString(json).getAsJsonObject();
            JsonObject header = requiredObject(root, "header");
            String name = readText(header.get("name"), "header.name");
            String description = readText(header.get("description"), "header.description");
            UUID uuid = UUID.fromString(requiredString(header, "uuid"));
            List<Integer> version = readVersion(header.get("version"));
            List<ModuleInfo> modules = new ArrayList<ModuleInfo>();
            JsonArray moduleArray = requiredArray(root, "modules");
            for (JsonElement element : moduleArray) {
                if (!element.isJsonObject()) throw new IOException("modules must contain objects");
                JsonObject module = element.getAsJsonObject();
                String type = requiredString(module, "type");
                UUID moduleUuid = UUID.fromString(requiredString(module, "uuid"));
                List<Integer> moduleVersion = readVersion(module.get("version"));
                modules.add(new ModuleInfo(type, moduleUuid, moduleVersion));
            }
            List<Dependency> dependencies = new ArrayList<Dependency>();
            JsonElement dependencyElement = root.get("dependencies");
            if (dependencyElement != null && dependencyElement.isJsonArray()) {
                for (JsonElement element : dependencyElement.getAsJsonArray()) {
                    if (!element.isJsonObject()) continue;
                    JsonObject dependency = element.getAsJsonObject();
                    JsonElement uuidElement = dependency.get("uuid");
                    // module_name dependencies refer to built-in Script API modules.
                    if (uuidElement == null) continue;
                    if (!uuidElement.isJsonPrimitive() || !uuidElement.getAsJsonPrimitive().isString()) {
                        throw new IOException("dependency uuid must be a string");
                    }
                    String dependencyUuid = uuidElement.getAsString();
                    List<Integer> dependencyVersion = readVersion(dependency.get("version"));
                    dependencies.add(new Dependency(UUID.fromString(dependencyUuid), dependencyVersion));
                }
            }
            return new EmbeddedPack(path, name, description, uuid, version, modules, dependencies);
        } catch (IllegalArgumentException exception) {
            throw new IOException("invalid UUID or manifest value in embedded pack " + path, exception);
        }
    }

    private static List<Integer> readVersion(JsonElement value) throws IOException {
        List<Integer> result = new ArrayList<Integer>(3);
        if (value != null && value.isJsonArray()) {
            JsonArray array = value.getAsJsonArray();
            if (array.size() != 3) throw new IOException("version must contain three numbers");
            for (JsonElement part : array) {
                if (!part.isJsonPrimitive() || !part.getAsJsonPrimitive().isNumber()) {
                    throw new IOException("version components must be integers");
                }
                int number = part.getAsInt();
                if (number < 0 || part.getAsDouble() != number) {
                    throw new IOException("version components must be non-negative integers");
                }
                result.add(Integer.valueOf(number));
            }
            return result;
        }
        if (value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isString()) {
            String[] parts = value.getAsString().split("\\\\.");
            if (parts.length != 3) throw new IOException("version string must use major.minor.patch");
            for (String part : parts) {
                try {
                    int number = Integer.parseInt(part);
                    if (number < 0) throw new NumberFormatException();
                    result.add(Integer.valueOf(number));
                } catch (NumberFormatException exception) {
                    throw new IOException("version string must contain numeric major.minor.patch", exception);
                }
            }
            return result;
        }
        throw new IOException("version must be a three-part array or semantic version string");
    }

    private static JsonObject requiredObject(JsonObject parent, String key) throws IOException {
        JsonElement value = parent.get(key);
        if (value == null || !value.isJsonObject()) throw new IOException("manifest missing object " + key);
        return value.getAsJsonObject();
    }

    private static JsonArray requiredArray(JsonObject parent, String key) throws IOException {
        JsonElement value = parent.get(key);
        if (value == null || !value.isJsonArray()) throw new IOException("manifest missing array " + key);
        return value.getAsJsonArray();
    }

    private static String requiredString(JsonObject parent, String key) throws IOException {
        JsonElement value = parent.get(key);
        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString()) {
            throw new IOException("manifest missing string " + key);
        }
        return value.getAsString();
    }

    private static String readText(JsonElement value, String field) throws IOException {
        if (value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isString()) {
            return value.getAsString();
        }
        if (value != null && value.isJsonObject()) {
            JsonElement localized = value.getAsJsonObject().get("value");
            if (localized != null && localized.isJsonPrimitive() && localized.getAsJsonPrimitive().isString()) {
                return localized.getAsString();
            }
        }
        throw new IOException("manifest missing text field " + field);
    }

    private static byte[] readLimited(InputStream input, long limit) throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        long total = 0;
        int read;
        while ((read = input.read(buffer)) != -1) {
            total += read;
            if (total > limit) throw new IOException("entry exceeds the configured read limit");
            output.write(buffer, 0, read);
        }
        return output.toByteArray();
    }

    private static long drain(InputStream input, long remaining) throws IOException {
        if (remaining < 0) throw new IOException("nested archive scan limit exceeded");
        byte[] buffer = new byte[8192];
        long total = 0;
        int read;
        while ((read = input.read(buffer)) != -1) {
            total += read;
            if (total > remaining) throw new IOException("nested archive scan limit exceeded");
        }
        return total;
    }

    private static String normalize(String path) {
        if (path == null || path.trim().isEmpty() || path.indexOf('\0') >= 0) return null;
        String value = path.replace('\\', '/');
        while (value.startsWith("./")) value = value.substring(2);
        if (value.startsWith("/") || value.contains("//") || value.equals("..")
                || value.startsWith("../") || value.contains("/../")) return null;
        return value;
    }

    private void ensureOpen() throws IOException {
        if (closed) throw new IOException("add-on archive is closed");
    }

    @Override
    public void close() throws IOException {
        if (!closed) {
            closed = true;
            archive.close();
        }
    }

    public static final class EmbeddedPack {
        private final String path, name, description;
        private final UUID uuid;
        private final List<Integer> version;
        private final List<ModuleInfo> modules;
        private final List<Dependency> dependencies;

        private EmbeddedPack(String path, String name, String description, UUID uuid,
                             List<Integer> version, List<ModuleInfo> modules, List<Dependency> dependencies) {
            this.path = path; this.name = name; this.description = description; this.uuid = uuid;
            this.version = immutable(version); this.modules = Collections.unmodifiableList(new ArrayList<ModuleInfo>(modules));
            this.dependencies = Collections.unmodifiableList(new ArrayList<Dependency>(dependencies));
        }
        public String getPath() { return path; }
        public String getName() { return name; }
        public String getDescription() { return description; }
        public UUID getUuid() { return uuid; }
        public List<Integer> getVersion() { return version; }
        public List<ModuleInfo> getModules() { return modules; }
        public List<Dependency> getDependencies() { return dependencies; }
    }

    public static final class ModuleInfo {
        private final String type;
        private final UUID uuid;
        private final List<Integer> version;
        private ModuleInfo(String type, UUID uuid, List<Integer> version) {
            this.type = type; this.uuid = uuid; this.version = immutable(version);
        }
        public String getType() { return type; }
        public UUID getUuid() { return uuid; }
        public List<Integer> getVersion() { return version; }
    }

    public static final class Dependency {
        private final UUID uuid;
        private final List<Integer> version;
        private Dependency(UUID uuid, List<Integer> version) {
            this.uuid = uuid; this.version = immutable(version);
        }
        public UUID getUuid() { return uuid; }
        public List<Integer> getVersion() { return version; }
    }

    private static List<Integer> immutable(List<Integer> values) {
        return Collections.unmodifiableList(new ArrayList<Integer>(values));
    }
}
