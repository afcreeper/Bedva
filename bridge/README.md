# CBLoader Minecraft Bridge

The bridge is the boundary between CBLoader's runtime and platform-specific Minecraft: Bedrock integration.

## Current implementation

- `src/contracts.ts` defines adapter, capability, game-info, and operation contracts.
- `src/bridge.ts` validates requests and rejects operations whose capabilities are unavailable.
- `src/mock-adapter.ts` records test calls without contacting Minecraft.
- `src/android-adapter.ts` adapts the runtime to native Android host methods.
- The native Kotlin implementation lives in `../android-adapter/`.

## Android capability currently implemented

| Operation | Capability | Status |
| --- | --- | --- |
| Import a user-selected Minecraft resource pack | `packages.import_handoff` | Native handoff implemented; device testing pending |
| Open custom screens | `ui.custom_screens` | Not implemented |
| Add a main-menu item | `ui.main_menu_extension` | Not implemented |
| Customize OreUI | `ui.oreui_customization` | Not implemented |
| Switch a pack mid-game | `resource_packs.mid_game_switch` | Not implemented |

The Android host exposes `getMinecraftVersion()` and `openResourcePack(contentUri)`. The Kotlin adapter implements the Android-side behavior. The eventual app must connect those methods to the TypeScript runtime using its chosen native bridge.

## Important limitations

The import operation hands a valid Minecraft `.mcpack` file to the Minecraft app. Minecraft itself performs the import. A successful Android launch is not proof that the pack imported successfully.

CBLoader's `.cpack` format is separate from Minecraft's `.mcpack` format. A validated/exported Minecraft-compatible pack is required before using the import handoff.

This adapter does not attach to Minecraft's process, alter game memory, replace OreUI, inject menu items, or switch packs while a world is running.

## Next steps

1. Connect the Kotlin methods to the Android app's native host bridge.
2. Build the Android module and fix any SDK/toolchain issues.
3. Test import handoff on a device with the target Bedrock version.
4. Add an explicit import result/UX flow without claiming success until Minecraft confirms it.
5. Investigate other capabilities separately and expose them only after a verified implementation exists.
