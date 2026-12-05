package dev.bedva.forge;

import dev.bedva.core.addon.BedrockAddonProcessor;
import net.minecraftforge.event.server.ServerStartingEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.loading.FMLPaths;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Connects Forge's server lifecycle to the platform-neutral Bedva Core.
 *
 * <p>At this stage the bridge discovers and interprets installed Bedrock
 * packages. It deliberately does not apply definitions to live game objects.</p>
 */
public final class BedvaForgeRuntime {
    private static final Logger LOGGER = LoggerFactory.getLogger("bedva/runtime");

    private final Path addonDirectory;
    private final BedrockAddonProcessor addonProcessor;

    public BedvaForgeRuntime() {
        this.addonDirectory = FMLPaths.GAMEDIR.get().resolve("addons").normalize();
        this.addonProcessor = new BedrockAddonProcessor();
    }

    /** Creates the active instance's add-ons directory during mod startup. */
    public void initialize() {
        try {
            Files.createDirectories(addonDirectory);
            LOGGER.info("Bedva add-ons directory: {}", addonDirectory);
        } catch (IOException exception) {
            LOGGER.error("Could not create Bedva add-ons directory at {}", addonDirectory, exception);
        }
    }

    /**
     * Runs the existing Core processing pipeline when a Forge server starts.
     * This also runs for an integrated single-player server.
     */
    @SubscribeEvent
    public void onServerStarting(ServerStartingEvent event) {
        LOGGER.info("Scanning Bedva add-ons before the Minecraft server starts...");
        try {
            BedrockAddonProcessor.DirectoryResult result =
                    addonProcessor.processDirectory(addonDirectory);

            int packCount = 0;
            for (BedrockAddonProcessor.ImportedAddon addon : result.getAddons()) {
                BedrockAddonProcessor.AddonResult addonResult = addon.getResult();
                packCount += addonResult.getPackCount();
                LOGGER.info("Processed Bedrock package {} ({} pack(s))",
                        addon.getPath().getFileName(), addonResult.getPackCount());

                for (BedrockAddonProcessor.PackResult pack : addonResult.getPacks()) {
                    LOGGER.info("Indexed Bedrock pack '{}' version {}",
                            pack.getName(), pack.getVersion());
                    for (String diagnostic : pack.getDiagnostics()) {
                        LOGGER.warn("[{}] {}", pack.getName(), diagnostic);
                    }
                }
                for (String diagnostic : addonResult.getDiagnostics()) {
                    LOGGER.warn("[{}] {}", addon.getPath().getFileName(), diagnostic);
                }
            }

            for (String diagnostic : result.getDiagnostics()) {
                LOGGER.warn("Bedva add-on scan: {}", diagnostic);
            }
            LOGGER.info("Bedva Core scan complete: {} package(s), {} pack(s). "
                    + "Definitions are indexed; live gameplay application is not implemented yet.",
                    result.getAddons().size(), packCount);
        } catch (IOException | RuntimeException exception) {
            LOGGER.error("Bedva Core could not complete the add-on scan.", exception);
        }
    }

    @SubscribeEvent
    public void onServerStopping(ServerStoppingEvent event) {
        LOGGER.info("Bedva Forge integration stopping.");
    }

    public Path getAddonDirectory() {
        return addonDirectory;
    }
}
