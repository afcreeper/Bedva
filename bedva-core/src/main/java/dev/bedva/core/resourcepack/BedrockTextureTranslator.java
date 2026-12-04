package dev.bedva.core.resourcepack;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;

/**
 * Converts common Bedrock resource-pack PNG texture paths into a Java
 * resource-pack ZIP. PNG pixel data is preserved; this class translates
 * resource locations, not Bedrock-specific rendering or material semantics.
 */
public final class BedrockTextureTranslator {
    private static final int MAX_TEXTURE_BYTES = 16 * 1024 * 1024;
    private static final long MAX_TOTAL_TEXTURE_BYTES = 256L * 1024L * 1024L;
    private static final int MAX_TEXTURE_COUNT = 10000;

    /**
     * Translates a directory or .mcpack archive into a Java resource-pack ZIP.
     *
     * @param source unpacked Bedrock resource pack or .mcpack archive
     * @param outputZip destination ZIP file
     * @param javaPackFormat Java resource-pack format number for the target version
     */
    public TranslationReport translate(Path source, Path outputZip, int javaPackFormat)
            throws IOException {
        if (source == null || outputZip == null) {
            throw new IllegalArgumentException("source and outputZip must not be null");
        }
        if (javaPackFormat < 1) {
            throw new IllegalArgumentException("javaPackFormat must be positive");
        }

        Path normalizedSource = source.toAbsolutePath().normalize();
        Path normalizedOutput = outputZip.toAbsolutePath().normalize();
        if (normalizedSource.equals(normalizedOutput)) {
            throw new IOException("output ZIP cannot overwrite the source pack");
        }
        if (!Files.isDirectory(normalizedSource) && !Files.isRegularFile(normalizedSource)) {
            throw new IOException("source pack does not exist");
        }

        Path parent = normalizedOutput.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }

        List<String> converted = new ArrayList<String>();
        List<String> skipped = new ArrayList<String>();
        Set<String> outputNames = new HashSet<String>();
        long[] totalBytes = new long[] {0L};

        try (OutputStream fileOutput = Files.newOutputStream(normalizedOutput);
             ZipOutputStream zipOutput = new ZipOutputStream(fileOutput)) {
            writePackMetadata(zipOutput, javaPackFormat);

            if (Files.isDirectory(normalizedSource)) {
                try (java.util.stream.Stream<Path> paths = Files.walk(normalizedSource)) {
                    java.util.Iterator<Path> iterator = paths.iterator();
                    while (iterator.hasNext()) {
                        Path file = iterator.next();
                        if (!Files.isRegularFile(file)) {
                            continue;
                        }
                        String relative = normalizedSource.relativize(file).toString()
                                .replace('\\', '/');
                        processTexture(relative, Files.newInputStream(file), zipOutput,
                                converted, skipped, outputNames, totalBytes);
                    }
                }
            } else {
                try (ZipFile archive = new ZipFile(normalizedSource.toFile())) {
                    java.util.Enumeration<? extends ZipEntry> entries = archive.entries();
                    while (entries.hasMoreElements()) {
                        ZipEntry entry = entries.nextElement();
                        if (!entry.isDirectory()) {
                            processTexture(entry.getName(), archive.getInputStream(entry),
                                    zipOutput, converted, skipped, outputNames, totalBytes);
                        }
                    }
                }
            }

            translateTextureAliases(normalizedSource, zipOutput, converted, skipped,
                    outputNames, totalBytes);
        } catch (IOException exception) {
            Files.deleteIfExists(normalizedOutput);
            throw exception;
        }

