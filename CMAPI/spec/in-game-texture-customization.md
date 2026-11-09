# CM API: In-Game Texture Customization

**Status:** Draft proposal  
**API area:** Assets / Texture customization  
**Format version:** 1

## Goal

Allow players to customize supported in-game textures through an in-game editor, including on console platforms where installing an external launcher or importing arbitrary files may not be available.

This feature is designed around **content supplied by the mod** and edited through an in-game interface. It does not assume that a console player can browse device storage, import arbitrary images, or modify Minecraft's protected files.

A key requirement is **live resource-pack switching**: players should be able to activate, deactivate, reorder, or switch between compatible texture packs while already playing in a world. They should not have to quit to the title screen and re-enter the world just to change textures. The target edition must apply changes through supported runtime resource-reload mechanisms.

## Player experience

A mod may expose a texture-customization screen that can be navigated with touch, mouse, keyboard, or controller.

Depending on the target edition and platform, the screen may let players:

- choose from mod-provided texture variants;
- recolor approved regions using a mod-provided palette;
- toggle optional visual layers;
- combine supported decals, patterns, or material presets;
- preview the result before applying it;
- reset to the mod's default appearance.

The dedicated Texture Editor Mod may also provide a **Resource Packs** screen while the player is in a world. From this screen, players can:

- view compatible installed or available packs;
- enable or disable a pack;
- change pack priority/order where the edition supports it;
- switch directly from one active pack to another;
- preview a selection and apply or cancel it;
- see whether a pack can be hot-reloaded on the current platform.

The mod must declare which customization operations it supports. A loader must not display controls for operations that its target runtime cannot apply.

## Live resource-pack switching

### Required behavior

For targets that advertise live reload support, applying a pack change must:

1. Validate the selected pack, dependencies, conflicts, and resource limits before changing the active resource set.
2. Build a new resource selection without first discarding the currently working one.
3. Apply the change using the edition's supported resource reload API while keeping the player in the current world.
4. Refresh affected texture/resource references and invalidate relevant caches as required by that runtime.
5. Confirm success to the UI only after the runtime reports that the new resources are active.
6. Preserve the previous working selection if validation or reload fails.

The UI should show a short applying state and then return to the game or pack screen. It must not falsely report success while the old textures are still active.

### No full world restart for supported changes

A compatible texture-only change should not require leaving the world, disconnecting from a server, or rebuilding the world. The implementation should prefer targeted or asynchronous resource reloads where the edition provides them.

Some editions may internally perform a resource reload that causes a brief pause, animation stall, or temporary visual placeholder. That is different from forcing the player to quit and reload the entire world. The UI should explain any unavoidable pause before applying.

### Changes that cannot be hot-reloaded

Not every resource or pack change is safe to apply live. A target adapter must identify resources that require a world transition, client restart, or are not dynamically reloadable.

- If only some resources can be reloaded, report partial support and apply only the supported set when the user approves.
- If a requested change requires leaving the world, tell the player before applying and let them cancel. Do not silently kick them to the title screen.
- If the runtime does not expose a supported live reload path, report the capability as unsupported; do not simulate success.
- Never unload the active pack first if doing so could leave the game without valid resources.

### Pack priority and conflicts

Pack ordering must follow the target edition's actual precedence rules. The editor should show which pack wins when multiple packs replace the same resource, where that information is available. Conflicts must be reported before applying; the system must not invent a cross-edition priority rule that differs from Minecraft's runtime.

### Capability identifiers

- textures.packs.live_switch — enable/disable or switch compatible texture packs without leaving the current world.
- textures.packs.live_reorder — change pack priority live.
- textures.packs.reload_async — perform resource reload without blocking the main UI thread, where supported.
- textures.packs.rollback — restore the previous working pack selection if applying changes fails.

Each loader reports each capability as supported, partial, or unsupported in its compatibility report. CJLoader and CBLoader may report different support levels.

## Package layout

A package may declare customization definitions and their source assets:

~~~text
MyMod/
├── manifest.json
└── textures/
    ├── customization/
    │   └── example_armor.json
    └── variants/
        ├── armor_default.png
        ├── armor_forest.png
        └── armor_desert.png
~~~

Example definition:

~~~json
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
~~~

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
- A console target may support variant selection while not supporting freehand texture generation or live pack switching.
- Distribution and activation still depend on the console platform's and Minecraft's approved content-delivery rules. CM cannot bypass those rules or make an unsupported package installable.

## Persistence and multiplayer

- Save customization choices as small, versioned player or world data, according to the mod's declared scope.
- Store stable option IDs and pack identifiers rather than absolute file paths.
- Validate saved choices when a mod updates; fall back to the declared default if an option no longer exists and report the change.
- Multiplayer behavior must be explicit: server-authoritative, player-local, or shared cosmetic state.
- Applying a client-side texture pack must not silently change server gameplay state.
- A loader must not claim other players can see a customization unless the target edition and content-delivery path actually synchronize the required assets and choices.

## Validation and limits

Loaders must validate texture dimensions, file type, resource size, declared target, option IDs, allowed combinations, pack dependencies, and pack conflicts. They must enforce reasonable memory and storage budgets and reject malformed or oversized assets.

A texture edit must not overwrite vanilla files or another mod's source assets. Player edits are stored as separate customization data. Mods must declare whether choices are cosmetic-only or affect gameplay readability.

## Capability identifiers

Texture customization capabilities:

- textures.customization.variants
- textures.customization.palette
- textures.customization.layers
- textures.customization.freehand
- textures.customization.controller_ui
- textures.customization.multiplayer_sync

Pack switching capabilities are listed in the Live resource-pack switching section above.

Each loader reports each capability as supported, partial, or unsupported in its compatibility report.

## Current implementation status

This document is a design specification, not a working in-game editor or live pack switcher. The first practical implementation should be pack-provided variant selection, in-world pack activation/deactivation, and saved pack/option IDs on a target runtime that exposes a supported reload mechanism. Palette editing, layer composition, freehand editing, and live priority changes should be added only after the Java and Bedrock adapters prove they can apply those changes on the relevant platform.
