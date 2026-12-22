# Watchio Native Android handoff

Updated 21 December 2026. This is the single handoff for DEV. Use Git history for older engineering notes.

## Start here

Work on `dev` in `native-android/`. Run `git status -sb`, fetch DEV and compare `HEAD` with `origin/dev` before editing. Preserve uncommitted work. Read [AGENTS.md](AGENTS.md) for project rules.

| Reference | Verified state |
| --- | --- |
| Latest application change | [3c5457d](https://github.com/IAMSKORPZ/Watchio-IPTV/commit/3c5457d274d312292b612e353600b7dbabb2bbe9) on DEV, 14 files changed |
| Published DEV | [v0.1.9-dev.1](https://github.com/IAMSKORPZ/Watchio-IPTV/releases/tag/v0.1.9-dev.1), code 22, source `eeb45a7`. Predates the fixes. |
| Public MAIN | `f901d99`, v0.1.8, code 21. Leave untouched. |
| Release decision | No public promotion. Separate approval required for distribution, tags and MAIN changes. |

Read the [DEV manifest](native-android/update/update.json) on DEV and [stable manifest on MAIN](https://github.com/IAMSKORPZ/Watchio-IPTV/blob/main/native-android/update/stable.json) for installed update channels. Gradle defaults and DEV's copy of stable metadata can lag published versions. Draft PR #2 targets the older candidate and omits the fixes. Do not merge it.

## What changed

The core rebuild covers search, Xtream and M3U loading, playlist sync, guide data, Media3 playback recovery and offline downloads. Legacy search remains the default. Keep Indexed and Shadow available for controlled comparisons.

- Buffered decoded Brotli XMLTV input for reliable guide imports. Plain and gzip feeds remain covered.
- Fixed focus timing on Downloads posters and Movies and Series search dialogs. Kept Live TV results visible above the phone keyboard.
- Added a backup fallback for devices missing the platform PBKDF2-HMAC-SHA256 factory. Kept the backup format, 310,000 iterations for new backups and AES-256-GCM. Existing backups remain portable.
- Updated UI tests for touch, D-pad, scrolling, compact layouts and current labels. Moved blocking player test setup off the main thread.

## Validation evidence

Local results below cover the 14-file candidate matching the tree of `3c5457d`. [GitHub Android run](https://github.com/IAMSKORPZ/Watchio-IPTV/actions/runs/50875106960) covers the pushed source. GitHub build checks do not include physical device tests.

| Check | Result and scope |
| --- | --- |
| Fire TV Stick 4K, first generation, AFTMM, API 25 | 60/60 across four isolated batches, including 22 UI checks and 38 core checks |
| Sony BRAVIA 4K VH22, API 31 | Same 60/60 passed |
| Backup portability | Synthetic encrypted exports restored in both directions between Fire Stick and Sony. The transfer used ADB. Network transfer was outside this test. |
| Galaxy S22 | 22/22 UI and 6/6 offline checks passed in earlier runs. Repeat on the final build. |
| JVM | 3,757 passed across variants, zero skipped or failed after rerunning Local separately following a Windows worker crash |
| Android lint | 0 errors, 7 warnings. Report generated from a temporary copy after Windows denied report output. Review cleartext networking, storage, resource lookup, Kotlin and dependency warnings. |
| Builds | Debug, UITEST and instrumentation APKs built locally. Updater files unchanged. |

The original emulator run mixed physical-device harnesses and missing fixtures with real regressions. The two 60-test runs are targeted results. Full emulator coverage and physical Fire Stick Lite and 2021 model coverage remain unverified.

## Next steps

1. Check the latest DEV CI result. Rerun the final S22 suite, especially landscape search with the keyboard open, focus restoration, downloads and encrypted backup. Test other Fire TV models when available.
2. Before distribution, check the current DEV version and tag availability. If approved, use [Watchio Dev Release](.github/workflows/dev-release-dispatch.yml) on DEV. Verify the new signed APK, checksum and update manifest. A normal push only runs CI.
3. Planned refresh work remains separate. Keep Watchio's blocking loading screen. Refresh on login and when due at startup, support configurable hours or days, and avoid duplicate downloads. Keep navigation blocked while updating. No new background browsing flow.

## Build and device safety

Use JDK 21 and the Android SDK. Kotlin, Compose, Room schema 10, DataStore, SecretStore and Media3 remain active. Preserve migrations and provider configuration. Run from `native-android/` with signing configured outside the repository.

```powershell
.\gradlew.bat test lintDebug assembleDebug assembleUitest assembleUitestAndroidTest
```

Use [testing instructions](native-android/docs/TESTING.md) and [isolation rules](native-android/docs/TEST_ISOLATION.md). Confirm the selected ADB serial and model before installing. Use only `com.iamskorpz.watchioiptv.uitest` and its `.test` runner for automation. Run `connectedUitestAndroidTest` only with the intended device and required fixtures. Keep the screen awake. Never use connected Debug tests against real data.

Do not uninstall, clear data, replace signing keys or publish without approval. Keep credentials and device addresses out of logs and commits. Keep generated APKs, caches, raw test output and temporary probes outside version control.
