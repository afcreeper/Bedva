package dev.bedva.core.addon;

import dev.bedva.api.AddonFormat;
import dev.bedva.api.AddonInfo;
import dev.bedva.api.AddonManager;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Discovers original .mcpack and .mcaddon files in BEDVA's add-ons directory.
 * Discovery does not imply that every contained feature is executable.
 */
public final class BedrockAddonManager implements AddonManager {
    private final Path addonDirectory;
    private volatile List<AddonInfo> discovered = Collections.emptyList();

    public BedrockAddonManager(Path addonDirectory) {
        if (addonDirectory == null) throw new IllegalArgumentException("addonDirectory must not be null");
        this.addonDirectory = addonDirectory.toAbsolutePath().normalize();
    }

    @Override
    public Path getAddonDirectory() { return addonDirectory; }

    @Override
    public List<AddonInfo> getDiscoveredAddons() { return discovered; }

    public synchronized List<AddonInfo> scan() throws IOException {
        Files.createDirectories(addonDirectory);
        List<AddonInfo> found = new ArrayList<AddonInfo>();
        try (DirectoryStream<Path> entries = Files.newDirectoryStream(addonDirectory)) {
            for (Path entry : entries) {
                if (!Files.isRegularFile(entry)) continue;
                String name = entry.getFileName().toString();
                String lower = name.toLowerCase(Locale.ROOT);
                AddonFormat format;
                if (lower.endsWith(".mcpack")) format = AddonFormat.MCPACK;
                else if (lower.endsWith(".mcaddon")) format = AddonFormat.MCADDON;
                else continue;
                found.add(new AddonInfo(name, entry.toAbsolutePath().normalize(), format));
            }
        }
        Collections.sort(found, (left, right) ->
                left.getFileName().compareToIgnoreCase(right.getFileName()));
        discovered = Collections.unmodifiableList(found);
        return discovered;
    }
}
