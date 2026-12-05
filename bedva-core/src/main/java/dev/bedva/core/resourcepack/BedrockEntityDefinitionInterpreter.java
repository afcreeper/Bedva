package dev.bedva.core.resourcepack;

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
 * Interprets the structural parts of Bedrock entity resource definitions.
 *
 * <p>Component values, component-group contents, and event responses are
 * preserved as JSON for specialized interpreters. This class does not execute
 * entity components, event sequences, Molang, or gameplay behavior.</p>
 */
public final class BedrockEntityDefinitionInterpreter {
    private static final int MAX_JSON_BYTES = 4 * 1024 * 1024;
    private static final int MAX_FILES = 2000;
    private static final int MAX_ENTITIES = 4096;
    private static final int MAX_NAMED_ENTRIES = 8192;

    public Result interpret(BedrockPackMount pack) throws IOException {
        if (pack == null) throw new IllegalArgumentException("pack must not be null");

        List<EntityDefinition> entities = new ArrayList<EntityDefinition>();
        List<String> diagnostics = new ArrayList<String>();
        int inspected = 0;

        for (String path : pack.listFiles()) {
            String lower = path.toLowerCase(Locale.ROOT);
            if (!(lower.startsWith("entity/") || lower.startsWith("entities/"))\n                    || !lower.endsWith(".json")) continue;
            if (++inspected > MAX_FILES) {
                diagnostics.add("Entity definition file limit reached (" + MAX_FILES + ")");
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

                JsonElement entityNode = parsed.getAsJsonObject().get("minecraft:entity");
                if (entityNode == null || !entityNode.isJsonObject()) {
                    diagnostics.add(path + ": missing minecraft:entity object");
                    continue;
                }
                if (entities.size() >= MAX_ENTITIES) {
                    diagnostics.add("Entity definition limit reached (" + MAX_ENTITIES + ")");
                    break;
                }

                EntityDefinition definition = parseEntity(path, entityNode.getAsJsonObject(),
                        diagnostics);
                if (definition != null) entities.add(definition);
            } catch (RuntimeException | IOException exception) {
                diagnostics.add(path + ": " + safeMessage(exception));
            }
        }
        return new Result(entities, diagnostics);
    }

    private static EntityDefinition parseEntity(String path, JsonObject root,
                                                 List<String> diagnostics) {
        JsonElement descriptionNode = root.get("description");
        if (descriptionNode == null || !descriptionNode.isJsonObject()) {
            diagnostics.add(path + ": minecraft:entity.description must be an object");
            return null;
        }

        JsonObject description = descriptionNode.getAsJsonObject();
        String identifier = stringValue(description.get("identifier"));
        if (identifier == null || identifier.trim().isEmpty()) {
            diagnostics.add(path + ": entity description has no valid identifier");
            return null;
        }

        boolean spawnable = booleanValue(description.get("is_spawnable"), false,
                path, "description.is_spawnable", diagnostics);
        boolean summonable = booleanValue(description.get("is_summonable"), false,
                path, "description.is_summonable", diagnostics);
        boolean experimental = booleanValue(description.get("is_experimental"), false,
                path, "description.is_experimental", diagnostics);

        Map<String, JsonElement> components = namedObjects(root.get("components"),
                path, "components", diagnostics);
        Map<String, JsonElement> groups = namedObjects(root.get("component_groups"),
                path, "component_groups", diagnostics);
        Map<String, JsonElement> events = namedObjects(root.get("events"),
                path, "events", diagnostics);

        return new EntityDefinition(path, identifier, spawnable, summonable, experimental,
                components, groups, events, root);
    }

