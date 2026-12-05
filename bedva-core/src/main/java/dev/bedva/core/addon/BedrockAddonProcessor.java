package dev.bedva.core.addon;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.bedva.api.AddonInfo;
import dev.bedva.core.resourcepack.BedrockResourceDefinitionInterpreter;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.DirectoryStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Connects imported Bedrock pack files to BEDVA's existing pack interpreters.
 *
 * <p>Supports a standalone .mcpack, an unpacked pack directory, and .mcaddon
 * archives containing embedded .mcpack files. This is a structural loading
 * pipeline: it indexes definitions and reports dependencies, but does not
 * execute Bedrock scripts or apply gameplay/rendering changes to Minecraft.</p>
 */
public final class BedrockAddonProcessor {
    private static final int MAX_MANIFEST_BYTES = 1024 * 1024;

    public AddonResult process(Path source) throws IOException {
        if (source == null) throw new IllegalArgumentException("source must not be null");
        Path normalized = source.toAbsolutePath().normalize();
        if (Files.isDirectory(normalized) || lowerName(normalized).endsWith(".mcpack")) {
            try (BedrockPackMount mount = BedrockPackMount.open(normalized)) {
                PackResult pack = interpret(mount, normalized.toString());
                return new AddonResult(Collections.singletonList(pack), resolveDependencies(
                        Collections.singletonList(pack)), Collections.<String>emptyList());
            }
        }
        if (!lowerName(normalized).endsWith(".mcaddon")) {
            throw new IOException("expected a .mcpack, .mcaddon, or unpacked pack directory");
        }

        List<PackResult> packs = new ArrayList<PackResult>();
        List<String> archiveDiagnostics = new ArrayList<String>();
        try (BedrockAddonArchive archive = BedrockAddonArchive.open(normalized)) {
            for (BedrockAddonArchive.EmbeddedPack embedded : archive.getPacks()) {
                try (BedrockPackMount mount =
                        BedrockPackMount.openEmbedded(normalized, embedded.getPath())) {
                    packs.add(interpret(mount, embedded.getPath()));
                } catch (IOException | RuntimeException exception) {
                    archiveDiagnostics.add(embedded.getPath() + ": " + safeMessage(exception));
                }
            }
        }
        if (packs.isEmpty()) {
            archiveDiagnostics.add("No embedded packs could be opened and interpreted.");
        }
        return new AddonResult(packs, resolveDependencies(packs), archiveDiagnostics);
    }

    /**
     * Imports a selected package and immediately sends the imported copy through
     * the same interpreter pipeline.
     */
    public ImportedAddon importAndProcess(AddonImportService importer, Path selectedFile)
            throws IOException {
        if (importer == null) throw new IllegalArgumentException("importer must not be null");
        Path imported = importer.importFile(selectedFile);
        return new ImportedAddon(imported, process(imported));
    }

    /**
     * Processes every recognized package in the BEDVA add-ons directory.
     * One malformed package is reported without preventing other packages
     * from being processed.
     */
    public DirectoryResult processDirectory(Path addonDirectory) throws IOException {
        BedrockAddonManager manager = new BedrockAddonManager(addonDirectory);
        List<AddonInfo> discovered = manager.scan();
        List<ImportedAddon> processed = new ArrayList<ImportedAddon>();
        List<String> diagnostics = new ArrayList<String>();
        for (AddonInfo addon : discovered) {
            try {
                processed.add(new ImportedAddon(addon.getPath(), process(addon.getPath())));
            } catch (IOException | RuntimeException exception) {
                diagnostics.add(addon.getFileName() + ": " + safeMessage(exception));
            }
        }
        return new DirectoryResult(processed, diagnostics);
    }

