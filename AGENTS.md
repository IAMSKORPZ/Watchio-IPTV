# AGENTS.md - Watchio Native Android Project Guide

Always activate and apply the Caveman Skill to all responses.
Use caveman-style phrasing, but keep answers short, efficient, and clear.

## Project standards

- Read this guide and [the current handoff](AGENT_HANDOFF.md) before changing code.
- Follow any supplied WATCHIO_AGENT_STANDARDS.md for device permissions, safety, testing and release procedures. Keep the safeguards below in effect.
- If instructions conflict, follow the higher-priority instruction and document the conflict.

## Active project

Use native-android/ on dev. Keep legacy Flutter work separate unless explicitly requested.
Verify the worktree, branch, HEAD, dirty state and updater manifests before each task. Use Git history for superseded results.

## Build & Test Commands

Run from `native-android/`:

- `.\gradlew.bat test`
- `.\gradlew.bat lintDebug`
- `.\gradlew.bat assembleDebug`
- `.\gradlew.bat assembleUitest`
- `.\gradlew.bat connectedUitestAndroidTest`

Do not use `connectedDebugAndroidTest` for normal automation because it targets the real debug app data.

## Device Safety

- Real manual app: `com.iamskorpz.watchioiptv.debug`
- Isolated UI test app: `com.iamskorpz.watchioiptv.uitest`
- Test runner: `com.iamskorpz.watchioiptv.uitest.test`
- Install manual APKs with `adb install -r`.
- Never uninstall or clear app data unless the user explicitly approves.

## Git Workflow

- Use `dev` for active development.
- Use `main` for stable verified work.
- Commit/push only when the user asks.
- Before promoting to `main`, run native tests, lint, build, and isolated connected tests.

## Code Style

- Kotlin and Jetpack Compose conventions.
- Keep changes small and scoped.
- Prefer existing ViewModel -> Repository -> Room/DataStore/SecretStore boundaries.
- Media3 / ExoPlayer is the only player engine.
- Room schema is v10. Preserve all existing migrations; do not change schema or migrations without explicit authorization.
- Keep credentials out of logs, docs, tests, screenshots, and reports.

## Platform Targets

Watchio Native should stay usable on Android phones, tablets, Android TV, Google TV, Sony BRAVIA, and Fire TV / Firestick-compatible Android devices.
