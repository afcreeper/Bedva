package dev.bedva.core.resourcepack;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.bedva.core.addon.BedrockPackMount;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Interprets the structural parts of Bedrock render-controller definitions.
 *
 * <p>Molang expressions and dynamic JSON values are preserved as JSON data.
 * This class does not evaluate Molang, resolve materials, select geometry at
 * runtime, or render Minecraft models.</p>
 */
public final class BedrockRenderControllerInterpreter {
    private static final int MAX_JSON_BYTES = 4 * 1024 * 1024;
    private static final int MAX_FILES = 2000;
    private static final int MAX_CONTROLLERS = 4096;

    public Result interpret(BedrockPackMount pack) throws IOException {
        if (pack == null) {
            throw new IllegalArgumentException("pack must not be null");
        }

        List<RenderController> controllers = new ArrayList<RenderController>();
        List<String> diagnostics = new ArrayList<String>();
        int inspected = 0;

        for (String path : pack.listFiles()) {
            String normalized = path.toLowerCase(java.util.Locale.ROOT);
            if (!normalized.startsWith("render_controllers/") || !normalized.endsWith(".json")) {
                continue;
            }
            if (++inspected > MAX_FILES) {
                diagnostics.add("Render-controller file limit reached (" + MAX_FILES + ")");
                break;
            }

            try (InputStream input = pack.openFile(path)) {
                if (input == null) {
                    diagnostics.add(path + ": file disappeared while reading");
                    continue;
                }
                JsonElement parsed = JsonParser.parseString(
                        new String(readBounded(input), StandardCharsets.UTF_8));
                if (!parsed.isJsonObject()) {
                    diagnostics.add(path + ": expected a JSON object at the root");
                    continue;
                }

                JsonElement definitions = parsed.getAsJsonObject().get("render_controllers");
                if (definitions == null || !definitions.isJsonArray()) {
                    diagnostics.add(path + ": missing render_controllers array");
                    continue;
                }

                JsonArray entries = definitions.getAsJsonArray();
                for (JsonElement entry : entries) {
                    if (!entry.isJsonObject()) {
                        diagnostics.add(path + ": ignored non-object render-controller entry");
                        continue;
                    }
                    JsonObject entryObject = entry.getAsJsonObject();
                    for (Map.Entry<String, JsonElement> named : entryObject.entrySet()) {
                        if (!named.getValue().isJsonObject()) {
                            diagnostics.add(path + ": controller '" + named.getKey()
                                    + "' must contain an object");
                            continue;
                        }
                        if (controllers.size() >= MAX_CONTROLLERS) {
                            diagnostics.add("Render-controller limit reached (" + MAX_CONTROLLERS + ")");
                            return new Result(controllers, diagnostics);
                        }
                        controllers.add(parseController(path, named.getKey(),
                                named.getValue().getAsJsonObject(), diagnostics));
                    }
                }
            } catch (RuntimeException | IOException exception) {
                diagnostics.add(path + ": " + safeMessage(exception));
            }
        }
        return new Result(controllers, diagnostics);
    }

    private static RenderController parseController(String path, String identifier,
                                                     JsonObject json, List<String> diagnostics) {
        JsonElement geometry = copy(json.get("geometry"));
        Map<String, JsonElement> materials = copyObject(json.get("materials"), path,
                identifier, "materials", diagnostics);
        List<JsonElement> textures = copyArray(json.get("textures"), path,
                identifier, "textures", diagnostics);
        Map<String, JsonElement> partVisibility = copyObject(json.get("part_visibility"),
                path, identifier, "part_visibility", diagnostics);
        Map<String, JsonElement> arrays = copyObject(json.get("arrays"),
                path, identifier, "arrays", diagnostics);

        JsonElement isVisible = copy(json.get("is_visible"));
        JsonElement onFire = copy(json.get("on_fire"));
        JsonElement isHurt = copy(json.get("is_hurt"));
        JsonElement overlayColor = copy(json.get("overlay_color"));
        JsonElement uvAnim = copy(json.get("uv_anim"));

        return new RenderController(path, identifier, geometry, materials, textures,
                partVisibility, arrays, isVisible, onFire, isHurt, overlayColor, uvAnim, json);
    }

    private static Map<String, JsonElement> copyObject(JsonElement value, String path,
            String identifier, String field, List<String> diagnostics) {
        Map<String, JsonElement> result = new LinkedHashMap<String, JsonElement>();
        if (value == null) return result;
        if (!value.isJsonObject()) {
            diagnostics.add(path + ": " + identifier + "." + field + " must be an object");
            return result;
        }
        for (Map.Entry<String, JsonElement> entry : value.getAsJsonObject().entrySet()) {
            result.put(entry.getKey(), entry.getValue().deepCopy());
        }
        return result;
    }

