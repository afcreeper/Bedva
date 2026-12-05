package dev.bedva.forge;

import net.minecraftforge.fml.common.Mod;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Forge entry point for Bedva.
 *
 * <p>This initial integration only confirms mod discovery. Core runtime
 * initialization and Minecraft gameplay bridges are added in later stages.</p>
 */
@Mod(BedvaForge.MOD_ID)
public final class BedvaForge {
    public static final String MOD_ID = "bedva";

    private static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public BedvaForge() {
        LOGGER.info("Bedva Forge integration discovered. Core game integration is not wired yet.");
    }
}
