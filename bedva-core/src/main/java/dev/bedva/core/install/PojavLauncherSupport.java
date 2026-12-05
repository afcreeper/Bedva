package dev.bedva.core.install;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;

/**
 * Legacy Pojav-specific facade for installing BEDVA into a PojavLauncher
 * Minecraft game directory.
 *
 * <p>PojavLauncher runs Minecraft Java Edition and uses a game directory
 * containing launcher version metadata and libraries. This class deliberately
 * accepts the game directory selected or resolved by the Android front end;
 * it does not guess Pojav's Android-private storage path and has no Android
 * SDK dependency.</p>
 *
 * <p>Android front ends should obtain access to the user's selected game
 * directory through the appropriate Android/Pojav storage mechanism, then
 * pass an accessible filesystem path here. A Storage Access Framework URI
 * cannot be treated as a {@link Path} without an Android-side adapter.</p>
 */
public final class PojavLauncherSupport {
    private final BedvaVersionInstaller versionInstaller;

    public PojavLauncherSupport() {
        this(new BedvaVersionInstaller());
    }

    public PojavLauncherSupport(BedvaVersionInstaller versionInstaller) {
        this.versionInstaller = Objects.requireNonNull(versionInstaller, "versionInstaller");
    }

    /**
     * Checks whether a directory resembles a usable Minecraft game directory
     * for a PojavLauncher installation. This is only a structural check.
     *
     * <p>The check is intentionally structural only. It cannot prove that the
     * directory belongs to PojavLauncher or that a profile will launch.</p>
     */
    public DirectoryCheck inspectGameDirectory(Path gameDirectory) {
        if (gameDirectory == null) {
            return new DirectoryCheck(false, "No Minecraft game directory was supplied.");
        }

        Path root = gameDirectory.toAbsolutePath().normalize();
        if (!Files.isDirectory(root)) {
            return new DirectoryCheck(false, "The selected game directory does not exist or is not a directory.");
        }
        if (!Files.isReadable(root) || !Files.isWritable(root)) {
            return new DirectoryCheck(false, "BEDVA needs read and write access to the selected game directory.");
        }

        Path versions = root.resolve("versions");
        Path libraries = root.resolve("libraries");
        if (Files.exists(versions) && !Files.isDirectory(versions)) {
            return new DirectoryCheck(false, "The versions path exists but is not a directory.");
        }
        if (Files.exists(libraries) && !Files.isDirectory(libraries)) {
            return new DirectoryCheck(false, "The libraries path exists but is not a directory.");
        }

        return new DirectoryCheck(true,
                "The directory is structurally suitable. PojavLauncher detection and launch compatibility still need on-device verification.");
    }

    /**
     * Installs a BEDVA profile into the supplied Pojav game directory.
     *
     * <p>The selected directory must already be accessible as a normal
     * filesystem path. This method does not launch Minecraft or install the
     * vanilla version's libraries/assets.</p>
     */
    public BedvaVersionInstaller.InstallResult install(
            Path gameDirectory,
            Path loaderJar,
            String minecraftVersion,
            String bedvaVersion,
            String loaderMainClass
    ) throws IOException {
        DirectoryCheck check = inspectGameDirectory(gameDirectory);
        if (!check.isSuitable()) {
            throw new IOException(check.getMessage());
        }
        return versionInstaller.install(gameDirectory, loaderJar,
                minecraftVersion, bedvaVersion, loaderMainClass);
    }

    public static final class DirectoryCheck {
        private final boolean suitable;
        private final String message;

        private DirectoryCheck(boolean suitable, String message) {
            this.suitable = suitable;
            this.message = message;
        }

        public boolean isSuitable() {
            return suitable;
        }

        public String getMessage() {
            return message;
        }
    }
}
