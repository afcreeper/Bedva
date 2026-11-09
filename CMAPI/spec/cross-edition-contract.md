# CM API: Cross-Edition Contract

**Status:** Draft proposal  
**API area:** Core / Cross-edition compatibility  
**Format version:** 1

## Goal

A mod author targets the shared CM contract once. CJLoader (Java Edition) and CBLoader (Bedrock Edition) implement that contract with edition-specific adapters.

The contract standardizes mod intent, identifiers, lifecycle, capability checks, events, and error reporting. It does **not** make Java and Bedrock engines identical, nor does it guarantee that every feature can run on both editions.

## Architecture

```text
                  One .cm package
                        |
                 CM manifest + API
                        |
              Shared CM mod contract
                   /          \
             CJLoader        CBLoader
             Java adapter    Bedrock adapter
                   \          /
                Minecraft edition
```

- **CM API:** edition-neutral contract and package definitions.
- **CJLoader:** maps supported contract operations to Java Edition facilities and its supported modding integration.
- **CBLoader:** maps supported contract operations to Bedrock Edition facilities and documented add-on/runtime integrations.
- **Mod:** declares the CM API version and required/optional capabilities it uses.

Loaders must not claim a capability is supported merely because a similarly named feature exists in the other edition.

## Package manifest

A version-1 package uses a manifest shaped like this:

```json
{
  "format_version": 1,
  "id": "example:sample_mod",
  "version": "1.0.0",
  "name": "Sample Mod",
  "cm_api": {
    "min_version": "1.0",
    "max_version": "1.x"
  },
  "entrypoints": {
    "shared": "scripts/main.js"
  },
  "capabilities": {
    "required": ["blocks.custom"],
    "optional": ["world.dimensions.create"]
  }
}
```

This is a proposed schema. The shared entrypoint is illustrative; the final executable language/runtime and sandbox rules must be specified separately. A loader must reject malformed manifests and unsupported required API versions before activation.

## Names and identifiers

- Use stable namespaced IDs: `namespace:name`.
- A mod must own its namespace or declare the namespace it is authorized to use.
- IDs are case-sensitive and must not collide with vanilla content or another installed mod.
- Display names are for users; they are not identifiers.
- Renaming a display name must not break references to an ID.

## Capability negotiation

Every nontrivial feature is represented by a named capability, for example:

- `blocks.custom`
- `items.custom`
- `entities.custom`
- `world.dimensions.create`
- `world.dimensions.edit`
- `world.biomes.custom`
- `events.world`

Before enabling a mod, each loader produces a compatibility report containing:

- requested capability;
- status: `supported`, `partial`, or `unsupported`;
- loader and game versions checked;
- any limits or missing sub-features;
- whether the capability was required or optional;
- actionable diagnostics.

A missing required capability blocks activation. A missing optional capability produces a warning and the mod may continue only if its code can safely operate without it. Partial support must list the exact supported subset. No silent fallback, data loss, or fake success is allowed.

Example report: [compatibility-report.json](../examples/compatibility-report.json).

## Shared lifecycle

The conceptual lifecycle is:

1. **Discover** package and read manifest without executing mod code.
2. **Validate** package structure, IDs, API version, dependencies, and declared capabilities.
3. **Plan** edition-specific mappings and detect conflicts.
4. **Approve** required permissions and any world-changing migration.
5. **Load** definitions and initialize the mod in its isolated runtime.
6. **Run** supported callbacks and API requests.
7. **Unload** the mod when the loader can safely do so; otherwise require a world/session restart and explain why.

Loaders must not execute a package during discovery or validation.

## Edition adapters

An adapter translates contract operations, not arbitrary source code. Each adapter must:

- validate arguments before calling the game integration;
- enforce the same identifier and permission rules;
- report the actual target-edition result;
- document edition-specific limits;
- avoid destructive changes unless the user approves them;
- return a clear unsupported result when no safe mapping exists.

The Java and Bedrock adapters may use different internal implementations. They must preserve shared observable behavior where a capability is marked fully supported.

