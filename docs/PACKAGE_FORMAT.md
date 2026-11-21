# Package Format Draft

This document defines an initial direction for CBLoader's custom package formats. It is a draft and may change.

## Extensions

- `.cpack` — CBLoader resource/texture package.
- `.caddon` — CBLoader add-on package, potentially including scripts, UI contributions, assets, and declared runtime capabilities.

These are CBLoader formats and are distinct from Minecraft's `.mcpack` and `.mcaddon` formats.

## Container

Initial proposal: ZIP-compatible archive with a required `manifest.json` at the archive root.

## Example manifest

```json
{
  "format_version": 1,
  "id": "example:sample_addon",
  "name": "Sample Add-on",
  "version": "1.0.0",
  "type": "caddon",
  "min_cbloader_version": "0.1.0",
  "capabilities": [
    "ui.main_menu"
  ],
  "entry": "scripts/main.js"
}
```

## Proposed package layouts

### .cpack

```text
Example.cpack
  manifest.json
  textures/
  sounds/
  ui/
```

### .caddon

```text
Example.caddon
  manifest.json
  scripts/
    main.js
  ui/
  assets/
```

## Validation rules

- Reject archives with invalid paths or duplicate manifest entries.
- Reject unsupported format versions.
- Validate IDs, versions, entry paths, and declared capabilities.
- Treat package scripts and metadata as untrusted input.
- Do not grant a capability merely because a package requests it; the host must support it and the user must approve it where appropriate.

## Status

Draft specification only. The parser, installer, runtime, and bridge are not implemented.
