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
- Understand Bedrock behavior-pack manifests and structurally index common gameplay definition files.
- Interpret Bedrock resource and behavior-pack formats directly through BEDVA's runtime, rather than converting packs into Java resource packs.
- Provide a stable Java API for BEDVA extensions and mods.
- Support multiple Minecraft versions through version-specific integration modules.

## Compatibility principles

Bedrock and Java Edition have different resource formats, entity systems, and scripting APIs. BEDVA will implement compatibility deliberately and report unsupported features rather than pretending every pack runs unchanged.

The long-term architecture is version-independent where practical, with game-version-specific adapters where Minecraft internals differ. Minecraft 1.16.5 is an initial development target, not the only version BEDVA is intended to support.

## Modules

- `bedva-api` — public interfaces and data types for BEDVA extensions.
- `bedva-core` — platform-neutral foundation shared by loader and compatibility implementations.
- `bedva-loader` — Java 8-bytecode bootstrap JAR for the Minecraft 1.16.5 launch smoke test; the full loader runtime is still under development.
- Version adapters — planned integrations for individual Minecraft versions.

## Launcher installation foundation

BEDVA Core includes a platform-neutral `BedvaVersionInstaller` that can install a built BEDVA loader/bootstrap JAR as a separate Minecraft version profile. It writes an inheritance-based version JSON under `versions/bedva-<minecraft-version>-<bedva-version>/` and places the loader JAR in the local Maven-style `libraries/dev/bedva/bedva-loader/<version>/` directory. It refuses to overwrite an existing profile or a different library file.

A minimal `bedva-loader` bootstrap module now produces `bedva-loader-0.1.0-SNAPSHOT.jar`. Its Java 8-compatible entry point creates the `addons/` and `bedva/logs/` directories, writes a bootstrap log, and delegates to the vanilla Minecraft 1.16.5 client entry point. Install the profile with `dev.bedva.loader.BedvaBootstrap` as its main class. This is a launch smoke-test bootstrap only: it does not yet load Bedrock add-ons, add in-game UI, or implement the full BEDVA runtime. The bootstrap can be built with `gradle :bedva-loader:jar` and is emitted under `bedva-loader/build/libs/`.

This is the installer engine foundation, not yet a complete Forge/Fabric-style downloadable installer application. A real installable release still needs a working BEDVA loader entry point, a packaged installer front end, version-specific runtime artifacts, and end-to-end launcher testing. The generated profile uses the standard `inheritsFrom` and `libraries` metadata pattern; PojavLauncher compatibility is a target but has not yet been verified on-device. The installer's filesystem operations use Java NIO and do not depend on Swing or Android UI classes.

## MJLauncher integration foundation

BEDVA now includes `MJLauncherSupport`, an MJLauncher-oriented facade over the standard version-profile installer. The Android front end supplies the confirmed MJLauncher game directory; BEDVA does not guess private storage paths or edit undocumented launcher databases. The facade checks that the directory is readable/writable and installs the separate BEDVA version metadata and loader library through the existing installer.

This is an initial filesystem integration boundary, not a completed Forge-style one-tap installer. The selected vanilla base version and built BEDVA loader JAR must already be present. The full Mojang library/native/asset download pipeline, Android Storage Access Framework document-provider adapter, MJLauncher profile refresh/discovery behavior, and actual game launch test remain outstanding. A positive directory check does not mean MJLauncher has accepted or launched the profile. MJLauncher is the next on-device validation target; it is not yet certified.

## Launcher-neutral compatibility foundation

BEDVA targets Minecraft Java launchers generally, not PojavLauncher alone. `LauncherCompatibility` is the launcher-neutral filesystem/profile boundary. It checks a user-supplied game directory and installs the standard BEDVA inheritance-based version profile through `BedvaVersionInstaller`. It does not hardcode launcher directories or assume that every launcher interprets version metadata identically.

