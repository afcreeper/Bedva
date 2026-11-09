# CBLoader Launcher

The Android-facing Godot application for CBLoader.

## Feature reference

See the repository's [FEATURES.md](../FEATURES.md) for the implemented feature list, manifest reference, and current limitations.

## Current prototype

- Home, Mods, Profiles, Settings, and Logs screens.
- Imports .cm ZIP packages and validates root-level manifest.json.
- Stores original .cm packages unchanged; no conversion to .mcpack or .mcaddon.
- Creates CBLoader-owned application data directories and settings profiles.
- Does not launch or modify the original Minecraft installation.

## Data directory layout

The launcher creates this layout under Godot's app-private user data directory:

    games/CB/
    ├── CBLoader.cfg
    ├── config/
    │   └── profiles.cfg
    ├── cache/
    ├── logs/
    ├── runtime-data/
    └── .CM/
        ├── mods/
        │   ├── example.cm
        │   └── another.cm
        ├── config/
        └── profiles/
            ├── default/
            │   └── enabled.cfg
            └── <profile-id>/
                └── enabled.cfg

The games/CB area is reserved for CBLoader-managed application data such as settings, cache, logs, and runtime data. The .CM/mods directory stores the shared original .cm packages. Profile-specific enable/disable preferences are stored under .CM/profiles/.

**Android storage distinction:** user:// is private to the CBLoader app. This implementation does not create /storage/emulated/0/games/CB/ and does not access Minecraft's shared games directory. Public shared storage would require a user-granted Android Storage Access Framework integration.

These folders are CBLoader data, not a separate Minecraft installation or runtime. A documented, supported Bedrock runtime provider is still required before CBLoader can launch a separate game instance.

## .cm package format

A .cm file is a ZIP archive with a root-level manifest.json. Import validates metadata and stores the original package unchanged.

Required fields: `id`, `uuid`, `name`, and `version`. An optional `description` string can explain what the mod does; CBLoader displays it on the Mods screen. The UUID must use the standard 8-4-4-4-12 hexadecimal format (for example, `123e4567-e89b-12d3-a456-426614174000`) and must be unique across installed mods. The ID remains a readable, lowercase package/dependency identifier and may contain letters, numbers, dots, underscores, and hyphens.



### Dependencies and version management

A manifest may include an optional `dependencies` object. Each key is another mod ID and each value is the minimum required version:

```json
{
  "id": "example.addon",
  "uuid": "123e4567-e89b-12d3-a456-426614174000",
  "name": "Example Add-on",
  "description": "Adds new creatures and items to the game.",
  "version": "1.2.0",
  "dependencies": {
    "example.library": "2.0.0"
  }
}
```

Dependencies must already be installed at the required version or newer before the package can be imported. Version values currently use numeric dot-separated parts (for example, `1.2` or `1.2.3`). Missing and too-old dependencies are reported with the affected mod ID and required version.

Importing a package with an already-installed ID is treated as an update when its version is newer. Re-importing the same version is allowed. Downgrades are blocked by default; callers may explicitly pass the downgrade override to the manager API. Packages are still stored as their original `.cm` archive.

The UUID is validated during import, and CBLoader rejects a UUID already assigned to a different installed mod. Keep the same UUID when publishing updates to an existing mod; generate a new UUID for a genuinely different mod. Import errors return a stable `code` plus a readable `error` message and, where relevant, details such as installed/requested versions, duplicate UUID information, or dependency errors. These checks are package-management metadata only: actual mod execution and runtime dependency resolution are not implemented until a supported Bedrock runtime provider is integrated.

## Android bridge setup

The Godot Android v2 plugin source and export integration are in addons/cbloader_bridge/. The plugin is enabled in project.godot.

Build and stage its AAR files using the instructions in AndroidBridge/README.md, then export with the Godot Android Gradle build enabled. The AAR binaries are generated build outputs and are not committed.
