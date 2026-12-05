package dev.bedva.core.install;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Launcher-neutral filesystem and profile installation boundary.
 *
 * <p>BEDVA writes a standard inheritance-based Minecraft version profile.
 * This can be used with launchers that consume the standard versions and
 * libraries layout, provided their own runtime and metadata rules are met.
 * It does not attempt to discover private launcher directories, authenticate
 * accounts, select Java runtimes, or start the game.</p>
 *
 * <p>Front ends should let users select or configure the game directory.
 * Android document-provider URIs require a platform storage adapter and
 * cannot be converted to a normal Path by this class.</p>
 */
public final class LauncherCompatibility {
    private final BedvaVersionInstaller installer;

    public LauncherCompatibility() {
        this(new BedvaVersionInstaller());
    }

    public LauncherCompatibility(BedvaVersionInstaller installer) {
        if (installer == null) throw new NullPointerException("installer");
        this.installer = installer;
    }

    /**
     * Performs a conservative structural check for a writable game directory.
     * A positive result does not certify compatibility with any particular launcher.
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
        if ((Files.exists(versions) && !Files.isDirectory(versions))
                || (Files.exists(libraries) && !Files.isDirectory(libraries))) {
            return new DirectoryCheck(false, "The versions and libraries paths must be directories.");
        }
        return new DirectoryCheck(true,
                "The directory is structurally suitable. Launcher-specific profile and launch compatibility are not verified.");
    }

    public BedvaVersionInstaller.InstallResult install(
            Path gameDirectory, Path loaderJar, String minecraftVersion,
            String bedvaVersion, String loaderMainClass) throws IOException {
        DirectoryCheck check = inspectGameDirectory(gameDirectory);
        if (!check.isSuitable()) throw new IOException(check.getMessage());
        return installer.install(gameDirectory, loaderJar, minecraftVersion,
                bedvaVersion, loaderMainClass);
    }

    public static final class DirectoryCheck {
        private final boolean suitable;
        private final String message;
        private DirectoryCheck(boolean suitable, String message) {
            this.suitable = suitable;
            this.message = message;
        }
        public boolean isSuitable() { return suitable; }
        public String getMessage() { return message; }
    }
}
