package dev.bedva.api;

import java.nio.file.Path;
import java.util.List;

/**
 * Read-only view of Bedrock add-on packages known to BEDVA.
 *
 * <p>This first API revision supports discovery only. Importing, translating,
 * enabling, and reloading packs will be added when those runtime systems exist.</p>
 */
public interface AddonManager {

    /**
     * @return the directory BEDVA uses for user-provided add-on packages
     */
    Path getAddonDirectory();

    /**
     * Lists add-on packages discovered by BEDVA.
     *
     * @return an immutable snapshot; never {@code null}
     */
    List<AddonInfo> getDiscoveredAddons();
}
