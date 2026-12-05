# Bedva

**Bedrock content. Java worlds.**

Bedva is a Minecraft Java Edition mod and compatibility platform intended to make selected Minecraft Bedrock add-on content usable in Java Edition. The initial integration targets Minecraft Forge; Bedva Core remains independent of Forge so its add-on processing and scripting systems can be reused across supported game versions.

## Project status

Bedva now has its first live Forge content-registration and script-bridge slice. It can discover Bedrock definitions before Forge registry events, register generic Java block/item/entity entries, expose a small server-side script API subset, and show an add-on overview from the title screen. This is not yet broad Bedrock compatibility: entity rendering uses a temporary pig model, block/item behavior is default-based, and most Bedrock components, resource assets, Molang, and Script API modules remain unsupported.

## Goals

- Load Bedva through Minecraft Forge, with an independent Bedva Core for add-on processing and scripting.
- Automatically create an `addons` directory in the active Minecraft game directory.
- Inspect and import Bedrock `.mcpack` and `.mcaddon` archives.
- Discover Bedrock resource packs and read their `manifest.json` metadata.
- Understand Bedrock behavior-pack manifests and structurally index common gameplay definition files.
- Interpret Bedrock resource and behavior-pack formats directly through Bedva's runtime, rather than converting packs into Java resource packs.
- Provide a stable Java API for Bedva extensions and mods.
- Support multiple Minecraft versions through version-specific integration modules.

## Compatibility principles

Bedrock and Java Edition have different resource formats, entity systems, and scripting APIs. Bedva implements compatibility deliberately and reports unsupported features rather than pretending every pack runs unchanged.

The long-term architecture is version-independent where practical, with game-version-specific adapters where Minecraft internals differ. Minecraft 1.21.1 Forge is the current integration target. Older releases and snapshots require their own compatible Forge versions and integration work.

## Modules

- `bedva-api` — public interfaces and data types for Bedva extensions.
- `bedva-core` — platform-neutral foundation shared by loader and compatibility implementations.
- `bedva-forge` — Forge integration, currently targeting Minecraft 1.21.1 and Java 21.
- `bedva-loader` — legacy standalone bootstrap experiment; it is not the primary launch path in the Forge-based architecture.
- Version adapters — planned internal adapters for Minecraft versions supported through the selected Forge loader.

## Forge-based installation architecture

Bedva is initially distributed as a Minecraft Forge mod. Users install a compatible Forge profile once and place the Bedva mod JAR in that profile's `mods/` directory. Bedva bug-fix releases can then update the Bedva JAR without reinstalling the Minecraft version. The launcher remains responsible for account authentication, Java runtime selection, game startup, and profile management. Bedva does not bypass launcher authentication.

`BedvaVersionInstaller` and the standalone bootstrap are retained as earlier installation experiments, but they are not the primary installation route for the Forge-based direction. The intended user installation is a compatible Forge profile plus the Bedva mod JAR in `mods/`. The Android-compatible `GameDirectoryStorage` interface abstracts relative file operations for a future Android front end.

## Current Forge integration

The Forge 1.21.1 entry point creates the active instance's `addons` directory and scans `.mcpack` and `.mcaddon` packages during mod construction, before registry events. The resulting definitions are available when Forge opens its block, item, and entity registries.

### Bedrock entities

- Each valid custom Bedrock entity identifier (excluding the reserved `minecraft` namespace) is registered as a Java entity type.
- Collision-box width and height are used when available.
- The current adapter uses a temporary Pig-derived Java entity and pig renderer so the registered entity can spawn and render.
- Bedrock entity components, component groups, events, geometry, textures, animations, AI, attributes, and spawn rules are not yet mapped to equivalent Java behavior. This is a registration shell, not full entity compatibility.

### Bedrock blocks and items

- Valid custom block identifiers are registered as native Java blocks.
- A corresponding BlockItem is registered for each block.
- Valid custom Bedrock item identifiers are registered as native Java items.
- Basic mining time, explosion resistance, and stack size values are read when the supported Bedrock JSON shape is present; conservative defaults are used otherwise.
- Placement, mining drops, tool requirements, food, durability, crafting, custom components, loot, textures, and other Bedrock item/block behavior are not yet translated.

### Bedrock Script API bridge

The Forge adapter starts valid JavaScript entry points from behavior-pack script modules using restricted GraalJS contexts. The current partial bridge supports:

- `import { world, system } from "@minecraft/server"` (named imports only).
- `world.sendMessage(...)`.
- `world.afterEvents.playerSpawn.subscribe(callback)`, currently approximated by the Java player-login event.
- `event.player.name`, `event.player.id`, and `event.player.sendMessage(...)`.
- `system.run(callback)`, scheduled through the Minecraft server executor.

Contexts deny Java host access, class lookup, file/network IO, thread creation, native access, environment access, and polyglot access, with a statement limit. This is a small compatibility subset, not a complete or fully resource-isolated security boundary. Other imports, `@minecraft/server-ui`, entity/block/item APIs, dimensions, commands, timers, most events, and persistent module semantics remain unsupported. Unsupported script code reports an error instead of receiving a fake API.

### In-game add-on menu

The title screen now has a **Bedva Add-ons** button. Its screen lists package files in the active instance's `addons` directory, can refresh the list, and displays the current content-registration summary. Registry content is loaded during game startup, so adding or changing packages requires restarting the world/game; the screen does not yet provide an operating-system file picker or enable/disable controls.

## Build and verification

Build from the repository root with JDK 21 and Gradle 8.x:

```bash
gradle :bedva-forge:build
```

The code changes have not yet been compiled or launched in a Forge 1.21.1 client/server test. The first verification pass must check Forge API signatures, Jar-in-Jar packaging, registry registration, client renderer registration, and script callback lifecycle. Do not treat the listed subset as verified until those tests pass.

## Core processing

`BedrockAddonProcessor` connects package formats to the existing behavior/resource interpreters. It supports unpacked pack directories, standalone `.mcpack` files, and `.mcaddon` archives containing embedded `.mcpack` files. The Core interpreters preserve original JSON and expose typed records for entity definitions, geometries, render controllers, animations, block/item definitions, loot, recipes, spawn rules, and other content families. Parsing and indexing do not imply that those features are implemented in live gameplay.

## License

See [LICENSE](LICENSE).
