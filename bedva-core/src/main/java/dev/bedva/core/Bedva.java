package dev.bedva.core;

/**
 * Entry point for BEDVA's platform-neutral compatibility core.
 *
 * <p>Game-version-specific integrations should depend on this module rather
 * than placing Minecraft loader APIs in the core.</p>
 */
public final class Bedva {
    public static final String NAME = "BEDVA";
    public static final String VERSION = "0.1.0-SNAPSHOT";

    private Bedva() {
    }

    public static String identify() {
        return NAME + " " + VERSION;
    }
}
