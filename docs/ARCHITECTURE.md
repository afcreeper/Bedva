# CBLoader Architecture

CBLoader is intended to extend Minecraft: Bedrock Edition beyond the capabilities of ordinary add-ons.

## Product goals

1. Load or switch supported texture/resource packs while a world is running.
2. Provide a custom package ecosystem using `.cpack` and `.caddon`.
3. Expose a CBLoader API for capabilities that vanilla add-ons do not expose, including custom screens and main-menu extensions.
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
- The first implementation should investigate supported integration points before choosing a runtime strategy.
- Do not assume that reading an APK or EXE grants permission or technical ability to modify the live game.

## Main-menu extension API

The long-term API should allow a package to register a menu contribution, for example:

```js
CBLoader.ui.registerMainMenuItem({
  id: "example:tools",
  label: "My Tools",
  onSelect() {
    CBLoader.ui.openScreen("example:tools_screen");
  }
});
```

This is an illustrative API proposal, not working integration code. The actual implementation depends on a verified way to extend the Bedrock UI on each platform.

## Runtime safety and compatibility

- Require explicit capability declarations in each package.
- Validate package manifests and resource paths.
- Version the public API.
- Provide clear errors for unsupported game versions and platform capabilities.
- Prefer documented or otherwise stable integration points.
- Never silently patch unknown game builds.

## Development milestones

1. Define package manifests and the `.cpack` / `.caddon` formats.
2. Build a package parser and validator independent of Minecraft.
3. Define the CBLoader runtime API and capability model.
4. Prototype one platform adapter against a test harness.
5. Investigate live texture-pack switching and main-menu UI integration separately.
6. Add the second platform only after the first adapter's boundaries are understood.

## Bridge implementation status

The first platform-neutral bridge core now exists under `bridge/`:

- Adapter and capability contracts are defined.
- The bridge initializes an adapter, reports game/platform information, validates operations, and rejects unsupported capabilities.
- A mock adapter is available for tests; it records requests but does not connect to Minecraft.

There is still **no live Minecraft connection**. Android and Windows adapters, OreUI integration, live resource-pack switching, and main-menu integration remain unimplemented. The next milestone is to select one target platform and verify an integration approach for a specific Minecraft build.
