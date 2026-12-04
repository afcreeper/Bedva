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
import java.util.Locale;
import java.util.Map;

/**
 * Parses and indexes native Bedrock resource-pack JSON definitions.
 *
 * <p>Geometry, render-controller, entity, and animation definitions are
 * additionally interpreted into typed structural records. Molang-bearing
 * values remain data until a runtime supplies the appropriate context.</p>
 */
public final class BedrockResourceDefinitionInterpreter {
    private static final int MAX_JSON_BYTES = 4 * 1024 * 1024;
    private static final int MAX_DEFINITION_FILES = 5000;

    public Result interpret(BedrockPackMount pack) throws IOException {
        if (pack == null) throw new IllegalArgumentException("pack must not be null");

        Map<String, Definition> definitions = new LinkedHashMap<String, Definition>();
        Map<String, String> textureAliases = new LinkedHashMap<String, String>();
        List<BedrockGeometryInterpreter.Geometry> geometries =
                new ArrayList<BedrockGeometryInterpreter.Geometry>();
        List<String> diagnostics = new ArrayList<String>();
        BedrockEntityDefinitionInterpreter.Result entityResult =
                new BedrockEntityDefinitionInterpreter().interpret(pack);
        diagnostics.addAll(entityResult.getDiagnostics());
        BedrockRenderControllerInterpreter.Result renderControllerResult =
                new BedrockRenderControllerInterpreter().interpret(pack);
        diagnostics.addAll(renderControllerResult.getDiagnostics());
        BedrockAnimationInterpreter.Result animationResult =
                new BedrockAnimationInterpreter().interpret(pack);
        diagnostics.addAll(animationResult.getDiagnostics());
        BedrockAnimationControllerInterpreter.Result animationControllerResult =
                new BedrockAnimationControllerInterpreter().interpret(pack);
        diagnostics.addAll(animationControllerResult.getDiagnostics());
        BedrockLanguageInterpreter.Result languageResult =
                new BedrockLanguageInterpreter().interpret(pack);
        diagnostics.addAll(languageResult.getDiagnostics());
        BedrockGeometryInterpreter geometryInterpreter = new BedrockGeometryInterpreter();
        int inspected = 0;

        for (String path : pack.listFiles()) {
            DefinitionType type = classify(path);
            if (type == null) continue;
            if (++inspected > MAX_DEFINITION_FILES) {
                diagnostics.add("Definition file limit reached (" + MAX_DEFINITION_FILES + ")");
                break;
            }
            try (InputStream input = pack.openFile(path)) {
                if (input == null) {
                    diagnostics.add(path + ": file disappeared while reading");
                    continue;
                }
                byte[] bytes = readBounded(input, MAX_JSON_BYTES);
                JsonElement parsed = JsonParser.parseString(
                        new String(bytes, StandardCharsets.UTF_8));
                if (!parsed.isJsonObject()) {
                    diagnostics.add(path + ": expected a JSON object at the root");
                    continue;
                }
                JsonObject json = parsed.getAsJsonObject();
                definitions.put(path, new Definition(path, type, json));
                if (type == DefinitionType.TERRAIN_TEXTURES
                        || type == DefinitionType.ITEM_TEXTURES) {
                    readTextureAliases(path, json, textureAliases, diagnostics);
                } else if (type == DefinitionType.GEOMETRY) {
                    BedrockGeometryInterpreter.Result result = geometryInterpreter.interpret(json);
                    geometries.addAll(result.getGeometries());
                    for (String diagnostic : result.getDiagnostics()) {
                        diagnostics.add(path + ": " + diagnostic);
                    }
                }
            } catch (RuntimeException | IOException exception) {
                diagnostics.add(path + ": " + safeMessage(exception));
            }
        }

        return new Result(definitions, textureAliases, geometries,
                renderControllerResult.getControllers(), entityResult.getEntities(),
                animationResult.getAnimations(), animationControllerResult.getControllers(), languageResult, diagnostics);
    }

