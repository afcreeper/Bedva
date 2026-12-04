package dev.bedva.api;

/**
 * Provides access to registries exposed by the active BEDVA runtime.
 */
public interface RegistryManager {

    /**
     * Looks up a registry by its namespaced type identifier.
     *
     * @param registryId registry type identifier
     * @param <T> registered object type
     * @return the registry, or {@code null} when that registry type is unavailable
     */
    <T> Registry<T> getRegistry(ResourceId registryId);
}
