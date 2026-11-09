# CM API: Dimensions

**Status:** Draft proposal  
**API area:** World / Dimensions  
**Format version:** 1

## Goal

Let a mod **create custom dimensions and modify supported properties of existing dimensions** using one shared CM format. CJLoader and CBLoader translate these declarations into the facilities available in Java Edition and Bedrock Edition.

This is an API design specification, not working in-game dimension editing yet.

## Package layout

A mod can define new dimensions and dimension edits in a `dimensions/` directory:

```text
MyMod/
├── manifest.json
├── pack_icon.png
├── dimensions/
│   ├── crystal_realm.json
│   └── overworld_changes.json
└── assets/
    ├── textures/
    └── biomes/
```

The manifest can list both kinds of definition:

```json
{
  "dimensions": [
    "dimensions/crystal_realm.json"
  ],
  "dimension_overrides": [
    "dimensions/overworld_changes.json"
  ]
}
```

## Creating a dimension

A new dimension definition uses a namespaced ID and declares edition-neutral intent.

| Field | Required | Meaning |
|---|---:|---|
| `format_version` | Yes | CM dimension format version; currently `1` |
| `id` | Yes | Stable namespaced ID, e.g. `example:crystal_realm` |
| `display_name` | Yes | Human-readable name |
| `environment` | Yes | `overworld_like`, `nether_like`, `end_like`, or `custom` |
| `world.min_y` | No | Requested minimum build height |
| `world.height` | No | Requested vertical build range |
| `world.coordinate_scale` | No | Requested coordinate scale relative to the default world |
| `world.generator` | No | Shared world-generation intent |
| `capabilities` | No | Features the definition expects |

See [crystal_realm.json](../examples/crystal_realm.json) for an example.

## Modifying an existing dimension

A dimension override targets an existing dimension by ID. It changes only the properties explicitly listed in `changes`; omitted properties remain unchanged.

Example:

```json
{
  "format_version": 1,
  "target": "minecraft:overworld",
  "changes": {
    "display_name": "Altered Overworld",
    "world": {
      "generator": {
        "type": "cm:configured",
        "preset": "example:overgrown_surface"
      }
    }
  },
  "capabilities": {
    "world_generator_override": {
      "required": false
    }
  }
}
```

See [overworld_changes.json](../examples/overworld_changes.json) for the standalone example.

An override is a request, not a guarantee. Some properties may be fixed by the game, restricted by an edition, or unsafe to change after a world has been created. A loader must check support before applying it.

## Compatibility and conflict rules

1. A loader validates every definition and override before applying it.
2. If a requested feature is unavailable, the loader reports the exact unsupported field or capability.
3. A loader must not silently replace a requested generator, height range, or coordinate scale with a materially different one.
4. A mod may mark a capability as required or optional. Missing required capabilities make that definition incompatible; missing optional capabilities produce a warning.
5. Dimension IDs are stable identifiers. Renaming a display name must not change the ID.
6. New dimensions must not reuse vanilla or another mod's IDs.
7. Overrides must explicitly name their target dimension. They must not create a missing target by accident.
8. If multiple mods change the same property, the loader reports a conflict and applies a documented deterministic priority policy. It must not silently choose an arbitrary value.
9. Changes that could affect existing world data require clear warnings and must not be applied destructively without an explicit user-approved migration or reset.
10. Loaders may expose different editable properties on each edition. The CM API reports those differences rather than pretending every edit is portable.

## Planned API surface

The eventual shared API is expected to provide operations conceptually similar to:

- register a new dimension definition;
- register an override for an existing dimension;
- query whether a dimension or property is editable;
- obtain a compatibility and conflict report;
- resolve a dimension by its namespaced ID;
- request a teleport through the loader.

These are design targets, not implemented functions.

## Implementation order

1. Parse and validate dimension definitions and overrides in CM packages.
2. Add compatibility and conflict reports for CJLoader and CBLoader.
3. Implement supported Bedrock adapter operations using documented facilities.
4. Implement supported Java adapter operations using established modding interfaces.
5. Add in-game registration, editing, and teleport APIs only for properties each adapter can reliably support.

## Important limitation

Java and Bedrock do not expose identical dimension systems. The shared CM format defines common intent; the loaders translate that intent and report differences. A single package does not guarantee every dimension or edit will behave identically on both editions.
