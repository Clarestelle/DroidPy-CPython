# Future extraction plan

## Current status — 2026-12-17

- Preserved the original Official ARM64 CPython implementation from DroidPy 2.0, with source provenance recorded in this repository.
- Created three standalone Gradle modules at the repository root:
- Added `OfficialPythonHostAdapter` as the app-facing Android entry point; it composes the Binder-backed session, pip bootstrap and one runtime-specific package directory without exposing JNI or Termux/shared package paths to the host app.
  - `:python-package-core`: generic pip argument and staging helpers.
  - `:official-cpython-core`: CPython runtime/session/package manager, provisioning, archive verification, slot registry and JNI host.
  - `:official-cpython-android`: Android service/IPC, process policy, JNI C++ shim and ARM64 CMake build.
- Moved the corresponding source and unit tests out of the historical app snapshot. The root project builds these modules without configuring the old DroidPy app.
- CI #11 passed: [DroidPy-CPython Actions run 50093780750](https://github.com/sumengjin/DroidPy-CPython/actions/runs/50093780750). It ran both JVM test suites, compiled the Android Kotlin layer, built the ARM64 JNI CMake target and assembled the Android AAR.
- DroidPy 2.0 was restored to its Termux-only runtime path in host commit `8e4e97167d3d9a2126397357712f05e0c7495a4e`; compile-fix commit `f256856d74bd549165dca0ba835ad1549effea2a`; host CI #1648 passed with Beta versionCode `21648` and Artifact ID `17130723076`.
- **Not yet a drop-in SDK or fully independent app integration.** The original `EmbeddedTermuxBridge.kt` remains mixed in the host snapshot, and shared package transaction/registry code is still in that snapshot because it was used by both Termux and Official CPython.

## Goal

Keep Official ARM64 CPython available as an independently maintained DroidPy component while keeping DroidPy 2.0 on its Termux-only runtime architecture.

## Work sequence

1. **Map ownership.** Trace every CPython-specific type, service, JNI symbol, manifest declaration, setting, package route, Gradle dependency and CI step. Mark each item as CPython-only, shared infrastructure or Termux-only.
2. **Create independent core modules.** Keep generic pip/package helpers separate from CPython runtime logic; expose small public runtime/session interfaces.
3. **Separate Android host adapter.** Keep Binder/Messenger, foreground service, process policy, JNI C++ and CMake inside the Android module.
4. **Separate shared package infrastructure deliberately.** Do not move Termux-specific code into the CPython modules. Do not duplicate generic transaction/registry logic without documenting ownership and compatibility.
5. **Extract app bridge integration.** Split CPython bridge calls out of the mixed `EmbeddedTermuxBridge.kt` behind a narrow host API.
6. **Extract UI/settings integration.** Define the module's install/select/upgrade/remove contract without depending on DroidPy screens or app resources.
7. **Validate independent modules.** Run JVM tests and Android AAR/CMake build from the repository root; keep this CI independent of the host app snapshot.
8. **Restore DroidPy 2.0.** Keep Official CPython out of the host project while preserving Termux Python and Android ARM64 support.
9. **Prove both sides.** Run DroidPy 2.0 regression/Termux checks and independent CPython module checks. Record exact commits and artifacts.

## Safety constraints

- Never delete the source snapshot or original host-project history during extraction.
- Never remove Android `arm64-v8a` support or Termux ARM64 bootstrap support as part of removing Official CPython.
- Never remove a mixed file wholesale; split CPython and Termux responsibilities first.
- Do not assume shared package ownership/overlay logic is CPython-only.
- Do not migrate user-installed runtime data or signing material into this repository.
- A successful module AAR build validates the module, not a complete consuming app integration or a physical-device runtime test.
