# Source provenance

## Immutable references

| Item | Reference |
|---|---|
| Host project | https://github.com/sumengjin/DroidPy-2.0 |
| Pre-Official-CPython baseline | `5afa0b0c6a289634080c1fb723e75de32acc6fe1` |
| Preserved source snapshot | `0cffb6222d751f2cead81df0b0cafc6d7b0ef5ca` |
| Snapshot date | 2026-12-17 |
| Snapshot validation | [Android Build #1643](https://github.com/sumengjin/DroidPy-2.0/actions/runs/50075445810) — completed successfully |

The pre-implementation boundary is the parent of the first CPython JNI loading commit (`ce4a3d6ad757dec12bd2c1ee46273bad91ab0040`). The migration design note was documented earlier, on 2026-12-10; the first CPython JNI implementation was committed on 2026-12-09. The original commit graph remains authoritative in DroidPy 2.0; this repository preserves the source snapshot and exact source references rather than fabricating a replacement history.

## What was captured

- The complete `app/src/main/java/org/droidpy/next/runtime/` source directory, including Official CPython implementation, runtime IPC/service clients, package transaction logic, shared-package helpers and Termux adapters needed to understand the original dependency boundaries.
- The complete `app/src/test/java/org/droidpy/next/runtime/` unit-test directory.
- Official CPython Android instrumentation test.
- Official CPython JNI C++ implementation and its CMake file.
- Official CPython settings screen.
- Complete host source snapshots: `MainActivity.kt`, `EmbeddedTermuxBridge.kt`, `NativeSettingsHub.kt`, and `AndroidManifest.xml`.
- Package-manager UI and Python asset snapshots: `NativePackageManagerScreen.kt`, `droidpy_native.py`, `droidpy_python.py`, and `test_droidpy_python.py`.
- Relevant Gradle configuration, Android workflow, migration/compatibility documentation and verification scripts.

All source files are stored under `snapshot/` at their original DroidPy 2.0 paths.

## Important boundary notes

Some captured files are mixed-responsibility files, not CPython-only files. In particular, `MainActivity.kt`, `EmbeddedTermuxBridge.kt`, `LongTaskService.kt`, `NativeSettingsHub.kt`, the manifest, Gradle configuration and Android workflow also contain DroidPy or Termux responsibilities. They are preserved as complete historical references; do not copy them wholesale into the standalone CPython modules.

The shared package transaction, overlay and ownership code also serves or touches Termux. It is included to preserve the original implementation context, not as a statement that all of it belongs in the standalone CPython modules.

The Android ARM64 CPython native source is included. Downloaded runtime/toolchain binaries, signing keys, credentials, local build outputs and user runtime data are intentionally not included.

## Verification status

CI #1643 passed all 20 workflow steps, including regression tests, pinned Termux ARM64 bootstrap verification, signed Beta APK build, APK package/version/signature verification and artifact upload. This validates the host snapshot commit's workflow, not an independent build of this preservation repository.

This repository's first source capture is a preservation snapshot. It is not yet a standalone Gradle module, and no independent build claim is made for that initial capture.
