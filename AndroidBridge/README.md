# AndroidBridge

Android platform bridge for the CBLoader Godot launcher.

## Current bridge operations

- Reports bridge version and Android platform identity.
- Provides a minimal Android plugin endpoint for the Godot launcher.

## NXCraft integration

CBLoader now launches its own NXCraft Godot game scene inside the same application. NXCraft uses a separate profile data directory under:

```text
user://games/CB/NXCraft/profiles/<profile-id>/
```

This is app-private storage. NXCraft is a new voxel-game project, not the official Minecraft engine. It does not modify or launch the user's Minecraft installation.

The first prototype includes a small generated block landscape and a basic first-person controller. Persistent worlds, touch controls, block interaction, and CM runtime integration remain future work.

## Build and stage the Godot plugin

Open this directory in Android Studio, sync Gradle, and run:

    gradle :bridge:stageDebugAar :bridge:stageReleaseAar

Align the godotVersion Gradle property with the Godot Android library used by the launcher. The default value is a placeholder and must match the installed Godot version.

The tasks copy generated AAR files into:

    Launcher/addons/cbloader_bridge/bin/debug/CBLoaderBridge.aar
    Launcher/addons/cbloader_bridge/bin/release/CBLoaderBridge.aar

The Godot v2 export integration is in Launcher/addons/cbloader_bridge/. It is enabled in Launcher/project.godot. The plugin has not been compiled or device-tested in this repository workflow.
