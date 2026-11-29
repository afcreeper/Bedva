# CBLoader Minecraft Bridge

The bridge is the boundary between CBLoader's runtime and a platform-specific
Minecraft: Bedrock integration.

## Current implementation

The first bridge layer is platform-neutral TypeScript:

- `src/contracts.ts` defines adapter, capability, game-info, and operation contracts.
- `src/bridge.ts` provides initialization, capability checks, request validation,
  and consistent bridge errors.
- `src/mock-adapter.ts` is a test adapter that records calls without contacting
  Minecraft.

## Important limitation

**This is not a live Minecraft connection yet.** The mock adapter is only for
testing CBLoader's bridge logic. It must never be presented as proof that a
Minecraft feature was changed.

Real integrations require separate adapters:

- Android: investigate a supported app/runtime integration and the exact
  Minecraft build and Android version.
- Windows: investigate a supported process/runtime integration and the exact
  Minecraft build.

No adapter should silently patch unknown game builds. A capability is exposed
only after the platform adapter has verified that it can perform that operation.

## Initial capability contract

| Operation | Required capability |
| --- | --- |
| Open a custom screen | `ui.custom_screens` |
| Add a main-menu item | `ui.main_menu_extension` |
| Customize an OreUI surface | `ui.oreui_customization` |
| Switch a resource pack mid-game | `resource_packs.mid_game_switch` |

These are CBLoader capability names, not claims that Minecraft currently
provides these APIs. A real adapter must implement and verify each capability.

## Next step

Choose the first target platform (Android or Windows), then build and test its
adapter independently against a specific Minecraft version. Until then, the
bridge core will correctly report unsupported capabilities instead of faking
success.
