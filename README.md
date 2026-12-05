# Bedva

**Bedrock content. Java worlds.**

Bedva is a Minecraft Java Edition mod and compatibility platform intended to make selected Minecraft Bedrock add-on content usable in Java Edition. The initial integration targets Minecraft Forge; Bedva Core remains independent of Forge so its add-on processing and scripting systems can be reused across supported game versions.

## Project status

Bedva is at the foundation stage. The repository contains an initial public Java API and a platform-neutral core foundation. It is not yet a working Minecraft loader, installer, or Bedrock add-on runtime.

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

Bedrock and Java Edition have different resource formats, entity systems, and scripting APIs. Bedva will implement compatibility deliberately and report unsupported features rather than pretending every pack runs unchanged.

The long-term architecture is version-independent where practical, with game-version-specific adapters where Minecraft internals differ. Minecraft 1.16.5 is an initial development target, not the only version Bedva is intended to support.

## Modules

- `bedva-api` — public interfaces and data types for Bedva extensions.
- `bedva-core` — platform-neutral foundation shared by loader and compatibility implementations.
- `bedva-forge` — initial Forge mod integration, targeting Minecraft 1.21.1 and Java 21.
- `bedva-loader` — legacy standalone bootstrap experiment for Minecraft 1.16.5; it is not the primary launch path in the Forge-based architecture.
- Version adapters — planned internal adapters for Minecraft versions supported through the selected Forge loader.

## Forge-based installation architecture

Bedva is initially distributed as a Minecraft Forge mod. Users install a compatible Forge profile once and place the Bedva mod JAR in that profile's `mods/` directory. Bedva bug-fix releases can then update the Bedva JAR without reinstalling the Minecraft version. The launcher remains responsible for account authentication, Java runtime selection, game startup, and profile management. Bedva does not bypass launcher authentication.

`BedvaVersionInstaller` and the standalone bootstrap are retained as earlier installation experiments, but they are not the primary installation route for the Forge-based direction. The intended user installation is a compatible Forge profile plus the Bedva mod JAR in `mods/`. `LauncherCompatibility` remains a generic filesystem boundary; it does not identify or contain code for any particular launcher.

The Android-compatible `GameDirectoryStorage` interface abstracts relative file operations, and `GameDirectoryStorageInstaller` uses it to write the same profile without requiring a Java NIO `Path`. An Android front end can implement this interface with the Storage Access Framework after the user grants access to the game directory. This is a platform storage adapter, not a launcher adapter.

The architecture deliberately has no `MJLauncherSupport` or `PojavLauncherSupport` classes. MJLauncher, PojavLauncher, the official Minecraft Launcher, Prism Launcher, MultiMC, ATLauncher, GDLauncher, Modrinth App, and CurseForge are potential environments to test—not separate Bedva implementations. Each remains unverified until Bedva's profile is discovered and the game actually launches there. Bedva must not bypass launcher authentication or silently edit undocumented launcher databases.

The legacy `bedva-loader` bootstrap remains in the repository for reference, but it is not used by the Forge integration. The Forge entry point now creates the active instance's `addons` directory and registers server lifecycle hooks. When an integrated or dedicated server starts, `BedvaForgeRuntime` calls `BedrockAddonProcessor.processDirectory(...)`, indexes installed `.mcpack` and `.mcaddon` content, and reports pack metadata and diagnostics in the log. The module embeds the API/Core class outputs and uses Forge Jar-in-Jar for selected Gson and GraalVM runtime dependencies so the installed mod is not dependent on a development-only Gradle classpath.

This is a real Forge-to-Core lifecycle connection, but it is not yet live gameplay compatibility: parsed definitions are not applied to Minecraft entities, blocks, items, rendering, or world state; Bedrock Script API modules are not exposed to scripts; and no in-game add-on management screen exists. The project has not yet been compiled or launched in a Forge client/server test, so packaging and runtime behavior still require verification.

## Full version installation planning

`MinecraftInstallationPlan` now reads the selected version's official metadata and describes the client JAR, library artifact candidates, native classifier candidates, asset-index file, and client logging configuration. It validates HTTPS distribution URLs, SHA-1 values, file sizes, and relative artifact paths before exposing an immutable plan. `MinecraftVersionService.fetchInstallationPlan(...)` obtains the metadata directly from the official version entry.

This is a planning foundation, not a complete download/install implementation. Library `rules` are not yet evaluated, native classifiers are candidates rather than selected platform binaries, and the asset index's individual objects are not yet expanded or downloaded. The next installer stage must implement platform selection, bounded parallel downloads with hash verification, asset-object downloads, and a complete launch profile. No launcher compatibility is claimed until tested in that launcher.