## API result and error model

Every operation returns a structured result conceptually equivalent to:

```json
{
  "ok": false,
  "code": "CM_UNSUPPORTED_CAPABILITY",
  "message": "The requested operation is not supported by this loader.",
  "details": {
    "capability": "world.dimensions.edit"
  }
}
```

Stable error codes should include:

- `CM_INVALID_ARGUMENT`
- `CM_INVALID_ID`
- `CM_PERMISSION_DENIED`
- `CM_UNSUPPORTED_CAPABILITY`
- `CM_VERSION_MISMATCH`
- `CM_CONFLICT`
- `CM_WORLD_MIGRATION_REQUIRED`
- `CM_RUNTIME_FAILURE`

Human-readable messages may change; programs should branch on stable codes.

## Security and permissions

- Treat every mod package and its assets as untrusted input.
- Validate archive paths and reject path traversal, malformed files, and oversized resources.
- Run mod logic with least privilege in a documented sandbox.
- Declare permissions before use; ask the player before granting sensitive access.
- Do not expose arbitrary filesystem, network, process, or app access by default.
- Never bypass platform security, Minecraft account protections, or device permission controls.
- Keep logs attributable to the mod ID and avoid recording secrets.

## Versioning and compatibility

- CM API uses semantic versioning for its public contract.
- A breaking contract change requires a new major version.
- Loaders advertise the API versions they implement.
- Mods declare the compatible API range.
- Unknown optional manifest fields may be ignored only when the format version explicitly permits it; unknown required fields must cause a clear validation error.
- A loader must report its own version, target game edition/version, and implemented CM API version in diagnostics.



## Broad in-game engine access

CM is intended to support deep, general-purpose Minecraft modding—not only a fixed collection of simple add-on features. The capability registry should grow to cover the full set of game systems that a target edition exposes through a supported integration. The following catalog is an initial taxonomy, not a claim that every item is already implemented or available on every edition.

- **World and simulation:** dimensions, dimension properties, generators, terrain, biomes, structures, time, weather, world rules, block updates, and world lifecycle.
- **Blocks and fluids:** custom blocks, states, components, interactions, placement, breaking, ticking, collision, lighting, fluid behavior, and block-entity data.
- **Items and inventories:** custom items, components, durability, equipment, containers, recipes, loot, trading, and inventory interactions.
- **Entities and actors:** custom entities, components, attributes, AI goals/behaviors, navigation, damage, effects, spawning, persistence, and player-related hooks exposed by the edition.
- **Rendering and resources:** textures, atlases, models, geometry, animations, materials, shaders/render pipelines where exposed, particles, UI assets, resource-pack priority, and live resource refresh where supported.
- **Audio:** sound events, audio assets, playback controls, ambience, and music hooks exposed by the edition.
- **Gameplay systems:** combat, movement, physics hooks, interactions, commands, achievements/advancements, scoring, and game-rule integration.
- **User interface:** HUD extensions, menus, screens, input mappings, accessibility settings, and controller support where exposed.
- **Networking and multiplayer:** synchronized state, custom messages, authority checks, replication, and multiplayer compatibility declarations.
- **Developer/runtime services:** event subscriptions, scheduling, persistent mod data, inter-mod APIs, diagnostics, profiling hooks, and safe mod lifecycle management.

### Capability granularity

Capabilities must be granular enough to describe real support. For example, resources.live_reload must not imply that every resource type can be replaced live; reports should identify the supported resource categories and any operations that still require a world reload or restart. Likewise, entities.ai.custom must not imply access to every internal AI implementation detail.

Loaders should expose supported public and documented integration points first. Where deeper engine hooks are available through a legitimate, maintainable integration, they may be exposed as additional capabilities with explicit version constraints. A loader must never label an internal or unstable hook as portable without documenting its edition and version limits.

### No artificial feature ceiling

The capability registry is extensible. A feature must not be rejected merely because it is absent from the initial catalog: a future CM API version can define a new capability and its contract. Mods may combine capabilities to build complex systems. The loader must still validate each operation against the target game version, edition adapter, runtime, permissions, and multiplayer context.

