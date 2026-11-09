# AndroidBridge

AndroidBridge is the Kotlin layer that will connect the Godot launcher to Android platform services.

## First milestone

This scaffold defines a small Godot Android plugin with read-only status methods. It does not load mods into Minecraft, execute package contents, or bypass Android's app sandbox.

## Contents

- `build.gradle.kts` — Android library build configuration.
- `src/main/AndroidManifest.xml` — minimal library manifest.
- `src/main/java/com/afcreeper/cbloader/bridge/CBLoaderBridge.kt` — Godot plugin singleton.

## Version alignment

Build this plugin against the exact Godot Android library version used by the launcher export. Set the `godotVersion` Gradle property to that version when building. The version shown in the sample build file is a placeholder and must be aligned with the installed Godot 4.7 export templates / Android plugin API before compiling.

## Godot integration

After building the Android library and packaging it as an Android plugin, enable the plugin in the Godot Android export preset. In GDScript, check for the singleton before calling it:

```gdscript
if Engine.has_singleton("CBLoaderBridge"):
    var bridge = Engine.get_singleton("CBLoaderBridge")
    print(bridge.get_bridge_version())
```

The plugin is not wired into the launcher export yet. Android plugin packaging and device testing are still required.

## Planned next step

Add a user-consented Storage Access Framework document picker so users can select a `.cbmod` file. The picker should return a content URI and the launcher should copy the selected package into its own app storage after validating it.
