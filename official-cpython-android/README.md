# Official CPython Android native module

This Android library builds and packages the ARM64 JNI shared library used by the standalone CPython runtime.

## Scope

- Builds `official_python_runtime_jni.cpp` with Android NDK and CMake.
- Packages the `arm64-v8a` shared library for the core JNI declarations.
- Does not declare an Android Activity, Service, foreground-service permission, Binder/Messenger endpoint, host adapter, or UI.
- Does not contain DroidPy 2.0 integration code.

The runtime archive itself is downloaded, verified and installed by `:official-cpython-core`; it is not bundled into this AAR.

## Build

From the repository root:

```bash
gradle --configure-on-demand :official-cpython-android:assembleDebug --no-daemon
```

Requirements are JDK 17, Android SDK platform 35, Android NDK 27.2.12479018 and CMake 3.22.1.
