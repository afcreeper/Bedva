# CM Runtime Foundation

**Status:** Draft architecture  
**Scope:** Manifest validation, capability negotiation, mod lifecycle, and edition adapters

## Components

- **Package reader:** safely inspects `.cm` archives without executing content.
- **Manifest validator:** validates format/API versions, IDs, paths, dependencies, entrypoints, and declared capabilities.
- **Capability registry:** canonical definitions of API capabilities, permissions, and version constraints.
- **Compatibility planner:** compares a mod's requirements with the target loader and game version.
- **Permission broker:** requests, records, scopes, and revokes player-approved permissions.
- **Runtime host:** executes only supported and approved entrypoints in a constrained environment.
- **Edition adapter:** implements shared CM operations using supported Java or Bedrock integration points.
- **Lifecycle manager:** controls discovery, validation, activation, callbacks, unloading, and recovery.
- **Diagnostics:** structured errors and compatibility reports attributed to a mod ID.

## Adapter contract

Each adapter reports:

- loader name and version;
- Minecraft edition and exact game version;
- CM API version;
- supported capability IDs and supported sub-features;
- known restrictions and required permissions.

Each operation returns a structured result with a stable code. Suggested result codes include `CM_OK`, `CM_INVALID_ARGUMENT`, `CM_PERMISSION_DENIED`, `CM_UNSUPPORTED_CAPABILITY`, `CM_VERSION_MISMATCH`, `CM_CONFLICT`, and `CM_RUNTIME_FAILURE`.

Adapters must validate inputs and world/session state before making changes. They must report partial support precisely and must not silently emulate a feature with behavior that changes its meaning.

## Execution model

The first runtime milestone should support manifest parsing, capability checks, permission decisions, and a minimal safe callback/event path. Do not begin with unrestricted native code execution. Shared mod logic should use a documented portable runtime; native extensions, if later supported, require separate platform-specific packages, explicit approval, ABI checks, and stronger isolation.

## Failure and recovery

- Failed validation never activates a package.
- Failed activation rolls back staged changes.
- Optional unavailable capabilities are reported to the mod as unavailable.
- Missing required capabilities block activation.
- A runtime fault is isolated to the responsible mod where possible.
- World-changing operations use transactions or backups where feasible and require explicit approval when destructive.
- Unloading is supported only when the target integration can safely detach all registered resources; otherwise the loader explains the restart requirement.

## Implementation milestones

1. Package format and manifest schema.
2. Capability registry and compatibility report generator.
3. Java and C++ adapter interface definitions.
4. Permission broker and structured diagnostics.
5. Minimal runtime host and test fixtures.
6. One end-to-end feature on Java, then one on Bedrock.
7. Expand capabilities incrementally with edition/version tests.

This architecture is a plan, not a claim that these runtime components already exist.
