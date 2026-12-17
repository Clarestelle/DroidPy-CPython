# Standalone CPython preservation status

## Current verified state — 2026-12-17

### Preserved and independently buildable

- The original Official ARM64 CPython source and host integration context are preserved under `snapshot/`, with source commit references in [SOURCE_PROVENANCE.md](SOURCE_PROVENANCE.md).
- Three standalone Gradle modules exist at the repository root:
  - `:python-package-core`: runtime-neutral pip argument validation and safe staging helpers.
  - `:official-cpython-core`: CPython runtime/session, provisioning, archive handling, pip environment/package manager, slot registry and JNI host.
  - `:official-cpython-android`: Android foreground service, Binder/Messenger IPC, process policy, JNI C++ shim and ARM64 CMake build.
- `OfficialPythonHostAdapter` is the Android module's host entry point. It composes the isolated service session, pip bootstrap and one runtime-specific package directory.
- Kotlin source and test paths use the `org.droidpy.cpython.runtime` namespace. The Android adapter uses `org.droidpy.cpython.android`; Manifest service declarations and JNI symbols use the runtime namespace.
- The root Gradle build does not configure the historical DroidPy app snapshot.
- Latest standalone CI #34 passed at commit `f0dd15eb3b82c8a68919ba41bcd2160fce8bbe73`: [workflow run](https://github.com/sumengjin/DroidPy-CPython/actions/runs/50170182111). It completed `:python-package-core:test`, `:official-cpython-core:test`, `:official-cpython-android:testDebugUnitTest` and `:official-cpython-android:assembleDebug`.
- DroidPy 2.0 has been restored to its Termux-only runtime path. The host restoration commits are recorded below; this did not remove `arm64-v8a` or Termux ARM64 support.

## Project boundary

This repository preserves and independently builds the Official ARM64 CPython components removed from the DroidPy 2.0 host. Its purpose is to keep that CPython implementation, Android runtime support, package tooling and source history available as a separate project.

The standalone modules may retain their own Android host API and runtime functionality. That does not make reintegration into DroidPy 2.0 a project goal. No DroidPy host integration, UI migration, bridge extraction or consuming-host SDK roadmap is planned here.

`snapshot/` is retained as historical source context and provenance only. It is not an active integration target and is not part of the root Gradle build.

## Host restoration references

- DroidPy 2.0 Termux-only restoration commit: `8e4e97167d3d9a2126397357712f05e0c7495a4e`.
- Host compile-fix commit: `f256856d74bd549165dca0ba835ad1549effea2a`.
- Host Beta CI #1648 passed with versionCode `21648` and Artifact ID `17130723076`.

## Maintenance sequence

1. Keep the standalone CPython modules internally coherent and independently buildable.
2. Remove only demonstrably unused code or stale documentation; preserve runtime, JNI, service, package-management and Android functionality.
3. Keep source provenance and the complete historical snapshot intact.
4. Validate code changes with the standalone module tests and Android AAR workflow.

## Safety constraints

- Never delete the source snapshot or original host-project history.
- Never modify the DroidPy 2.0 host as part of maintenance in this repository.
- Never remove Android `arm64-v8a` support or Termux ARM64 bootstrap support from DroidPy 2.0.
- Do not copy mixed-responsibility snapshot files wholesale into standalone modules.
- Do not assume shared package ownership/overlay logic is CPython-only.
- Do not migrate user-installed runtime data, signing keys or credentials into this repository.
- A successful AAR build validates module compilation, not a physical-device runtime test.
