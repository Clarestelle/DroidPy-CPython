# Future extraction plan

## Current status — 2026-12-17

- The Official ARM64 CPython source has been preserved here as a **114-file source snapshot**, including runtime, JNI, IPC, package-management, UI integration, native helper, tests, Android build configuration and CI context.
- Snapshot source revision: `0cffb6222d751f2cead81df0b0cafc6d7b0ef5ca` from DroidPy 2.0.
- DroidPy 2.0 has since been restored to its Termux-only runtime path. Host removal commit: `8e4e97167d3d9a2126397357712f05e0c7495a4e`; compile-fix commit: `f256856d74bd549165dca0ba835ad1549effea2a`.
- Host CI run #1648 passed, including regression tests, Termux ARM64 bootstrap verification, signed Beta APK verification and Artifact upload. Beta versionCode: `21648`; Artifact ID: `17130723076`.
- **This repository is currently a preserved source snapshot, not yet an independently buildable Android library/module.** Steps 2–7 below remain future work.

## Goal

Keep Official ARM64 CPython available as an independently maintained DroidPy component while restoring DroidPy 2.0 to its pre-Official-CPython Termux runtime architecture.

## Work sequence

1. **Map ownership.** Trace every CPython-specific type, service, JNI symbol, manifest declaration, setting, package route, Gradle dependency and CI step. Mark each item as CPython-only, shared infrastructure or Termux-only.
2. **Define module boundary.** Introduce a standalone Android library/module for the CPython runtime. Keep Android UI and app lifecycle integration behind small host interfaces.
3. **Separate shared infrastructure deliberately.** Do not move Termux-specific code into the CPython module. Do not duplicate generic package transaction code without documenting ownership and compatibility.
4. **Isolate native build.** Move CPython JNI and its NDK/CMake configuration into the module, preserving ARM64 ABI requirements and artifact verification.
5. **Isolate tests.** Move CPython unit and instrumentation tests with the implementation; add independent module build and test tasks.
6. **Document host contract.** Specify runtime lifecycle, execution, cancellation, output, package-management and error-reporting interfaces required by DroidPy.
7. **Validate the independent repository.** Build and test the module independently before removing its implementation from DroidPy 2.0.
8. **Restore DroidPy 2.0.** Remove Official CPython references from the host project in focused commits, preserving Termux Python and Android ARM64 support.
9. **Prove both sides.** Run DroidPy 2.0 regression/Termux checks and the independent CPython module checks. Record exact commits and artifacts.

## Safety constraints

- Never delete the source snapshot or original host-project history during extraction.
- Never remove Android `arm64-v8a` support or Termux ARM64 bootstrap support as part of removing Official CPython.
- Never remove a mixed file wholesale; split CPython and Termux responsibilities first.
- Do not assume shared package ownership/overlay logic is CPython-only.
- Do not migrate user-installed runtime data or signing material into this repository.
- Treat a green DroidPy host CI run as host validation only; it does not replace independent module validation.
