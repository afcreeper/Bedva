# CBLoader Architecture

CBLoader is intended to extend Minecraft: Bedrock Edition beyond the capabilities of ordinary add-ons.

## Product goals

1. Load or switch supported texture/resource packs while a world is running.
2. Provide a custom package ecosystem using `.cpack` and `.caddon`.
3. Expose a CBLoader API for custom screens and other advanced extensions.
4. Support Android and Windows through separate platform adapters.

## High-level components

```text
.cpack / .caddon
       |
Package Manager + Manifest Validator
       |
CBLoader Runtime + Public API
       |
Capability Bridge
       |
Platform Adapter (Android / Windows)
       |
Minecraft Bedrock
```

## Components

### Package manager
- Reads package manifests and validates package contents.
- Checks package version and declared capabilities.
- Rejects malformed packages and unsupported capabilities.
- Keeps packages isolated from each other where possible.

### Runtime
- Loads package-defined content and scripts.
- Provides lifecycle events such as package load, enable, disable, and unload.
- Exposes versioned APIs rather than allowing packages to depend on private internals.

### Capability bridge
- Translates documented CBLoader API calls into platform-supported operations.
- Reports unavailable capabilities instead of pretending an operation succeeded.
- Keeps Android and Windows implementation details out of package code.

### Platform adapters
- Android and Windows require separate adapters because their app models, permissions, and game builds differ.
- Android's first implemented operation is a user-initiated resource-pack import handoff.
- Do not assume that reading an APK or EXE grants permission or technical ability to modify the live game.

## Android adapter: first integration

The native Android module lives in `android-adapter/`. It:

- Detects the official Bedrock Android package and reads its installed version.
- Accepts a user-selected `content://` URI for a resource-pack file.
- Uses Android's `ACTION_VIEW` intent and a temporary read-URI grant to hand the file to Minecraft.
- Reports that the handoff was launched; it does not claim to know whether Minecraft completed the import.

The TypeScript adapter in `bridge/src/android-adapter.ts` defines the host methods that the eventual CBLoader Android app must expose to the runtime.

This is a file-based integration only. A CBLoader `.cpack` is not automatically a Minecraft `.mcpack`; package validation/export must produce a valid Minecraft resource pack before this import handoff is used.

## Main-menu extension API

The long-term API may allow a package to register a menu contribution, for example:

```js
CBLoader.ui.registerMainMenuItem({
  id: "example:tools",
  label: "My Tools",
  onSelect() {
    CBLoader.ui.openScreen("example:tools_screen");
  }
});
```

This is an illustrative API proposal, not working integration code. The actual implementation depends on a verified way to extend Bedrock UI on each platform.

## Runtime safety and compatibility

- Require explicit capability declarations in each package.
- Validate package manifests and resource paths.
- Version the public API.
- Provide clear errors for unsupported game versions and platform capabilities.
- Prefer documented or otherwise stable integration points.
- Never silently patch unknown game builds.
- Treat package scripts and imported files as untrusted input.

## Development milestones

1. Define package manifests and the `.cpack` / `.caddon` formats.
2. Build a package parser and validator independent of Minecraft.
3. Define the CBLoader runtime API and capability model.
4. Implement Android's first supported file-import handoff.
5. Investigate live texture-pack switching and UI integration separately.
6. Add Windows after the Android integration boundaries are understood.

## Current status

- Platform-neutral TypeScript bridge core: implemented.
- Android app detection and version query: implemented in native Kotlin.
- Android `.mcpack` handoff: implemented; requires device testing against the target Minecraft build.
- TypeScript-to-native host binding: interface defined, app-specific binding not implemented.
- OreUI customization, main-menu extension, and mid-game pack switching: not implemented.
- Windows adapter: not implemented.

The Android module has not yet been built or tested on a physical Android device in this repository.