    private static Map<String, JsonElement> namedObjects(JsonElement value, String path,
            String field, List<String> diagnostics) {
        Map<String, JsonElement> result = new LinkedHashMap<String, JsonElement>();
        if (value == null) return result;
        if (!value.isJsonObject()) {
            diagnostics.add(path + ": " + field + " must be an object");
            return result;
        }

        JsonObject object = value.getAsJsonObject();
        int count = 0;
        for (Map.Entry<String, JsonElement> entry : object.entrySet()) {
            if (++count > MAX_NAMED_ENTRIES) {
                diagnostics.add(path + ": " + field + " entry limit reached");
                break;
            }
            if (!entry.getValue().isJsonObject()) {
                diagnostics.add(path + ": ignored non-object " + field + " entry '"
                        + entry.getKey() + "'");
                continue;
            }
            result.put(entry.getKey(), entry.getValue().deepCopy());
        }
        return result;
    }

    private static boolean booleanValue(JsonElement value, boolean fallback, String path,
            String field, List<String> diagnostics) {
        if (value == null) return fallback;
        if (value.isJsonPrimitive() && value.getAsJsonPrimitive().isBoolean()) {
            return value.getAsBoolean();
        }
        diagnostics.add(path + ": " + field + " must be a boolean");
        return fallback;
    }

    private static String stringValue(JsonElement value) {
        return value != null && value.isJsonPrimitive()
                && value.getAsJsonPrimitive().isString() ? value.getAsString() : null;
    }

    private static byte[] readBounded(InputStream input) throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int total = 0;
        int read;
        while ((read = input.read(buffer)) != -1) {
            total += read;
            if (total > MAX_JSON_BYTES) {
                throw new IOException("Entity JSON exceeds the 4 MiB limit");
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

    public static final class EntityDefinition {
        private final String sourcePath;
        private final String identifier;
        private final boolean spawnable;
        private final boolean summonable;
        private final boolean experimental;
        private final Map<String, JsonElement> components;
        private final Map<String, JsonElement> componentGroups;
        private final Map<String, JsonElement> events;
        private final JsonObject rawDefinition;

        private EntityDefinition(String sourcePath, String identifier, boolean spawnable,
                boolean summonable, boolean experimental, Map<String, JsonElement> components,
                Map<String, JsonElement> componentGroups, Map<String, JsonElement> events,
                JsonObject rawDefinition) {
            this.sourcePath = sourcePath;
            this.identifier = identifier;
            this.spawnable = spawnable;
            this.summonable = summonable;
            this.experimental = experimental;
            this.components = immutableJsonMap(components);
            this.componentGroups = immutableJsonMap(componentGroups);
            this.events = immutableJsonMap(events);
            this.rawDefinition = rawDefinition.deepCopy();
        }

        public String getSourcePath() { return sourcePath; }
        public String getIdentifier() { return identifier; }
        public boolean isSpawnable() { return spawnable; }
        public boolean isSummonable() { return summonable; }
        public boolean isExperimental() { return experimental; }
        public Map<String, JsonElement> getComponents() { return immutableJsonMap(components); }
        public Map<String, JsonElement> getComponentGroups() { return immutableJsonMap(componentGroups); }
        public Map<String, JsonElement> getEvents() { return immutableJsonMap(events); }
        public JsonObject getRawDefinition() { return rawDefinition.deepCopy(); }
    }

    public static final class Result {
        private final List<EntityDefinition> entities;
        private final List<String> diagnostics;

        private Result(List<EntityDefinition> entities, List<String> diagnostics) {
            this.entities = Collections.unmodifiableList(
                    new ArrayList<EntityDefinition>(entities));
            this.diagnostics = Collections.unmodifiableList(
                    new ArrayList<String>(diagnostics));
        }
        public List<EntityDefinition> getEntities() { return entities; }
        public List<String> getDiagnostics() { return diagnostics; }
        public int getEntityCount() { return entities.size(); }
    }

    private static Map<String, JsonElement> immutableJsonMap(Map<String, JsonElement> source) {
        Map<String, JsonElement> copy = new LinkedHashMap<String, JsonElement>();
        for (Map.Entry<String, JsonElement> entry : source.entrySet()) {
            copy.put(entry.getKey(), entry.getValue().deepCopy());
        }
        return Collections.unmodifiableMap(copy);
    }
}
