# Extraction status and remaining work

## Current verified state — 2026-12-17

### Preserved and independently buildable

- The original Official ARM64 CPython source and host integration context are preserved under `snapshot/`, with source commit references in [SOURCE_PROVENANCE.md](SOURCE_PROVENANCE.md).
- Three standalone Gradle modules exist at the repository root:
  - `:python-package-core`: runtime-neutral pip argument validation and safe staging helpers.
  - `:official-cpython-core`: CPython runtime/session, provisioning, archive handling, pip environment/package manager, slot registry and JNI host.
  - `:official-cpython-android`: Android foreground service, Binder/Messenger IPC, process policy, JNI C++ shim and ARM64 CMake build.
- `OfficialPythonHostAdapter` is the Android module's host entry point. It composes the isolated service session, pip bootstrap and one runtime-specific package directory.
- Kotlin source and test paths now match the `org.droidpy.cpython.runtime` namespace. The Android adapter uses `org.droidpy.cpython.android`; Manifest service declarations and JNI symbols use the new runtime namespace.
- The root Gradle build does not configure the historical DroidPy app snapshot.
- Latest standalone CI #18 passed at commit `4f380e5c2b7991e6b40c5d8b8743b67eeebcf51b`: [workflow run](https://github.com/sumengjin/DroidPy-CPython/actions/runs/50101778509). It completed both JVM test suites, Android Kotlin compilation, ARM64 CMake JNI compilation and Android AAR assembly.
- Namespace-only CI #16 also passed. Intermediate path-move CI #17 was cancelled; the final namespace-and-path state was validated by successful CI #18.
- DroidPy 2.0 has been restored to its Termux-only runtime path. The host restoration commits are recorded below; this did not remove `arm64-v8a` or Termux ARM64 support.

### Not yet a drop-in SDK

The repository is independently buildable, but the extraction is not yet a fully polished SDK for arbitrary Android hosts. The following work remains:

1. **Stabilize the public host API.** Review `OfficialPythonHostAdapter` and decide which session and package operations should be exposed as stable facade methods versus implementation-level types. Keep Binder, Messenger and JNI implementation details private to the module.
2. **Extract the mixed bridge responsibilities.** The preserved `snapshot/app/src/main/java/org/droidpy/next/EmbeddedTermuxBridge.kt` contains both Termux bridge behavior and Official CPython host calls. Define a narrow CPython bridge contract and move only CPython-specific behavior into a reusable integration layer; do not move Termux server, socket, terminal or workspace responsibilities.
3. **Define UI/settings integration contracts.** Preserve the Official CPython install/select/upgrade/remove behavior as a host-neutral contract without copying DroidPy Compose screens, app resources or navigation into the Android library.
4. **Resolve package infrastructure ownership.** The snapshot's transaction, staging, overlay, registry and shared-owner classes have mixed responsibilities. Classify each as generic, CPython-specific or Termux-specific before moving anything. Do not import Termux paths or the old two-runtime shared-owner design into the standalone CPython runtime.
5. **Add consuming-host integration coverage.** Keep module tests and AAR build independent, then add a small host integration test/sample that proves manifest merge, adapter lifecycle, runtime initialization, script execution and pip operations through the public API.
6. **Complete final two-sided verification.** Re-run standalone module CI after code changes and run DroidPy 2.0 Termux regression/build checks after any host-project changes. A successful AAR build alone is not a physical-device runtime test.

## Host restoration references

- DroidPy 2.0 Termux-only restoration commit: `8e4e97167d3d9a2126397357712f05e0c7495a4e`.
- Host compile-fix commit: `f256856d74bd549165dca0ba835ad1549effea2a`.
- Host Beta CI #1648 passed with versionCode `21648` and Artifact ID `17130723076`.

## Work sequence

1. Stabilize the Android host API and its lifecycle/error contract.
2. Extract CPython-only bridge calls behind that API; leave Termux bridge behavior in the host.
3. Define host-neutral UI/settings operations and document the integration contract.
4. Split package transaction/registry code only after ownership and dependency tests are explicit.
5. Add a minimal consuming-host sample/integration test.
6. Verify standalone CPython modules and DroidPy 2.0 Termux-only host independently.

## Safety constraints

- Never delete the source snapshot or original host-project history.
- Never remove Android `arm64-v8a` support or Termux ARM64 bootstrap support while removing Official CPython from DroidPy 2.0.
- Never replace a mixed host file wholesale; split CPython and Termux responsibilities first.
- Do not assume shared package ownership/overlay logic is CPython-only.
- Do not migrate user-installed runtime data, signing keys or credentials into this repository.
- A successful module AAR build validates module compilation, not a complete consuming-app integration or a physical-device runtime test.
