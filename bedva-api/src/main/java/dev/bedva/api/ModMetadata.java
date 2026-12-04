package dev.bedva.api;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Immutable descriptive metadata for a BEDVA mod.
 */
public final class ModMetadata {
    private static final Pattern ID_PATTERN = Pattern.compile("[a-z][a-z0-9_-]{1,63}");

    private final String id;
    private final String name;
    private final String version;
    private final String description;
    private final List<String> authors;
    private final List<ModDependency> dependencies;

    private ModMetadata(Builder builder) {
        this.id = requireId(builder.id);
        this.name = requireText(builder.name, "name");
        this.version = requireText(builder.version, "version");
        this.description = builder.description == null ? "" : builder.description;
        this.authors = Collections.unmodifiableList(new ArrayList<String>(builder.authors));
        this.dependencies = Collections.unmodifiableList(new ArrayList<ModDependency>(builder.dependencies));
    }

    private static String requireId(String value) {
        if (value == null || !ID_PATTERN.matcher(value).matches()) {
            throw new IllegalArgumentException("id must start with a lowercase letter and contain only lowercase letters, digits, '_' or '-'");
        }
        return value;
    }

    private static String requireText(String value, String field) {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException(field + " must not be blank");
        }
        return value.trim();
    }

    public String getId() { return id; }
    public String getName() { return name; }
    public String getVersion() { return version; }
    public String getDescription() { return description; }
    public List<String> getAuthors() { return authors; }
    public List<ModDependency> getDependencies() { return dependencies; }

    public static Builder builder(String id, String name, String version) {
        return new Builder(id, name, version);
    }

    /** Builder for immutable mod metadata. */
    public static final class Builder {
        private final String id;
        private final String name;
        private final String version;
        private String description = "";
        private final List<String> authors = new ArrayList<String>();
        private final List<ModDependency> dependencies = new ArrayList<ModDependency>();

        private Builder(String id, String name, String version) {
            this.id = id;
            this.name = name;
            this.version = version;
        }

        public Builder description(String description) {
            this.description = description == null ? "" : description;
            return this;
        }

        public Builder author(String author) {
            authors.add(requireText(author, "author"));
            return this;
        }

        public Builder dependency(ModDependency dependency) {
            if (dependency == null) throw new IllegalArgumentException("dependency must not be null");
            dependencies.add(dependency);
            return this;
        }

        public ModMetadata build() {
            return new ModMetadata(this);
        }
    }
}
