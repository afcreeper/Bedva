# NXCraft Runtime Notes

The earlier Bedrock runtime-provider proposal has been superseded.

CBLoader now launches the in-repository NXCraft Godot scene directly:

- Game scene: `Launcher/nxcraft/scenes/nxcraft_world.tscn`
- Runtime controller: `Launcher/scripts/runtime_manager.gd`
- Profile data: `user://games/CB/NXCraft/profiles/<profile-id>/`

NXCraft is a new voxel game project. It is not the official Minecraft Bedrock engine, and this integration does not launch or modify the Minecraft app.

The current game is an early prototype. Block interaction, world persistence, mobile touch controls, CM runtime loading, and many other game systems remain to be implemented. See [Launcher/nxcraft/README.md](../Launcher/nxcraft/README.md).
