# CM API: Custom Dimensions

**Status:** Draft proposal  
**API area:** World / Dimensions  
**Format version:** 1

## Goal

Let a mod declare a custom dimension once in a `.cm` package. CJLoader and
CBLoader are responsible for translating that declaration into the facilities
available in their respective Minecraft editions.

This specification describes the shared data contract. It does **not** mean
that either loader can create dimensions in-game yet.

## Package layout

A mod can store dimension definitions in a `dimensions/` directory:

```text
MyMod/
├── manifest.json
├── pack_icon.png
├── dimensions/
│   └── crystal_realm.json
└── assets/
    ├── textures/
    └── biomes/
```

The mod manifest may list the definition files:

```json
{
  "dimensions": [
    "dimensions/crystal_realm.json"
  ]
}
```

## Shared dimension definition

Each definition uses a namespaced identifier and declares only edition-neutral
intent. Loader-specific details belong in adapter code, not in the shared file.

| Field | Required | Meaning |
|---|---:|---|
| `format_version` | Yes | CM dimension format version; currently `1` |
| `id` | Yes | Stable namespaced ID, e.g. `example:crystal_realm` |
| `display_name` | Yes | Human-readable name |
| `environment` | Yes | Intended environment: `overworld_like`, `nether_like`, `end_like`, or `custom` |
| `world.min_y` | No | Requested minimum build height |
| `world.height` | No | Requested vertical build range |
| `world.coordinate_scale` | No | Requested coordinate scale relative to the default world |
| `world.generator` | No | Shared world-generation intent |
| `capabilities` | No | Optional features the definition expects |

All values are requests to the loader. A loader must validate them against the
target edition and current game version before enabling the dimension.

## Example

See [crystal_realm.json](../examples/crystal_realm.json) for a complete draft
definition.

## Compatibility rules

1. A loader validates the definition before making it available.
2. If a requested feature is unavailable, the loader reports the exact
   unsupported field or capability.
3. A loader must not silently replace a requested generator, height range, or
   coordinate scale with a materially different one.
4. A mod may mark a capability as required or optional. Missing required
   capabilities make that dimension incompatible; missing optional
   capabilities produce a warning.
5. Dimension IDs are stable identifiers. Renaming a display name must not
   change the ID.
6. Definitions must not overwrite vanilla dimension IDs.

## Planned API surface

The eventual shared API is expected to provide operations conceptually similar
to:

- register a dimension definition during mod loading;
- query whether a dimension is supported;
- obtain a compatibility report;
- resolve a dimension by its namespaced ID;
- request a teleport to a dimension through the loader.

These are design targets, not implemented functions.

## Implementation order

1. Parse and validate dimension JSON in the CM package.
2. Add a compatibility report for CJLoader and CBLoader.
3. Implement the Bedrock adapter using supported/documented Bedrock facilities.
4. Implement the Java adapter using supported Java modding interfaces.
5. Add in-game registration and teleport APIs only after each adapter can
   support them reliably.

## Important limitation

Java and Bedrock do not expose identical dimension systems. The shared CM
format defines common intent; the loaders translate that intent and report
differences. A single package does not guarantee every advanced dimension
feature will be identical on both editions.
