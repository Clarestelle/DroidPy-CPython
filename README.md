# DroidPy-CPython

A standalone Gradle build for the Official ARM64 CPython components preserved from DroidPy 2.0.

The reusable CPython modules now live at the repository root and build independently of the original DroidPy application. The original host source context remains under `snapshot/` for provenance and future integration work.

## Modules

| Module | Responsibility |
|---|---|
| `:python-package-core` | Runtime-neutral pip argument validation and safe staging helpers; pure Kotlin/JVM. |
| `:official-cpython-core` | CPython runtime session, pip manager, pinned catalog, download/extract/probe/install, slot registry and JNI host; pure Kotlin/JVM. |
| `:official-cpython-android` | Android foreground service, Binder/Messenger IPC, process policy, JNI C++ shim and ARM64 CMake build; Android Library/AAR. |

The Android module packages the JNI bridge, not a preinstalled Python runtime. Runtime archives are selected from the pinned catalog and installed into app-private storage by the core installer.

## App-facing API

Use `org.droidpy.cpython.android.OfficialPythonHostAdapter` as the host application's entry point. It owns the Binder-backed session and the runtime-specific pip manager; the app does not need to construct the service client or access JNI directly.

```kotlin
val adapter = OfficialPythonHostAdapter(
    context = context,
    runtimePrefix = installedRuntimePrefix,
    expectedMinorVersion = "3.15",
    workingDirectory = appFilesDir,
    packageDirectory = File(appFilesDir, "python-packages/official-cpython/site-packages")
)
val runtime = adapter.initialize()
val session = adapter.session
val packages = adapter.packageManager
```

Close the adapter when the host no longer needs the runtime session. The package manager writes only to the supplied runtime-specific package directory; this API does not accept Termux or shared-runtime package paths.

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

Latest verified standalone build:
- CI run #18: [successful](https://github.com/sumengjin/DroidPy-CPython/actions/runs/50101778509)
- Validated source commit: `4f380e5c2b7991e6b40c5d8b8743b67eeebcf51b`
- Verified tasks: `:python-package-core:test`, `:official-cpython-core:test`, `:official-cpython-android:assembleDebug`
- The run completed all workflow steps successfully, including both JVM test suites, the Android Kotlin service/IPC compilation, the ARM64 CMake JNI target and AAR assembly.
- Earlier namespace-only CI run #16 also passed at `409c521988563916c8f52f290c9743d134f9ab4e`; the intermediate path-move run #17 was cancelled and is superseded by successful run #18.

## Host snapshot and remaining work

`snapshot/` preserves the original DroidPy 2.0 integration context. It is not part of the root Gradle build. In particular, `EmbeddedTermuxBridge.kt` still contains mixed Termux/Official-CPython host responsibilities, and shared package transaction/registry code remains in the host snapshot because it served both runtimes. UI/settings integration and a clean host-facing API still need separate work before this can be treated as a drop-in SDK for another app.

The source snapshot was captured from:
- Source repository: https://github.com/sumengjin/DroidPy-2.0
- Snapshot source commit: `0cffb6222d751f2cead81df0b0cafc6d7b0ef5ca`

DroidPy 2.0 has since been restored to its Termux-only runtime path. Removing Official CPython from that host did not remove Android `arm64-v8a` or Termux ARM64 support.

See [EXTRACTION_PLAN.md](EXTRACTION_PLAN.md) and [SOURCE_PROVENANCE.md](SOURCE_PROVENANCE.md) for ownership boundaries and source history.
