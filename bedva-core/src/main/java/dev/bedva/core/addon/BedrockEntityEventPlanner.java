package dev.bedva.core.addon;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Converts a bounded subset of Bedrock entity event responses into explicit operations.
 *
 * <p>This is a planning/state layer, not a Minecraft gameplay runtime. It applies
 * component-group membership changes and queues self-targeted event triggers.
 * Property expressions, commands, randomization, filters, and game side effects
 * are deliberately not evaluated or executed.</p>
 */
public final class BedrockEntityEventPlanner {
    private static final int MAX_DEPTH = 32;
    private static final int MAX_OPERATIONS = 4096;

    public Plan plan(BedrockEntityBehaviorInterpreter.EntityEvent event) {
        if (event == null) throw new IllegalArgumentException("event must not be null");
        Builder builder = new Builder();
        for (BedrockEntityBehaviorInterpreter.EventResponse response : event.getResponses()) {
            builder.readResponse(response.getResponseType(), response.getPayload(), 0);
        }
        return new Plan(event.getEntityIdentifier(), event.getName(),
                builder.operations, builder.diagnostics);
    }

    private static final class Builder {
        private final List<Operation> operations = new ArrayList<Operation>();
        private final List<String> diagnostics = new ArrayList<String>();

        private void readResponse(String type, JsonElement payload, int depth) {
            if (depth > MAX_DEPTH) {
                diagnostics.add("Event response nesting limit reached");
                return;
            }
            if (operations.size() >= MAX_OPERATIONS) {
                diagnostics.add("Event operation limit reached (" + MAX_OPERATIONS + ")");
                return;
            }

            if ("sequence".equals(type)) {
                if (!payload.isJsonArray()) {
                    diagnostics.add("sequence response must be an array");
                    return;
                }
                for (JsonElement step : payload.getAsJsonArray()) {
                    if (!step.isJsonObject()) {
                        diagnostics.add("Ignored non-object sequence entry");
                        continue;
                    }
                    JsonObject object = step.getAsJsonObject();
                    for (Map.Entry<String, JsonElement> entry : object.entrySet()) {
                        readResponse(entry.getKey(), entry.getValue(), depth + 1);
                    }
                }
                return;
            }

            if ("add".equals(type) || "remove".equals(type)) {
                readGroupChanges(type, payload);
                return;
            }

            if ("set_property".equals(type)) {
                if (!payload.isJsonObject()) {
                    diagnostics.add("set_property response must be an object");
                    return;
                }
                for (Map.Entry<String, JsonElement> entry : payload.getAsJsonObject().entrySet()) {
                    add(new Operation(OperationType.SET_PROPERTY, entry.getKey(),
                            entry.getValue(), null));
                }
                return;
            }

            if ("trigger".equals(type)) {
                readTrigger(payload);
                return;
            }

            String reason = "Unsupported event response: " + type;
            diagnostics.add(reason + " (preserved, not executed)");
            add(new Operation(OperationType.UNSUPPORTED, type, payload, reason));
        }

        private void readGroupChanges(String type, JsonElement payload) {
            if (!payload.isJsonObject()) {
                diagnostics.add(type + " response must be an object");
                return;
            }
            JsonElement groups = payload.getAsJsonObject().get("component_groups");
            if (groups == null || !groups.isJsonArray()) {
                diagnostics.add(type + ".component_groups must be an array");
                return;
            }
            OperationType operationType = "add".equals(type)
                    ? OperationType.ADD_COMPONENT_GROUP : OperationType.REMOVE_COMPONENT_GROUP;
            for (JsonElement group : groups.getAsJsonArray()) {
                if (!isString(group) || group.getAsString().trim().isEmpty()) {
                    diagnostics.add("Ignored invalid component group name in " + type);
                    continue;
                }
                add(new Operation(operationType, group.getAsString(), JsonNullHolder.VALUE, null));
            }
        }

        private void readTrigger(JsonElement payload) {
            if (!payload.isJsonObject()) {
                diagnostics.add("trigger response must be an object");
                return;
            }
            JsonObject object = payload.getAsJsonObject();
            JsonElement event = object.get("event");
            if (!isString(event) || event.getAsString().trim().isEmpty()) {
                diagnostics.add("trigger.event must be a non-empty string");
                return;
            }
            String target = object.has("target") && isString(object.get("target"))
                    ? object.get("target").getAsString() : "self";
            if (!"self".equals(target)) {
                diagnostics.add("Trigger target '" + target + "' is preserved but not queued");
                add(new Operation(OperationType.UNSUPPORTED, "trigger", payload,
                        "Only self-targeted triggers are planned"));
                return;
            }
            add(new Operation(OperationType.TRIGGER_EVENT, event.getAsString(),
                    payload, null));
        }

