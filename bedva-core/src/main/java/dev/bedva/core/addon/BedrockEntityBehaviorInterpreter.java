package dev.bedva.core.addon;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.bedva.core.resourcepack.BedrockEntityDefinitionInterpreter;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Builds typed indexes of entity components, component groups, and event responses.
 *
 * <p>Payloads remain JSON. This class does not apply component groups, execute
 * event responses, evaluate Molang conditions, or simulate entity behavior.</p>
 */
public final class BedrockEntityBehaviorInterpreter {
    private static final int MAX_COMPONENTS_PER_ENTITY = 16384;
    private static final int MAX_EVENT_RESPONSES = 4096;

    public Result interpret(List<BedrockEntityDefinitionInterpreter.EntityDefinition> entities) {
        if (entities == null) throw new IllegalArgumentException("entities must not be null");

        List<Component> components = new ArrayList<Component>();
        List<ComponentGroup> groups = new ArrayList<ComponentGroup>();
        List<EntityEvent> events = new ArrayList<EntityEvent>();
        List<String> diagnostics = new ArrayList<String>();

        for (BedrockEntityDefinitionInterpreter.EntityDefinition entity : entities) {
            int entityComponentCount = 0;
            for (Map.Entry<String, JsonElement> entry : entity.getComponents().entrySet()) {
                if (++entityComponentCount > MAX_COMPONENTS_PER_ENTITY) {
                    diagnostics.add(entity.getSourcePath() + ": entity component limit reached");
                    break;
                }
                components.add(new Component(entity.getIdentifier(), ComponentScope.ENTITY,
                        null, entry.getKey(), entry.getValue()));
            }

            for (Map.Entry<String, JsonElement> groupEntry : entity.getComponentGroups().entrySet()) {
                List<Component> groupComponents = new ArrayList<Component>();
                if (!groupEntry.getValue().isJsonObject()) continue;
                JsonObject object = groupEntry.getValue().getAsJsonObject();
                int count = 0;
                for (Map.Entry<String, JsonElement> component : object.entrySet()) {
                    if (++count > MAX_COMPONENTS_PER_ENTITY) {
                        diagnostics.add(entity.getSourcePath() + ": component group '"
                                + groupEntry.getKey() + "' limit reached");
                        break;
                    }
                    Component parsed = new Component(entity.getIdentifier(),
                            ComponentScope.COMPONENT_GROUP, groupEntry.getKey(),
                            component.getKey(), component.getValue());
                    groupComponents.add(parsed);
                    components.add(parsed);
                }
                groups.add(new ComponentGroup(entity.getIdentifier(), groupEntry.getKey(),
                        groupComponents));
            }

            for (Map.Entry<String, JsonElement> eventEntry : entity.getEvents().entrySet()) {
                List<EventResponse> responses = new ArrayList<EventResponse>();
                JsonElement eventValue = eventEntry.getValue();
                if (eventValue.isJsonObject()) {
                    JsonObject eventObject = eventValue.getAsJsonObject();
                    JsonElement response = eventObject.get("sequence");
                    if (response == null) response = eventObject.get("randomize");
                    if (response == null) response = eventObject.get("trigger");
                    if (response == null) response = eventObject.get("filters");
                    if (response == null) response = eventObject.get("add");
                    if (response == null) response = eventObject.get("remove");
                    if (response == null) response = eventObject.get("set_property");
                    if (response == null) response = eventObject.get("queue_command");
                    if (response == null) response = eventObject.get("run_command");
                    for (Map.Entry<String, JsonElement> responseEntry : eventObject.entrySet()) {
                        if (responses.size() >= MAX_EVENT_RESPONSES) {
                            diagnostics.add(entity.getSourcePath() + ": event response limit reached");
                            break;
                        }
                        responses.add(new EventResponse(responseEntry.getKey(),
                                responseEntry.getValue()));
                    }
                } else {
                    diagnostics.add(entity.getSourcePath() + ": event '" + eventEntry.getKey()
                            + "' is not an object; preserved by the entity definition");
                }
                events.add(new EntityEvent(entity.getIdentifier(), eventEntry.getKey(), responses,
                        eventValue));
            }
        }
        return new Result(components, groups, events, diagnostics);
    }

    public enum ComponentScope { ENTITY, COMPONENT_GROUP }

    public static final class Component {
        private final String entityIdentifier;
        private final ComponentScope scope;
        private final String componentGroup;
        private final String identifier;
        private final JsonElement value;

        private Component(String entityIdentifier, ComponentScope scope, String componentGroup,
                String identifier, JsonElement value) {
            this.entityIdentifier = entityIdentifier;
            this.scope = scope;
            this.componentGroup = componentGroup;
            this.identifier = identifier;
            this.value = value.deepCopy();
        }
        public String getEntityIdentifier() { return entityIdentifier; }
        public ComponentScope getScope() { return scope; }
        public String getComponentGroup() { return componentGroup; }
        public String getIdentifier() { return identifier; }
        public JsonElement getValue() { return value.deepCopy(); }
    }

    public static final class ComponentGroup {
        private final String entityIdentifier;
        private final String name;
        private final List<Component> components;

        private ComponentGroup(String entityIdentifier, String name, List<Component> components) {
            this.entityIdentifier = entityIdentifier;
            this.name = name;
            this.components = Collections.unmodifiableList(new ArrayList<Component>(components));
        }
        public String getEntityIdentifier() { return entityIdentifier; }
        public String getName() { return name; }
        public List<Component> getComponents() { return components; }
    }

    public static final class EventResponse {
        private final String responseType;
        private final JsonElement payload;

        private EventResponse(String responseType, JsonElement payload) {
            this.responseType = responseType;
            this.payload = payload.deepCopy();
        }
        public String getResponseType() { return responseType; }
        public JsonElement getPayload() { return payload.deepCopy(); }
    }

    public static final class EntityEvent {
        private final String entityIdentifier;
        private final String name;
        private final List<EventResponse> responses;
        private final JsonElement rawEvent;

        private EntityEvent(String entityIdentifier, String name, List<EventResponse> responses,
                JsonElement rawEvent) {
            this.entityIdentifier = entityIdentifier;
            this.name = name;
            this.responses = Collections.unmodifiableList(new ArrayList<EventResponse>(responses));
            this.rawEvent = rawEvent.deepCopy();
        }
        public String getEntityIdentifier() { return entityIdentifier; }
        public String getName() { return name; }
        public List<EventResponse> getResponses() { return responses; }
        public JsonElement getRawEvent() { return rawEvent.deepCopy(); }
    }

    public static final class Result {
        private final List<Component> components;
        private final List<ComponentGroup> componentGroups;
        private final List<EntityEvent> events;
        private final List<String> diagnostics;

        private Result(List<Component> components, List<ComponentGroup> componentGroups,
                List<EntityEvent> events, List<String> diagnostics) {
            this.components = Collections.unmodifiableList(new ArrayList<Component>(components));
            this.componentGroups = Collections.unmodifiableList(
                    new ArrayList<ComponentGroup>(componentGroups));
            this.events = Collections.unmodifiableList(new ArrayList<EntityEvent>(events));
            this.diagnostics = Collections.unmodifiableList(new ArrayList<String>(diagnostics));
        }
        public List<Component> getComponents() { return components; }
        public List<ComponentGroup> getComponentGroups() { return componentGroups; }
        public List<EntityEvent> getEvents() { return events; }
        public List<String> getDiagnostics() { return diagnostics; }
    }
}