        return new TranslationReport(converted, skipped, normalizedOutput);
    }

    private static void processTexture(String sourceName, InputStream input,
                                       ZipOutputStream output, List<String> converted,
                                       List<String> skipped, Set<String> outputNames,
                                       long[] totalBytes) throws IOException {
        String target = mapTexturePath(sourceName);
        if (target == null) {
            closeQuietly(input);
            if (sourceName.toLowerCase(Locale.ROOT).contains("textures/")) {
                skipped.add(sourceName + " (unsupported texture path or format)");
            }
            return;
        }
        if (converted.size() >= MAX_TEXTURE_COUNT) {
            closeQuietly(input);
            skipped.add(sourceName + " (texture count limit reached)");
            return;
        }
        if (!outputNames.add(target)) {
            closeQuietly(input);
            skipped.add(sourceName + " (collides with " + target + ")");
            return;
        }

        byte[] bytes;
        try (InputStream stream = input) {
            bytes = readBounded(stream, MAX_TEXTURE_BYTES);
        } catch (IOException exception) {
            skipped.add(sourceName + " (" + exception.getMessage() + ")");
            return;
        }
        if (totalBytes[0] + bytes.length > MAX_TOTAL_TEXTURE_BYTES) {
            skipped.add(sourceName + " (total texture size limit reached)");
            return;
        }
        totalBytes[0] += bytes.length;

        ZipEntry outputEntry = new ZipEntry(target);
        output.putNextEntry(outputEntry);
        output.write(bytes);
        output.closeEntry();
        converted.add(sourceName + " -> " + target);
    }

    /**
     * Maps common Bedrock texture directories to Java's conventional locations.
     * Returns null for non-PNG files, unsafe paths, and unknown directories.
     */
    static String mapTexturePath(String sourceName) {
        if (sourceName == null || sourceName.indexOf('\\0') >= 0) {
            return null;
        }
        String path = sourceName.replace('\\', '/');
        while (path.startsWith("./")) {
            path = path.substring(2);
        }
        if (path.startsWith("/") || path.contains("../") || path.equals("..")) {
            return null;
        }

        String lower = path.toLowerCase(Locale.ROOT);
        if (!lower.startsWith("textures/") || !lower.endsWith(".png")) {
            return null;
        }

        String relative = path.substring("textures/".length());
        String lowerRelative = relative.toLowerCase(Locale.ROOT);
        String javaFolder;

        if (lowerRelative.startsWith("blocks/")) {
            javaFolder = "block/";
            relative = relative.substring("blocks/".length());
        } else if (lowerRelative.startsWith("block/")) {
            javaFolder = "block/";
            relative = relative.substring("block/".length());
        } else if (lowerRelative.startsWith("items/")) {
            javaFolder = "item/";
            relative = relative.substring("items/".length());
        } else if (lowerRelative.startsWith("item/")) {
            javaFolder = "item/";
            relative = relative.substring("item/".length());
        } else if (lowerRelative.startsWith("entity/")) {
            javaFolder = "entity/";
            relative = relative.substring("entity/".length());
        } else if (lowerRelative.startsWith("environment/")) {
            javaFolder = "environment/";
            relative = relative.substring("environment/".length());
        } else if (lowerRelative.startsWith("gui/")) {
            javaFolder = "gui/";
            relative = relative.substring("gui/".length());
        } else if (lowerRelative.startsWith("particle/")) {
            javaFolder = "particle/";
            relative = relative.substring("particle/".length());
        } else if (lowerRelative.startsWith("painting/")) {
            javaFolder = "painting/";
            relative = relative.substring("painting/".length());
        } else if (lowerRelative.startsWith("map/")) {
            javaFolder = "map/";
            relative = relative.substring("map/".length());
        } else if (lowerRelative.startsWith("misc/")) {
            javaFolder = "misc/";
            relative = relative.substring("misc/".length());
        } else if (lowerRelative.startsWith("models/armor/")) {
            javaFolder = "models/armor/";
            relative = relative.substring("models/armor/".length());
        } else {
            return null;
        }

        if (relative.isEmpty() || relative.contains("../")) {
            return null;
        }
        String normalized = relative.toLowerCase(Locale.ROOT);
        if (normalized.startsWith("/") || normalized.contains("//")) {
            return null;
        }
        return "assets/minecraft/textures/" + javaFolder + normalized;
    }

    /**
     * Reads Bedrock terrain_texture.json and item_texture.json aliases and
     * emits additional Java texture names for aliases whose source PNG exists.
     * This makes alias-based textures addressable; it does not create Java
     * blockstates, item models, or Bedrock material definitions.
     */
    private static void translateTextureAliases(Path source, ZipOutputStream output,
                                                List<String> converted, List<String> skipped,
                                                Set<String> outputNames, long[] totalBytes)
            throws IOException {
        translateAliasFile(source, "textures/terrain_texture.json", "block",
                output, converted, skipped, outputNames, totalBytes);
        translateAliasFile(source, "textures/item_texture.json", "item",
                output, converted, skipped, outputNames, totalBytes);
    }

    private static void translateAliasFile(Path source, String metadataPath, String javaFolder,
                                           ZipOutputStream output, List<String> converted,
                                           List<String> skipped, Set<String> outputNames,
                                           long[] totalBytes) throws IOException {
        byte[] metadata;
        try (InputStream input = openSourceEntry(source, metadataPath)) {
            if (input == null) {
                return;
            }
            metadata = readBounded(input, 1024 * 1024);
        } catch (IOException exception) {
            skipped.add(metadataPath + " (" + exception.getMessage() + ")");
            return;
        }

        JsonObject root;
        try {
            root = JsonParser.parseString(new String(metadata, StandardCharsets.UTF_8))
                    .getAsJsonObject();
        } catch (RuntimeException exception) {
            skipped.add(metadataPath + " (invalid JSON)");
            return;
        }
        JsonElement dataElement = root.get("texture_data");
        if (dataElement == null || !dataElement.isJsonObject()) {
            skipped.add(metadataPath + " (missing texture_data object)");
            return;
        }

        for (java.util.Map.Entry<String, JsonElement> entry
                : dataElement.getAsJsonObject().entrySet()) {
            String alias = safeAlias(entry.getKey());
            if (alias == null) {
                skipped.add(metadataPath + ": invalid alias " + entry.getKey());
                continue;
            }
            String sourceTexture = findTexturePath(entry.getValue());
            if (sourceTexture == null) {
                skipped.add(metadataPath + ": " + entry.getKey()
                        + " has no supported texture path");
                continue;
            }

            String sourcePng = sourceTexture.toLowerCase(Locale.ROOT).endsWith(".png")
                    ? sourceTexture : sourceTexture + ".png";
            String target = "assets/minecraft/textures/" + javaFolder + alias + ".png";
            if (outputNames.contains(target)) {
                continue;
            }
            if (converted.size() >= MAX_TEXTURE_COUNT) {
                skipped.add(metadataPath + ": texture count limit reached");
                return;
            }

            try (InputStream texture = openSourceEntry(source, sourcePng)) {
                if (texture == null) {
                    skipped.add(metadataPath + ": missing source " + sourcePng);
                    continue;
                }
                byte[] bytes = readBounded(texture, MAX_TEXTURE_BYTES);
                if (totalBytes[0] + bytes.length > MAX_TOTAL_TEXTURE_BYTES) {
                    skipped.add(metadataPath + ": total texture size limit reached");
                    return;
                }
                outputNames.add(target);
                totalBytes[0] += bytes.length;
                output.putNextEntry(new ZipEntry(target));
                output.write(bytes);
                output.closeEntry();
                converted.add(sourcePng + " -> " + target + " (alias)");
            } catch (IOException exception) {
                skipped.add(metadataPath + ": " + sourcePng + " ("
                        + exception.getMessage() + ")");
            }
        }
    }

    private static String findTexturePath(JsonElement definition) {
        if (definition == null || !definition.isJsonObject()) {
            return null;
        }
        JsonElement textures = definition.getAsJsonObject().get("textures");
        if (textures == null) {
            return null;
        }
        if (textures.isJsonPrimitive() && textures.getAsJsonPrimitive().isString()) {
            return normalizeBedrockTexturePath(textures.getAsString());
        }
        if (textures.isJsonArray()) {
            JsonArray array = textures.getAsJsonArray();
            for (JsonElement element : array) {
                if (element.isJsonPrimitive() && element.getAsJsonPrimitive().isString()) {
                    String path = normalizeBedrockTexturePath(element.getAsString());
                    if (path != null) {
                        return path;
                    }
                }
            }
        }
        return null;
    }

    private static String normalizeBedrockTexturePath(String value) {
        if (value == null || value.trim().isEmpty()) {
            return null;
        }
        String path = value.trim().replace('\\\\', '/');
        while (path.startsWith("./")) {
            path = path.substring(2);
        }
        if (path.startsWith("/") || path.contains("../") || path.equals("..")) {
            return null;
        }
        if (!path.startsWith("textures/")) {
            path = "textures/" + path;
        }
        return path;
    }

    private static String safeAlias(String alias) {
        if (alias == null || alias.trim().isEmpty()) {
            return null;
        }
        String value = alias.toLowerCase(Locale.ROOT).replace('\\\\', '/');
        if (value.startsWith("/") || value.contains("../") || value.equals("..")
                || value.contains("//") || value.endsWith("/")) {
            return null;
        }
        for (String part : value.split("/")) {
            if (!part.matches("[a-z0-9_.-]+") || part.equals(".") || part.equals("..")) {
                return null;
            }
        }
        return value;
    }

    private static InputStream openSourceEntry(Path source, String entryName) throws IOException {
        String safeName = entryName.replace('\\\\', '/');
        if (safeName.startsWith("/") || safeName.contains("../")) {
            return null;
        }
        if (Files.isDirectory(source)) {
            Path file = source.resolve(safeName).normalize();
            if (!file.startsWith(source) || !Files.isRegularFile(file)) {
                return null;
            }
            return Files.newInputStream(file);
        }
        ZipFile archive = new ZipFile(source.toFile());
        ZipEntry entry = archive.getEntry(safeName);
        if (entry == null || entry.isDirectory()) {
            archive.close();
            return null;
        }
        // The returned stream closes the owning ZipFile as well.
        InputStream stream = archive.getInputStream(entry);
        return new java.io.FilterInputStream(stream) {
            @Override
            public void close() throws IOException {
                try {
                    super.close();
                } finally {
                    archive.close();
                }
            }
        };
    }

    private static byte[] readBounded(InputStream input, int limit) throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int total = 0;
        int read;
        while ((read = input.read(buffer)) != -1) {
            total += read;
            if (total > limit) {
                throw new IOException("texture exceeds the 16 MiB per-file limit");
            }
            output.write(buffer, 0, read);
        }
        return output.toByteArray();
    }

    private static void writePackMetadata(ZipOutputStream output, int packFormat)
            throws IOException {
        JsonObject root = new JsonObject();
        JsonObject pack = new JsonObject();
        pack.addProperty("pack_format", packFormat);
        pack.addProperty("description", "Converted Bedrock textures by BEDVA");
        root.add("pack", pack);

        ZipEntry metadata = new ZipEntry("pack.mcmeta");
        output.putNextEntry(metadata);
        output.write(root.toString().getBytes(StandardCharsets.UTF_8));
        output.closeEntry();
    }

    private static void closeQuietly(InputStream input) {
        try {
            input.close();
        } catch (IOException ignored) {
            // The source entry is already being skipped.
        }
    }

    /** Immutable summary of one texture translation run. */
    public static final class TranslationReport {
        private final List<String> convertedTextures;
        private final List<String> skippedTextures;
        private final Path output;

        private TranslationReport(List<String> converted, List<String> skipped, Path output) {
            this.convertedTextures = Collections.unmodifiableList(
                    new ArrayList<String>(converted));
            this.skippedTextures = Collections.unmodifiableList(
                    new ArrayList<String>(skipped));
            this.output = output;
        }

        public List<String> getConvertedTextures() {
            return convertedTextures;
        }

        public List<String> getSkippedTextures() {
            return skippedTextures;
        }

        public Path getOutput() {
            return output;
        }

        public int getConvertedCount() {
            return convertedTextures.size();
        }

        public int getSkippedCount() {
            return skippedTextures.size();
        }
    }
}
