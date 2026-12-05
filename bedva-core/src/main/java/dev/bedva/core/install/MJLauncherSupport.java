package dev.bedva.core.install;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;

/**
 * MJLauncher-oriented installation boundary for BEDVA.
 *
 * <p>The Android front end must supply the actual MJLauncher game directory
 * after the user selects or confirms it. This class deliberately does not
 * guess MJLauncher's private storage path, edit launcher-private profile
 * databases, or assume that MJLauncher accepts every standard version
 * metadata field.</p>
 *
 * <p>This first integration stage requires a game directory exposed as a
 * writable filesystem Path. An Android Storage Access Framework document URI
 * is not a Path; a future Android storage adapter must implement the required
 * document operations rather than converting the URI to a guessed path.</p>
 *
 * <p>A successful install result means only that BEDVA's profile files were
 * written. It does not certify that MJLauncher lists the profile or can launch
 * it. That requires an on-device test.</p>
 */
public final class MJLauncherSupport {
    private final BedvaVersionInstaller versionInstaller;

    public MJLauncherSupport() {
        this(new BedvaVersionInstaller());
    }

    public MJLauncherSupport(BedvaVersionInstaller versionInstaller) {
        this.versionInstaller = Objects.requireNonNull(versionInstaller, "versionInstaller");
    }

    /**
     * Checks that the user-supplied directory is structurally usable for a
     * standard Minecraft versions/libraries installation.
     */
    public DirectoryCheck inspectGameDirectory(Path gameDirectory) {
        if (gameDirectory == null) {
            return new DirectoryCheck(false, "No MJLauncher game directory was supplied.");
        }

        Path root = gameDirectory.toAbsolutePath().normalize();
        if (!Files.isDirectory(root)) {
            return new DirectoryCheck(false,
                    "The selected MJLauncher game directory does not exist or is not a directory.");
        }
        if (!Files.isReadable(root) || !Files.isWritable(root)) {
            return new DirectoryCheck(false,
                    "BEDVA needs read and write access to the selected MJLauncher game directory.");
        }

        Path versions = root.resolve("versions");
        Path libraries = root.resolve("libraries");
        if ((Files.exists(versions) && !Files.isDirectory(versions))
                || (Files.exists(libraries) && !Files.isDirectory(libraries))) {
            return new DirectoryCheck(false,
                    "The versions and libraries paths must be directories.");
        }

        return new DirectoryCheck(true,
                "The directory is structurally suitable. MJLauncher profile discovery and game launch are not yet verified.");
    }

    /**
     * Writes BEDVA's separate version profile into the supplied game directory.
     * The vanilla base version and the BEDVA loader JAR must already exist.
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
