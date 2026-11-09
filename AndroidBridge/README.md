# AndroidBridge

Android platform bridge for the CBLoader Godot launcher.

## Current bridge operations

- Reports bridge version and Android platform identity.
- Provides a minimal Android plugin endpoint for the Godot launcher.

The bridge intentionally does not launch the original Minecraft app, hand .mcpack / .mcaddon files to it, inject into its process, patch memory, or bypass Android/Minecraft security.

## Storage layout

The launcher currently creates games/CB/ and games/CB/.CM/ beneath Godot's app-private user:// data root. This includes CBLoader-owned config, cache, logs, runtime-data, .CM/mods, .CM/config, and profile preference folders.

This is deliberately app-private storage. It is not the shared /storage/emulated/0/games/CB/ directory. Access to shared storage would need a user-selected directory through Android's Storage Access Framework; the bridge does not implement that picker yet.

## Separate-instance direction

CBLoader is moving toward a separate-instance architecture with its own game profile and data location. The current profile manager creates CBLoader-owned data directories, but that alone does not create or launch a separate Minecraft instance.

The launcher now contains a RuntimeManager provider boundary and a documented provider contract in [RUNTIME_PROVIDER.md](RUNTIME_PROVIDER.md). No compatible Bedrock runtime provider is bundled or registered yet, so the launcher correctly reports the runtime as unavailable and does not claim to launch Minecraft.

## Build and stage the Godot plugin

Open this directory in Android Studio, sync Gradle, and run:

    gradle :bridge:stageDebugAar :bridge:stageReleaseAar

Align the godotVersion Gradle property with the Godot Android library used by the launcher. The default value is a placeholder and must match the installed Godot version.

The tasks copy generated AAR files into:

    Launcher/addons/cbloader_bridge/bin/debug/CBLoaderBridge.aar
    Launcher/addons/cbloader_bridge/bin/release/CBLoaderBridge.aar

The Godot v2 export integration is in Launcher/addons/cbloader_bridge/. It is enabled in Launcher/project.godot. The plugin has not been compiled or device-tested in this repository workflow.
