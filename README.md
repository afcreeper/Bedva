# BEDVA

**Bedrock content. Java worlds.**

BEDVA is an independent Minecraft Java Edition loader and compatibility platform intended to make selected Minecraft Bedrock add-on content usable in Java Edition.

## Project status

BEDVA is at the foundation stage. The repository contains an initial public Java API and a platform-neutral core foundation. It is not yet a working Minecraft loader, installer, or Bedrock add-on runtime.

## Goals

- Install and launch Minecraft through BEDVA's own loader runtime.
- Automatically create an `addons` directory in the active Minecraft game directory.
- Inspect and import Bedrock `.mcpack` and `.mcaddon` archives.
- Discover Bedrock resource packs and read their `manifest.json` metadata.
- Understand Bedrock behavior-pack manifests.
- Translate supported resource assets and behavior features into Java-compatible equivalents.
- Provide a stable Java API for BEDVA extensions and mods.
- Support multiple Minecraft versions through version-specific integration modules.

## Compatibility principles

Bedrock and Java Edition have different resource formats, entity systems, and scripting APIs. BEDVA will implement compatibility deliberately and report unsupported features rather than pretending every pack runs unchanged.

The long-term architecture is version-independent where practical, with game-version-specific adapters where Minecraft internals differ. Minecraft 1.16.5 is an initial development target, not the only version BEDVA is intended to support.

## Modules

- `bedva-api` — public interfaces and data types for BEDVA extensions.
- `bedva-core` — platform-neutral foundation shared by loader and compatibility implementations.
- `bedva-loader` — planned independent Minecraft launch and integration runtime.
- Version adapters — planned integrations for individual Minecraft versions.

## Public API features

The API currently defines:

- Mod lifecycle entry points through `BedvaMod`.
- Immutable mod metadata and dependency declarations.
- Runtime context with game version, add-on directory, logger, event bus, and registry access.
- Add-on package discovery types for `.mcpack` and `.mcaddon`.
- Bedrock resource-pack discovery through `ResourcePackManager`, with immutable pack metadata in `ResourcePackInfo`.
- Namespaced resource identifiers.
- Generic event-bus and registry contracts.

## Resource-pack discovery

BEDVA Core includes `BedrockResourcePackScanner`. Create it with the resource-pack directory and call `scan()` to discover:

- Unpacked resource-pack folders with a root `manifest.json`.
- `.mcpack` ZIP archives with a root `manifest.json`.

The scanner reads the manifest header (name, description, UUID, and three-part version) and returns immutable `ResourcePackInfo` entries. It does not extract archives, modify pack files, or translate assets. Malformed packs are skipped; inspect `getScanErrors()` for diagnostics. Manifest reads are limited to 1 MiB.

## Texture translation (initial implementation)

`BedrockTextureTranslator` converts common Bedrock PNG texture paths into a Java resource-pack ZIP. It accepts either an unpacked resource-pack directory or a `.mcpack` archive and writes a Java `pack.mcmeta` file using the pack-format number supplied by the caller.

Example:

```java
Path bedrockPack = gameDirectory.resolve("resource_packs/MyPack.mcpack");
Path javaPack = gameDirectory.resolve("resourcepacks/MyPack-converted.zip");

// Use the pack-format number matching the Minecraft Java version being targeted.
BedrockTextureTranslator translator = new BedrockTextureTranslator();
BedrockTextureTranslator.TranslationReport report =
        translator.translate(bedrockPack, javaPack, targetPackFormat);

System.out.println("Converted: " + report.getConvertedCount());
System.out.println("Skipped: " + report.getSkippedCount());
for (String skipped : report.getSkippedTextures()) {
    System.out.println("Skipped texture: " + skipped);
}
```

The translator also reads common `texture_data` aliases from `textures/terrain_texture.json` and `textures/item_texture.json`. When an alias points to an existing PNG, BEDVA writes an additional Java block- or item-texture path for that alias. For arrays of texture paths, the first usable string is selected. Invalid JSON, missing source images, and unsafe aliases are reported as skipped entries. This makes the image addressable by a Java resource location; it does not infer blockstates, item models, or rendering rules from the Bedrock metadata.\n\nThe initial path mappings include Bedrock `textures/blocks` to Java `textures/block`, `textures/items` to `textures/item`, and common entity, environment, GUI, particle, painting, map, miscellaneous, and armor texture folders. PNG bytes are copied without altering image pixels. The translator applies per-file, total-size, and file-count limits and reports unsupported paths, formats, and collisions.

**Compatibility limitation:** this is a generic PNG path mapper, not a complete Bedrock-to-Java renderer. It does not yet translate `terrain_texture.json` or `item_texture.json` aliases, blockstate/model definitions, animation metadata, texture atlases, entity geometry, materials, shaders, or Bedrock-specific render behavior. A texture may therefore be present in the generated Java pack without being referenced by the correct Java model or asset definition. Additional mapping rules and version-specific pack metadata will be needed for broad compatibility.

These are foundations, not a completed runtime integration. The loader still needs to create and wire the scanner and translator into the BEDVA launch process, scan the user's configured add-on/resource-pack locations, and apply generated Java packs to Minecraft.
```
