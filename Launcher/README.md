# CBLoader Launcher

The Android-facing Godot application for CBLoader.

## Current prototype

- Home, Mods, Settings, and Logs screens.
- Imports `.cbmod` ZIP packages.
- Reads and validates a root-level `manifest.json`.
- Stores imported packages in the app's `user://mods` directory.
- Remembers each mod's enabled/disabled preference (this does not activate the mod yet).
- Displays installed mod information and launcher logs.

The current file picker is a prototype. Android shared-file import still needs a native Storage Access Framework (SAF) bridge; test package import in the Godot editor/desktop build first.

## .cbmod package format

A `.cbmod` file is a ZIP archive. Its root must contain `manifest.json`.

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

## Important limitation

This prototype manages package files and saves each mod's enabled preference only. It does not activate mods, execute native libraries, modify Minecraft, or provide a Bedrock runtime mod API. A real runtime requires a separately designed, documented, and permission-respecting integration layer.
