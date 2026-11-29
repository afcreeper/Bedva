# CBLoader Android adapter

This is the first native Android integration layer.

## Implemented: resource-pack import handoff

`AndroidMinecraftAdapter`:

1. Checks whether Minecraft Bedrock for Android (`com.mojang.minecraftpe`) is installed.
2. Reads the installed app version through Android's package manager.
3. Creates an Android Storage Access Framework picker intent.
4. Accepts the selected `content://` URI and verifies the displayed filename ends in `.mcpack`.
5. Checks that the URI is readable.
6. Sends an Android `ACTION_VIEW` intent to Minecraft with temporary read access.

Minecraft is responsible for parsing and importing the `.mcpack`. A `HandoffStarted` result only means Android launched the handoff; it is not an import-success callback.

## Host app flow

The Android app should launch `createResourcePackPickerIntent()` only after the user taps an Import button. When the picker returns a URI, pass it to `openResourcePack(uri)`. Use the Activity Result API in the app shell, or the equivalent picker-result callback in the chosen Android UI framework.

## File access and permissions

The adapter does not request broad storage permissions and does not write into Minecraft's private app data. It uses Android's Storage Access Framework and temporary URI read grants through `FLAG_GRANT_READ_URI_PERMISSION`.

The manifest declares package visibility for Minecraft on Android 11 and newer.

## Connect to the CBLoader runtime

The TypeScript `AndroidBridgeAdapter` expects a native host implementing:

- `getMinecraftVersion()`
- `openResourcePack(contentUri)`

Expose the Kotlin adapter through the native bridge used by the eventual CBLoader Android app. Map `HandoffStarted` to `{ status: "handoff_started" }` and return a clear error for other results.

## Build status

The Android library module and Gradle configuration have been added. It has not yet been compiled or tested on a physical Android device in this repository.

## Not implemented

- Live process attachment or memory modification
- OreUI replacement/customization
- Main-menu injection
- Mid-game resource-pack switching
- Import completion detection

These require separately verified integration methods and must not be advertised as available based on this file-import adapter.