### Honest limits and safe failure

"Full modding freedom" is the project goal, not a promise that Minecraft exposes every internal system or that Java and Bedrock can implement every operation identically. If a requested engine operation is unavailable, unstable, restricted by the platform, or unsafe for the current world/session, the adapter must return a precise unsupported/partial result with the reason. It must not silently ignore the request, corrupt world data, or claim success. Destructive world edits and live changes that can invalidate existing data require explicit player approval and a recovery strategy.



## Internet and network access

CM may expose controlled internet connectivity to mods through explicit capabilities. This is in-game mod functionality; it does not grant access to arbitrary device files, other apps, or operating-system services.

Initial capability identifiers:

- `network.http`: make outbound HTTP/HTTPS requests to permitted hosts.
- `network.websocket`: establish WebSocket connections to permitted hosts.
- `network.download`: download mod-owned data/assets subject to size, type, and storage limits.
- `network.online_services`: use approved service integrations such as leaderboards, live events, and mod backend services.

### Permission declaration

Mods must declare the network capabilities they need in their manifest. A loader must show the player the purpose and requested access before granting it. The player can deny or revoke permission. A denied optional capability must produce a clear result so the mod can continue safely where possible; a denied required capability prevents activation.

Where practical, permissions should support host allowlists. Wildcard or unrestricted host access must be clearly identified to the player and should not be the default.

### Runtime requirements

- Use HTTPS by default; plain HTTP requires an explicit capability/policy exception and a clear warning.
- Apply request timeouts, response-size limits, download quotas, and concurrency limits.
- Validate URLs and redirect destinations; do not allow requests to local device services or private-network targets by default.
- Do not expose authentication tokens, cookies, or account credentials to mods automatically.
- Store mod-owned credentials in a protected, scoped secret facility if the platform provides one; never write secrets into ordinary mod data or logs.
- Provide cancellation, structured network errors, and diagnostics that identify the requesting mod.
- Treat all remote responses as untrusted input and validate them before use.
- Do not allow a mod to silently execute downloaded code. Downloaded executable content requires separate validation, explicit user approval, and loader policy support.
- Respect platform, marketplace, multiplayer-host, and operating-system network restrictions.

### Edition and platform compatibility

CJLoader and CBLoader must implement these capabilities using supported networking facilities available to their target edition and platform. The compatibility report must state whether each capability is supported, partial, or unavailable, including host restrictions, certificate/TLS limitations, and platform-specific constraints. Console and hosted environments may impose restrictions that prevent some network operations.

Internet access is not guaranteed to work identically on every platform. A mod must handle offline mode, denied permission, unavailable hosts, timeouts, and service errors without crashing or corrupting the world.


## Terrain generation access

The detailed contract is in [Terrain Generation API](terrain-generation.md). CM terrain generation is intended to let mods define custom generators and participate in supported generation stages, including noise and terrain shaping, surface rules, biome placement, carving, structures, placed features, and chunk-generation callbacks.

The capability registry separates these operations so a loader can report precise support instead of treating all world generation as one feature. Mods should request only the sub-capabilities they need. Generation must be deterministic for a given world seed and generator configuration, use bounded callbacks, and respect dimension/world-format limits.

Generator changes normally affect new worlds or newly generated chunks. Existing terrain must not be silently regenerated; rewriting it requires an explicit, recoverable, player-approved migration. In multiplayer, the world host/server remains authoritative for terrain generation.

Java and Bedrock expose different world-generation extension points. Each adapter must map only the stages it can genuinely support and report unsupported or partial stages with version-specific diagnostics. This is a design target, not a claim that either loader currently implements these hooks.

## Current limits

This document defines a design contract, not a functioning cross-edition runtime. No shared code execution, automatic Java-to-Bedrock bytecode translation, or complete feature parity exists yet. The next implementation work is manifest parsing and validation, capability reports, and adapter interfaces before in-game features are connected.
