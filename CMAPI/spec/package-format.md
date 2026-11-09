# CM Package Format

**Status:** Draft proposal  
**Format version:** 1  
**File extension:** `.cm`

## Purpose

A `.cm` file is a portable mod package understood by both CJLoader and CBLoader. It is a ZIP-based container with a required root `manifest.json`. A shared package does not imply identical executable code or identical feature support on Java and Bedrock.

## Initial layout

```text
example-mod.cm
├── manifest.json
├── assets/
├── data/
├── scripts/
├── java/
├── native/
└── docs/
```

Only files referenced by the manifest are loaded. The folders are conventions, not automatic execution locations.

## Required manifest fields

- `format_version`: package format integer; initially `1`.
- `id`: stable namespaced identifier, such as `example:sample_mod`.
- `name`: display name.
- `version`: semantic version.
- `cm_api.min_version` and `cm_api.max_version`: supported CM API range.
- `capabilities.required` and `capabilities.optional`: capability IDs used by the mod.

Optional fields include `description`, `authors`, `license`, `dependencies`, `entrypoints`, `assets`, and `platforms`.

## Validation rules

1. Reject malformed ZIP archives, duplicate paths, absolute paths, path traversal, symlinks, and unsupported compression methods.
2. Enforce configurable limits for total uncompressed size, individual file size, file count, and compression ratio.
3. Require exactly one root `manifest.json`; reject duplicate JSON keys.
4. Validate identifiers, semantic versions, paths, API ranges, dependencies, and capability names before loading.
5. Treat every package file as untrusted data. Never execute code during import, scanning, or validation.
6. Do not load unreferenced executable files.
7. Verify declared hashes/signatures when package signing is introduced; unsigned packages must be clearly identified.
8. Install atomically into a staging directory and roll back if validation or installation fails.

## Runtime and edition payloads

The package may contain shared data and multiple edition-specific entrypoints. The manifest must identify each entrypoint and target. CJLoader and CBLoader choose only an entrypoint they explicitly support. A loader must not try to execute Java bytecode as Bedrock code or assume that scripts have identical engine bindings.

Native payloads are optional, platform-specific, and disabled unless the loader has a documented, compatible native integration. A `.cm` package cannot bypass operating-system, Minecraft, marketplace, or platform security controls.

## Lifecycle

`discover -> inspect -> validate -> resolve dependencies -> capability check -> request permissions -> stage -> activate`

Activation failure must leave the previous installed state intact. Uninstalling a mod must not silently delete player-created world data; data migration and removal require explicit policies.

## Versioning

A future incompatible container change requires a new `format_version`. Loaders must reject unknown required format versions with an actionable error. This document is a draft and does not yet describe a production-ready package parser.