The profile installer is intended for launchers that support the standard Minecraft `versions/`, `libraries/`, `inheritsFrom`, and library-coordinate conventions. Examples of launcher families to validate include the official Minecraft Launcher, Prism Launcher, MultiMC, ATLauncher, GDLauncher, Modrinth App, CurseForge, and PojavLauncher. This is a compatibility target list, not a claim that each has been tested or will accept the generated profile without launcher-specific adjustments.

BEDVA's core remains launcher-independent. Launcher-specific front ends/adapters may be added for directory discovery, profile import/refresh, Java runtime selection, and platform storage access. Authentication stays with the launcher; BEDVA must not bypass Microsoft account authentication. Android Storage Access Framework URIs require a platform storage adapter and cannot automatically be treated as Java `Path` objects.

PojavLauncher and MJLauncher are Android test targets, alongside desktop launchers. MJLauncher is the next on-device validation target. No launcher is certified until installation, profile discovery, and actual game launch have been tested with that launcher.

## Full version installation planning

`MinecraftInstallationPlan` now reads the selected version's official metadata and describes the client JAR, library artifact candidates, native classifier candidates, asset-index file, and client logging configuration. It validates HTTPS distribution URLs, SHA-1 values, file sizes, and relative artifact paths before exposing an immutable plan. `MinecraftVersionService.fetchInstallationPlan(...)` obtains the metadata directly from the official version entry.

This is a planning foundation, not a complete download/install implementation. Library `rules` are not yet evaluated, native classifiers are candidates rather than selected platform binaries, and the asset index's individual objects are not yet expanded or downloaded. The next installer stage must implement Android/Linux platform selection, bounded parallel downloads with hash verification, asset-object downloads, and a complete launch profile. No Pojav launch compatibility is claimed until tested on-device.

## Official Minecraft version metadata and client download

`MinecraftVersionService` connects to Mojang's official Java Edition version manifest at `https://piston-meta.mojang.com/mc/game/version_manifest_v2.json`. It can list published versions, retrieve the selected version's metadata, and download that version's client JAR into `versions/<version>/<version>.jar`. The client download is checked against the official metadata's expected file size and SHA-1 before it is accepted. Downloads use HTTPS, bounded metadata reads, timeouts, temporary files, and an official Mojang-host allowlist.

This is an initial version-catalog and client-JAR download stage, not yet a complete vanilla installation pipeline. It does not yet download all libraries, native classifiers, asset indexes/assets, logging files, or Java runtimes, and it does not merge the downloaded version metadata with BEDVA's loader profile. Microsoft account authentication is deliberately separate and is not performed by this service. The API uses Mojang's public distribution metadata; a Pojav-facing UI and on-device network/storage testing are still required.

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


## Add-on import foundation

The core now includes `AddonImportService` for the planned main-menu **Add Add-ons** action. A Minecraft-version UI adapter can use the service's supported extension list to configure its file picker so it offers only `.mcpack` and `.mcaddon` files, then pass the selected file to `importFile(...)`. The service copies the original package into BEDVA's active add-ons directory without unpacking or modifying it, and refuses unsupported extensions or overwriting an existing file.

The visible Minecraft main-menu button and native file-picker screen are not yet wired: those require the still-planned Minecraft-version client adapter. This commit provides the safe import operation for that UI to call; it does not claim that the button is already visible in-game.

The platform-neutral `MainMenuAddonImportButton` action now defines the stable button ID (`bedva:add_addons`), visible label (`Add Add-ons`), accepted file extensions, and a result object for imported, cancelled, or failed selections. A version-specific client adapter can use this contract to render the button and show the result message. The button is not yet rendered by Minecraft itself because that client adapter is not implemented.

The main-menu import workflow now also has a platform-neutral `MainMenuAddonImportController`. A client adapter supplies a native file-picker implementation and result listener; pressing the button opens the picker with only the supported `.mcpack` and `.mcaddon` extensions, then routes selection, cancellation, or import failure back to the UI. The controller is an adapter boundary, not a Minecraft screen implementation.

