package dev.bedva.forge;

import dev.bedva.core.addon.BedrockAddonProcessor;
import net.minecraftforge.event.RegisterEvent;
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
 * Connects Forge's registry and server lifecycles to Bedva Core.
 * Add-ons are scanned before Forge registry events so their custom entries
 * can be registered before Minecraft freezes those registries.
 */
public final class BedvaForgeRuntime {
    private static final Logger LOGGER = LoggerFactory.getLogger("bedva/runtime");

    private final Path addonDirectory;
    private final BedrockAddonProcessor addonProcessor;
    private BedrockAddonProcessor.DirectoryResult loadedAddons;
    private BedvaScriptRuntime scriptRuntime;

    public BedvaForgeRuntime() {
        this.addonDirectory = FMLPaths.GAMEDIR.get().resolve("addons").normalize();
        this.addonProcessor = new BedrockAddonProcessor();
    }

    /** Creates and scans the active instance's add-ons directory before registry events. */
    public void initialize() {
        try {
            Files.createDirectories(addonDirectory);
            LOGGER.info("Bedva add-ons directory: {}", addonDirectory);
            loadedAddons = addonProcessor.processDirectory(addonDirectory);
            BedvaContentRegistry.prepare(loadedAddons);
            logScanResult();
        } catch (IOException | RuntimeException exception) {
            LOGGER.error("Bedva could not prepare add-ons before registry registration.", exception);
        }
    }

    /** Mod-bus registry callback; called once for each Forge registry. */
    public void onRegister(RegisterEvent event) {
        BedvaContentRegistry.register(event);
    }

    private void logScanResult() {
        if (loadedAddons == null) return;
        int packCount = 0;
        for (BedrockAddonProcessor.ImportedAddon addon : loadedAddons.getAddons()) {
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
        for (String diagnostic : loadedAddons.getDiagnostics()) {
            LOGGER.warn("Bedva add-on scan: {}", diagnostic);
        }
        LOGGER.info("Bedva Core prepared {} package(s) and {} pack(s) for Forge registry events.",
                loadedAddons.getAddons().size(), packCount);
    }

    @SubscribeEvent
    public void onServerStarting(ServerStartingEvent event) {
        if (loadedAddons == null) {
            LOGGER.warn("No Bedva add-on snapshot is available; gameplay content will not be loaded.");
            return;
        }
        scriptRuntime = new BedvaScriptRuntime(event.getServer());
        scriptRuntime.load(loadedAddons);
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(scriptRuntime);
        LOGGER.info("Bedva server bridge started. Custom entity shells, blocks and items were "
                + "registered during mod loading; script API support is partial.");
    }

    @SubscribeEvent
    public void onServerStopping(ServerStoppingEvent event) {
        if (scriptRuntime != null) {
            scriptRuntime.close();
            net.minecraftforge.common.MinecraftForge.EVENT_BUS.unregister(scriptRuntime);
            scriptRuntime = null;
        }
        LOGGER.info("Bedva Forge integration stopping.");
    }

    public Path getAddonDirectory() {
        return addonDirectory;
    }

    public BedrockAddonProcessor.DirectoryResult getLoadedAddons() {
        return loadedAddons;
    }
}
