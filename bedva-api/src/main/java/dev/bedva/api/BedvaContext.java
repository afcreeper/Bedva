package dev.bedva.api;

import java.nio.file.Path;
import java.util.logging.Logger;

/**
 * Runtime information and services exposed to a BEDVA extension.
 *
 * <p>Implementations are supplied by the BEDVA loader. The API deliberately
 * avoids exposing Minecraft-version-specific classes here.</p>
 */
public interface BedvaContext {

    /**
     * @return the BEDVA runtime version
     */
    String getBedvaVersion();

    /**
     * @return the Minecraft version currently being launched
     */
    String getGameVersion();

    /**
     * @return the directory in which users place Bedrock add-on packages
     */
    Path getAddonDirectory();

    /**
     * @return the extension's logger
     */
    Logger getLogger();

    /**
     * @return the add-on discovery service
     */
    AddonManager getAddonManager();
}