The desktop module also includes `SwingAddonFilePicker`, a Swing file chooser that disables the all-files option, permits only the supported `.mcpack` and `.mcaddon` suffixes, and returns the selected path or cancellation to the import controller. It is a reusable desktop picker implementation; the Minecraft main-menu button still requires a version-specific client adapter to instantiate and connect these pieces.

## Native Bedrock behavior-pack interpreter

`BedrockBehaviorPackInterpreter` reads common gameplay definition families from a mounted Bedrock pack: loot tables, recipes, spawn rules, trading definitions, item definitions, and block definitions. It preserves each JSON definition, records its source path and category, and extracts identifiers from item/block descriptions when available. It also exposes typed entity definitions and a typed index of their components, component groups, and event response entries through `BedrockEntityBehaviorInterpreter`. Input is bounded (4 MiB per JSON file and 5,000 indexed definition files), and malformed files are reported through diagnostics.

Example:

```java
try (BedrockPackMount pack = BedrockPackMount.open(behaviorPackPath)) {
    BedrockBehaviorPackInterpreter.Result result =
            new BedrockBehaviorPackInterpreter().interpret(pack);
    System.out.println("Behavior definitions: " + result.getDefinitionCount());
    System.out.println("Recipes: " + result.getDefinitions(
            BedrockBehaviorPackInterpreter.DefinitionType.RECIPE).size());
    System.out.println("Entities: " + result.getEntities().size());
    System.out.println("Entity components: "
            + result.getEntityBehaviors().getComponents().size());
    System.out.println("Entity events: " + result.getEntityBehaviors().getEvents().size());
}
```

Component values and event response payloads remain JSON. `BedrockBuiltInEntityEventDispatcher` recognizes Bedrock's four documented built-in lifecycle events (entity spawned, born, transformed, and on prime) and resolves each against the matching entity definition. A version adapter must detect the corresponding Minecraft lifecycle condition and call the dispatcher; the dispatcher does not itself spawn, breed, transform, or prime entities. `BedrockEntityEventPlanner` converts a bounded subset of entity event responses into typed operations: adding/removing component groups, retaining `set_property` payloads, queuing self-targeted event triggers, and flattening ordered `sequence` entries. Its `EntityState` applies group membership changes and queues triggers deterministically. Property values are not evaluated or applied; randomization, commands, filters, non-self triggers, and other unsupported responses are diagnosed and preserved rather than executed. This is not a complete entity runtime and does not simulate Minecraft gameplay.

## Native Bedrock resource-definition interpreter

`BedrockPackMount` provides read-only access to original Bedrock pack files. `BedrockResourceDefinitionInterpreter` parses and indexes supported JSON definition families directly from that mount:

- Terrain and item texture alias definitions.
- Flipbook texture metadata.
- Entity definitions and geometry files.
- Render controllers, animations, and animation controllers.
- Particle and attachable definitions.
- Sound definitions and `blocks.json`.
- Localization metadata in `texts/languages.json` and translations in `texts/*.lang`.

Entity files are also passed to `BedrockEntityDefinitionInterpreter`, which produces typed entity records containing identifiers, spawn/summon/experimental flags, component maps, component groups, and event definitions. Component and event payloads remain original JSON for later specialized interpretation. Geometry files are passed to `BedrockGeometryInterpreter`, which produces typed immutable geometry data. Render-controller files are passed to `BedrockRenderControllerInterpreter`, which produces typed controller records containing:

- Geometry identifiers, texture dimensions, and visible bounds.
- Bone names, parent relationships, pivots, rotations, bind-pose rotations, and render flags.
- Cubes with origins, dimensions, inflate values, pivots, rotations, and mirror flags.
- Box UV coordinates and per-face UV mappings.

Example:

```java
try (BedrockPackMount pack = BedrockPackMount.open(packPath)) {
    BedrockResourceDefinitionInterpreter interpreter =
            new BedrockResourceDefinitionInterpreter();
    BedrockResourceDefinitionInterpreter.Result result = interpreter.interpret(pack);
    System.out.println("Definitions: " + result.getDefinitionCount());
    System.out.println("Texture aliases: " + result.getTextureAliases().size());
    System.out.println("Parsed geometries: " + result.getGeometries().size());
    System.out.println("Render controllers: " + result.getRenderControllers().size());
    System.out.println("Entity definitions: " + result.getEntities().size());
    System.out.println("Available languages: " + result.getLanguages().getLanguages());
}
```

The entity, geometry, and render-controller interpreters validate their supported structures, apply bounded input limits, and report malformed definitions through diagnostics. `BedrockAnimationInterpreter` indexes animation definitions into typed records containing animation timing/loop metadata and per-bone position, rotation, and scale channels. `BedrockAnimationControllerInterpreter` indexes controller identifiers, initial states, state animation references, transition targets and Molang conditions, plus on-entry/on-exit expressions. `BedrockLanguageInterpreter` reads the locale list from `texts/languages.json` and key/value translations from `texts/*.lang`, exposing immutable locale maps and lookup methods. Keyframe values are preserved as JSON because they may contain Molang expressions or time-keyed data. The new `MolangExpressionInterpreter` compiles and evaluates a bounded expression subset: numeric literals, variables, arithmetic, comparisons, logical operators, ternary expressions, and selected `math.*` functions. Game adapters provide context variables (for example, `query.*`) and may register additional functions. Unknown variables currently evaluate to zero; unsupported syntax and functions produce explicit errors. This is not full Bedrock Molang compatibility, and it does not execute entity components or events. Material aliases are not resolved against a live render context, and Minecraft models are not yet selected or drawn. These systems still need game-version adapters. Animation-controller state machines are not yet advanced at runtime; transition conditions and state expressions are preserved but not evaluated by the controller interpreter. Animation timelines are not yet sampled, blended, or rendered. Other definition families are still retained as parsed JSON for their own specialized interpreters. Bedrock Script API execution is a separate runtime layer.


### Molang expression evaluation

```java
MolangExpressionInterpreter molang = new MolangExpressionInterpreter();
MolangExpressionInterpreter.Context context =
        new MolangExpressionInterpreter.Context()
                .setVariable("query.health", 18)
                .setVariable("variable.threshold", 10);
double visible = molang.evaluate(
        "query.health > variable.threshold && math.sin(0) == 0 ? 1 : 0",
        context);
```

Expressions can be compiled once with `compile(...)` and evaluated repeatedly with different contexts. The interpreter enforces source, token, parser-depth, and evaluation-step limits. It does not yet implement Molang assignments, loops, statement blocks, query-specific game data, or the full built-in function catalogue.

These are foundations, not a completed runtime integration. The loader still needs to wire native pack mounts into the BEDVA launch process, interpret Bedrock resource and behavior definitions, execute supported Bedrock scripts, and connect those systems to each supported Minecraft Java version.


### Android document-tree storage bridge

The core now defines `GameDirectoryStorage`, a relative-path storage contract that an Android front end can implement with the Storage Access Framework. `GameDirectoryStorageInstaller` writes the separate BEDVA version profile and loader library through that contract, using staged files, non-replacing moves, cleanup on failure, and a 256 MiB loader-stream limit. `MJLauncherSupport` exposes this storage-based install overload alongside the existing filesystem-`Path` overload.

This removes the core installer's direct dependency on Java NIO paths for the SAF-based route, but it is not yet an Android SAF implementation: the Android app must still obtain the user's document-tree permission and implement the interface using document-provider operations. Provider behavior (especially rename/move semantics), MJLauncher profile refresh/discovery, and actual in-game launch still need device testing. The vanilla version, its libraries/assets, and a built loader JAR are still prerequisites; the full one-tap vanilla download pipeline is not complete.
