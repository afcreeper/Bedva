# NXCraft Features

NXCraft is the standalone voxel game project built with Godot. The app launches directly into the game world; CBLoader's former launcher interface is no longer the app's entry point.

## Implemented prototype

- Main application scene opens directly into the NXCraft world.
- Procedurally creates a small flat block landscape using a MultiMesh.
- Adds terrain collision, a generated sky, ambient lighting, and directional sunlight.
- Includes a first-person CharacterBody3D player controller.
- Supports WASD movement, Space to jump, and mouse look.
- Displays a minimal in-game HUD and crosshair.

## Current limitations

- This is an early prototype, not the official Minecraft engine or a feature-complete voxel game.
- The terrain is currently a small flat test area.
- There is no persistent world generation or save/load yet.
- Block breaking and placement, inventory, crafting, entities, biomes, and multiplayer are not implemented.
- Touch controls and a mobile HUD are not implemented; current controls are keyboard and mouse.
- The prototype has not yet been parsed or tested in Godot, built for Android, or tested on a device.

## Future work

- Add touch movement, jump, and look controls for Android.
- Implement block targeting, breaking, and placement.
- Add block types, chunk-based world data, and terrain generation.
- Add world creation and persistent save/load.
- Add inventory and crafting.
- Define the NXCraft mod API before connecting any mod package format.
