# CBLoader Features

This document lists the features implemented in the current CBLoader launcher prototype and clearly separates them from planned runtime capabilities.

## Implemented

### Launcher and profiles
- Godot-based launcher interface with Home, Mods, Profiles, Settings, and Logs screens.
- Create and switch between settings profiles.
- Store each profile's mod enable/disable preferences separately.
- Keep installed `.cm` packages in a shared CM mods directory across profiles.

### CM package handling
- Import `.cm` packages, which are ZIP archives containing a root-level `manifest.json`.
- Validate package metadata before import.
- Preserve the original `.cm` archive; do not convert it into `.mcpack` or `.mcaddon`.
- Display a mod's name, description (when provided), version, author (when provided), and ID in the Mods screen.

### Manifest fields

Required fields:

| Field | Purpose | Validation |
|---|---|---|
| `id` | Readable package identifier and dependency key | Lowercase letters, numbers, dots, underscores, and hyphens |
| `uuid` | Stable unique identity for the mod | Standard 8-4-4-4-12 hexadecimal UUID; unique among installed mods |
| `name` | Display name | Non-empty text |
| `version` | Mod version | Numeric dot-separated parts, such as `1.2.3` |

Optional fields:

| Field | Purpose |
|---|---|
| `description` | Explains what the mod does; shown on the Mods screen |
| `author` | Mod author shown in the Mods list |
| `dependencies` | Object mapping dependency mod IDs to minimum required versions |

Example:

```json
{
  "id": "example.addon",
  "uuid": "123e4567-e89b-12d3-a456-426614174000",
  "name": "Example Add-on",
  "description": "Adds new creatures and items to the game.",
  "version": "1.2.0",
  "author": "Example Author",
  "dependencies": {
    "example.library": "2.0.0"
  }
}
```

### UUID identity
- Reject missing or malformed UUIDs.
- Reject a UUID already assigned to a different installed mod.
- Require an update to keep the same UUID as the installed package with the same mod ID.
- Use a new UUID for a genuinely different mod; keep the UUID stable across releases.

### Dependencies
- Check that declared dependencies are installed before importing a package.
- Check each installed dependency against its declared minimum version.
- Report missing dependencies, invalid dependency IDs, and insufficient dependency versions.
- Dependency checks currently operate on package metadata; they do not load or execute mods.

### Version management
- Recognize a package with an existing mod ID as an update/reinstall candidate.
- Identify newer versions as updates.
- Allow reinstalling the same version.
- Block downgrades by default; the manager API has an explicit downgrade override.
- Compare numeric dot-separated versions (for example, `1.2`, `1.2.0`, and `1.3.0`).

### Error reporting
- Return stable error codes alongside readable messages.
- Include relevant details for dependency failures, UUID conflicts, and version downgrades.
- Keep recent package-manager log messages available to the Logs screen.

## Current limitations

- NXCraft now has an initial Godot voxel-game scene with generated flat block terrain, a first-person player controller, basic lighting, and a sky. This is an early prototype; it is not the official Minecraft engine.
- Mod enable/disable settings are saved as profile preferences; they do not currently activate or deactivate code inside Minecraft.
- Dependency validation is performed during package management only; runtime dependency loading is not implemented.
- NXCraft profile data is stored under `user://games/CB/NXCraft/profiles/<profile-id>/`; this is app-private storage.
- Public shared-storage access would require a user-granted Android Storage Access Framework integration.
- No Godot parse test, Android build test, or on-device test has been completed for these changes.

### Custom dimensions — planned CM capability

Custom dimensions are a planned runtime feature. The current CBLoader launcher does **not** create, register, or load dimensions in Minecraft.

The intended cross-edition design is declarative: a `.cm` package describes its dimensions once, while each edition's runtime adapter translates the supported parts to that edition's native dimension system. The `.cm` archive remains unchanged; CBLoader must not silently convert it into a Bedrock add-on.

Proposed package layout:

```text
example.cm
├── manifest.json
└── dimensions/
    └── crystal_realm.json
```

Proposed manifest entry:

```json
{
  "dimensions": [
    "dimensions/crystal_realm.json"
  ]
}
```

Proposed dimension definition:

```json
{
  "id": "example:crystal_realm",
  "name": "Crystal Realm",
  "environment": "custom",
  "world": {
    "min_y": -64,
    "height": 384
  },
  "generator": {
    "type": "noise",
    "settings": "example:crystal_realm"
  }
}
```

This is a **design proposal**, not a finalized or currently accepted manifest schema. Before implementation, the CM API must define the portable dimension contract and capability checks. CJLoader and CBLoader must each report which properties they can support natively; unsupported properties must produce a clear compatibility error rather than being silently ignored. Dimension IDs must be namespaced and unique, and packages must be checked for duplicate IDs and invalid definitions.

Runtime work still required:
- Validate dimension definition files during `.cm` import.
- Define CM API operations for registering and querying dimensions.
- Implement edition-specific adapters and map only genuinely equivalent features.
- Handle world-save compatibility and missing/disabled dimension packages safely.
- Test creation, loading, travel, and reopening worlds on each supported Minecraft edition.

**Status:** planned; no custom dimension is currently registered or playable through CBLoader.

### NXCraft runtime — first prototype added
- `RuntimeManager` is registered as a Godot autoload and launches `res://nxcraft/scenes/nxcraft_world.tscn`.
- CBLoader Home includes a **Play NXCraft** button.
- NXCraft creates a small flat block landscape with a `MultiMeshInstance3D`, collision floor, sky, and directional sunlight.
- A first-person `CharacterBody3D` controller supports WASD movement, Space to jump, and mouse look.
- Each CBLoader profile gets a separate NXCraft data directory under `games/CB/NXCraft/profiles/<profile-id>/`.
- Source and controls: `Launcher/nxcraft/README.md`.
- This is a small playable-intent prototype, not a feature-complete voxel game. It has not yet been parsed or tested in Godot or on Android.

## Planned / not yet implemented

The following are not claimed as working features until implemented and tested:
- Persistent world generation and save/load.
- Touch controls and mobile HUD.
- Block breaking and placement, inventory, crafting, entities, and multiplayer.
- CM runtime API and actual `.cm` mod loading.
- Actual runtime mod loading and dependency resolution.
- Public shared-storage integration, if required by the chosen design.
