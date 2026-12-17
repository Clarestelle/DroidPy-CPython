# Standalone CPython project boundary

## Current direction — 2026-12-17

This repository is an independent Official ARM64 CPython runtime project. It is not a DroidPy 2.0 module, SDK integration branch, or future reintegration staging area.

## Active modules

- `:python-package-core`: runtime-neutral pip argument validation and safe staging helpers.
- `:official-cpython-core`: CPython runtime/session, provisioning, archive handling, pip environment/package manager, slot registry and JNI declarations.
- `:official-cpython-android`: Android NDK/CMake packaging of the ARM64 JNI shared library.

## Removed DroidPy host integration

The following integration-only layer has been removed from the active build:

- App-facing `OfficialPythonHostAdapter`.
- Isolated `:python` foreground service and its Android manifest declarations/resources.
- Binder/Messenger service client and IPC wire protocol.
- Foreground-service lifecycle, process guard, IPC control and executor-shutdown policies that existed solely for that service.
- Unit tests dedicated only to the removed adapter/service/IPC policies.

The standalone CPython runtime, installer, archive verification, package environment/manager, runtime catalog, JNI loader and historical source provenance remain separate project responsibilities. The JNI/script bridge still requires a further audit for residual DroidPy-specific environment variables and transport behavior.

## Historical snapshot

`snapshot/` is retained unchanged as historical source context and provenance only. It is excluded from the root Gradle build and is not an active integration target.

## Safety constraints

- Do not modify the DroidPy 2.0 repository as part of this project.
- Do not delete or rewrite `snapshot/`.
- Do not remove ARM64 CPython runtime installation, archive verification, package management or JNI execution capabilities as part of host-integration cleanup.
- A successful AAR build validates compilation and packaging, not physical-device runtime behavior.