## Official Minecraft version metadata and client download

`MinecraftVersionService` connects to Mojang's official Java Edition version manifest at `https://piston-meta.mojang.com/mc/game/version_manifest_v2.json`. It can list published versions, retrieve the selected version's metadata, and download that version's client JAR into `versions/<version>/<version>.jar`. The client download is checked against the official metadata's expected file size and SHA-1 before it is accepted. Downloads use HTTPS, bounded metadata reads, timeouts, temporary files, and an official Mojang-host allowlist.

This is an initial version-catalog and client-JAR download stage, not yet a complete vanilla installation pipeline. It does not yet download all libraries, native classifiers, asset indexes/assets, logging files, or Java runtimes, and it does not merge the downloaded version metadata with Bedva's loader profile. Microsoft account authentication is deliberately separate and is not performed by this service. The API uses Mojang's public distribution metadata; a front end and on-device network/storage testing are still required.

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

Bedva Core includes `BedrockResourcePackScanner`. Create it with the resource-pack directory and call `scan()` to discover:

- Unpacked resource-pack folders with a root `manifest.json`.
- `.mcpack` ZIP archives with a root `manifest.json`.

The scanner reads the manifest header (name, description, UUID, and three-part version) and returns immutable `ResourcePackInfo` entries. `.mcaddon` containers can be inspected separately with `BedrockAddonArchive`, which indexes the embedded packs and their manifest module/dependency metadata. It does not extract archives, modify pack files, or translate assets. Malformed packs are skipped; inspect `getScanErrors()` for diagnostics. Manifest reads are limited to 1 MiB.

## Add-on import foundation

The core now includes `AddonImportService` for the planned main-menu **Add Add-ons** action. It also includes `BedrockAddonArchive`, which indexes embedded `.mcpack` files in a `.mcaddon` container and reads their manifests, module types, UUIDs, versions, and dependency declarations without extracting or modifying the archive. A Minecraft-version UI adapter can use the service's supported extension list to configure its file picker so it offers only `.mcpack` and `.mcaddon` files, then pass the selected file to `importFile(...)`. The service copies the original package into Bedva's active add-ons directory without unpacking or modifying it, and refuses unsupported extensions or overwriting an existing file.

The visible Minecraft main-menu button and native file-picker screen are not yet wired: those require the still-planned Minecraft-version client adapter. This commit provides the safe import operation for that UI to call; it does not claim that the button is already visible in-game.

The platform-neutral `MainMenuAddonImportButton` action now defines the stable button ID (`bedva:add_addons`), visible label (`Add Add-ons`), accepted file extensions, and a result object for imported, cancelled, or failed selections. A version-specific client adapter can use this contract to render the button and show the result message. The button is not yet rendered by Minecraft itself because that client adapter is not implemented.

The main-menu import workflow now also has a platform-neutral `MainMenuAddonImportController`. A client adapter supplies a native file-picker implementation and result listener; pressing the button opens the picker with only the supported `.mcpack` and `.mcaddon` extensions, then routes selection, cancellation, or import failure back to the UI. The controller is an adapter boundary, not a Minecraft screen implementation.

The desktop module also includes `SwingAddonFilePicker`, a Swing file chooser that disables the all-files option, permits only the supported `.mcpack` and `.mcaddon` suffixes, and returns the selected path or cancellation to the import controller. It is a reusable desktop picker implementation; the Minecraft main-menu button still requires a version-specific client adapter to instantiate and connect these pieces.

## Bedrock JavaScript Script API foundation

`BedrockScriptModuleInterpreter` inspects behavior-pack manifests for `script` modules. It validates each declared entry path, reads bounded JavaScript entry-point source, records discovered `.js`/`.mjs` files, and captures `module_name` dependencies such as `@minecraft/server`. `BedrockAddonProcessor` exposes the result through `PackResult.getScripts()`.

`BedrockJavaScriptRuntime` now embeds GraalJS Community Edition through the Polyglot API. It can execute an individual JavaScript source string in a fresh context and return the final expression value or a diagnostic. Each context denies Java host access and class lookup, filesystem/network IO, thread creation, native access, environment access, and polyglot access. Source size and statement-count limits are applied before/during execution.

