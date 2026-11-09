# AndroidBridge

Android platform bridge for the CBLoader Godot launcher.

## Implemented bridge operations

- Read-only bridge/platform status.
- Detect whether the standard Minecraft Bedrock Android package (`com.mojang.minecraftpe`) is installed.
- Launch the installed Minecraft Bedrock app through Android's package launch intent.
- Hand a user-selected `.mcpack` or `.mcaddon` archive to Minecraft using a read-only AndroidX FileProvider content URI.
- Pack handoff copies the selected archive into CBLoader's private cache first and rejects files larger than 256 MiB.

This is an approved app-to-app handoff. It does **not** inject into Minecraft, patch its memory, load native code into its process, or bypass Android/Minecraft security.

## Build

The bridge is an Android library module. From this directory, build it with the Android SDK and a compatible JDK:

```sh
./gradlew :bridge:assembleRelease
```

Align the `godotVersion` Gradle property with the Godot Android library used by the launcher export. The default value is only a placeholder.

Copy the resulting `bridge/build/outputs/aar/bridge-release.aar` to:

```
../Launcher/android/plugins/CBLoaderBridge.aar
```

The matching `CBLoaderBridge.gdap` descriptor is already in that folder. Enable **CBLoaderBridge** in the Godot Android export preset and build the APK/AAB.

## Godot calls

The launcher checks for the `CBLoaderBridge` singleton before calling it:

- `is_minecraft_installed()`
- `launch_minecraft()`
- `open_bedrock_pack(absolute_path)`

The pack path must be readable by the app. Android's system document picker (Storage Access Framework) is still a follow-up task for selecting files from Downloads and other shared locations; the current Godot FileDialog is a prototype and may not browse shared Android storage on all devices.

## Current limitations

- Only the standard Bedrock Android package ID is detected.
- Minecraft must already be installed.
- Pack import depends on the installed Minecraft version registering the Android open-file intent for Bedrock packs.
- The bridge hands off existing Bedrock add-on archives; it does not convert `.cm` packages into Bedrock packs.
- No Bedrock runtime hooks, live mod activation, or CM capability adapters are implemented yet.
- The plugin has not been compiled or device-tested in this repository workflow.
