package dev.bedva.api;

/**
 * Declares another BEDVA mod required or recommended by a mod.
 *
 * <p>The version range is an opaque string interpreted by the loader. BEDVA's
 * initial API does not prescribe a range syntax.</p>
 */
public final class ModDependency {
    private final String modId;
    private final String versionRange;
    private final boolean optional;

    public ModDependency(String modId, String versionRange, boolean optional) {
        if (modId == null || !modId.matches("[a-z][a-z0-9_-]{1,63}")) {
            throw new IllegalArgumentException("Invalid dependency mod id");
        }
        if (versionRange == null || versionRange.trim().isEmpty()) {
            throw new IllegalArgumentException("versionRange must not be blank");
        }
        this.modId = modId;
        this.versionRange = versionRange.trim();
        this.optional = optional;
    }

    public String getModId() { return modId; }
    public String getVersionRange() { return versionRange; }
    public boolean isOptional() { return optional; }
}
