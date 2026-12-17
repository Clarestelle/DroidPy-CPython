# Official CPython for Android

An independently maintained ARM64 CPython runtime project. It is separate from DroidPy 2.0: neither project consumes the other's runtime or host-integration layer.

## Modules

| Module | Responsibility |
|---|---|
| `:python-package-core` | Runtime-neutral pip argument validation and safe staging helpers; pure Kotlin/JVM. |
| `:official-cpython-core` | CPython runtime/session, pip bootstrap and package manager, pinned catalog, archive download/extraction/probing/installation, slot registry and JNI declarations. |
| `:official-cpython-android` | Android NDK/CMake build that packages the ARM64 JNI shared library. It contains no DroidPy host adapter, foreground service, Binder/Messenger IPC, UI, or app lifecycle integration. |

The Android artifact packages the JNI shared library, not a preinstalled Python runtime. Runtime archives are selected from the pinned catalog and installed into app-private storage by the core installer.

## Runtime API

The standalone runtime is composed from the core APIs:

- `OfficialPythonRuntimeCatalog` selects pinned official Android ARM64 releases and source-build metadata.
- `OfficialPythonRuntimeInstaller` downloads, verifies, extracts and installs a runtime into an available slot.
- `OfficialPythonRuntimeHost` owns one in-process interpreter session.
- `OfficialPythonRuntimeSession` executes scripts and manages stdin, pause and interrupt.
- `OfficialPythonPackageEnvironment` bootstraps pip.
- `OfficialPythonPackageManager` manages packages in one runtime-specific package directory.

The former DroidPy-specific app adapter, isolated service, Binder/Messenger protocol, foreground-service policy and their tests have been removed. This repository does not provide a DroidPy 2.0 integration path.

Runtime prefixes, package directories and staging paths must remain within the owning app's private storage. Package directories must remain separate from the runtime prefix.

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

## Historical source snapshot

`snapshot/` preserves the original DroidPy 2.0 source context for provenance only. It is excluded from the root Gradle build and is not an active integration target. It remains unchanged.

The snapshot source repository is https://github.com/sumengjin/DroidPy-2.0. See [SOURCE_PROVENANCE.md](SOURCE_PROVENANCE.md) for source history.
