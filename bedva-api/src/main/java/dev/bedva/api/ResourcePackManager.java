package dev.bedva.api;

import java.nio.file.Path;
import java.util.List;

/**
 * Read-only discovery service for Bedrock resource packs.
 *
 * <p>Resource packs may be supplied as standalone {@code .mcpack} files or
 * as directories containing a Bedrock {@code manifest.json}. Discovery does
 * not imply that a pack has been translated or applied to the Java game.</p>
 */
public interface ResourcePackManager {

    /**
     * @return the directory BEDVA scans for user-provided resource packs
     */
    Path getResourcePackDirectory();

    /**
     * Lists resource packs whose manifests BEDVA has successfully discovered.
     *
     * @return an immutable snapshot; never {@code null}
     */
    List<ResourcePackInfo> getDiscoveredResourcePacks();
}
