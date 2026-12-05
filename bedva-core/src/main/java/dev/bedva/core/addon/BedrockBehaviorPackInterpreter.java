package dev.bedva.core.addon;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.bedva.core.resourcepack.BedrockEntityDefinitionInterpreter;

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
 * Structurally indexes common Bedrock behavior-pack definition files.
 *
 * <p>Preserves authored JSON and extracts identifiers from both modern
 * minecraft:block/minecraft:item wrappers and older root-level descriptions.
 * It does not execute component behavior or gameplay.</p>
 */
public final class BedrockBehaviorPackInterpreter {
    private static final int MAX_JSON_BYTES = 4 * 1024 * 1024;
    private static final int MAX_FILES = 5000;

    public Result interpret(BedrockPackMount pack) throws IOException {
        if (pack == null) throw new IllegalArgumentException("pack must not be null");

        Map<String, Definition> definitions = new LinkedHashMap<String, Definition>();
        List<String> diagnostics = new ArrayList<String>();
        int inspected = 0;

        for (String path : pack.listFiles()) {
            DefinitionType type = classify(path);
            if (type == null) continue;
            if (++inspected > MAX_FILES) {
                diagnostics.add("Behavior definition file limit reached (" + MAX_FILES + ")");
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
                JsonObject json = parsed.getAsJsonObject();
                String identifier = readIdentifier(json, type);
                definitions.put(path, new Definition(path, type, identifier, json));
            } catch (RuntimeException | IOException exception) {
                diagnostics.add(path + ": " + safeMessage(exception));
            }
        }

        BedrockEntityDefinitionInterpreter.Result entities =
                new BedrockEntityDefinitionInterpreter().interpret(pack);
        diagnostics.addAll(entities.getDiagnostics());
        BedrockEntityBehaviorInterpreter.Result entityBehaviors =
                new BedrockEntityBehaviorInterpreter().interpret(entities.getEntities());
        diagnostics.addAll(entityBehaviors.getDiagnostics());
        return new Result(definitions, entities.getEntities(), entityBehaviors, diagnostics);
    }

    private static DefinitionType classify(String path) {
        String lower = path.toLowerCase(Locale.ROOT);
        if (startsWithJson(lower, "loot_tables/")) return DefinitionType.LOOT_TABLE;
        if (startsWithJson(lower, "recipes/")) return DefinitionType.RECIPE;
        if (startsWithJson(lower, "spawn_rules/")) return DefinitionType.SPAWN_RULE;
        if (startsWithJson(lower, "trading/")) return DefinitionType.TRADING;
        if (startsWithJson(lower, "items/")) return DefinitionType.ITEM;
        if (startsWithJson(lower, "blocks/")) return DefinitionType.BLOCK;
        return null;
    }

    private static boolean startsWithJson(String path, String prefix) {
        return path.startsWith(prefix) && path.endsWith(".json");
    }

    private static String readIdentifier(JsonObject json, DefinitionType type) {
        JsonObject content = unwrap(json, type);
        JsonElement description = content.get("description");
        if ((type == DefinitionType.ITEM || type == DefinitionType.BLOCK)
                && description != null && description.isJsonObject()) {
            JsonElement identifier = description.getAsJsonObject().get("identifier");
            if (identifier != null && identifier.isJsonPrimitive()
                    && identifier.getAsJsonPrimitive().isString()) {
                return identifier.getAsString();
            }
        }
        JsonElement identifier = content.get("identifier");
        if (identifier != null && identifier.isJsonPrimitive()
                && identifier.getAsJsonPrimitive().isString()) {
            return identifier.getAsString();
        }
        return null;
    }

    /** Returns the inner minecraft:item or minecraft:block object when present. */
    public static JsonObject unwrap(JsonObject json, DefinitionType type) {
        if (json == null || type == null) return json;
        String key = type == DefinitionType.ITEM ? "minecraft:item"
                : type == DefinitionType.BLOCK ? "minecraft:block" : null;
        if (key == null) return json;
        JsonElement wrapped = json.get(key);
        return wrapped != null && wrapped.isJsonObject() ? wrapped.getAsJsonObject() : json;
    }

    private static byte[] readBounded(InputStream input) throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int total = 0;
        int read;
        while ((read = input.read(buffer)) != -1) {
            total += read;
            if (total > MAX_JSON_BYTES) {
                throw new IOException("Behavior JSON exceeds the 4 MiB limit");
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

    public enum DefinitionType {
        LOOT_TABLE, RECIPE, SPAWN_RULE, TRADING, ITEM, BLOCK
    }

    public static final class Definition {
        private final String sourcePath;
        private final DefinitionType type;
        private final String identifier;
        private final JsonObject rawDefinition;

        private Definition(String sourcePath, DefinitionType type, String identifier,
                JsonObject rawDefinition) {
            this.sourcePath = sourcePath;
            this.type = type;
            this.identifier = identifier;
            this.rawDefinition = rawDefinition.deepCopy();
        }

        public String getSourcePath() { return sourcePath; }
        public DefinitionType getType() { return type; }
        public String getIdentifier() { return identifier; }
        public JsonObject getRawDefinition() { return rawDefinition.deepCopy(); }
    }

    public static final class Result {
        private final Map<String, Definition> definitions;
        private final List<BedrockEntityDefinitionInterpreter.EntityDefinition> entities;
        private final BedrockEntityBehaviorInterpreter.Result entityBehaviors;
        private final List<String> diagnostics;

        private Result(Map<String, Definition> definitions,
                List<BedrockEntityDefinitionInterpreter.EntityDefinition> entities,
                BedrockEntityBehaviorInterpreter.Result entityBehaviors, List<String> diagnostics) {
            this.definitions = Collections.unmodifiableMap(
                    new LinkedHashMap<String, Definition>(definitions));
            this.entities = Collections.unmodifiableList(
                    new ArrayList<BedrockEntityDefinitionInterpreter.EntityDefinition>(entities));
            this.entityBehaviors = entityBehaviors;
            this.diagnostics = Collections.unmodifiableList(new ArrayList<String>(diagnostics));
        }

        public Map<String, Definition> getDefinitions() { return definitions; }
        public List<BedrockEntityDefinitionInterpreter.EntityDefinition> getEntities() {
            return entities;
        }
        public BedrockEntityBehaviorInterpreter.Result getEntityBehaviors() {
            return entityBehaviors;
        }
        public List<String> getDiagnostics() { return diagnostics; }
        public int getDefinitionCount() { return definitions.size(); }
        public List<Definition> getDefinitions(DefinitionType type) {
            if (type == null) throw new IllegalArgumentException("type must not be null");
            List<Definition> matches = new ArrayList<Definition>();
            for (Definition definition : definitions.values()) {
                if (definition.getType() == type) matches.add(definition);
            }
            return Collections.unmodifiableList(matches);
        }
    }
}
