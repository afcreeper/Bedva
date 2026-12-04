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

    /** @return the runtime version of BEDVA */
    String getBedvaVersion();

    /** @return the Minecraft version currently being launched */
    String getGameVersion();

    /** @return the metadata belonging to the current extension */
    ModMetadata getModMetadata();

    /** @return the directory in which users place Bedrock add-on packages */
    Path getAddonDirectory();

    /** @return the extension's logger */
    Logger getLogger();

    /** @return the add-on discovery service */
    AddonManager getAddonManager();

    /** @return the Bedrock resource-pack discovery service */
    ResourcePackManager getResourcePackManager();

    /** @return the shared event bus */
    EventBus getEventBus();

    /** @return registries exposed by the active BEDVA runtime */
    RegistryManager getRegistryManager();
}
