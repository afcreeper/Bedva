# CBLoader Launcher

The Android-facing user interface for CBLoader.

## Planned responsibilities

- Provide the main launcher screen.
- Display installed mods and their status.
- Import and validate `.cbmod` packages.
- Show application logs and compatibility information.
- Communicate with Android bridge components through an explicit, documented interface.

## Technology

- Godot 4.x
- GDScript

The launcher UI is separate from the native integration layer. It does not load or inject code into Minecraft by itself.

The Godot project files and scenes will be added here as the launcher prototype is built.
