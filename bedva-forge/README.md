# Bedva Forge Integration

This module is the Minecraft Forge host for Bedva.

## Current target

- Minecraft: 1.21.1
- Forge: 52.1.21
- Java: 21
- Mod ID: `bedva`

## Implemented adapter slice

- Scans add-ons before Forge registry events.
- Registers valid custom Bedrock entity identifiers as generic Java entity types.
- Registers Bedrock block identifiers as Java blocks and corresponding block items.
- Registers Bedrock item identifiers as Java items.
- Starts valid script entry points with a restricted GraalJS context and a small `@minecraft/server` bridge.
- Adds a title-screen Bedva Add-ons screen for listing and refreshing package files.

The entity model and gameplay components are placeholders. Block/item behavior and the Script API are partial. See the root README for exact supported behavior and limitations.

## Build

From the repository root, use a Gradle 8.x installation and JDK 21:

```bash
gradle :bedva-forge:build
```

No successful build or Minecraft launch is claimed until the project is built and tested in a Forge 1.21.1 development environment.
