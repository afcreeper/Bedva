# AndroidBridge

Android platform bridge for the CBLoader Godot launcher.

## Implemented bridge operations

- Detect whether the standard Minecraft Bedrock Android package (`com.mojang.minecraftpe`) is installed.
- Launch the installed Minecraft Bedrock app through Android's package launch intent.
- Hand a user-selected `.mcpack` or `.mcaddon` archive to Minecraft using a read-only AndroidX FileProvider content URI.
- Copy the selected archive into CBLoader's private cache before handoff; reject files larger than 256 MiB.

This is an approved app-to-app handoff. It does **not** inject into Minecraft, patch its memory, load code into its process, or bypass Android/Minecraft security.

## Build and stage the Godot plugin

Open this directory in Android Studio, sync Gradle, and run:

```sh
gradle :bridge:stageDebugAar :bridge:stageReleaseAar
```

Alternatively, run the same Gradle tasks from Android Studio's Gradle panel. Align the `godotVersion` Gradle property with the Godot Android library used by the launcher export. The default value is a placeholder and must match the installed Godot version.

The tasks copy the debug and release AARs into:

```
Launcher/addons/cbloader_bridge/bin/debug/CBLoaderBridge.aar
Launcher/addons/cbloader_bridge/bin/release/CBLoaderBridge.aar
```

The Godot v2 export integration is in `Launcher/addons/cbloader_bridge/`. It is enabled in `Launcher/project.godot`. Open the launcher in Godot, install the Android build template, configure an Android export preset, and enable **Use Gradle Build** before exporting.

## Godot calls

The launcher checks for the `CBLoaderBridge` singleton before calling these exact Kotlin method names:

- `isMinecraftInstalled()`
- `launchMinecraft()`
- `openBedrockPack(absolutePath)`

## Current limitations

- Only the standard Bedrock Android package ID is detected.
- Minecraft must already be installed.
- Pack handoff depends on the installed Minecraft version registering an Android open-file handler for Bedrock packs.
- The current Godot FileDialog is a prototype. A native Android Storage Access Framework picker is still needed for reliable selection from Downloads and other shared locations.
- The bridge hands off existing Bedrock add-on archives; it does not convert `.cm` packages into Bedrock packs.
- No Bedrock runtime hooks, live mod activation, or CM capability adapters are implemented yet.
- The plugin has not been compiled or device-tested in this repository workflow.