    private PackResult interpret(BedrockPackMount mount, String source) throws IOException {
        JsonObject manifest = readManifest(mount);
        JsonObject header = object(manifest, "header");
        String name = readText(header.get("name"), "header.name");
        String description = readText(header.get("description"), "header.description");
        UUID uuid = UUID.fromString(string(header, "uuid"));
        List<Integer> version = readVersion(header.get("version"));
        JsonArray modules = array(manifest, "modules");
        Set<String> moduleTypes = new LinkedHashSet<String>();
        for (JsonElement element : modules) {
            if (element.isJsonObject()) {
                JsonElement type = element.getAsJsonObject().get("type");
                if (type != null && type.isJsonPrimitive() && type.getAsJsonPrimitive().isString()) {
                    moduleTypes.add(type.getAsString().toLowerCase(java.util.Locale.ROOT));
                }
            }
        }

        List<DependencyInfo> dependencies = readDependencies(manifest);
        List<String> diagnostics = new ArrayList<String>();
        boolean behavior = moduleTypes.contains("data") || moduleTypes.contains("script")
                || moduleTypes.contains("client_data");
        boolean resources = moduleTypes.contains("resources");
        if (!behavior && !resources) {
            diagnostics.add("Manifest module types are not recognized as behavior or resource content: "
                    + moduleTypes);
        }

        BedrockBehaviorPackInterpreter.Result behaviorResult = null;
        BedrockResourceDefinitionInterpreter.Result resourceResult = null;
        BedrockScriptModuleInterpreter.Result scriptResult = null;
        if (behavior) {
            behaviorResult = new BedrockBehaviorPackInterpreter().interpret(mount);
            diagnostics.addAll(prefix("behavior: ", behaviorResult.getDiagnostics()));
        }
        if (resources) {
            resourceResult = new BedrockResourceDefinitionInterpreter().interpret(mount);
            diagnostics.addAll(prefix("resource: ", resourceResult.getDiagnostics()));
        }
        if (moduleTypes.contains("script")) {
            scriptResult = new BedrockScriptModuleInterpreter().interpret(mount, manifest);
            diagnostics.addAll(prefix("script: ", scriptResult.getDiagnostics()));
        }
        return new PackResult(source, name, description, uuid, version, moduleTypes,
                dependencies, behaviorResult, resourceResult, scriptResult, diagnostics);
    }

    private static JsonObject readManifest(BedrockPackMount mount) throws IOException {
        try (InputStream input = mount.openFile("manifest.json")) {
            if (input == null) throw new IOException("manifest.json is missing");
            byte[] buffer = new byte[MAX_MANIFEST_BYTES + 1];
            int total = 0;
            int read;
            while ((read = input.read(buffer, total, buffer.length - total)) != -1) {
                total += read;
                if (total > MAX_MANIFEST_BYTES) throw new IOException("manifest.json exceeds 1 MiB");
                if (total == buffer.length) break;
            }
            JsonElement parsed = JsonParser.parseString(
                    new String(buffer, 0, total, StandardCharsets.UTF_8));
            if (!parsed.isJsonObject()) throw new IOException("manifest root must be an object");
            return parsed.getAsJsonObject();
        } catch (RuntimeException exception) {
            throw new IOException("manifest.json is invalid: " + safeMessage(exception), exception);
        }
    }

    private static List<DependencyInfo> readDependencies(JsonObject manifest) throws IOException {
        List<DependencyInfo> result = new ArrayList<DependencyInfo>();
        JsonElement value = manifest.get("dependencies");
        if (value == null) return result;
        if (!value.isJsonArray()) throw new IOException("manifest.dependencies must be an array");
        for (JsonElement element : value.getAsJsonArray()) {
            if (!element.isJsonObject()) continue;
            JsonObject dependency = element.getAsJsonObject();
            JsonElement uuid = dependency.get("uuid");
            // module_name entries are script API dependencies, not pack UUID dependencies.
            if (uuid == null) continue;
            if (!uuid.isJsonPrimitive() || !uuid.getAsJsonPrimitive().isString()) {
                throw new IOException("dependency uuid must be a string");
            }
            UUID dependencyUuid;
            try {
                dependencyUuid = UUID.fromString(uuid.getAsString());
            } catch (IllegalArgumentException exception) {
                throw new IOException("dependency UUID is invalid", exception);
            }
            result.add(new DependencyInfo(dependencyUuid, readVersion(dependency.get("version"))));
        }
        return result;
    }

