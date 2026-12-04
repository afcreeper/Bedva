# BEDVA

**Bedrock content. Java worlds.**

BEDVA is an independent Minecraft Java Edition loader and compatibility platform intended to make selected Minecraft Bedrock add-on content usable in Java Edition.

## Project status

BEDVA is at the foundation stage. The repository contains an initial public Java API and a platform-neutral core foundation. It is not yet a working Minecraft loader, installer, or Bedrock add-on runtime.

## Goals

- Install and launch Minecraft through BEDVA's own loader runtime.
- Automatically create an `addons` directory in the active Minecraft game directory.
- Inspect and import Bedrock `.mcpack` and `.mcaddon` archives.
- Understand Bedrock resource-pack and behavior-pack manifests.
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

## Development

- Language: Java
- Build system: Gradle
- Public API bytecode target: Java 8
- Core runtime target: Java 21 for the current foundation; game-version adapters will use the Java version required by their Minecraft target.

## Current API scope

The initial API defines a mod lifecycle, a context supplied by BEDVA, and read-only discovery types for add-on files. It is an API contract only: the loader and add-on importer that implement these interfaces are not yet present.
