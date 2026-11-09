# Terrain Generation API

**Status:** Draft proposal  
**API area:** World generation  
**Capability family:** `world.generation.*`

## Goal

Allow CM mods to define, extend, inspect, and customize Minecraft terrain generation through one edition-neutral contract. CJLoader and CBLoader translate the shared operations to the supported world-generation systems of their target edition.

This is intended to cover more than placing blocks after a chunk appears. Where the target edition exposes the relevant hooks, mods can participate in the generation pipeline itself.

## Capability identifiers

The capability registry defines these granular permissions of the API:

- `world.generation.custom`: register or select a custom terrain generator.
- `world.generation.noise`: define or modify supported noise settings and density functions.
- `world.generation.surface_rules`: define surface and underground material rules.
- `world.generation.biome_placement`: control supported biome source and biome placement rules.
- `world.generation.structures`: register or configure generated structures and their placement rules.
- `world.generation.features`: register or configure placed features, including vegetation, ores, and other generation-time features.
- `world.generation.chunk_events`: receive supported generation-stage callbacks for a chunk.
- `world.generation.chunk_data.read`: inspect supported chunk-generation context and metadata.
- `world.generation.chunk_data.modify`: make bounded, validated changes during an allowed generation stage.

The existing broad `world.generation.custom` capability remains as a compatibility umbrella for early drafts. New manifests should request the narrow capabilities they actually use.

## Generation pipeline

The shared API should describe stages by intent rather than copying one edition's internal names:

1. **World configuration:** resolve the world seed, dimension, generator selection, and generation settings.
2. **Biome selection:** determine the biome context for positions or regions.
3. **Terrain shaping:** calculate terrain density, height, caves, ridges, and other supported shape data.
4. **Surface construction:** apply surface, subsurface, and material replacement rules.
5. **Carving:** apply supported cave and terrain-carving operations.
6. **Structures:** place configured structures using deterministic placement rules.
7. **Placed features:** generate configured features such as vegetation, ores, and decorations.
8. **Finalization:** run supported post-generation callbacks and validate the resulting chunk.

Adapters may combine, reorder, or omit internal stages when the target engine does not expose a matching stage. They must report the mapping and its limitations; they must not claim full support based only on a loosely similar callback.

## Shared API concepts

A generator definition should be data-driven where possible and use stable namespaced identifiers. Its conceptual fields include:

- generator ID and schema version;
- target dimension IDs;
- seed inputs and deterministic random context;
- biome source or biome placement definition;
- terrain/noise settings and supported density functions;
- surface rules;
- carving configuration;
- structure sets and placement settings;
- placed features and generation ordering;
- explicit capability requirements and edition-specific constraints.

The final serialized schema will be versioned separately. Unknown required fields must fail validation clearly; optional extensions may be ignored only when the schema version permits it.

## Determinism and performance

- Generation results should be deterministic for the same world seed, dimension, generator version, and position, unless a feature explicitly declares otherwise.
- Randomness must come from a generation-scoped random source supplied by the loader, not an uncontrolled global random source.
- Generation callbacks must have documented execution limits. Expensive work should be bounded and must not block the game indefinitely.
- Adapters should expose batching or region-based operations where supported to avoid excessive per-block cross-runtime calls.
- A mod must not assume generation callbacks run on the main thread unless the adapter explicitly guarantees it.
- Errors must identify the mod, dimension, chunk/region context where available, and failed stage.


### Performance architecture

The preferred execution path is a compiled, immutable generation plan rather than interpreting the complete mod definition for every block or position.

1. **Validate once:** parse and validate generator definitions when a world is created or its generator configuration changes, not during every chunk callback.
2. **Compile once:** resolve identifiers, references, stage dependencies, noise graphs, and feature ordering into an immutable plan. Cache the plan by generator content hash, schema version, target edition/game version, and relevant dimension settings.
3. **Batch work:** expose chunk-, section-, column-, or region-level operations where the target adapter supports them. Avoid a runtime boundary crossing for each individual block when a bulk operation can express the same work.
4. **Reuse safe results:** allow bounded caches for pure noise/density samples and reusable immutable lookup data. Cache keys must include every input that affects the result, including world seed, dimension, generator version, and coordinates or region. Never share mutable chunk buffers between concurrent jobs.
5. **Schedule by dependencies:** represent generation stages as a dependency graph. Independent work may run concurrently only when the adapter and mod callback declare it thread-safe. Preserve required ordering and deterministic output.
6. **Commit in batches:** collect validated writes in a generation-local buffer and apply them at the stage boundary where supported. Reject out-of-stage writes and conflicting writes according to a documented deterministic rule.

### Resource budgets and profiling

Each adapter should publish configurable limits for callback time, memory, cache size, recursion/dependency depth, generated operations, and queued work. Budgets should be measured per mod and generation task where practical. A mod that exceeds a budget receives a structured error; the loader cancels or isolates the offending task without leaving a partially committed chunk. It must not silently skip arbitrary generation steps and report success.

Adapters should provide optional diagnostics for stage duration, cache hit rate, callback count, generated-operation count, and budget failures. Profiling must be disableable or sampled so diagnostics do not become a major source of generation overhead. Performance limits are adapter- and version-specific and must appear in compatibility reports.

### Safe parallelism

- Generation callbacks receive immutable context snapshots and task-scoped random sources.
- Mutable chunk state is owned by one generation task or protected by an explicit adapter-managed write phase.
- Cross-chunk dependencies must be declared; the scheduler must not assume neighboring chunks are ready.
- A callback that is not explicitly marked thread-safe runs through the adapter's serialized execution path.
- Cancellation, world shutdown, and generation failure must release task resources and discard uncommitted writes.
- Parallel and serial execution must produce equivalent results for deterministic generators.


## Existing worlds and generated chunks

Changing a generator normally affects newly generated chunks; it does not automatically rebuild terrain that already exists.

- Generator changes must declare whether they apply to new chunks, newly created worlds, or require a separate migration.
- Existing chunks must not be silently erased, regenerated, or rewritten.
- Any operation that can replace existing terrain requires an explicit player-approved migration plan and a recoverable backup where feasible.
- A loader must explain when a world must be closed and reopened for generator changes to take effect.
- Dimension-specific generator settings must be validated against the target dimension's height, coordinate, and storage constraints.

## Compatibility and diagnostics

For each capability and sub-feature, adapters report `supported`, `partial`, or `unsupported`, along with:

- edition, game version, loader version, and CM API version;
- supported generation stages and generator components;
- numeric, performance, and world-format limits;
- whether the feature is available only for new worlds or new chunks;
- required permissions and any multiplayer-host restrictions.

If a required terrain-generation capability is unavailable, activation is blocked. If an optional capability is unavailable, the mod receives a structured result and must be able to continue safely without it.

## Multiplayer

World generation is authoritative on the world host/server. Clients must not independently generate or overwrite authoritative terrain. A loader must validate that the host supports the mod's required generator capabilities and compatible generator version before allowing affected worlds to be joined or modified.

## Security and stability

- Treat generator definitions and all referenced data as untrusted package input.
- Validate ranges, identifiers, references, recursion depth, and resource sizes before registration.
- Prevent unbounded recursion and pathological noise/density definitions.
- Apply time and memory budgets to generation callbacks where the runtime permits.
- Isolate mod faults and report the responsible package.
- Do not expose arbitrary native engine memory or unrestricted internal pointers as a terrain API.

## Implementation status

This document defines the intended API contract. It does not mean terrain generation hooks are implemented in CJLoader or CBLoader. Each loader must add and test its own adapter for each supported Minecraft version and report actual support through capability negotiation.