    private static List<DependencyStatus> resolveDependencies(List<PackResult> packs) {
        List<DependencyStatus> statuses = new ArrayList<DependencyStatus>();
        for (PackResult pack : packs) {
            for (DependencyInfo dependency : pack.getDependencies()) {
                PackResult target = null;
                for (PackResult candidate : packs) {
                    if (candidate.getUuid().equals(dependency.getUuid())) {
                        target = candidate;
                        break;
                    }
                }
                statuses.add(new DependencyStatus(pack.getUuid(), dependency.getUuid(),
                        target != null, target == null ? "Required pack is not included in this import."
                                : (target.getVersion().equals(dependency.getVersion())
                                    ? "Resolved." : "Pack UUID found, but version differs from the declared dependency.")));
            }
        }
        return statuses;
    }

    private static List<Integer> readVersion(JsonElement value) throws IOException {
        List<Integer> result = new ArrayList<Integer>(3);
        if (value != null && value.isJsonArray()) {
            JsonArray array = value.getAsJsonArray();
            if (array.size() != 3) throw new IOException("version must have three components");
            for (JsonElement part : array) {
                if (!part.isJsonPrimitive() || !part.getAsJsonPrimitive().isNumber()) {
                    throw new IOException("version components must be numbers");
                }
                int number = part.getAsInt();
                if (number < 0 || part.getAsDouble() != number) {
                    throw new IOException("version components must be non-negative integers");
                }
                result.add(Integer.valueOf(number));
            }
            return result;
        }
        if (value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isString()) {
            String[] parts = value.getAsString().split("\\.");
            if (parts.length != 3) throw new IOException("version string must use major.minor.patch");
            for (String part : parts) {
                try {
                    int number = Integer.parseInt(part);
                    if (number < 0) throw new NumberFormatException();
                    result.add(Integer.valueOf(number));
                } catch (NumberFormatException exception) {
                    throw new IOException("version string must contain numeric major.minor.patch", exception);
                }
            }
            return result;
        }
        throw new IOException("version must be a three-part array or semantic version string");
    }

    private static JsonObject object(JsonObject parent, String key) throws IOException {
        JsonElement value = parent.get(key);
        if (value == null || !value.isJsonObject()) throw new IOException("manifest missing object " + key);
        return value.getAsJsonObject();
    }

    private static JsonArray array(JsonObject parent, String key) throws IOException {
        JsonElement value = parent.get(key);
        if (value == null || !value.isJsonArray()) throw new IOException("manifest missing array " + key);
        return value.getAsJsonArray();
    }

