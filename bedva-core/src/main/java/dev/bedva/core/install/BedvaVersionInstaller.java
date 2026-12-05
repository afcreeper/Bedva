package dev.bedva.core.install;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Installs a BEDVA loader JAR as a separate, inheritance-based Minecraft
 * version profile for launchers that support standard version metadata.
 *
 * <p>The installer writes standard launcher version metadata under
 * {@code versions/} and places the loader JAR in the local Maven-style
 * {@code libraries/} directory. It does not modify the vanilla version,
 * download Minecraft, or provide the loader bootstrap itself.</p>
 *
 * <p>Launchers must support the standard {@code inheritsFrom} version
 * metadata and local Maven library layout. Actual compatibility depends on
 * each launcher's metadata handling, Java runtime, and game-directory access
 * and must be verified separately.</p>
 */
public final class BedvaVersionInstaller {
    private static final Pattern SAFE_ID = Pattern.compile("[A-Za-z0-9._-]{1,128}");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    /**
     * Installs BEDVA into a separate launcher profile.
     *
     * @param gameDirectory the Minecraft game directory (the directory
     *                      containing {@code versions/} and {@code libraries/})
     * @param loaderJar     the built BEDVA loader/bootstrap JAR
     * @param minecraftVersion the vanilla version ID to inherit from
     * @param bedvaVersion the BEDVA loader version
     * @param mainClass    the fully qualified loader entry-point class
     * @return details of the installed profile and loader library
     * @throws IOException if validation or installation fails
     */
    public InstallResult install(
            Path gameDirectory,
            Path loaderJar,
            String minecraftVersion,
            String bedvaVersion,
            String mainClass
    ) throws IOException {
        Objects.requireNonNull(gameDirectory, "gameDirectory");
        Objects.requireNonNull(loaderJar, "loaderJar");
        requireSafeId(minecraftVersion, "minecraftVersion");
        requireSafeId(bedvaVersion, "bedvaVersion");
        if (mainClass == null || !mainClass.matches("[A-Za-z_$][A-Za-z0-9_$.]{0,255}")) {
            throw new IllegalArgumentException("mainClass must be a valid Java class name");
        }

        Path sourceJar = loaderJar.toAbsolutePath().normalize();
        if (!Files.isRegularFile(sourceJar)) {
            throw new IOException("BEDVA loader JAR does not exist: " + sourceJar);
        }

        Path root = gameDirectory.toAbsolutePath().normalize();
        Files.createDirectories(root);

        String profileId = "bedva-" + minecraftVersion + "-" + bedvaVersion;
        requireSafeId(profileId, "profileId");

        Path versionsDirectory = root.resolve("versions").resolve(profileId);
        Path versionJson = versionsDirectory.resolve(profileId + ".json");

        String libraryVersion = bedvaVersion;
        String libraryFileName = "bedva-loader-" + libraryVersion + ".jar";
        Path libraryJar = root.resolve("libraries")
                .resolve("dev").resolve("bedva").resolve("bedva-loader")
                .resolve(libraryVersion).resolve(libraryFileName);

        if (Files.exists(versionJson)) {
            throw new IOException("BEDVA profile already exists: " + profileId);
        }
        if (Files.exists(libraryJar)) {
            if (!Files.isRegularFile(libraryJar) || Files.mismatch(sourceJar, libraryJar) != -1) {
                throw new IOException("A different BEDVA loader library already exists: " + libraryJar);
            }
        }

        JsonObject metadata = createVersionMetadata(
                profileId, minecraftVersion, bedvaVersion, mainClass);

        Files.createDirectories(versionsDirectory);
        Files.createDirectories(libraryJar.getParent());

        boolean libraryCreated = false;
        Path stagedLibrary = null;
        Path stagedMetadata = null;
        try {
            if (!Files.exists(libraryJar)) {
                stagedLibrary = Files.createTempFile(libraryJar.getParent(), "bedva-", ".jar.tmp");
                Files.copy(sourceJar, stagedLibrary, StandardCopyOption.REPLACE_EXISTING);
                moveWithoutReplacement(stagedLibrary, libraryJar);
                stagedLibrary = null;
                libraryCreated = true;
            }

            stagedMetadata = Files.createTempFile(versionsDirectory, "bedva-", ".json.tmp");
            Files.writeString(stagedMetadata, GSON.toJson(metadata));
            moveWithoutReplacement(stagedMetadata, versionJson);
            stagedMetadata = null;

            return new InstallResult(profileId, versionJson, libraryJar,
                    minecraftVersion, bedvaVersion);
        } catch (IOException | RuntimeException exception) {
            if (libraryCreated) {
                Files.deleteIfExists(libraryJar);
            }
            throw exception;
        } finally {
            if (stagedLibrary != null) {
                Files.deleteIfExists(stagedLibrary);
            }
            if (stagedMetadata != null) {
                Files.deleteIfExists(stagedMetadata);
            }
        }
    }

    private static JsonObject createVersionMetadata(
            String profileId,
            String minecraftVersion,
            String bedvaVersion,
            String mainClass
    ) {
        JsonObject metadata = new JsonObject();
        metadata.addProperty("id", profileId);
        metadata.addProperty("inheritsFrom", minecraftVersion);
        metadata.addProperty("time", Instant.now().toString());
        metadata.addProperty("releaseTime", Instant.now().toString());
        metadata.addProperty("type", "release");
        metadata.addProperty("mainClass", mainClass);

        JsonArray libraries = new JsonArray();
        JsonObject bedvaLibrary = new JsonObject();
        bedvaLibrary.addProperty("name", "dev.bedva:bedva-loader:" + bedvaVersion);
        libraries.add(bedvaLibrary);
        metadata.add("libraries", libraries);
        return metadata;
    }

    private static void requireSafeId(String value, String fieldName) {
        if (value == null || !SAFE_ID.matcher(value).matches()
                || value.equals(".") || value.equals("..")) {
            throw new IllegalArgumentException(fieldName + " must contain only letters, numbers, dots, underscores, or hyphens");
        }
    }

    private static void moveWithoutReplacement(Path source, Path target) throws IOException {
        try {
            Files.move(source, target, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException exception) {
            Files.move(source, target);
        }
    }

    public static final class InstallResult {
        private final String profileId;
        private final Path versionJson;
        private final Path loaderJar;
        private final String minecraftVersion;
        private final String bedvaVersion;

        private InstallResult(
                String profileId,
                Path versionJson,
                Path loaderJar,
                String minecraftVersion,
                String bedvaVersion
        ) {
            this.profileId = profileId;
            this.versionJson = versionJson;
            this.loaderJar = loaderJar;
            this.minecraftVersion = minecraftVersion;
            this.bedvaVersion = bedvaVersion;
        }

        public String getProfileId() {
            return profileId;
        }

        public Path getVersionJson() {
            return versionJson;
        }

        public Path getLoaderJar() {
            return loaderJar;
        }

        public String getMinecraftVersion() {
            return minecraftVersion;
        }

        public String getBedvaVersion() {
            return bedvaVersion;
        }
    }
}
