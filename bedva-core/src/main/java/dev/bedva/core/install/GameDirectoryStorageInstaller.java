package dev.bedva.core.install;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Installs a BEDVA version profile through a storage-provider-neutral API.
 *
 * <p>This is the SAF-ready installation engine. An Android application still
 * needs to implement {@link GameDirectoryStorage} using its granted document
 * tree and supply the loader JAR stream.</p>
 */
public final class GameDirectoryStorageInstaller {
    private static final Pattern SAFE_ID = Pattern.compile("[A-Za-z0-9._-]{1,128}");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final long MAX_LOADER_BYTES = 256L * 1024L * 1024L;

    public InstallResult install(
            GameDirectoryStorage storage,
            InputStream loaderJar,
            String minecraftVersion,
            String bedvaVersion,
            String mainClass
    ) throws IOException {
        Objects.requireNonNull(storage, "storage");
        Objects.requireNonNull(loaderJar, "loaderJar");
        requireSafeId(minecraftVersion, "minecraftVersion");
        requireSafeId(bedvaVersion, "bedvaVersion");
        if (mainClass == null || !mainClass.matches("[A-Za-z_$][A-Za-z0-9_$.]{0,255}")) {
            throw new IllegalArgumentException("mainClass must be a valid Java class name");
        }

        String profileId = "bedva-" + minecraftVersion + "-" + bedvaVersion;
        requireSafeId(profileId, "profileId");

        String profileDirectory = "versions/" + profileId;
        String metadataPath = profileDirectory + "/" + profileId + ".json";
        String libraryDirectory = "libraries/dev/bedva/bedva-loader/" + bedvaVersion;
        String libraryPath = libraryDirectory + "/bedva-loader-" + bedvaVersion + ".jar";

        if (storage.exists(metadataPath) || storage.exists(libraryPath)) {
            throw new IOException("The BEDVA profile or loader library already exists; refusing to overwrite it.");
        }
        requireDirectoryOrMissing(storage, "versions");
        requireDirectoryOrMissing(storage, "libraries");

        storage.createDirectories(profileDirectory);
        storage.createDirectories(libraryDirectory);

        String token = UUID.randomUUID().toString();
        String stagedLibrary = libraryDirectory + "/.bedva-" + token + ".jar.tmp";
        String stagedMetadata = profileDirectory + "/.bedva-" + token + ".json.tmp";
        boolean libraryCommitted = false;
        boolean metadataCommitted = false;
        try {
            copyBounded(loaderJar, storage.openOutput(stagedLibrary, false));
            byte[] metadata = GSON.toJson(createMetadata(
                    profileId, minecraftVersion, bedvaVersion, mainClass))
                    .getBytes(StandardCharsets.UTF_8);
            try (OutputStream output = storage.openOutput(stagedMetadata, false)) {
                output.write(metadata);
            }

            storage.move(stagedLibrary, libraryPath);
            libraryCommitted = true;
            storage.move(stagedMetadata, metadataPath);
            metadataCommitted = true;

            return new InstallResult(profileId, metadataPath, libraryPath,
                    minecraftVersion, bedvaVersion);
        } catch (IOException | RuntimeException failure) {
            if (libraryCommitted && !metadataCommitted) {
                try {
                    storage.delete(libraryPath);
                } catch (IOException cleanupFailure) {
                    failure.addSuppressed(cleanupFailure);
                }
            }
            throw failure;
        } finally {
            deleteQuietly(storage, stagedLibrary);
            deleteQuietly(storage, stagedMetadata);
        }
    }

    private static void requireDirectoryOrMissing(
            GameDirectoryStorage storage, String path) throws IOException {
        if (storage.exists(path) && !storage.isDirectory(path)) {
            throw new IOException(path + " exists but is not a directory.");
        }
    }

    private static void copyBounded(InputStream input, OutputStream output) throws IOException {
        try (OutputStream destination = output) {
            byte[] buffer = new byte[8192];
            long total = 0;
            int read;
            while ((read = input.read(buffer)) != -1) {
                total += read;
                if (total > MAX_LOADER_BYTES) {
                    throw new IOException("BEDVA loader JAR exceeds the 256 MiB safety limit.");
                }
                destination.write(buffer, 0, read);
            }
        }
    }

    private static void deleteQuietly(GameDirectoryStorage storage, String path) {
        try {
            storage.delete(path);
        } catch (IOException ignored) {
            // Preserve the original installation failure.
        }
    }

    private static JsonObject createMetadata(
            String profileId, String minecraftVersion, String bedvaVersion, String mainClass) {
        String now = Instant.now().toString();
        JsonObject metadata = new JsonObject();
        metadata.addProperty("id", profileId);
        metadata.addProperty("inheritsFrom", minecraftVersion);
        metadata.addProperty("time", now);
        metadata.addProperty("releaseTime", now);
        metadata.addProperty("type", "release");
        metadata.addProperty("mainClass", mainClass);

        JsonArray libraries = new JsonArray();
        JsonObject library = new JsonObject();
        library.addProperty("name", "dev.bedva:bedva-loader:" + bedvaVersion);
        libraries.add(library);
        metadata.add("libraries", libraries);
        return metadata;
    }

    private static void requireSafeId(String value, String fieldName) {
        if (value == null || !SAFE_ID.matcher(value).matches()
                || value.equals(".") || value.equals("..")) {
            throw new IllegalArgumentException(fieldName
                    + " must contain only letters, numbers, dots, underscores, or hyphens");
        }
    }

    public static final class InstallResult {
        private final String profileId;
        private final String metadataPath;
        private final String loaderLibraryPath;
        private final String minecraftVersion;
        private final String bedvaVersion;

        private InstallResult(String profileId, String metadataPath, String loaderLibraryPath,
                String minecraftVersion, String bedvaVersion) {
            this.profileId = profileId;
            this.metadataPath = metadataPath;
            this.loaderLibraryPath = loaderLibraryPath;
            this.minecraftVersion = minecraftVersion;
            this.bedvaVersion = bedvaVersion;
        }

        public String getProfileId() { return profileId; }
        public String getMetadataPath() { return metadataPath; }
        public String getLoaderLibraryPath() { return loaderLibraryPath; }
        public String getMinecraftVersion() { return minecraftVersion; }
        public String getBedvaVersion() { return bedvaVersion; }
    }
}