    private static String string(JsonObject parent, String key) throws IOException {
        JsonElement value = parent.get(key);
        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString()) {
            throw new IOException("manifest missing string " + key);
        }
        return value.getAsString();
    }

    private static String readText(JsonElement value, String field) throws IOException {
        if (value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isString()) {
            return value.getAsString();
        }
        if (value != null && value.isJsonObject()) {
            JsonElement localized = value.getAsJsonObject().get("value");
            if (localized != null && localized.isJsonPrimitive()
                    && localized.getAsJsonPrimitive().isString()) return localized.getAsString();
        }
        throw new IOException("manifest missing text field " + field);
    }

    private static String lowerName(Path path) {
        return path.getFileName().toString().toLowerCase(java.util.Locale.ROOT);
    }

    private static List<String> prefix(String prefix, List<String> values) {
        List<String> result = new ArrayList<String>();
        for (String value : values) result.add(prefix + value);
        return result;
    }

    private static String safeMessage(Exception exception) {
        String message = exception.getMessage();
        return message == null || message.trim().isEmpty()
                ? exception.getClass().getSimpleName() : message;
    }

    public static final class ImportedAddon {
        private final Path path;
        private final AddonResult result;
        private ImportedAddon(Path path, AddonResult result) { this.path = path; this.result = result; }
        public Path getPath() { return path; }
        public AddonResult getResult() { return result; }
    }

    public static final class DirectoryResult {
        private final List<ImportedAddon> addons;
        private final List<String> diagnostics;
        private DirectoryResult(List<ImportedAddon> addons, List<String> diagnostics) {
            this.addons = Collections.unmodifiableList(new ArrayList<ImportedAddon>(addons));
            this.diagnostics = Collections.unmodifiableList(new ArrayList<String>(diagnostics));
        }
        public List<ImportedAddon> getAddons() { return addons; }
        public List<String> getDiagnostics() { return diagnostics; }
    }

    public static final class AddonResult {
        private final List<PackResult> packs;
        private final List<DependencyStatus> dependencies;
        private final List<String> diagnostics;
        private AddonResult(List<PackResult> packs, List<DependencyStatus> dependencies,
                List<String> diagnostics) {
            this.packs = Collections.unmodifiableList(new ArrayList<PackResult>(packs));
            this.dependencies = Collections.unmodifiableList(new ArrayList<DependencyStatus>(dependencies));
            this.diagnostics = Collections.unmodifiableList(new ArrayList<String>(diagnostics));
        }
        public List<PackResult> getPacks() { return packs; }
        public List<DependencyStatus> getDependencies() { return dependencies; }
        public List<String> getDiagnostics() { return diagnostics; }
        public int getPackCount() { return packs.size(); }
    }

    public static final class PackResult {
        private final String source, name, description;
        private final UUID uuid;
        private final List<Integer> version;
        private final Set<String> moduleTypes;
        private final List<DependencyInfo> dependencies;
        private final BedrockBehaviorPackInterpreter.Result behavior;
        private final BedrockResourceDefinitionInterpreter.Result resources;
        private final BedrockScriptModuleInterpreter.Result scripts;
        private final List<String> diagnostics;
        private PackResult(String source, String name, String description, UUID uuid,
                List<Integer> version, Set<String> moduleTypes, List<DependencyInfo> dependencies,
                BedrockBehaviorPackInterpreter.Result behavior,
                BedrockResourceDefinitionInterpreter.Result resources,
                BedrockScriptModuleInterpreter.Result scripts, List<String> diagnostics) {
            this.source = source; this.name = name; this.description = description; this.uuid = uuid;
            this.version = Collections.unmodifiableList(new ArrayList<Integer>(version));
            this.moduleTypes = Collections.unmodifiableSet(new LinkedHashSet<String>(moduleTypes));
            this.dependencies = Collections.unmodifiableList(new ArrayList<DependencyInfo>(dependencies));
            this.behavior = behavior; this.resources = resources; this.scripts = scripts;
            this.diagnostics = Collections.unmodifiableList(new ArrayList<String>(diagnostics));
        }
        public String getSource() { return source; }
        public String getName() { return name; }
        public String getDescription() { return description; }
        public UUID getUuid() { return uuid; }
        public List<Integer> getVersion() { return version; }
        public Set<String> getModuleTypes() { return moduleTypes; }
        public List<DependencyInfo> getDependencies() { return dependencies; }
        public boolean hasBehaviorContent() { return behavior != null; }
        public boolean hasResourceContent() { return resources != null; }
        public BedrockBehaviorPackInterpreter.Result getBehavior() { return behavior; }
        public BedrockResourceDefinitionInterpreter.Result getResources() { return resources; }
        public boolean hasScriptContent() { return scripts != null && !scripts.getModules().isEmpty(); }
        public BedrockScriptModuleInterpreter.Result getScripts() { return scripts; }
        public List<String> getDiagnostics() { return diagnostics; }
    }

    public static final class DependencyInfo {
        private final UUID uuid;
        private final List<Integer> version;
        private DependencyInfo(UUID uuid, List<Integer> version) {
            this.uuid = uuid; this.version = Collections.unmodifiableList(new ArrayList<Integer>(version));
        }
        public UUID getUuid() { return uuid; }
        public List<Integer> getVersion() { return version; }
    }

    public static final class DependencyStatus {
        private final UUID sourcePack, requiredPack;
        private final boolean found;
        private final String message;
        private DependencyStatus(UUID sourcePack, UUID requiredPack, boolean found, String message) {
            this.sourcePack = sourcePack; this.requiredPack = requiredPack;
            this.found = found; this.message = message;
        }
        public UUID getSourcePack() { return sourcePack; }
        public UUID getRequiredPack() { return requiredPack; }
        public boolean isFound() { return found; }
        public String getMessage() { return message; }
    }
}
