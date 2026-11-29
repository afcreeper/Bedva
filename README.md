# CBLoader

CBLoader is a Minecraft: Bedrock Edition project intended to provide capabilities beyond ordinary vanilla add-ons.

## Main goals

- **Mid-game texture pack loading:** Activate supported texture packs while already playing, without leaving and re-entering the world.
- **Custom add-on ecosystem:** Use CBLoader's own `.cpack` and `.caddon` package formats.
- **Extended UI:** Give add-on developers an API for custom screens and, where platform integration allows, adding buttons to the Minecraft main menu.
- **Platform support:** Build separate integration layers for Android and Windows.

## Architecture

CBLoader is organized around a package manager, runtime, capability bridge, and platform-specific adapters. The bridge translates CBLoader API calls into operations supported by the target platform.

See:
- [Architecture](docs/ARCHITECTURE.md)
- [Package format draft](docs/PACKAGE_FORMAT.md)
- [Android adapter](android-adapter/README.md)
- [Bridge core](bridge/README.md)

## Status

🚧 Under development — being rebuilt from scratch.

The platform-neutral bridge core and first native Android integration are now present. Android can detect the installed Bedrock app and hand a user-selected `.mcpack` file to Minecraft for import. This is a file-import handoff, **not** live game modification.

OreUI customization, main-menu extension, mid-game pack switching, and the Windows adapter are not implemented yet.
