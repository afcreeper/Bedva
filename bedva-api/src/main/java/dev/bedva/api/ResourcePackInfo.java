package dev.bedva.api;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 * Immutable manifest metadata for a discovered Bedrock resource pack.
 *
 * <p>The version is the three-part version declared by the pack manifest.
 * This class describes metadata only; it does not expose or translate pack
 * assets.</p>
 */
public final class ResourcePackInfo {
    private final String name;
    private final String description;
    private final UUID uuid;
    private final List<Integer> version;
    private final Path path;
    private final ResourcePackFormat format;

    /**
     * Creates a resource-pack description.
     *
     * @param name pack name from its manifest
     * @param description pack description from its manifest
     * @param uuid pack header UUID
     * @param version three non-negative manifest version components
     * @param path path to the pack file or directory
     * @param format detected source format
     */
    public ResourcePackInfo(
            String name,
            String description,
            UUID uuid,
            List<Integer> version,
            Path path,
            ResourcePackFormat format) {
        if (name == null || name.trim().isEmpty()) {
            throw new IllegalArgumentException("name must not be blank");
        }
        if (description == null) {
            throw new IllegalArgumentException("description must not be null");
        }
        if (uuid == null) {
            throw new IllegalArgumentException("uuid must not be null");
        }
        if (version == null || version.size() != 3) {
            throw new IllegalArgumentException("version must contain exactly three components");
        }
        List<Integer> versionCopy = new ArrayList<Integer>(version);
        for (Integer component : versionCopy) {
            if (component == null || component.intValue() < 0) {
                throw new IllegalArgumentException("version components must be non-negative");
            }
        }
        if (path == null) {
            throw new IllegalArgumentException("path must not be null");
        }
        if (format == null) {
            throw new IllegalArgumentException("format must not be null");
        }

        this.name = name;
        this.description = description;
        this.uuid = uuid;
        this.version = Collections.unmodifiableList(versionCopy);
        this.path = path;
        this.format = format;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public UUID getUuid() {
        return uuid;
    }

    /**
     * @return an immutable three-component manifest version
     */
    public List<Integer> getVersion() {
        return version;
    }

    /**
     * @return path to the source pack file or directory
     */
    public Path getPath() {
        return path;
    }

    public ResourcePackFormat getFormat() {
        return format;
    }
}
