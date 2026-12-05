package dev.bedva.core.addon;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Describes the Bedrock JavaScript API modules recognized by BEDVA.
 *
 * <p>This is a compatibility catalogue, not an implementation of the
 * Minecraft Script API. Entries remain PLANNED until a runtime adapter
 * implements and tests their behavior.</p>
 */
public final class BedrockScriptApi {
    private BedrockScriptApi() { }

    public static List<ApiModule> getKnownModules() {
        return Collections.unmodifiableList(Arrays.asList(
                new ApiModule("@minecraft/server", "Core world, entity, block, item and system APIs",
                        SupportStatus.PLANNED),
                new ApiModule("@minecraft/server-ui", "Forms and player-facing UI APIs",
                        SupportStatus.PLANNED),
                new ApiModule("@minecraft/server-admin", "Administrative APIs",
                        SupportStatus.PLANNED),
                new ApiModule("@minecraft/server-net", "Network request APIs",
                        SupportStatus.PLANNED),
                new ApiModule("@minecraft/server-gametest", "GameTest APIs",
                        SupportStatus.PLANNED)));
    }

    public enum SupportStatus {
        PLANNED,
        PARTIAL,
        SUPPORTED
    }

    public static final class ApiModule {
        private final String name;
        private final String description;
        private final SupportStatus status;
        private ApiModule(String name, String description, SupportStatus status) {
            this.name = name;
            this.description = description;
            this.status = status;
        }
        public String getName() { return name; }
        public String getDescription() { return description; }
        public SupportStatus getStatus() { return status; }
    }
}
