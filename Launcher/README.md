# CBLoader Launcher

The Android-facing Godot application for CBLoader.

## Current prototype

- Home, Mods, Settings, and Logs screens.
- Imports `.cbmod` ZIP packages and validates a root-level `manifest.json`.
- Stores imported packages in the app's `user://mods` directory.
- Remembers enabled/disabled preferences; this alone does not activate a mod.
- Home screen includes actions to launch Minecraft Bedrock and hand an existing `.mcpack` / `.mcaddon` file to Minecraft through the Android bridge.

## Android bridge setup

The Godot Android v2 plugin source and export integration are in `addons/cbloader_bridge/`. The plugin is enabled in `project.godot`.

Build and stage its AAR files using the instructions in [AndroidBridge](../AndroidBridge/README.md), then export with the Godot Android Gradle build enabled. The AAR binaries are generated build outputs and are not committed.

The current Godot FileDialog is still a prototype. A native Android Storage Access Framework picker is needed for reliable selection from Downloads and other shared storage locations.

## Bedrock integration boundary

The launcher can start the installed Minecraft Bedrock app and pass an already-built `.mcpack` or `.mcaddon` to Minecraft. This uses Android's normal app launch and read-only content-URI sharing mechanisms.

It does **not** inject code into Minecraft or activate arbitrary `.cm` package code. CM-to-Bedrock package translation, the CBLoader Bedrock runtime, capability adapters, and live mod activation still need implementation.

## `.cbmod` package format

A `.cbmod` file is a ZIP archive with a root-level `manifest.json`.

Example:

```json
{
  "id": "example.cool_mod",
  "name": "Cool Mod",
  "author": "Example Author",
  "version": "1.0.0",
  "min_cbloader_version": "0.1.0",
  "description": "An example package."
}
```

Required fields: `id`, `name`, and `version`. The ID must be lowercase and may contain letters, numbers, dots, underscores, and hyphens.