    private static DefinitionType classify(String path) {
        String lower = path.toLowerCase(Locale.ROOT);
        if ("textures/terrain_texture.json".equals(lower)) return DefinitionType.TERRAIN_TEXTURES;
        if ("textures/item_texture.json".equals(lower)) return DefinitionType.ITEM_TEXTURES;
        if ("textures/flipbook_textures.json".equals(lower)) return DefinitionType.FLIPBOOK_TEXTURES;
        if (startsWithJson(lower, "entity/")) return DefinitionType.ENTITY;
        if (startsWithJson(lower, "models/entity/")) return DefinitionType.GEOMETRY;
        if (startsWithJson(lower, "render_controllers/")) return DefinitionType.RENDER_CONTROLLERS;
        if (startsWithJson(lower, "animations/")) return DefinitionType.ANIMATIONS;
        if (startsWithJson(lower, "animation_controllers/")) return DefinitionType.ANIMATION_CONTROLLERS;
        if (startsWithJson(lower, "particles/")) return DefinitionType.PARTICLES;
        if (startsWithJson(lower, "attachables/")) return DefinitionType.ATTACHABLES;
        if ("sounds/sound_definitions.json".equals(lower)) return DefinitionType.SOUND_DEFINITIONS;
        if ("blocks.json".equals(lower)) return DefinitionType.BLOCK_DEFINITIONS;
        return null;
    }

    private static boolean startsWithJson(String path, String prefix) {
        return path.startsWith(prefix) && path.endsWith(".json");
    }

    private static void readTextureAliases(String file, JsonObject root,
            Map<String, String> aliases, List<String> diagnostics) {
        JsonElement textureData = root.get("texture_data");
        if (textureData == null || !textureData.isJsonObject()) {
            diagnostics.add(file + ": missing texture_data object");
            return;
        }
        for (Map.Entry<String, JsonElement> entry : textureData.getAsJsonObject().entrySet()) {
            String alias = normalizeAlias(entry.getKey());
            String texture = findTexture(entry.getValue());
            if (alias == null || texture == null) {
                diagnostics.add(file + ": could not resolve texture alias '" + entry.getKey() + "'");
                continue;
            }
            String previous = aliases.put(alias, texture);
            if (previous != null && !previous.equals(texture)) {
                diagnostics.add(file + ": alias '" + alias + "' overrides an earlier mapping");
            }
        }
    }

    private static String findTexture(JsonElement definition) {
        if (definition == null || !definition.isJsonObject()) return null;
        JsonElement textures = definition.getAsJsonObject().get("textures");
        if (textures == null) return null;
        if (textures.isJsonPrimitive() && textures.getAsJsonPrimitive().isString()) {
            return normalizeTexturePath(textures.getAsString());
        }
        if (textures.isJsonArray()) {
            for (JsonElement candidate : textures.getAsJsonArray()) {
                if (candidate.isJsonPrimitive() && candidate.getAsJsonPrimitive().isString()) {
                    String normalized = normalizeTexturePath(candidate.getAsString());
                    if (normalized != null) return normalized;
                }
            }
        }
        return null;
    }

    private static String normalizeTexturePath(String path) {
        if (path == null || path.trim().isEmpty()) return null;
        String value = path.trim().replace('\\', '/');
        while (value.startsWith("./")) value = value.substring(2);
        if (value.startsWith("/") || value.contains("../") || value.equals("..")
                || value.contains("//")) return null;
        return value.startsWith("textures/") ? value : "textures/" + value;
    }

    private static String normalizeAlias(String alias) {
        if (alias == null || alias.trim().isEmpty()) return null;
        String value = alias.toLowerCase(Locale.ROOT).replace('\\', '/');
        if (value.startsWith("/") || value.contains("../") || value.contains("//")
                || value.equals("..")) return null;
        return value;
    }

