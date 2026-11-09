# CBLoader

A modular Android companion project for Minecraft Bedrock customization.

> **Status:** Early planning / prototype stage. APIs, platform support, and compatibility are not implemented yet.

## Project goals

CBLoader is planned as three connected parts:

- **Launcher** — a Godot 4.7 Android interface for browsing installed content, settings, and logs.
- **CBAPI** — documented interfaces and tools for compatible mod developers.
- **CBManager** — importing, listing, enabling, disabling, and managing supported packages.

A separate native component (**CBNative**) may be explored for legitimate, documented integration points where the platform and Minecraft's terms and technical interfaces permit it.

## Planned architecture

| Component | Planned technology | Responsibility |
|---|---|---|
| Launcher | Godot 4.7 / GDScript | Android user interface |
| Android bridge | Kotlin / Java | Android app integration |
| CBNative | C++ / Android NDK | Native components using supported interfaces |
| CBAPI | Documentation + headers | Stable developer-facing interfaces |
| CBManager | GDScript / Kotlin | Package and mod management |
| SDK | Tooling | Templates, validation, and developer utilities |

The exact technology choices may change as compatibility is tested.

## Initial milestones

- [ ] Establish repository structure and project documentation
- [ ] Create the Godot launcher shell
- [ ] Build a mod list and mod details screen using sample data
- [ ] Define and validate a package manifest format
- [ ] Add safe import, enable/disable, and logging workflows
- [ ] Document Android and Minecraft version compatibility
- [ ] Investigate supported native integration options before implementing native loading

## Package format (proposal)

The `.cbmod` extension is a proposal, not a finalized format. A package manifest should identify at least:

- Package ID
- Display name
- Author
- Version
- Minimum CBLoader version
- Declared capabilities and dependencies

Package contents must be validated before they are imported or enabled.

## Compatibility and safety

Minecraft Bedrock updates and Android restrictions can affect compatibility. CBLoader will prioritize transparent behavior, user consent, package validation, and documented interfaces. It will not promise compatibility with every Minecraft version or bypass platform security protections.

## Contributing

The project is at an early stage. Design proposals, bug reports, and implementation contributions can be organized through GitHub Issues and Pull Requests.

## License

No license has been selected yet. Until one is added, all rights are reserved by the copyright holder.
