# CBLoader Launcher

The Android-facing Godot application for CBLoader.

## Current prototype

- Home, Mods, Profiles, Settings, and Logs screens.
- Imports .cbmod ZIP packages and validates root-level manifest.json.
- Stores mods and enabled preferences separately inside each CBLoader profile.
- Creates and switches between CBLoader-owned data profiles.
- Does not launch the original Minecraft installation or hand .mcpack / .mcaddon files to it.

## Profile architecture

Each profile has its own launcher-managed directory:

    user://profiles/<profile-id>/
    ├── mods/
    ├── runtime-data/
    └── enabled.cfg

Profiles currently isolate CBLoader's own package and runtime data only. They are not yet separate Minecraft installations or game processes. A Bedrock runtime provider and a supported way to start that isolated runtime are still required.

## Android bridge setup

The Godot Android v2 plugin source and export integration are in addons/cbloader_bridge/. The plugin is enabled in project.godot.

Build and stage its AAR files using the instructions in AndroidBridge/README.md, then export with the Godot Android Gradle build enabled. The AAR binaries are generated build outputs and are not committed.

## .cbmod package format

A .cbmod file is a ZIP archive with a root-level manifest.json. Import validates metadata and stores the original package unchanged; it does not translate the package into a Bedrock add-on.

Required fields: id, name, and version. The ID must be lowercase and may contain letters, numbers, dots, underscores, and hyphens.