    private static byte[] readBounded(InputStream input, int limit) throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int total = 0;
        int read;
        while ((read = input.read(buffer)) != -1) {
            total += read;
            if (total > limit) throw new IOException("JSON definition exceeds the 4 MiB limit");
            output.write(buffer, 0, read);
        }
        return output.toByteArray();
    }

    private static String safeMessage(Exception exception) {
        String message = exception.getMessage();
        return message == null || message.trim().isEmpty()
                ? exception.getClass().getSimpleName() : message;
    }

    public enum DefinitionType {
        TERRAIN_TEXTURES, ITEM_TEXTURES, FLIPBOOK_TEXTURES, ENTITY, GEOMETRY,
        RENDER_CONTROLLERS, ANIMATIONS, ANIMATION_CONTROLLERS, PARTICLES,
        ATTACHABLES, SOUND_DEFINITIONS, BLOCK_DEFINITIONS
    }

    public static final class Definition {
        private final String path;
        private final DefinitionType type;
        private final JsonObject json;
        private Definition(String path, DefinitionType type, JsonObject json) {
            this.path = path;
            this.type = type;
            this.json = json.deepCopy();
        }
        public String getPath() { return path; }
        public DefinitionType getType() { return type; }
        public JsonObject getJson() { return json.deepCopy(); }
    }

    public static final class Result {
        private final Map<String, Definition> definitions;
        private final Map<String, String> textureAliases;
        private final List<BedrockGeometryInterpreter.Geometry> geometries;
        private final List<BedrockRenderControllerInterpreter.RenderController> renderControllers;
        private final List<BedrockEntityDefinitionInterpreter.EntityDefinition> entities;
        private final List<BedrockAnimationInterpreter.Animation> animations;
        private final List<BedrockAnimationControllerInterpreter.AnimationController> animationControllers;
        private final BedrockLanguageInterpreter.Result languages;
        private final List<String> diagnostics;

        private Result(Map<String, Definition> definitions, Map<String, String> textureAliases,
                List<BedrockGeometryInterpreter.Geometry> geometries,
                List<BedrockRenderControllerInterpreter.RenderController> renderControllers,
                List<BedrockEntityDefinitionInterpreter.EntityDefinition> entities,
                List<BedrockAnimationInterpreter.Animation> animations,
                List<BedrockAnimationControllerInterpreter.AnimationController> animationControllers,
                BedrockLanguageInterpreter.Result languages, List<String> diagnostics) {
            this.definitions = Collections.unmodifiableMap(new LinkedHashMap<String, Definition>(definitions));
            this.textureAliases = Collections.unmodifiableMap(new LinkedHashMap<String, String>(textureAliases));
            this.geometries = Collections.unmodifiableList(new ArrayList<BedrockGeometryInterpreter.Geometry>(geometries));
            this.renderControllers = Collections.unmodifiableList(new ArrayList<BedrockRenderControllerInterpreter.RenderController>(renderControllers));
            this.entities = Collections.unmodifiableList(new ArrayList<BedrockEntityDefinitionInterpreter.EntityDefinition>(entities));
            this.animations = Collections.unmodifiableList(new ArrayList<BedrockAnimationInterpreter.Animation>(animations));
            this.animationControllers = Collections.unmodifiableList(new ArrayList<BedrockAnimationControllerInterpreter.AnimationController>(animationControllers));
            this.languages = languages;
            this.diagnostics = Collections.unmodifiableList(new ArrayList<String>(diagnostics));
        }
        public Map<String, Definition> getDefinitions() { return definitions; }
        public Map<String, String> getTextureAliases() { return textureAliases; }
        public List<BedrockGeometryInterpreter.Geometry> getGeometries() { return geometries; }
        public List<BedrockRenderControllerInterpreter.RenderController> getRenderControllers() { return renderControllers; }
        public List<BedrockEntityDefinitionInterpreter.EntityDefinition> getEntities() { return entities; }
        public List<BedrockAnimationInterpreter.Animation> getAnimations() { return animations; }
        public List<BedrockAnimationControllerInterpreter.AnimationController> getAnimationControllers() { return animationControllers; }
        public BedrockLanguageInterpreter.Result getLanguages() { return languages; }
        public List<String> getDiagnostics() { return diagnostics; }
        public int getDefinitionCount() { return definitions.size(); }
    }
}
