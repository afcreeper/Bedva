package dev.bedva.forge.client;

import dev.bedva.api.AddonInfo;
import dev.bedva.core.addon.BedrockAddonManager;
import dev.bedva.forge.BedvaContentRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraftforge.fml.loading.FMLPaths;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Small in-game add-on overview and refresh screen. */
public final class BedvaAddonScreen extends Screen {
    private final Screen parent;
    private final List<String> entries = new ArrayList<>();
    private String status = "Add .mcpack or .mcaddon files to the addons folder.";
    private Path addonDirectory;

    public BedvaAddonScreen(Screen parent) {
        super(Component.literal("Bedva Add-ons"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        addonDirectory = FMLPaths.GAMEDIR.get().resolve("addons");
        refreshEntries();
        addRenderableWidget(Button.builder(Component.literal("Refresh"),
                button -> refreshEntries()).bounds(width / 2 - 104, height - 42, 100, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Done"),
                button -> onClose()).bounds(width / 2 + 4, height - 42, 100, 20).build());
    }

    private void refreshEntries() {
        entries.clear();
        try {
            List<AddonInfo> addons = new BedrockAddonManager(addonDirectory).scan();
            for (AddonInfo addon : addons) entries.add(addon.getFileName());
            status = addons.size() + " add-on package(s) found. Restart the world to reload registry content.";
        } catch (IOException exception) {
            status = "Could not read add-ons folder: " + exception.getMessage();
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(font, title, width / 2, 24, 0xFFFFFF);
        graphics.drawCenteredString(font, Component.literal(addonDirectory.toString()),
                width / 2, 42, 0xA0A0A0);

        int y = 68;
        if (entries.isEmpty()) {
            graphics.drawCenteredString(font, Component.literal("No add-ons found."),
                    width / 2, y, 0xB0B0B0);
        } else {
            for (int i = 0; i < Math.min(entries.size(), 12); i++) {
                graphics.drawString(font, Component.literal("• " + entries.get(i)),
                        width / 2 - 145, y, 0xFFFFFF);
                y += 14;
            }
            if (entries.size() > 12) {
                graphics.drawCenteredString(font,
                        Component.literal("…and " + (entries.size() - 12) + " more"),
                        width / 2, y + 2, 0xA0A0A0);
            }
        }

        y = Math.min(height - 78, y + 12);
        graphics.drawCenteredString(font, Component.literal(status), width / 2, y, 0xFFFF55);
        for (String line : BedvaContentRegistry.getContentSummary()) {
            y += 13;
            if (y < height - 55) {
                graphics.drawCenteredString(font, Component.literal(line), width / 2, y, 0xB0B0B0);
            }
        }
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public void onClose() {
        Minecraft.getInstance().setScreen(parent);
    }
}
