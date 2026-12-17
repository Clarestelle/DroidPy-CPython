# Official CPython Android module

This Android library is the app-facing integration boundary for Official ARM64 CPython.

## Public entry point

Use `org.droidpy.cpython.android.OfficialPythonHostAdapter`. Runtime and IPC implementation classes live in `org.droidpy.cpython.runtime`; source paths match that package namespace. The JNI entry points use the same namespace. The adapter composes:

- `PythonRuntimeServiceClient` for the Binder/Messenger connection to the isolated `:python` service.
- `OfficialPythonPackageEnvironment` for pip detection and bootstrap.
- `OfficialPythonPackageManager` for pip operations against one runtime-specific package directory.

The consuming app should not construct the service client, access JNI classes, or call the foreground service directly.

## Storage requirements

- `runtimePrefix` must already exist under the consuming app's private `filesDir`.
- `workingDirectory` and `packageDirectory` must remain under that same private root.
- `packageDirectory` must not overlap the CPython runtime prefix.
- The package manager receives one package directory. This module's host adapter does not expose Termux paths or cross-runtime shared package directories.

## Lifecycle

Call `initialize()` from a worker thread; Binder-backed session operations must not block the Android main thread. Keep the adapter for the lifetime of the session and call `close()` when the host no longer needs it.

The library manifest contributes the isolated `:python` service declaration. The consuming app must merge the library manifest and retain the required foreground-service permissions for its target Android version.
