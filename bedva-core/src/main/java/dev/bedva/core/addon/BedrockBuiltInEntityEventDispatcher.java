package dev.bedva.core.addon;

import java.util.List;

/**
 * Resolves the four documented Bedrock built-in entity lifecycle events
 * against an entity's authored behavior-pack event definitions.
 *
 * <p>The Minecraft-version adapter is responsible for detecting the actual
 * lifecycle condition and calling {@link #dispatch}. This class does not
 * create entities, perform transformations, or ignite entities itself.</p>
 */
public final class BedrockBuiltInEntityEventDispatcher {

    /**
     * Dispatches the selected built-in lifecycle event to the matching
     * event definition for the specified entity.
     */
    public DispatchResult dispatch(String entityIdentifier, BuiltInEvent builtInEvent,
            List<BedrockEntityBehaviorInterpreter.EntityEvent> entityEvents) {
        if (entityIdentifier == null || entityIdentifier.trim().isEmpty()) {
            throw new IllegalArgumentException("entityIdentifier must not be empty");
        }
        if (builtInEvent == null) {
            throw new IllegalArgumentException("builtInEvent must not be null");
        }
        if (entityEvents == null) {
            throw new IllegalArgumentException("entityEvents must not be null");
        }

        for (BedrockEntityBehaviorInterpreter.EntityEvent event : entityEvents) {
            if (entityIdentifier.equals(event.getEntityIdentifier())
                    && builtInEvent.getIdentifier().equals(event.getName())) {
                BedrockEntityEventPlanner.Plan plan =
                        new BedrockEntityEventPlanner().plan(event);
                return new DispatchResult(builtInEvent, true, plan);
            }
        }
        return new DispatchResult(builtInEvent, false, null);
    }

    /** Built-in lifecycle events documented by Bedrock's entity JSON reference. */
    public enum BuiltInEvent {
        ENTITY_SPAWNED("minecraft:entity_spawned",
                "Runs when the entity spawns in the world."),
        ENTITY_BORN("minecraft:entity_born",
                "Runs when the entity is born through breeding."),
        ENTITY_TRANSFORMED("minecraft:entity_transformed",
                "Runs when the entity is created by transformation."),
        ON_PRIME("minecraft:on_prime",
                "Runs when the entity is primed to explode.");

        private final String identifier;
        private final String description;

        BuiltInEvent(String identifier, String description) {
            this.identifier = identifier;
            this.description = description;
        }

        public String getIdentifier() { return identifier; }
        public String getDescription() { return description; }

        public static BuiltInEvent fromIdentifier(String identifier) {
            if (identifier == null) return null;
            for (BuiltInEvent event : values()) {
                if (event.identifier.equals(identifier)) return event;
            }
            return null;
        }
    }

    public static final class DispatchResult {
        private final BuiltInEvent builtInEvent;
        private final boolean definitionFound;
        private final BedrockEntityEventPlanner.Plan plan;

        private DispatchResult(BuiltInEvent builtInEvent, boolean definitionFound,
                BedrockEntityEventPlanner.Plan plan) {
            this.builtInEvent = builtInEvent;
            this.definitionFound = definitionFound;
            this.plan = plan;
        }

        public BuiltInEvent getBuiltInEvent() { return builtInEvent; }
        public boolean isDefinitionFound() { return definitionFound; }
        /** Returns null when this entity has no definition for the built-in event. */
        public BedrockEntityEventPlanner.Plan getPlan() { return plan; }
    }
}
