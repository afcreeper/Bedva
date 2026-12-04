package dev.bedva.api;

import java.util.Objects;

/**
 * Namespaced identifier used by BEDVA APIs.
 *
 * <p>Examples: {@code example:magic_wand} and {@code bedva:default}.</p>
 */
public final class ResourceId {
    private final String namespace;
    private final String path;

    public ResourceId(String namespace, String path) {
        if (namespace == null || !namespace.matches("[a-z0-9_.-]+")) {
            throw new IllegalArgumentException("Invalid resource namespace");
        }
        if (path == null || !path.matches("[a-z0-9/._-]+")) {
            throw new IllegalArgumentException("Invalid resource path");
        }
        this.namespace = namespace;
        this.path = path;
    }

    public String getNamespace() { return namespace; }
    public String getPath() { return path; }

    @Override
    public String toString() { return namespace + ":" + path; }

    @Override
    public boolean equals(Object other) {
        if (this == other) return true;
        if (!(other instanceof ResourceId)) return false;
        ResourceId that = (ResourceId) other;
        return namespace.equals(that.namespace) && path.equals(that.path);
    }

    @Override
    public int hashCode() { return Objects.hash(namespace, path); }
}
