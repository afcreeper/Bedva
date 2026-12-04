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

The resource-pack API describes discovered pack metadata and source paths. It does not yet parse packs at runtime, translate assets, or apply them to Minecraft.

These are API contracts, not completed runtime implementations. Event dispatch, dependency resolution, registry storage, mod discovery, add-on importing, resource-pack scanning, and compatibility translation still need to be implemented by BEDVA Loader/Core. Registry types and supported content will be defined by BEDVA and its game-version adapters.
