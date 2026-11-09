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

## Current limits

This document defines a design contract, not a functioning cross-edition runtime. No shared code execution, automatic Java-to-Bedrock bytecode translation, or complete feature parity exists yet. The next implementation work is manifest parsing and validation, capability reports, and adapter interfaces before in-game features are connected.
