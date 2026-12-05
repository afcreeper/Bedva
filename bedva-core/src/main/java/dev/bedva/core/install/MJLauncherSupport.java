package dev.bedva.core.install;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;

/**
 * MJLauncher-oriented installation boundary for BEDVA.
 *
 * <p>The Android front end supplies the actual game directory or implements
 * {@link GameDirectoryStorage} for a user-granted document tree. This class
 * never guesses MJLauncher's private storage path or edits launcher-private
 * profile databases.</p>
 *
 * <p>A successful install means BEDVA's profile files were written. It does
 * not certify that MJLauncher discovers or launches that profile.</p>
 */
public final class MJLauncherSupport {
    private final BedvaVersionInstaller versionInstaller;
    private final GameDirectoryStorageInstaller storageInstaller;

    public MJLauncherSupport() {
        this(new BedvaVersionInstaller(), new GameDirectoryStorageInstaller());
    }

    public MJLauncherSupport(BedvaVersionInstaller versionInstaller) {
        this(versionInstaller, new GameDirectoryStorageInstaller());
    }

    public MJLauncherSupport(BedvaVersionInstaller versionInstaller,
            GameDirectoryStorageInstaller storageInstaller) {
        this.versionInstaller = Objects.requireNonNull(versionInstaller, "versionInstaller");
        this.storageInstaller = Objects.requireNonNull(storageInstaller, "storageInstaller");
    }

    public DirectoryCheck inspectGameDirectory(Path gameDirectory) {
        if (gameDirectory == null) {
            return new DirectoryCheck(false, "No MJLauncher game directory was supplied.");
        }
        Path root = gameDirectory.toAbsolutePath().normalize();
        if (!Files.isDirectory(root) || !Files.isReadable(root) || !Files.isWritable(root)) {
            return new DirectoryCheck(false,
                    "The selected MJLauncher game directory must exist and be readable and writable.");
        }
        Path versions = root.resolve("versions");
        Path libraries = root.resolve("libraries");
        if ((Files.exists(versions) && !Files.isDirectory(versions))
                || (Files.exists(libraries) && !Files.isDirectory(libraries))) {
            return new DirectoryCheck(false, "The versions and libraries paths must be directories.");
        }
        return new DirectoryCheck(true,
                "Directory access looks suitable; MJLauncher profile discovery and launch remain unverified.");
    }

    /**
     * Installs using an Android SAF-compatible storage implementation.
     * The caller owns and should close the supplied loader stream.
     */
    public GameDirectoryStorageInstaller.InstallResult install(
            GameDirectoryStorage storage,
            InputStream loaderJar,
            String minecraftVersion,
            String bedvaVersion,
            String loaderMainClass
    ) throws IOException {
        Objects.requireNonNull(storage, "storage");
        return storageInstaller.install(storage, loaderJar,
                minecraftVersion, bedvaVersion, loaderMainClass);
    }

    /** Filesystem-path installation for desktop launchers or accessible game directories. */
    public BedvaVersionInstaller.InstallResult install(
            Path gameDirectory, Path loaderJar, String minecraftVersion,
            String bedvaVersion, String loaderMainClass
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
        public boolean isSuitable() { return suitable; }
        public String getMessage() { return message; }
    }
}
