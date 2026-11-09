# CM API

The **Creeper Mods API** is the shared modding interface intended to let one
`.cm` package target both Minecraft Java Edition and Bedrock Edition.

CJLoader and CBLoader will provide edition-specific adapters for the shared API.
The goal is to keep mod code edition-neutral wherever the editions expose
equivalent capabilities.

## Current status

This folder contains early API design specifications. It is not a working
Minecraft runtime API yet.

## Design principles

- Prefer Bedrock Add-on-style data definitions for common content.
- Expose Java-level capabilities through shared API interfaces when they can be
  represented consistently.
- Support both creating custom dimensions and modifying supported properties
  of existing dimensions.
- Keep edition-specific implementation details inside CJLoader or CBLoader.
- Declare capabilities so loaders can report unsupported features clearly.
- Never silently pretend an unsupported feature works.

## Specifications

- [Cross-edition API contract](spec/cross-edition-contract.md)
- [CM package format](spec/package-format.md)
- [Runtime foundation architecture](spec/runtime-foundation.md)
- [Capability registry](spec/capability-registry.json)
- [In-game texture customization](spec/in-game-texture-customization.md)
- [Dimensions: creation and editing](spec/custom-dimensions.md)
- [Terrain generation API](spec/terrain-generation.md)

## Examples

- [Example CM manifest](examples/manifest.json)
- [Compatibility report](examples/compatibility-report.json)

## Package convention

A CM package may declare shared content and API resources in its
`manifest.json`. The exact package manifest and runtime contracts are still
being designed.
