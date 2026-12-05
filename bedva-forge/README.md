# BEDVA Forge Integration

This module is the initial Minecraft Forge host for BEDVA.

## Initial target

- Minecraft: 1.21.1
- Forge: 52.1.21
- Java: 21
- Mod ID: `bedva`

## Current scope

- ForgeGradle development configuration.
- Forge mod metadata in `META-INF/mods.toml`.
- A Forge-discovered `@Mod("bedva")` entry point.
- Dependencies on the loader-independent `bedva-api` and `bedva-core` modules.

The entry point currently logs that BEDVA was discovered. It does not yet initialize the add-on pipeline, register Bedrock content, expose the Bedrock Script API, or add an in-game menu.

## Build

From the repository root, use a Gradle 8.x installation and JDK 21:

```bash
gradle :bedva-forge:build
```

No successful build or Minecraft launch is claimed until the project is built and tested in a Forge 1.21.1 development environment.
