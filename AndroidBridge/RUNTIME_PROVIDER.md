# CBLoader Runtime Provider Contract

## Purpose

CBLoader delegates game execution to a separately supplied, supported Bedrock runtime provider. The launcher does not bundle Minecraft, recreate its engine, or modify the user's original Minecraft installation.

## Registration

A provider is registered with `RuntimeManager.register_provider(provider)`. It must implement all four methods:

| Method | Contract |
|---|---|
| `get_runtime_status()` | Return the string `"ready"` only when the provider can launch its isolated runtime; otherwise return a state such as `"unavailable"` or `"install_required"`. |
| `prepare_instance(profile_id: String, data_directory: String)` | Prepare the isolated profile and return a Dictionary containing at least `ok: bool`; failures should include `code` and `error`. |
| `launch_instance(profile_id: String)` | Launch the provider-owned Bedrock instance and return a Dictionary containing at least `ok: bool`. |
| `stop_instance()` | Request a graceful stop and return a Dictionary containing at least `ok: bool`. |

The provider owns runtime installation, version compatibility, process/activity lifecycle, and any platform-approved game-data handling. It must not inject into, patch, or bypass protections of the original Minecraft process.

## Data isolation

CBLoader supplies a profile-specific directory under:

```text
user://games/CB/runtime-data/profiles/<profile-id>/
```

This path is app-private and is passed to the provider as an absolute path. It is not proof that Minecraft supports using that path. The provider must confirm that its runtime supports the requested isolated data location before returning `"ready"`.

## Mod and dimension integration

The runtime provider contract alone does not load `.cm` mods or register custom dimensions. Those require a separate CM runtime API and an edition-specific adapter supported by the actual game runtime. The provider must report unsupported capabilities rather than claiming compatibility.

## Current status

No provider is registered or bundled. Therefore `RuntimeManager` reports the Bedrock runtime as unavailable and refuses to launch. This is an integration boundary, not a functioning Minecraft runtime.