        private void add(Operation operation) {
            if (operations.size() < MAX_OPERATIONS) operations.add(operation);
            else if (diagnostics.isEmpty()
                    || !diagnostics.get(diagnostics.size() - 1).startsWith("Event operation limit")) {
                diagnostics.add("Event operation limit reached (" + MAX_OPERATIONS + ")");
            }
        }
    }

    private static boolean isString(JsonElement value) {
        return value != null && value.isJsonPrimitive()
                && value.getAsJsonPrimitive().isString();
    }

    public enum OperationType {
        ADD_COMPONENT_GROUP,
        REMOVE_COMPONENT_GROUP,
        SET_PROPERTY,
        TRIGGER_EVENT,
        UNSUPPORTED
    }

    public static final class Operation {
        private final OperationType type;
        private final String name;
        private final JsonElement value;
        private final String note;

        private Operation(OperationType type, String name, JsonElement value, String note) {
            this.type = type;
            this.name = name;
            this.value = value.deepCopy();
            this.note = note;
        }
        public OperationType getType() { return type; }
        /** Group, property, or event name, depending on the operation type. */
        public String getName() { return name; }
        public JsonElement getValue() { return value.deepCopy(); }
        public String getNote() { return note; }
    }

    public static final class Plan {
        private final String entityIdentifier;
        private final String eventName;
        private final List<Operation> operations;
        private final List<String> diagnostics;

        private Plan(String entityIdentifier, String eventName,
                List<Operation> operations, List<String> diagnostics) {
            this.entityIdentifier = entityIdentifier;
            this.eventName = eventName;
            this.operations = Collections.unmodifiableList(new ArrayList<Operation>(operations));
            this.diagnostics = Collections.unmodifiableList(new ArrayList<String>(diagnostics));
        }
        public String getEntityIdentifier() { return entityIdentifier; }
        public String getEventName() { return eventName; }
        public List<Operation> getOperations() { return operations; }
        public List<String> getDiagnostics() { return diagnostics; }
    }

    /**
     * Small deterministic state container for the operations this planner can apply.
     * Property values are retained in the plan but not applied because Bedrock
     * Molang/property typing and evaluation are not yet implemented.
     */
    public static final class EntityState {
        private final Set<String> componentGroups = new LinkedHashSet<String>();
        private final List<String> pendingEvents = new ArrayList<String>();

        public EntityState addInitialComponentGroup(String name) {
            requireName(name);
            componentGroups.add(name);
            return this;
        }

        public void apply(Plan plan) {
            if (plan == null) throw new IllegalArgumentException("plan must not be null");
            for (Operation operation : plan.getOperations()) {
                if (operation.type == OperationType.ADD_COMPONENT_GROUP) {
                    componentGroups.add(operation.name);
                } else if (operation.type == OperationType.REMOVE_COMPONENT_GROUP) {
                    componentGroups.remove(operation.name);
                } else if (operation.type == OperationType.TRIGGER_EVENT) {
                    pendingEvents.add(operation.name);
                }
            }
        }

        public Snapshot snapshot() {
            return new Snapshot(componentGroups, pendingEvents);
        }

        private static void requireName(String name) {
            if (name == null || name.trim().isEmpty()) {
                throw new IllegalArgumentException("name must not be empty");
            }
        }
    }

    public static final class Snapshot {
        private final Set<String> componentGroups;
        private final List<String> pendingEvents;

        private Snapshot(Set<String> componentGroups, List<String> pendingEvents) {
            this.componentGroups = Collections.unmodifiableSet(
                    new LinkedHashSet<String>(componentGroups));
            this.pendingEvents = Collections.unmodifiableList(
                    new ArrayList<String>(pendingEvents));
        }
        public Set<String> getComponentGroups() { return componentGroups; }
        public List<String> getPendingEvents() { return pendingEvents; }
    }

    /** Avoids sharing a mutable Gson singleton with callers. */
    private static final class JsonNullHolder {
        private static final JsonElement VALUE = new JsonPrimitive(true);
    }
}
