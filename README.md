# BEDVA

**Bedrock content. Java worlds.**

BEDVA is a Java Edition compatibility platform designed to make selected Minecraft Bedrock add-on content usable in Minecraft Java Edition.

## Project status

BEDVA is at the foundation stage. The current repository is a clean Java-first starting point, not a claim of complete Bedrock compatibility.

## Goals

- Inspect and import Bedrock `.mcpack` and `.mcaddon` archives.
- Understand Bedrock resource-pack and behavior-pack manifests.
- Translate supported resource assets into Java Edition-compatible formats where practical.
- Build a compatibility runtime for selected Bedrock behavior features.
- Provide a stable Java API for BEDVA extensions.

## Compatibility principles

Bedrock and Java Edition have different resource formats, entity systems, and scripting APIs. BEDVA will implement compatibility deliberately and report unsupported features rather than pretending every pack runs unchanged.

## Development

- Language: Java
- Build system: Gradle
- Initial target: Java 21
- Architecture: platform-neutral core, with game-version-specific integration modules added separately

## Planned modules

- `bedva-core` — package inspection, manifests, compatibility model, and shared APIs.
- `bedva-loader` — Java Edition integration entry point.
- `bedva-api` — public extension interfaces.

## Name

BEDVA is the project name. The repository may still appear as `CBLoader` on GitHub until its repository name is changed in GitHub settings.
