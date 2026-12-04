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
import java.util.Map;

/**
 * Interprets the structural state-machine data in Bedrock animation controllers.
 *
 * <p>Transition conditions and state animation expressions are preserved, not
 * evaluated. Runtime state progression, Molang evaluation, and animation
 * playback are responsibilities of later runtime components.</p>
 */
public final class BedrockAnimationControllerInterpreter {
    private static final int MAX_JSON_BYTES = 4 * 1024 * 1024;
    private static final int MAX_FILES = 2000;
    private static final int MAX_CONTROLLERS = 4096;
    private static final int MAX_STATES_PER_CONTROLLER = 2048;
    private static final int MAX_LIST_ENTRIES = 4096;

    public Result interpret(BedrockPackMount pack) throws IOException {
        if (pack == null) throw new IllegalArgumentException("pack must not be null");
        List<AnimationController> controllers = new ArrayList<AnimationController>();
        List<String> diagnostics = new ArrayList<String>();
        int inspected = 0;

        for (String path : pack.listFiles()) {
            if (!path.startsWith("animation_controllers/")
                    || !path.toLowerCase().endsWith(".json")) continue;
            if (++inspected > MAX_FILES) {
                diagnostics.add("Animation-controller file limit reached (" + MAX_FILES + ")");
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
                JsonElement container = parsed.getAsJsonObject().get("animation_controllers");
                if (container == null || !container.isJsonObject()) {
                    diagnostics.add(path + ": missing animation_controllers object");
                    continue;
                }
                for (Map.Entry<String, JsonElement> entry : container.getAsJsonObject().entrySet()) {
                    if (controllers.size() >= MAX_CONTROLLERS) {
                        diagnostics.add("Animation-controller count limit reached (" + MAX_CONTROLLERS + ")");
                        break;
                    }
                    if (!entry.getValue().isJsonObject()) {
                        diagnostics.add(path + ": controller '" + entry.getKey() + "' must be an object");
                        continue;
                    }
                    AnimationController controller = parseController(path, entry.getKey(),
                            entry.getValue().getAsJsonObject(), diagnostics);
                    if (controller != null) controllers.add(controller);
                }
            } catch (RuntimeException | IOException exception) {
                diagnostics.add(path + ": " + safeMessage(exception));
            }
        }
        return new Result(controllers, diagnostics);
    }

    private static AnimationController parseController(String path, String identifier,
            JsonObject json, List<String> diagnostics) {
        String initialState = stringValue(json.get("initial_state"));
        if (initialState == null || initialState.trim().isEmpty()) {
            diagnostics.add(path + ": controller '" + identifier + "' has no valid initial_state");
        }
        Map<String, State> states = new LinkedHashMap<String, State>();
        JsonElement statesNode = json.get("states");
        if (statesNode == null || !statesNode.isJsonObject()) {
            diagnostics.add(path + ": controller '" + identifier + "' states must be an object");
        } else {
            int count = 0;
            for (Map.Entry<String, JsonElement> entry : statesNode.getAsJsonObject().entrySet()) {
                if (++count > MAX_STATES_PER_CONTROLLER) {
                    diagnostics.add(path + ": controller '" + identifier + "' state limit reached");
                    break;
                }
                if (!entry.getValue().isJsonObject()) {
                    diagnostics.add(path + ": state '" + entry.getKey() + "' must be an object");
                    continue;
                }
                states.put(entry.getKey(), parseState(path, identifier, entry.getKey(),
                        entry.getValue().getAsJsonObject(), diagnostics));
            }
        }
        if (initialState != null && !states.containsKey(initialState)) {
            diagnostics.add(path + ": controller '" + identifier
                    + "' initial_state '" + initialState + "' is not declared in states");
        }
        return new AnimationController(path, identifier, initialState, states, json);
    }

    private static State parseState(String path, String controller, String name, JsonObject json,
            List<String> diagnostics) {
        List<JsonElement> animations = copyList(json.get("animations"), path,
                controller + "." + name + ".animations", diagnostics);
        List<Transition> transitions = new ArrayList<Transition>();
        JsonElement transitionNode = json.get("transitions");
        if (transitionNode != null) {
            if (!transitionNode.isJsonArray()) {
                diagnostics.add(path + ": transitions for state '" + name + "' must be an array");
            } else {
                JsonElement[] entries = transitionNode.getAsJsonArray().toArray(new JsonElement[0]);
                int limit = Math.min(entries.length, MAX_LIST_ENTRIES);
                if (entries.length > MAX_LIST_ENTRIES) {
                    diagnostics.add(path + ": transition limit reached for state '" + name + "'");
                }
                for (int i = 0; i < limit; i++) {
                    JsonElement item = entries[i];
                    if (!item.isJsonObject()) {
                        diagnostics.add(path + ": ignored malformed transition in state '" + name + "'");
                        continue;
                    }
                    JsonObject transition = item.getAsJsonObject();
                    for (Map.Entry<String, JsonElement> target : transition.entrySet()) {
                        if (!target.getValue().isJsonPrimitive()
                                || !target.getValue().getAsJsonPrimitive().isString()) {
                            diagnostics.add(path + ": transition condition for target '"
                                    + target.getKey() + "' must be a string");
                            continue;
                        }
                        transitions.add(new Transition(target.getKey(),
                                target.getValue().getAsString()));
                    }
                }
            }
        }
        List<JsonElement> onEntry = copyList(json.get("on_entry"), path,
                controller + "." + name + ".on_entry", diagnostics);
        List<JsonElement> onExit = copyList(json.get("on_exit"), path,
                controller + "." + name + ".on_exit", diagnostics);
        return new State(name, animations, transitions, onEntry, onExit, json);
    }

