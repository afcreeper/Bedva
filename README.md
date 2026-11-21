# CBLoader

CBLoader is a Minecraft: Bedrock Edition project intended to provide capabilities beyond ordinary vanilla add-ons.

## Main goals

- **Mid-game texture pack loading:** Activate supported texture packs while already playing, without leaving and re-entering the world.
- **Custom add-on ecosystem:** Use CBLoader's own `.cpack` and `.caddon` package formats.
- **Extended UI:** Give add-on developers an API for custom screens and, where platform integration allows, adding buttons to the Minecraft main menu.
- **Platform support:** Plan separate integration layers for Android and Windows.

## Architecture

CBLoader is planned as a package manager, runtime, capability bridge, and platform-specific adapters. The bridge will translate CBLoader API calls into operations supported by the target Minecraft version and platform.

See:
- [Architecture](docs/ARCHITECTURE.md)
- [Package format draft](docs/PACKAGE_FORMAT.md)

## Status

🚧 Under development — being rebuilt from scratch.

The architecture and package formats are currently drafts. No live Minecraft bridge, APK/EXE integration, mid-game pack switching, or main-menu extension is implemented yet.
