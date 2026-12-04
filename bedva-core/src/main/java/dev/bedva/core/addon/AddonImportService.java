package dev.bedva.core.addon;

import dev.bedva.api.AddonFormat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Imports user-selected Bedrock add-on packages into BEDVA's active add-ons
 * directory without unpacking or modifying their contents.
 *
 * <p>A Minecraft-version UI adapter can call this service from the main-menu
 * "Add Add-ons" button after its native file picker returns a selected file.</p>
 */
public final class AddonImportService {
    private static final List<String> SUPPORTED_EXTENSIONS =
            Collections.unmodifiableList(Arrays.asList(".mcpack", ".mcaddon"));

    private final Path addonDirectory;

    public AddonImportService(Path addonDirectory) {
        if (addonDirectory == null) {
            throw new IllegalArgumentException("addonDirectory must not be null");
        }
        this.addonDirectory = addonDirectory.toAbsolutePath().normalize();
    }

    /** Returns the extensions that the main-menu file picker must display. */
    public static List<String> getSupportedExtensions() {
        return SUPPORTED_EXTENSIONS;
    }

    public Path getAddonDirectory() {
        return addonDirectory;
    }

    /**
     * Copies one selected .mcpack or .mcaddon file into the add-ons directory.
     * Existing files are never overwritten.
     *
     * @param selectedFile file returned by the platform file picker
     * @return the imported file path
     * @throws IOException if the file is invalid or cannot be copied
     */
    public Path importFile(Path selectedFile) throws IOException {
        if (selectedFile == null) {
            throw new IOException("No add-on file was selected.");
        }

        Path source = selectedFile.toAbsolutePath().normalize();
        if (!Files.isRegularFile(source)) {
            throw new IOException("The selected add-on is not a regular file.");
        }

        String fileName = source.getFileName().toString();
        String lowerName = fileName.toLowerCase(Locale.ROOT);
        AddonFormat format;
        if (lowerName.endsWith(".mcpack")) {
            format = AddonFormat.MCPACK;
        } else if (lowerName.endsWith(".mcaddon")) {
            format = AddonFormat.MCADDON;
        } else {
            throw new IOException("Only .mcpack and .mcaddon files are supported.");
        }

        if (format == AddonFormat.UNKNOWN) {
            throw new IOException("Unsupported add-on format.");
        }

        Files.createDirectories(addonDirectory);
        Path destination = addonDirectory.resolve(fileName).normalize();
        if (!destination.getParent().equals(addonDirectory)) {
            throw new IOException("Invalid add-on file name.");
        }
        if (Files.exists(destination)) {
            throw new IOException("An add-on with that file name already exists.");
        }

        Files.copy(source, destination);
        return destination;
    }
}