    private static List<JsonElement> copyList(JsonElement value, String path, String field,
            List<String> diagnostics) {
        if (value == null) return Collections.emptyList();
        if (!value.isJsonArray()) {
            diagnostics.add(path + ": " + field + " must be an array");
            return Collections.emptyList();
        }
        List<JsonElement> result = new ArrayList<JsonElement>();
        int count = 0;
        for (JsonElement element : value.getAsJsonArray()) {
            if (++count > MAX_LIST_ENTRIES) {
                diagnostics.add(path + ": " + field + " entry limit reached");
                break;
            }
            result.add(element.deepCopy());
        }
        return result;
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
                throw new IOException("Animation-controller JSON exceeds the 4 MiB limit");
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

    public static final class Transition {
        private final String targetState;
        private final String condition;
        private Transition(String targetState, String condition) {
            this.targetState = targetState;
            this.condition = condition;
        }
        public String getTargetState() { return targetState; }
        public String getCondition() { return condition; }
    }

    public static final class State {
        private final String name;
        private final List<JsonElement> animations;
        private final List<Transition> transitions;
        private final List<JsonElement> onEntry;
        private final List<JsonElement> onExit;
        private final JsonObject rawDefinition;
        private State(String name, List<JsonElement> animations, List<Transition> transitions,
                List<JsonElement> onEntry, List<JsonElement> onExit, JsonObject rawDefinition) {
            this.name = name;
            this.animations = immutableJsonList(animations);
            this.transitions = Collections.unmodifiableList(new ArrayList<Transition>(transitions));
            this.onEntry = immutableJsonList(onEntry);
            this.onExit = immutableJsonList(onExit);
            this.rawDefinition = rawDefinition.deepCopy();
        }
        public String getName() { return name; }
        public List<JsonElement> getAnimations() { return immutableJsonList(animations); }
        public List<Transition> getTransitions() { return transitions; }
        public List<JsonElement> getOnEntry() { return immutableJsonList(onEntry); }
        public List<JsonElement> getOnExit() { return immutableJsonList(onExit); }
        public JsonObject getRawDefinition() { return rawDefinition.deepCopy(); }
    }

    public static final class AnimationController {
        private final String sourcePath;
        private final String identifier;
        private final String initialState;
        private final Map<String, State> states;
        private final JsonObject rawDefinition;
        private AnimationController(String sourcePath, String identifier, String initialState,
                Map<String, State> states, JsonObject rawDefinition) {
            this.sourcePath = sourcePath;
            this.identifier = identifier;
            this.initialState = initialState;
            this.states = Collections.unmodifiableMap(new LinkedHashMap<String, State>(states));
            this.rawDefinition = rawDefinition.deepCopy();
        }
        public String getSourcePath() { return sourcePath; }
        public String getIdentifier() { return identifier; }
        public String getInitialState() { return initialState; }
        public Map<String, State> getStates() { return states; }
        public JsonObject getRawDefinition() { return rawDefinition.deepCopy(); }
    }

    public static final class Result {
        private final List<AnimationController> controllers;
        private final List<String> diagnostics;
        private Result(List<AnimationController> controllers, List<String> diagnostics) {
            this.controllers = Collections.unmodifiableList(
                    new ArrayList<AnimationController>(controllers));
            this.diagnostics = Collections.unmodifiableList(new ArrayList<String>(diagnostics));
        }
        public List<AnimationController> getControllers() { return controllers; }
        public List<String> getDiagnostics() { return diagnostics; }
        public int getControllerCount() { return controllers.size(); }
    }

    private static List<JsonElement> immutableJsonList(List<JsonElement> source) {
        List<JsonElement> copy = new ArrayList<JsonElement>();
        for (JsonElement element : source) copy.add(element.deepCopy());
        return Collections.unmodifiableList(copy);
    }
}
