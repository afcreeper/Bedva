package dev.bedva.core.addon;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Discovers and validates JavaScript entry points declared by Bedrock script
 * modules. This stage deliberately does not execute JavaScript.
 */
public final class BedrockScriptModuleInterpreter {
    private static final int MAX_ENTRY_BYTES = 2 * 1024 * 1024;

    public Result interpret(BedrockPackMount mount, JsonObject manifest) throws IOException {
        if (mount == null || manifest == null) {
            throw new IllegalArgumentException("mount and manifest are required");
        }
        JsonElement modulesElement = manifest.get("modules");
        if (modulesElement == null || !modulesElement.isJsonArray()) {
            throw new IOException("manifest.modules must be an array");
        }

        List<String> files = mount.listFiles();
        Set<String> fileSet = new LinkedHashSet<String>(files);
        List<ScriptModule> modules = new ArrayList<ScriptModule>();
        List<String> diagnostics = new ArrayList<String>();
        for (JsonElement element : modulesElement.getAsJsonArray()) {
            if (!element.isJsonObject()) continue;
            JsonObject module = element.getAsJsonObject();
            if (!"script".equalsIgnoreCase(text(module.get("type")))) continue;

            String language = text(module.get("language"));
            if (language == null || language.trim().isEmpty()) language = "javascript";
            String entry = text(module.get("entry"));
            if (entry == null || entry.trim().isEmpty()) {
                diagnostics.add("Script module has no entry point.");
                modules.add(new ScriptModule(language, null, false, 0, null));
                continue;
            }
            String safeEntry = normalizeEntry(entry);
            if (safeEntry == null) {
                diagnostics.add("Rejected unsafe script entry path: " + entry);
                modules.add(new ScriptModule(language, entry, false, 0, null));
                continue;
            }
            if (!fileSet.contains(safeEntry)) {
                diagnostics.add("Script entry point was not found: " + safeEntry);
                modules.add(new ScriptModule(language, safeEntry, false, 0, null));
                continue;
            }

            byte[] source = readLimited(mount, safeEntry);
            modules.add(new ScriptModule(language, safeEntry, true, source.length,
                    new String(source, StandardCharsets.UTF_8)));
            if (!"javascript".equalsIgnoreCase(language)) {
                diagnostics.add("Unsupported script language '" + language
                        + "' at " + safeEntry + "; only JavaScript is recognized.");
            }
        }

        List<ModuleDependency> dependencies = readModuleDependencies(manifest, diagnostics);
        List<String> scriptFiles = new ArrayList<String>();
        for (String file : files) {
            String lower = file.toLowerCase(java.util.Locale.ROOT);
            if (lower.endsWith(".js") || lower.endsWith(".mjs")) scriptFiles.add(file);
        }
        return new Result(modules, dependencies, scriptFiles, diagnostics);
    }

    private static List<ModuleDependency> readModuleDependencies(
            JsonObject manifest, List<String> diagnostics) {
        List<ModuleDependency> result = new ArrayList<ModuleDependency>();
        JsonElement value = manifest.get("dependencies");
        if (value == null || !value.isJsonArray()) return result;
        for (JsonElement element : value.getAsJsonArray()) {
            if (!element.isJsonObject()) continue;
            JsonObject dependency = element.getAsJsonObject();
            String name = text(dependency.get("module_name"));
            if (name == null) continue;
            String version = versionText(dependency.get("version"));
            if (version == null) {
                diagnostics.add("Script module dependency '" + name + "' has no valid version.");
                continue;
            }
            result.add(new ModuleDependency(name, version));
        }
        return result;
    }

    private static String versionText(JsonElement value) {
        if (value == null) return null;
        if (value.isJsonPrimitive() && value.getAsJsonPrimitive().isString()) {
            return value.getAsString();
        }
        if (value.isJsonArray()) {
            JsonArray array = value.getAsJsonArray();
            if (array.size() != 3) return null;
            StringBuilder out = new StringBuilder();
            for (int i = 0; i < 3; i++) {
                JsonElement part = array.get(i);
                if (!part.isJsonPrimitive() || !part.getAsJsonPrimitive().isNumber()) return null;
                if (i > 0) out.append('.');
                out.append(part.getAsInt());
            }
            return out.toString();
        }
        return null;
    }

    private static byte[] readLimited(BedrockPackMount mount, String entry) throws IOException {
        try (InputStream input = mount.openFile(entry)) {
            if (input == null) throw new IOException("script entry disappeared: " + entry);
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int total = 0;
            int read;
            while ((read = input.read(buffer)) != -1) {
                total += read;
                if (total > MAX_ENTRY_BYTES) {
                    throw new IOException("script entry exceeds 2 MiB: " + entry);
                }
                output.write(buffer, 0, read);
            }
            return output.toByteArray();
        }
    }

    private static String normalizeEntry(String path) {
        if (path == null || path.trim().isEmpty() || path.indexOf('\0') >= 0) return null;
        String value = path.replace('\\', '/');
        while (value.startsWith("./")) value = value.substring(2);
        if (value.startsWith("/") || value.contains("//")) return null;
        String[] parts = value.split("/");
        for (String part : parts) {
            if (part.isEmpty() || ".".equals(part) || "..".equals(part)) return null;
        }
        return value;
    }

    private static String text(JsonElement element) {
        return element != null && element.isJsonPrimitive()
                && element.getAsJsonPrimitive().isString() ? element.getAsString() : null;
    }

    public static final class Result {
        private final List<ScriptModule> modules;
        private final List<ModuleDependency> dependencies;
        private final List<String> scriptFiles;
        private final List<String> diagnostics;

        private Result(List<ScriptModule> modules, List<ModuleDependency> dependencies,
                List<String> scriptFiles, List<String> diagnostics) {
            this.modules = immutable(modules);
            this.dependencies = immutable(dependencies);
            this.scriptFiles = immutable(scriptFiles);
            this.diagnostics = immutable(diagnostics);
        }
        public List<ScriptModule> getModules() { return modules; }
        public List<ModuleDependency> getDependencies() { return dependencies; }
        public List<String> getScriptFiles() { return scriptFiles; }
        public List<String> getDiagnostics() { return diagnostics; }
        public boolean hasValidEntryPoint() {
            for (ScriptModule module : modules) if (module.isEntryPointValid()) return true;
            return false;
        }
    }

    public static final class ScriptModule {
        private final String language, entryPoint, source;
        private final boolean entryPointValid;
        private final int sourceBytes;
        private ScriptModule(String language, String entryPoint, boolean valid,
                int sourceBytes, String source) {
            this.language = language;
            this.entryPoint = entryPoint;
            this.entryPointValid = valid;
            this.sourceBytes = sourceBytes;
            this.source = source;
        }
        public String getLanguage() { return language; }
        public String getEntryPoint() { return entryPoint; }
        public boolean isEntryPointValid() { return entryPointValid; }
        public int getSourceBytes() { return sourceBytes; }
        /** Returns null when the entry point was invalid or missing. */
        public String getSource() { return source; }
    }

    public static final class ModuleDependency {
        private final String moduleName, version;
        private ModuleDependency(String moduleName, String version) {
            this.moduleName = moduleName;
            this.version = version;
        }
        public String getModuleName() { return moduleName; }
        public String getVersion() { return version; }
    }

    private static <T> List<T> immutable(List<T> values) {
        return Collections.unmodifiableList(new ArrayList<T>(values));
    }
}