This is the first JavaScript execution engine stage, not full Bedrock script support. The runtime does not yet resolve ES module imports, implement `@minecraft/server` or other Bedrock modules, expose a game bridge, schedule callbacks on the Minecraft game thread, or connect script calls to world/entity/player operations. Scripts that import Bedrock modules therefore cannot run successfully yet. The statement limit helps stop runaway loops, but it is not a complete memory or wall-clock sandbox; production execution still needs broader resource controls and runtime testing. Every script gets a fresh context in this foundation, so persistent globals and event lifecycles are not implemented.

`BedrockScriptApi` lists known Bedrock API modules and their current compatibility status. All modules remain **PLANNED**: the catalogue is a roadmap, not a claim that those APIs are implemented.

## Connected add-on processing pipeline

`BedrockAddonProcessor` connects the package and interpreter foundations into one structural processing entry point. Call `process(Path)` with an unpacked pack directory, a standalone `.mcpack`, or a `.mcaddon` containing embedded `.mcpack` files. `BedrockAddonManager` implements the public `AddonManager` discovery API for `.mcpack` and `.mcaddon` files in the add-ons folder. `importAndProcess(...)` connects `AddonImportService` directly to processing, while `processDirectory(...)` scans and processes all recognized packages in that folder.

The processor reads each pack manifest and routes modules by type: `data`, `script`, and legacy `client_data` modules are sent to `BedrockBehaviorPackInterpreter`; `resources` modules are sent to `BedrockResourceDefinitionInterpreter`. For a `.mcaddon`, `BedrockAddonArchive` indexes the embedded packs and `BedrockPackMount.openEmbedded(...)` mounts each nested archive in place, without extracting it. The processor also reports pack UUID dependencies and whether each required pack is present in the same import.

Example:

```java
BedrockAddonProcessor processor = new BedrockAddonProcessor();
BedrockAddonProcessor.AddonResult result = processor.process(addonPath);

for (BedrockAddonProcessor.PackResult pack : result.getPacks()) {
    System.out.println(pack.getName() + " " + pack.getVersion());
    if (pack.hasBehaviorContent()) {
        System.out.println("Behavior definitions: "
                + pack.getBehavior().getDefinitionCount());
    }
    if (pack.hasResourceContent()) {
        System.out.println("Resource definitions: "
                + pack.getResources().getDefinitionCount());
    }
    for (String diagnostic : pack.getDiagnostics()) {
        System.out.println(diagnostic);
    }
}
for (BedrockAddonProcessor.DependencyStatus dependency : result.getDependencies()) {
    System.out.println(dependency.getMessage());
}
```

This joins importable package formats to the existing JSON interpreters; it is not yet a live game runtime. Bedrock Script API code is not executed by the package processor, dependency resolution does not download missing packs, and parsed definitions are not yet applied to Minecraft entities, blocks, items, models, textures, or sounds. The current `.mcaddon` archive index supports embedded `.mcpack` entries; other composite entries such as `.mcworld` are not processed by this pipeline.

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

These are foundations, not a completed runtime integration. The loader still needs to wire native pack mounts into the Bedva launch process, interpret Bedrock resource and behavior definitions, execute supported Bedrock scripts, and connect those systems to each supported Minecraft Java version.

### Android document-tree storage bridge

The core now defines `GameDirectoryStorage`, a relative-path storage contract that an Android front end can implement with the Storage Access Framework. `GameDirectoryStorageInstaller` writes the separate Bedva version profile and loader library through that contract, using staged files, non-replacing moves, cleanup on failure, and a 256 MiB loader-stream limit. `GameDirectoryStorageInstaller` is the storage-based installation path alongside the existing filesystem-`Path` installer.

This removes the core installer's direct dependency on Java NIO paths for the SAF-based route, but it is not yet an Android SAF implementation: the Android app must still obtain the user's document-tree permission and implement the interface using document-provider operations. Provider behavior (especially rename/move semantics), MJLauncher profile refresh/discovery, and actual in-game launch still need device testing. The vanilla version, its libraries/assets, and a built loader JAR are still prerequisites; the full one-tap vanilla download pipeline is not complete.


## Initial Forge integration

The first loader integration is **Minecraft Forge 1.21.1**, using Java 21 to match the current Bedva Core toolchain. The new `bedva-forge` module contains the ForgeGradle build configuration, `META-INF/mods.toml` metadata, and the `@Mod("bedva")` entry point. It depends on `bedva-core` and `bedva-api`; those modules must remain free of Forge imports.

Forge 1.21.1 is the first development target, not a promise that one Forge build supports every Minecraft release or snapshot. Older releases and snapshots require their own compatible Forge versions and integration work. The immediate goal is to prove the Forge 1.21.1 mod loads, then connect the Bedva Core pipeline to the game.
