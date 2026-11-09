# CM API: In-Game Texture Customization

**Status:** Draft proposal  
**API area:** Assets / Texture customization  
**Format version:** 1

## Goal

Allow players to customize supported in-game textures through an in-game editor, including on console platforms where installing an external launcher or importing arbitrary files may not be available.

This feature is designed around **content supplied by the mod** and edited through an in-game interface. It does not assume that a console player can browse device storage, import arbitrary images, or modify Minecraft's protected files.

## Player experience

A mod may expose a texture-customization screen that can be navigated with touch, mouse, keyboard, or controller.

Depending on the target edition and platform, the screen may let players:

- choose from mod-provided texture variants;
- recolor approved regions using a mod-provided palette;
- toggle optional visual layers;
- combine supported decals, patterns, or material presets;
- preview the result before applying it;
- reset to the mod's default appearance.

The mod must declare which customization operations it supports. A loader must not display controls for operations that its target runtime cannot apply.

## Package layout

A package may declare customization definitions and their source assets:

```text
MyMod/
├── manifest.json
└── textures/
    ├── customization/
    │   └── example_armor.json
    └── variants/
        ├── armor_default.png
        ├── armor_forest.png
        └── armor_desert.png
```

Example definition:

```json
{
  "format_version": 1,
  "id": "example:armor_appearance",
  "target": "example:armor",
  "display_name": "Armor appearance",
  "options": {
    "variant": {
      "type": "choice",
      "default": "default",
      "values": [
        {
          "id": "default",
          "texture": "textures/variants/armor_default.png"
        },
        {
          "id": "forest",
          "texture": "textures/variants/armor_forest.png"
        },
        {
          "id": "desert",
          "texture": "textures/variants/armor_desert.png"
        }
      ]
    }
  },
  "capabilities": {
    "required": ["textures.customization.variants"]
  }
}
```

This is a proposed schema. Texture dimensions, formats, atlas rules, and target identifiers must be validated against the actual edition adapter.

## Customization modes

### 1. Pack-provided variants

The most portable mode. The mod ships multiple approved textures and the in-game screen lets the player select one.

### 2. Palette recoloring

A mod may mark regions or indexed colors that can be recolored from a fixed palette. This requires explicit adapter support; it must not be assumed to work on every target.

### 3. Layer and decal selection

A mod may provide optional layers or decals that can be enabled and combined using declared rules. The loader validates combinations and texture limits.

### 4. Freehand pixel editor

A freehand editor is an optional advanced capability. It is only available where the target game integration can safely generate, store, and apply a player-created texture. It is **not** a baseline console promise. If the platform or game does not expose a supported way to apply generated textures, the loader must report this mode as unsupported rather than pretending the edit was applied.

## Console compatibility

Console compatibility is based on supported in-game content and UI paths, not on installing CBLoader.

- The mod must ship all required base textures, palettes, and selectable variants.
- The player interacts through Minecraft's supported in-game UI and controller navigation where the platform permits the content to run.
- The system must not require access to console file browsers, external storage, sideloading, or protected game directories.
- A console target may support variant selection while not supporting freehand texture generation.
- Distribution and activation still depend on the console platform's and Minecraft's approved content-delivery rules. CM cannot bypass those rules or make an unsupported package installable.

## Persistence and multiplayer

- Save customization choices as small, versioned player or world data, according to the mod's declared scope.
- Store stable option IDs rather than absolute file paths.
- Validate saved choices when a mod updates; fall back to the declared default if an option no longer exists and report the change.
- Multiplayer behavior must be explicit: server-authoritative, player-local, or shared cosmetic state.
- A loader must not claim other players can see a customization unless the target edition and content-delivery path actually synchronize the required assets and choices.

## Validation and limits

Loaders must validate texture dimensions, file type, resource size, declared target, option IDs, and allowed combinations. They must enforce reasonable memory and storage budgets and reject malformed or oversized assets.

A texture edit must not overwrite vanilla files or another mod's source assets. Player edits are stored as separate customization data. Mods must declare whether choices are cosmetic-only or affect gameplay readability.

## Capability identifiers

- `textures.customization.variants`
- `textures.customization.palette`
- `textures.customization.layers`
- `textures.customization.freehand`
- `textures.customization.controller_ui`
- `textures.customization.multiplayer_sync`

Each loader reports each capability as `supported`, `partial`, or `unsupported` in its compatibility report.

## Current implementation status

This document is a design specification, not a working in-game editor. The first practical implementation should be pack-provided variant selection and saved option IDs. Palette editing, layer composition, and freehand editing should be added only after the Java and Bedrock adapters prove they can apply those changes on the relevant platform.
