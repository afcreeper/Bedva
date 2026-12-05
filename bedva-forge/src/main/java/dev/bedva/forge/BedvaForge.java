package dev.bedva.forge;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Main Forge entry point for Bedva. */
@Mod(BedvaForge.MOD_ID)
public final class BedvaForge {
    public static final String MOD_ID = "bedva";

    private static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);
    private final BedvaForgeRuntime runtime;

    @SuppressWarnings("removal")
    public BedvaForge() {
        runtime = new BedvaForgeRuntime();
        runtime.initialize();

        FMLJavaModLoadingContext.get().getModEventBus().addListener(runtime::onRegister);
        FMLJavaModLoadingContext.get().getModEventBus().addListener(
                BedvaContentRegistry::onEntityAttributes);

        MinecraftForge.EVENT_BUS.register(runtime);
        MinecraftForge.EVENT_BUS.addListener(BedvaContentRegistry::addCreativeContents);
        LOGGER.info("Bedva Forge integration initialized.");
    }
}
