# DroidPy-CPython

A standalone Gradle build for the Official ARM64 CPython components preserved from DroidPy 2.0.

This repository separates the CPython implementation from the Termux-only DroidPy 2.0 host. The reusable modules are built from the repository root; the original DroidPy host snapshot remains under `snapshot/` for provenance and future integration work.

## Modules

| Module | Responsibility |
|---|---|
| `:python-package-core` | Runtime-neutral pip argument validation and safe staging helpers; pure Kotlin/JVM. |
| `:official-cpython-core` | CPython runtime session, pip manager, pinned catalog, download/extract/probe/install, slot registry and JNI host; pure Kotlin/JVM. |
| `:official-cpython-android` | Android foreground service, Binder/Messenger IPC, process policy, JNI C++ shim and ARM64 CMake build; Android Library/AAR. |

The Android module packages the JNI bridge, not a preinstalled Python runtime. Runtime archives are selected from the pinned catalog and installed into app-private storage by the core installer.

## Build and test

Requirements:
- JDK 17
- Gradle 8.11.1
- Android SDK platform 35 and build-tools 35.0.0
- Android NDK 27.2.12479018
- CMake 3.22.1

Run from the repository root:

```bash
gradle --configure-on-demand \
  :python-package-core:test \
  :official-cpython-core:test \
  :official-cpython-android:assembleDebug \
  --no-daemon
```

The same checks run in [GitHub Actions](https://github.com/sumengjin/DroidPy-CPython/actions/workflows/python-package-core.yml).

Latest verified module build:
- CI run #9: [successful](https://github.com/sumengjin/DroidPy-CPython/actions/runs/50092538523)
- Source commit at validation: `e828999dc1f174b2f3a75611432d39d3f6cc8f34`
- Verified tasks: `:python-package-core:test`, `:official-cpython-core:test`, `:official-cpython-android:assembleDebug`
- The Android AAR build compiled the ARM64 JNI CMake target and packaged the native library.

## Host snapshot and remaining work

`snapshot/` preserves the original DroidPy 2.0 integration context. It is not part of the root Gradle build. In particular, `EmbeddedTermuxBridge.kt` still contains mixed Termux/Official-CPython host responsibilities, and shared package transaction/registry code remains in the host snapshot because it served both runtimes. UI/settings integration and a clean host-facing API still need separate work before this can be treated as a drop-in SDK for another app.

The source snapshot was captured from:
- Source repository: https://github.com/sumengjin/DroidPy-2.0
- Snapshot source commit: `0cffb6222d751f2cead81df0b0cafc6d7b0ef5ca`

DroidPy 2.0 has since been restored to its Termux-only runtime path. Removing Official CPython from that host did not remove Android `arm64-v8a` or Termux ARM64 support.

See [EXTRACTION_PLAN.md](EXTRACTION_PLAN.md) and [SOURCE_PROVENANCE.md](SOURCE_PROVENANCE.md) for ownership boundaries and source history.
