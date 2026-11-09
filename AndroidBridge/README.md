# AndroidBridge

Android platform bridge for the CBLoader Godot launcher.

## Current bridge operations

- Reports bridge version and Android platform identity.
- Provides a minimal Android plugin endpoint for the Godot launcher.

The bridge intentionally does not launch the original Minecraft app, hand .mcpack / .mcaddon files to it, inject into its process, patch memory, or bypass Android/Minecraft security.

## Separate-instance direction

CBLoader is moving toward a separate-instance architecture with its own game profile and data location. The current profile manager creates CBLoader-owned data directories, but that alone does not create or launch a separate Minecraft instance.

The next runtime milestone is a documented runtime-provider integration that can own an isolated game-data location and launch lifecycle without modifying the user's original Minecraft installation. Until that provider exists, the launcher must report that the Bedrock runtime is unavailable.

## Build and stage the Godot plugin

Open this directory in Android Studio, sync Gradle, and run:

    gradle :bridge:stageDebugAar :bridge:stageReleaseAar

Align the godotVersion Gradle property with the Godot Android library used by the launcher. The default value is a placeholder and must match the installed Godot version.

The tasks copy generated AAR files into:

    Launcher/addons/cbloader_bridge/bin/debug/CBLoaderBridge.aar
    Launcher/addons/cbloader_bridge/bin/release/CBLoaderBridge.aar

The Godot v2 export integration is in Launcher/addons/cbloader_bridge/. It is enabled in Launcher/project.godot. The plugin has not been compiled or device-tested in this repository workflow.
