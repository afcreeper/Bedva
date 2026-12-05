package dev.bedva.forge.client;

import dev.bedva.forge.BedvaContentRegistry;
import dev.bedva.forge.BedvaEntity;
import dev.bedva.forge.BedvaForge;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.renderer.entity.PigRenderer;
import net.minecraft.world.entity.EntityType;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Client-only Forge hooks. This class is never loaded on a dedicated server. */
@Mod.EventBusSubscriber(modid = BedvaForge.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD,
        value = Dist.CLIENT)
public final class BedvaClientEvents {
    private BedvaClientEvents() { }

    @SubscribeEvent
    @SuppressWarnings({"rawtypes", "unchecked"})
    public static void registerEntityRenderers(EntityRenderersEvent.RegisterRenderers event) {
        for (EntityType<BedvaEntity> type : BedvaContentRegistry.getEntityTypes().values()) {
            // Temporary visible placeholder until Bedrock geometry is translated.
            event.registerEntityRenderer((EntityType) type, (context) -> new PigRenderer(context));
        }
    }

    @Mod.EventBusSubscriber(modid = BedvaForge.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE,
            value = Dist.CLIENT)
    public static final class MenuHooks {
        private MenuHooks() { }

        @SubscribeEvent
        public static void addTitleScreenButton(ScreenEvent.Init.Post event) {
            if (!(event.getScreen() instanceof TitleScreen title)) return;
            int x = title.width / 2 - 100;
            int y = title.height - 28;
            event.addListener(Button.builder(
                    net.minecraft.network.chat.Component.literal("Bedva Add-ons"),
                    button -> net.minecraft.client.Minecraft.getInstance()
                            .setScreen(new BedvaAddonScreen(title)))
                    .bounds(x, y, 200, 20).build());
        }
    }
}
