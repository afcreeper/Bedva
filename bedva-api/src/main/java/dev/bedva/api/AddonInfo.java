package dev.bedva.api;

import java.nio.file.Path;

/**
 * Describes a discovered Bedrock add-on package.
 */
public final class AddonInfo {
    private final String fileName;
    private final Path path;
    private final AddonFormat format;

    /**
     * Creates an add-on description.
     *
     * @param fileName displayed file name
     * @param path package path
     * @param format detected package format
     */
    public AddonInfo(String fileName, Path path, AddonFormat format) {
        if (fileName == null || fileName.trim().isEmpty()) {
            throw new IllegalArgumentException("fileName must not be blank");
        }
        if (path == null) {
            throw new IllegalArgumentException("path must not be null");
        }
        if (format == null) {
            throw new IllegalArgumentException("format must not be null");
        }
        this.fileName = fileName;
        this.path = path;
        this.format = format;
    }

    public String getFileName() {
        return fileName;
    }

    public Path getPath() {
        return path;
    }

    public AddonFormat getFormat() {
        return format;
    }
}