    private static List<JsonElement> copyArray(JsonElement value, String path,
            String identifier, String field, List<String> diagnostics) {
        List<JsonElement> result = new ArrayList<JsonElement>();
        if (value == null) return result;
        if (!value.isJsonArray()) {
            diagnostics.add(path + ": " + identifier + "." + field + " must be an array");
            return result;
        }
        for (JsonElement element : value.getAsJsonArray()) {
            result.add(element.deepCopy());
        }
        return result;
    }

    private static JsonElement copy(JsonElement value) {
        return value == null ? null : value.deepCopy();
    }

    private static byte[] readBounded(InputStream input) throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int total = 0;
        int read;
        while ((read = input.read(buffer)) != -1) {
            total += read;
            if (total > MAX_JSON_BYTES) {
                throw new IOException("Render-controller JSON exceeds the 4 MiB limit");
            }
            output.write(buffer, 0, read);
        }
        return output.toByteArray();
    }

    private static String safeMessage(Exception exception) {
        String message = exception.getMessage();
        return message == null || message.trim().isEmpty()
                ? exception.getClass().getSimpleName() : message;
    }

    public static final class RenderController {
        private final String sourcePath;
        private final String identifier;
        private final JsonElement geometry;
        private final Map<String, JsonElement> materials;
        private final List<JsonElement> textures;
        private final Map<String, JsonElement> partVisibility;
        private final Map<String, JsonElement> arrays;
        private final JsonElement isVisible;
        private final JsonElement onFire;
        private final JsonElement isHurt;
        private final JsonElement overlayColor;
        private final JsonElement uvAnim;
        private final JsonObject rawDefinition;

        private RenderController(String sourcePath, String identifier, JsonElement geometry,
                Map<String, JsonElement> materials, List<JsonElement> textures,
                Map<String, JsonElement> partVisibility, Map<String, JsonElement> arrays,
                JsonElement isVisible, JsonElement onFire, JsonElement isHurt,
                JsonElement overlayColor, JsonElement uvAnim, JsonObject rawDefinition) {
            this.sourcePath = sourcePath;
            this.identifier = identifier;
            this.geometry = copy(geometry);
            this.materials = immutableMap(materials);
            this.textures = immutableList(textures);
            this.partVisibility = immutableMap(partVisibility);
            this.arrays = immutableMap(arrays);
            this.isVisible = copy(isVisible);
            this.onFire = copy(onFire);
            this.isHurt = copy(isHurt);
            this.overlayColor = copy(overlayColor);
            this.uvAnim = copy(uvAnim);
            this.rawDefinition = rawDefinition.deepCopy();
        }

        public String getSourcePath() { return sourcePath; }
        public String getIdentifier() { return identifier; }
        public JsonElement getGeometry() { return copy(geometry); }
        public Map<String, JsonElement> getMaterials() { return immutableMap(materials); }
        public List<JsonElement> getTextures() { return immutableList(textures); }
        public Map<String, JsonElement> getPartVisibility() { return immutableMap(partVisibility); }
        public Map<String, JsonElement> getArrays() { return immutableMap(arrays); }
        public JsonElement getIsVisible() { return copy(isVisible); }
        public JsonElement getOnFire() { return copy(onFire); }
        public JsonElement getIsHurt() { return copy(isHurt); }
        public JsonElement getOverlayColor() { return copy(overlayColor); }
        public JsonElement getUvAnim() { return copy(uvAnim); }
        public JsonObject getRawDefinition() { return rawDefinition.deepCopy(); }
    }

    public static final class Result {
        private final List<RenderController> controllers;
        private final List<String> diagnostics;

        private Result(List<RenderController> controllers, List<String> diagnostics) {
            this.controllers = Collections.unmodifiableList(
                    new ArrayList<RenderController>(controllers));
            this.diagnostics = Collections.unmodifiableList(
                    new ArrayList<String>(diagnostics));
        }
        public List<RenderController> getControllers() { return controllers; }
        public List<String> getDiagnostics() { return diagnostics; }
        public int getControllerCount() { return controllers.size(); }
    }

    private static Map<String, JsonElement> immutableMap(Map<String, JsonElement> source) {
        Map<String, JsonElement> copy = new LinkedHashMap<String, JsonElement>();
        for (Map.Entry<String, JsonElement> entry : source.entrySet()) {
            copy.put(entry.getKey(), entry.getValue().deepCopy());
        }
        return Collections.unmodifiableMap(copy);
    }

    private static List<JsonElement> immutableList(List<JsonElement> source) {
        List<JsonElement> copy = new ArrayList<JsonElement>();
        for (JsonElement element : source) copy.add(element.deepCopy());
        return Collections.unmodifiableList(copy);
    }
}
