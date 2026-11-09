# CBNative

CBNative is the native-code foundation for CBLoader. This first milestone is deliberately small: a portable C++ library with a stable C interface that can be built with the Android NDK.

## Current milestone

- CMake-based C++ shared-library project.
- Small C API for version reporting and mod-ID validation.
- No Minecraft process access, memory modification, code injection, or execution of code bundled inside mod packages.

## Build

Install CMake and an Android NDK, then configure this directory with the NDK toolchain file for the Android ABI you are targeting.

Example desktop smoke build:

```sh
cmake -S . -B build
cmake --build build
```

Android builds should use the NDK's `android.toolchain.cmake` and an explicit ABI/API level.

## Planned next steps

1. Add automated tests for the C API.
2. Define a versioned interface between the Godot launcher and native library.
3. Add an Android bridge for user-selected files using Android's Storage Access Framework.
4. Investigate only documented, authorized Bedrock extension points before designing any runtime API.

A native library existing on disk does not mean Minecraft loads it. Runtime integration is a separate milestone and must respect Android's app sandbox and Minecraft's supported interfaces.
