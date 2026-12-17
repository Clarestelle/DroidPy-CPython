# DroidPy-CPython

A standalone Gradle build for the Official ARM64 CPython components preserved from DroidPy 2.0.

The CPython modules live at the repository root and build independently of the DroidPy application. The original host source context remains under `snapshot/` for historical provenance only; reintegration into DroidPy 2.0 is not a project goal.

## Modules

| Module | Responsibility |
|---|---|
| `:python-package-core` | Runtime-neutral pip argument validation and safe staging helpers; pure Kotlin/JVM. |
| `:official-cpython-core` | CPython runtime session, pip manager, pinned catalog, download/extract/probe/install, slot registry and JNI host; pure Kotlin/JVM. |
| `:official-cpython-android` | Android foreground service, Binder/Messenger IPC, process policy, JNI C++ shim and ARM64 CMake build; Android Library/AAR. |

The Android module packages the JNI bridge, not a preinstalled Python runtime. Runtime archives are selected from the pinned catalog and installed into app-private storage by the core installer.

## App-facing API

Use `org.droidpy.cpython.android.OfficialPythonHostAdapter` as the Android application's entry point for this standalone CPython runtime. The adapter owns the Binder-backed session and runtime-specific package manager. The host should call the adapter facade rather than accessing implementation-level session, service-client, or package-manager classes.

```kotlin
val adapter = OfficialPythonHostAdapter(
    context = context,
    runtimePrefix = installedRuntimePrefix,
    expectedMinorVersion = "3.15",
    workingDirectory = appFilesDir,
    packageDirectory = File(
        appFilesDir,
        "python-packages/official-cpython/site-packages"
    )
)

// initialize() performs service/runtime and pip setup.
// Run initialization and other blocking runtime/package operations on a worker thread.
val initialization = adapter.initialize()

// Execute scripts through the adapter; callbacks receive runtime output.
val exitCode = adapter.executeScript(
    script = File(appFilesDir, "main.py"),
    onOutput = { output -> /* forward output to the host UI */ }
)

// Package operations also go through the facade.
val installExitCode = adapter.installPackage(
    packageName = "httpx",
    preferBinary = true,
    onOutput = { output -> /* forward package output */ }
)
val installed = adapter.listInstalledPackages()

// Close when the host no longer needs the runtime session.
adapter.close()
```

The example assumes the runtime has already been installed into `installedRuntimePrefix`, the script exists, and all blocking calls run off the main thread. The package manager writes only to the supplied runtime-specific package directory; this API does not accept Termux or shared-runtime package paths.

**Foreground-service launch requirement:** On Android 12 (API 31) and later, when the host targets API 31 or later, initialize the adapter while the host app is visible to the user (for example, in response to a user action from a foreground Activity). The adapter starts a foreground service during initialization; starting that service from the background can throw `ForegroundServiceStartNotAllowedException` unless the host qualifies for a documented Android exemption. Dispatch the blocking initialization to a worker thread without postponing the service start until the app has moved to the background.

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
  :official-cpython-android:testDebugUnitTest \
  :official-cpython-android:assembleDebug \
  --no-daemon
```

The same checks run in [GitHub Actions](https://github.com/sumengjin/DroidPy-CPython/actions/workflows/python-package-core.yml).

Latest verified standalone build:
- CI run #34: [successful](https://github.com/sumengjin/DroidPy-CPython/actions/runs/50170182111)
- Validated source commit: `f0dd15eb3b82c8a68919ba41bcd2160fce8bbe73`
- The run completed `:python-package-core:test`, `:official-cpython-core:test`, `:official-cpython-android:testDebugUnitTest` and `:official-cpython-android:assembleDebug`.

## Historical host snapshot

`snapshot/` preserves the original DroidPy 2.0 source context, including mixed Termux and Official-CPython responsibilities. It is excluded from the root Gradle build and retained for provenance and historical reference; it is not an active integration target. The standalone CPython modules are maintained independently, and no DroidPy UI/settings migration, bridge extraction or consuming-host SDK roadmap is planned here.

The source snapshot was captured from:
- Source repository: https://github.com/sumengjin/DroidPy-2.0
- Snapshot source commit: `0cffb6222d751f2cead81df0b0cafc6d7b0ef5ca`

DroidPy 2.0 has since been restored to its Termux-only runtime path. Removing Official CPython from that host did not remove Android `arm64-v8a` or Termux ARM64 support.

See [EXTRACTION_PLAN.md](EXTRACTION_PLAN.md) and [SOURCE_PROVENANCE.md](SOURCE_PROVENANCE.md) for project boundaries and source history.
