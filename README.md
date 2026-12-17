# DroidPy Official ARM64 CPython

Independent preservation area for the Official ARM64 CPython runtime work developed inside [DroidPy 2.0](https://github.com/sumengjin/DroidPy-2.0).

This repository exists so the Official CPython implementation can be removed from the DroidPy 2.0 application without losing the implementation, tests, native bridge, integration points, or development provenance. It is a preservation and future extraction workspace, not yet a standalone Android application or a claim that every captured source file builds independently.

## Source snapshot

- Source repository: https://github.com/sumengjin/DroidPy-2.0
- Snapshot commit: `0cffb6222d751f2cead81df0b0cafc6d7b0ef5ca`
- Snapshot CI: [Android Build #1643](https://github.com/sumengjin/DroidPy-2.0/actions/runs/50075445810) — completed successfully.
- Pre-Official-CPython project baseline: `a401f801aacd398dd96c5af9ae500db75d5fa5a7` (2026-12-09). This is the clean pre-migration reference; later non-CPython Termux improvements are to be preserved selectively during removal.

## Preservation rules

1. Keep the original source paths under `snapshot/` so files can be traced back to DroidPy 2.0.
2. Preserve mixed integration files as complete snapshots; they contain both Termux and Official CPython responsibilities and must be separated carefully before reuse.
3. Keep the original source repository and commit identifiers as the authoritative Git history. This archive does not pretend to recreate the original commit graph.
4. Do not copy signing keys, credentials, local build outputs, private user data, or device runtime data.
5. Do not remove or change Official CPython code in DroidPy 2.0 until the archive contents and provenance have been verified.

## Planned layout

- `snapshot/app/src/main/java/.../runtime/`: runtime implementation and shared dependencies as they existed at the snapshot commit.
- `snapshot/app/src/test/.../runtime/`: runtime unit tests.
- `snapshot/app/src/androidTest/.../`: Android instrumentation coverage.
- `snapshot/integration/`: app entry points, manifest, settings, Gradle, native build and CI wiring that must be disentangled from the host app.
- `snapshot/docs/` and `snapshot/scripts/`: migration design and Android artifact verification.
- `SOURCE_PROVENANCE.md`: immutable source references and extraction notes.

## Future extraction

The next phase should identify the minimum standalone Android library/module boundary, move only CPython-owned responsibilities behind explicit interfaces, and add independent build/test automation. Termux runtime support remains in DroidPy 2.0; this repository is not permission to remove Android ARM64 or Termux support.
