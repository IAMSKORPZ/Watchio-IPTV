# Watchio Agent Handoff

## 2026-10-20 - Offline Downloads library redesign and offline metadata (uncommitted)

- Redesigned Downloads as a local media library using the same `WatchioPageHeader`, responsive adaptive poster grid, themed cards, focus styling, and category treatment as Movies and Series. The top-level categories are Movies and TV Shows; active and queued items remain visible with progress overlays.
- Movie posters open a fully local details view with saved poster/backdrop, title, synopsis, year, genre, rating, runtime, status, Play/Resume, pause/resume/retry/cancel, and confirmed Delete Download actions.
- TV Shows now appear once per series. Series details show locally stored metadata and seasons; season details show only downloaded or queued episodes in episode order with local thumbnails, descriptions, progress/status, playback, individual deletion, and confirmed whole-season deletion.
- Expanded offline metadata additively in Room v10. `MIGRATION_9_10` adds nullable local backdrop/thumbnail paths and synopsis/year/genre/rating/runtime/episode-title fields without altering existing media rows. Exported schema `10.json` and added migration coverage. No destructive migration was introduced.
- Movie and episode enqueue now persists all available non-sensitive metadata. Poster, backdrop, and episode-thumbnail bytes are copied into app-private `offline-media/artwork/`; only local paths are stored in Room. Remote source URLs, provider credentials, authentication headers, and video URLs remain absent from ordinary metadata. Artwork is deleted with its owning download.
- Added best-effort metadata/artwork backfill for existing downloads when their cached Movie or Series details are next available. Backfill never redownloads video media, and Downloads details never query providers or require internet.
- Download engine, Media3 queue concurrency, progress polling, source resolution, provider status, streaming, cache-only playback, Live TV, Sports, TV Guide, and Automatic Content Sync behavior remain unchanged.
- Focused `DownloadsViewModelTest` and UITEST Compose compilation passed. Full JVM rerun passed **2,091/2,091** (Debug 521, Local 521, Release 521, UITEST 528). Initial full run exposed one pre-existing timing-sensitive `CatalogRefreshPhase1Test.concurrentRefreshDeduplicationPreventsDuplicateXtreamRequests` failure (`expected 1, was 2`); isolated rerun and complete clean rerun passed without code changes to that behavior.
- `lintDebug` passed with zero errors and 32 existing warnings. `assembleDebug`, `assembleLocal`, `assembleUitest`, `assembleUitestAndroidTest`, and `git diff --check` passed. Room v9-to-v10 migration test and redesigned Compose tests compiled but were not executed because this task did not authorize physical-device access.
- Physical phone/TV layout, D-pad traversal, real metadata backfill, migration, and offline detail/playback acceptance remain pending. No device was accessed, installed, uninstalled, launched, or data-cleared during this redesign task.
- Branch/HEAD remain `codex/dev-rescue-bridge` / `ce075929c8b67a71c404bd86ee69437161224532`. Protected updater manifest remains `AB1963BA44FBFDAFDC37EC60C6DADBDCF1D53E59F153CABE9E882026D83A94BB`. Nothing staged, committed, pushed, merged, released, reset, cleaned, or rebased.

## 2026-10-20 - Offline Downloads V1 TV Shows and seasons (uncommitted)

- Extended existing movie download engine to episode downloads for Xtream and M3U series. Episode sources resolve transiently through `SeriesRepository`; credential-bearing URLs/headers remain absent from Room, notifications, filenames, and persisted Media3 requests.
- Added per-episode Download, progress/status, pause, resume, retry, and cancel controls without changing episode Play behavior or ordering. Added confirmed `Download Season`; each eligible episode is queued independently and duplicate records are skipped by existing stable provider/content identity.
- Added season summaries and provider/show/season-scoped pause, resume, cancel-remaining, and confirmed delete-season controls in Downloads. Individual episode Play/Delete controls remain available. Media3 remains capped by existing `MAX_PARALLEL_DOWNLOADS`.
- Downloads library now separates Movies and TV Shows, retains individual episode rows, and shows show title, season/episode numbers, progress, status, and season aggregate counts.
- Room upgraded additively from v8 to v9. `MIGRATION_8_9` adds `contentType`, `showId`, `showTitle`, `seasonNumber`, and `episodeNumber`; old movie rows default to `contentType='Movie'`. No provider foreign key or cascade. Exported `9.json`; migration instrumentation added but not executed because physical-device access was prohibited for this phase.
- Completed episodes use existing cache-only offline playback path; no remote fallback. Catalogue refresh/provider deletion cannot cascade-delete offline records. Live TV download/recording remains absent.
- Formats unchanged: progressive MP4/M4V/compatible MKV only; HLS, DASH, DRM, and Live TV remain blocked.
- Validation: full JVM **2,087/2,087 PASS**; `lintDebug`, `assembleDebug`, `assembleLocal`, `assembleUitest`, `assembleUitestAndroidTest`, and `git diff --check` PASS. No physical device accessed; TV/phone/Fire TV focus and real episode-transfer acceptance remain pending.
- Branch/HEAD remain `codex/dev-rescue-bridge` / `ce075929c8b67a71c404bd86ee69437161224532`. Protected updater manifest remains `AB1963BA44FBFDAFDC37EC60C6DADBDCF1D53E59F153CABE9E882026D83A94BB`. Nothing staged, committed, pushed, merged, released, uninstalled, or data-cleared.

## 2026-10-20 - Offline Downloads V1 Phase 3 Sony-TV validation (uncommitted)

- Continued on `codex/dev-rescue-bridge` at `ce075929c8b67a71c404bd86ee69437161224532`. Samsung S22 was explicitly excluded and untouched; only authorised Sony `BRAVIA 4K VH22` at `192.168.1.49:5555` was accessed.
- Confirmed the Phase 2 UITEST fixture authorised UI eligibility only; it supplied no downloadable media. Added an exact UITEST-source resolver for the existing authorised fixture. Debug, Local, and Release builds retain the production repository resolver and deny-by-default eligibility policy.
- Used Blender's public sample `Cycles_3.0_viewport_interactivity.mp4` as controlled non-DRM media: `23,367,080` bytes, SHA-256 `312B0B0853B673EDF729A9D33DF51C91B1881B3E1ED66F1C7B7C225CDB84F027`. Served outside the repository by a temporary localhost HTTP server with byte-range support and throttling; Sony reached it only through temporary ADB reverse. TV network settings were not changed. Server and reverse mapping were removed after testing.
- Found and fixed a real progress defect: Media3 change callbacks did not continuously persist transfer progress, leaving Room/UI near `8,192` bytes until completion. `OfflineMovieDownloadRepository` now polls active Media3 downloads every `500 ms` and persists only changing active progress. API requests, matching, and playback behavior remain unchanged.
- Decoupled download source resolution from `MoviesRepository` behind `OfflineDownloadSourceResolver`, enabling the exact UITEST fixture without allowing blanket production downloads. Media3 persisted requests still use opaque `watchio-offline` URIs and empty request data; source URL and headers remain transient.
- Added sequential Sony end-to-end instrumentation covering actual transfer/progress, pause, process restart, unreachable-source failure, range resume/retry, duplicate prevention, completion, cache-only playback, seek, offline app restart reconciliation, delete/storage reclamation, and partial-download cancellation. Final result: **6/6 PASS**.
- Offline proof: fixture server was stopped and ADB reverse removed before a fresh instrumentation process created cache-only ExoPlayer playback. Player reached `STATE_READY`, seeked to midpoint, advanced position, and reported no error. No upstream/network fallback exists for offline media.
- Room v7 to v8 migration: **PASS** on Sony. Downloads Compose/UI actions: **2/2 PASS** after correcting a test-only host defect by replacing hostless `createComposeRule` with explicit `ComponentActivity`. Home Downloads navigation/Back: **1/1 PASS**. Movies repository/player regressions: **9/9 PASS**. Final focused non-transfer connected set: **13/13 PASS**.
- Full validation: JVM **2,083/2,083 PASS**; `lintDebug`, `assembleDebug`, `assembleLocal`, `assembleUitest`, `assembleUitestAndroidTest`, and `git diff --check` PASS.
- Controlled physical storage exhaustion used repository tests only; physical storage was not filled. Provider removal/catalogue refresh independence are covered architecturally and by automated tests; no real provider account was removed. Production IPTV content and credentials were not used.
- Remaining limitation: S22/phone acceptance was excluded by user instruction. Movie-details-to-download initiation was validated by UI/unit wiring plus Sony engine tests, not by manually selecting a production catalogue movie. Release consideration is reasonable after phone acceptance if phone support is required.
- Protected updater manifest remains `AB1963BA44FBFDAFDC37EC60C6DADBDCF1D53E59F153CABE9E882026D83A94BB`. Nothing staged, committed, pushed, merged, released, uninstalled, or data-cleared. Existing provider data and recovery evidence remain preserved.

## 2026-10-20 - Offline Downloads V1 Phase 2 (uncommitted)

- Continued on `codex/dev-rescue-bridge` at `ce075929c8b67a71c404bd86ee69437161224532`; preserved Phase 1, Automatic Content Sync V1, Sports V6.5.5, recovery assets, existing app data, and untracked evidence.
- Replaced the Home `Coming Soon` tile in place with `Downloads`, retaining its dimensions, navigation position, touch action, D-pad behavior, and Back restoration.
- Added a responsive Downloads library with active/completed sections, poster/title/size/status/progress, pause/resume/retry/cancel, confirmed delete, completed-only Play, and clear empty/error states.
- Added Movie Details download status/action without removing Play, Trailer, or Favourite. Actions wrap on narrow layouts. Duplicate requests are rejected.
- Production eligibility remains deny-by-default. Only the exact isolated UITEST fixture (`watchio-uitest-download-provider` / `watchio-uitest-authorized-movie`) is authorised for UI validation. Format support remains authorised non-DRM progressive MP4/M4V and compatible MKV; HLS/DASH remain unsupported.
- Completed offline items use the existing fullscreen Media3 player through cache-only playback. There is no remote fallback and no catalogue/provider dependency. Credential-bearing URLs remain transient and are not persisted or displayed.
- Fixed a Phase 2 Sony-TV layout defect found during physical validation: the unconstrained Back button consumed the header row width. The Back control is now bounded and the Downloads header receives remaining width.
- Fixed the recurring `CatalogAutoRefreshPhase2Test` full-suite coroutine cleanup failure by giving DataStore each test's managed `backgroundScope`; production sync behavior is unchanged.
- Validation: focused download/player JVM tests PASS; full JVM **2,083/2,083 PASS**; `lintDebug`, `assembleDebug`, `assembleLocal`, `assembleUitest`, `assembleUitestAndroidTest`, and `git diff --check` PASS.
- Authorised Sony `BRAVIA 4K VH22` only: in-place debug and isolated UITEST replacement installs PASS with data preserved. Downloads/Home/Room migration tests **4/4 PASS**; Movies repository/player tests **9/9 PASS**; focused connected total **13/13 PASS**. Home Downloads tile, responsive empty library, D-pad/OK Back, and Home restoration were physically observed. Evidence is under `evidence/offline-downloads-phase2-tv-*.png` and remains untracked.
- Gradle `connectedUitestAndroidTest` could not launch because the Windows UTP device profile writer reported `Invalid file path`; direct AndroidJUnitRunner testing was used. No real media transfer or offline movie playback occurred, so end-to-end download/offline playback remains **NOT VERIFIED** for Phase 3. Samsung S22 was offline and untouched.
- Protected updater manifest remains `AB1963BA44FBFDAFDC37EC60C6DADBDCF1D53E59F153CABE9E882026D83A94BB`. Nothing staged, committed, pushed, merged, released, uninstalled, or data-cleared.

## 2026-10-19 - Offline Downloads V1 Phase 1 (uncommitted)

- Baseline: `codex/dev-rescue-bridge` at `ce075929c8b67a71c404bd86ee69437161224532`. Existing Automatic Content Sync V1 work, Sports V6.5.5, recovery assets, and untracked evidence preserved.
- Added persistent Media3 `DownloadManager`/`DownloadService` backed by `SimpleCache` under `context.noBackupFilesDir/offline-media/`. Queue supports pause, resume, retry, cancel, removal, restart recovery, and Room/Media3 index reconciliation.
- Added deny-by-default eligibility policy. Only explicitly authorised, non-DRM progressive MP4/M4V and MKV content qualifies. HLS/DASH remain unsupported.
- Sensitive provider URLs and headers are resolved transiently by `ResolvingDataSource`. Room, `DownloadRequest`, cache keys, filenames, notifications, and logs contain only opaque download IDs and non-secret metadata.
- Added storage reserve checks (minimum 128 MiB or 5% of total storage), unknown-size allowance, and safe storage-exhaustion state mapping.
- Upgraded Room v7 to v8 with additive `MIGRATION_7_8`; added independent `offline_downloads` metadata table with no provider foreign key or cascade. Exported schema `8.json`.
- Extended shared Media3 player source model for unchanged remote playback, local-file playback, and cache-only offline playback. Completed downloads can play without provider/catalogue lookup.
- Added `OfflineDownloadPolicyTest`, `PlaybackMediaSourceTest`, and `OfflineDownloadsMigrationTest`. Migration test compiles but was not executed because physical-device installation/testing was prohibited.
- Validation: focused download/player JVM tests PASS; full JVM produced 2,075/2,075 PASS during initial combined run. Later full reruns exposed one pre-existing/flaky `CatalogAutoRefreshPhase2Test.automaticContentRefreshSettingDefaultOnAndDisablesAutoRefreshWhenOffPreservingManualAndEpg` coroutine-cleanup failure in Local and UITEST variants; both isolated reruns PASS. `lintDebug`, `assembleDebug`, `assembleLocal`, `assembleUitest`, `assembleUitestAndroidTest`, and `git diff --check` PASS.
- Protected updater manifest SHA-256 remains `AB1963BA44FBFDAFDC37EC60C6DADBDCF1D53E59F153CABE9E882026D83A94BB`. No device access, staging, commit, push, merge, branch change, release, download execution, uninstall, or data clearing.

## Latest Authoritative State - Sports V6.5.5

This section is current. Older V6.5.2-V6.5.4 defects and investigations below are historical engineering records. They are resolved or superseded where stated by the V6.5.5 validation evidence.

| Item | Current status |
|---|---|
| Sports V6.5.5 implementation | **COMPLETE** |
| Git implementation commit | **COMPLETE - LOCAL ONLY**: `c23904e1832012aa3a4edaed49fc1e6c532f76eb` |
| Branch | `codex/dev-rescue-bridge` |
| Commit topology | One parent: `9fb917427c4fe6420fe96c9a2fbff94fdfeededf` |
| Approved implementation tree | `2a2d1f6a642eea6b63e351bc61f0e4a53aa11eb4` |
| GitHub push | **PENDING USER APPROVAL** |
| S22 physical navigation acceptance | **15/15 PASS** |
| Connected instrumentation | **45/45 PASS** |
| Sports Compose | **35/35 PASS** |
| JVM | **1,943/1,943 PASS** |
| Lint and APK build gates | **PASS** |
| Git integrity | **PASS** |
| BRAVIA | **NOT ACCESSED** |

The 15/15 physical S22 navigation acceptance belongs to the validated navigation implementation. The later APK containing Compose-test corrections was not independently subjected to all 15 physical navigation trials. The approved Git implementation tree matches the validated integration snapshot. No new physical testing is claimed by this documentation update.

## 2026-10-19 - Automatic Content Sync V1 — Phase 3 (uncommitted)

- Baseline verified on `codex/dev-rescue-bridge` at `ce075929c8b67a71c404bd86ee69437161224532` (`origin/dev` at `ce075929c8b67a71c404bd86ee69437161224532`, `origin/main` untouched at `9fb917427c4fe6420fe96c9a2fbff94fdfeededf`). All Phase 1 and Phase 2 uncommitted changes, all 738 original untracked evidence files, recovery references/backups, and protected updater manifest `native-android/update/update.json` (`AB1963BA44FBFDAFDC37EC60C6DADBDCF1D53E59F153CABE9E882026D83A94BB`) were preserved.
- Implemented silent catalogue updates across Live TV, Movies, Series, and TV Guide when background sync discovers new content (`CatalogRefreshCoordinator.updates`):
  - `LiveTvViewModel`: Added `refreshSilently()`, preserving `selectedCategory`, `selectedChannel`, `browsedChannel`, search query, favorites, and filters without showing loading screens or invoking `playerManager.load()`. Active playback is preserved continuously even if the playing channel is removed from the updated provider snapshot.
  - `MoviesViewModel`: Observes `ContentType.Movie` events. Added `refreshSilently()`, preserving category selection, search queries, filters, pagination depth, and open details modal (`detailsState.details`) without triggering loading overlays or interrupting movie playback. Replaced hardcoded `Dispatchers.Default` with injectable `defaultDispatcher`, and updated `MoviesRepository` to use injectable `ioDispatcher`.
  - `SeriesViewModel`: Observes `ContentType.Series` events. Added `refreshSilently()`, preserving category selection, search, pagination depth, open series details modal, and selected season/episode where still valid. Preserves detail-cache without unnecessary full refetches. Replaced hardcoded `Dispatchers.Default` with injectable `defaultDispatcher`, and updated `SeriesRepository` to use injectable `ioDispatcher`.
  - `TvGuideViewModel`: Observes `ContentType.Live` events. Added `refreshSilently()`, reloading channels and programs while preserving selected category, channel, and preview playback.
  - `WatchioNativeApp.kt`: Wired `container.catalogRefreshCoordinator` into `LiveTvViewModel`, `MoviesViewModel`, `SeriesViewModel`, and `TvGuideViewModel`.
  - Sports & TV Guide protection: Preserved all Sports V6.5.5 navigation and playback protections. Invalidation of Sports channel matching cache is handled via `SportsMatchCache` / `SportsRepository` invalidations on committed updates.
  - Provider switching safety: Handled in `refreshSilently()` — updates are only applied if the event provider ID matches the active provider ID. Stale events from previously selected providers or out-of-order reloads are ignored.
- Compose list/grid stability: Ensured stable item keys are retained in Live TV, Movies, Series, and TV Guide, preserving D-pad focus, scroll positions, search query inputs, and playback states without focus jumps.
- Validation: Added targeted test suite `CatalogSilentUiPhase3Test` (7/7 PASS: Live TV channel updates without playback interruption, playing channel preservation if removed from catalogue, Movies category/pagination preservation, Movies details modal preservation, Series category/details preservation, unchanged catalogue no-op emission, and stale provider switching isolation).
- Full Windows JVM suite **2,051/2,051 PASS** (`511` Debug + `511` Local + `511` Release + `518` UITEST; `0` failures, `0` errors); `lintDebug` **PASS** (`0` errors, `29` existing warnings); `assembleDebug`, `assembleLocal`, `assembleUitest`, and `assembleUitestAndroidTest` **PASS**.
- Room schema remains v7 with `MIGRATION_6_7` untouched; no physical device accessed; nothing staged, committed, pushed, or merged.

## 2026-10-19 - Automatic Content Sync V1 — Phase 2 (uncommitted)

- Baseline verified on `codex/dev-rescue-bridge` at `ce075929c8b67a71c404bd86ee69437161224532` (`origin/dev` at `ce075929c8b67a71c404bd86ee69437161224532`, `origin/main` untouched at `9fb917427c4fe6420fe96c9a2fbff94fdfeededf`). All Phase 1 uncommitted changes, all 738 original untracked evidence files, recovery references/backups, and protected updater manifest `native-android/update/update.json` (`AB1963BA44FBFDAFDC37EC60C6DADBDCF1D53E59F153CABE9E882026D83A94BB`) were preserved.
- Implemented `CatalogAutoRefreshScheduler` (`data/refresh/CatalogAutoRefreshScheduler.kt`) using lifecycle-aware Kotlin coroutines and Phase 1 `CatalogRefreshCoordinator`:
  - Waits `3_000L` ms after Home becomes ready (`onHomeReady`) before checking the active provider while displaying cached content immediately without blocking overlays or full-screen spinners.
  - Evaluates section staleness from successful refresh timestamps (`observeSectionRefreshEpochMs` / `lastRefreshAtEpochMs`) with defaults: Live TV `2 hours`, Movies `6 hours`, Series `6 hours`.
  - Runs lightweight staleness checks every `15 minutes` while foregrounded (`FOREGROUND_CHECK_INTERVAL_MS`), suspends periodic checks when backgrounded (`onAppBackgrounded`), checks on app resume (`onAppForegrounded`) with a `15-minute` resume attempt cooldown (`RESUME_ATTEMPT_COOLDOWN_MS`), prevents duplicate startup jobs on activity recreation, and checks newly selected providers on provider switch while ignoring inactive providers.
  - Consolidates M3U automatic refresh into a single full-provider download and parse pass per refresh cycle.
  - Defers automatic catalogue refresh whenever playback is active (`isActivePlaybackForRefreshDeferral` and `isPlaybackRouteForAutoRefreshDeferral`: Live TV, embedded Live TV, fullscreen content, movies, series episodes, or Sports streams) and re-evaluates deferred refresh when playback ends without interrupting ExoPlayer or navigation.
  - Skips automatic requests when offline (`AndroidNetworkConnectivityChecker`), tracks failed attempts separately (`SectionFailureState`) without advancing successful refresh timestamps or clearing cached content, and enforces bounded exponential retry backoff (`60s` to `15m`) plus HTTP 429 `Retry-After` (`ProviderRateLimitException` / `HttpException`, up to `60m`).
- Added persisted `Automatic Content Refresh` setting (`ON` / `OFF`, default `ON` / `true`) in `SettingsRepository`, `WatchioSettingsRepository` (`automatic_content_refresh_enabled`), `SettingsViewModel`, and `EpgSettingsContent` (`WatchioNativeApp.kt`), disabling automatic catalogue refresh when `OFF` while preserving manual catalogue refresh and existing EPG refresh functionality.
- Validation: `CatalogAutoRefreshPhase2Test` 9/9 PASS and `CatalogRefreshPhase1Test` 11/11 PASS; full Windows JVM suite **2,023/2,023 PASS** (`504` Debug + `504` Local + `504` Release + `511` UITEST; `0` failures, `0` errors); `lintDebug` **PASS** (`0` errors, `29` existing warnings); `assembleDebug`, `assembleLocal`, `assembleUitest`, and `assembleUitestAndroidTest` **PASS**.
- Phase 3 silent UI list updates not enabled yet; no playback navigation changes; Room schema remains v7; no physical device accessed; nothing staged, committed, pushed, or merged.

## 2026-10-19 - Automatic Content Sync V1 — Phase 1 (uncommitted)

- Baseline verified on `codex/dev-rescue-bridge` at `ce075929c8b67a71c404bd86ee69437161224532` (`origin/dev` at `ce075929c8b67a71c404bd86ee69437161224532`, `origin/main` untouched at `9fb917427c4fe6420fe96c9a2fbff94fdfeededf`). `git fsck --full --no-reflogs` reported only the eight previously documented dangling objects. All 738 untracked evidence files and recovery refs/backups were preserved; protected updater manifest `native-android/update/update.json` remained `AB1963BA44FBFDAFDC37EC60C6DADBDCF1D53E59F153CABE9E882026D83A94BB`.
- Implemented `CatalogRefreshCoordinator` (`data/refresh/CatalogRefreshCoordinator.kt`) with per-provider concurrency protection, section/full-provider lock coordination, manual/automatic request coalescing (`RefreshTrigger`), structured `CatalogRefreshResult` (`Success` with `RefreshStatus.Updated`/`RefreshStatus.Unchanged`, `Skipped`, `Failure`), `getOrThrow()` manual compatibility, and `updates: SharedFlow<CatalogUpdateEvent>` for silent catalogue update notifications.
- Consolidated M3U section and provider refreshes through `CatalogRefreshCoordinator` into a single download and parse pass.
- Fixed `SeriesDao.replaceSeriesWithDiff` (`core/database/CatalogDaos.kt`) to diff/merge retained parent `SeriesEntity` rows without deleting/reinserting unchanged series or cascading away cached `seasons`/`episodes`, while chunking obsolete `DELETE` and changed `UPSERT` batches by `SQLITE_MAX_BIND_PARAMS = 500`, preserving detail-enriched fields when detail cache is fresh, and invalidating detail freshness (`updatedAtEpochMs = 0L`) when Xtream `last_modified` advances. Room schema remains v7 with `MIGRATION_6_7` untouched.
- Hardened `XtreamRepository`, `M3uRepository`, `M3uParser`, and `SeriesRepository` against failed, malformed, and suspicious empty catalogue responses when cached content exists, while allowing legitimate empty initial catalogues, keeping refresh timestamps tied to committed refreshes, preserving login UI state during background refreshes, and invalidating `SearchRepository` and `SportsRepository`/`SportsMatchCache` per-provider caches on committed updates.
- Validation: `CatalogRefreshPhase1Test` 11/11 PASS; full Windows JVM suite **1,987/1,987 PASS** (`495` Debug + `495` Local + `495` Release + `502` UITEST; `0` failures, `0` errors); `lintDebug` **PASS** (`0` errors, `29` existing warnings); `assembleDebug`, `assembleLocal`, `assembleUitest`, and `assembleUitestAndroidTest` **PASS**.
- No automatic scheduler enabled yet; no playback or navigation UI changes; no physical device accessed; nothing staged, committed, pushed, or merged.

## 2026-10-17 - Sports V6.5.3 S22 physical validation (FAIL)

- Authorised Samsung S22 test device reconnected through Android Studio wireless ADB. Model `SM-S901B` verified; no other device was accessed.
- Installed `app-debug.apk` in place with `adb install -r`: PASS. APK SHA-256 `FB6F71FA405324E1976B0BC510A4466537D8904930E3E369747C5518F7DABA9E`, 32,060,846 bytes. Package remained `com.iamskorpz.watchioiptv.debug`, version `0.1.7-debug` / code 20. Original `firstInstallTime` remained `2026-09-14 23:02:57`; provider/session remained visible.
- Connected isolated UITEST run: 40/45 PASS, 5 FAIL. `LivePlaybackNavigationComposeTest` passed 10/10. `SportsScreenComposeTest` passed 30/35; failures remained `unavailableLiveFixtureShowsDisabledNoChannelAction`, `refreshActionSupportsDpadEnter`, `candidatePlayInvokesExistingChannelCallback`, `dpadTraversalMovesAcrossCompetitionFilters`, and `broadcasterTeamAndFixtureChannelsUseSeparateCompactGroups`.
- Physical Sports regression setup passed: fixtures loaded; Aston Villa FC vs Manchester City FC appeared for 24 October; Sports offered `CHOOSE CHANNEL`; candidate dialog showed `Aston Villa - EPL Premier League` as `TEAM CHANNEL - UNVERIFIED`; Media3 playback initialized. Active provider/session remained present.
- Hidden-controls rapid double-Back: FAIL on first valid trial. Fullscreen controls were hidden before input. Result was Watchio Home, not restored Sports. This reproduces the navigation defect at a less severe destination than the previous launcher exit, but still fails required behavior.
- Four later scripted loop rows were invalid because the first failure changed navigation state; they are discarded and not counted as trials. Per instruction to stop on failure, visible-controls 0/5, normal Back 0/5, and Live TV regression remain PENDING.
- No current-session Watchio fatal exception or ANR was found. Later launcher/settings UI records came from invalid follow-on inputs after setup was lost, not valid Sports trials.
- V6.5.3 physical decision: FAIL. Automated harness still does not reproduce physical Back ownership/order. Do not commit or describe this fix as accepted.
- No uninstall, data clear, credential change, source-code change during validation, staging, commit, push, release, or deployment occurred. Protected updater manifest remains unchanged.

## 2026-10-17 - Sports V6.5.3 S22 validation attempt (device unavailable)

- Fresh testing approval received for the authorised Samsung S22 test device, model `SM-S901B`.
- Device preflight failed: approved serial was not present after ADB daemon startup and one read-only `adb devices -l` retry. Only `emulator-5554` appeared, in `offline` state; it was not accessed.
- Per authorization instructions, testing stopped before package inspection, installation, launch, instrumentation, or interaction.
- APK installation, connected instrumentation, five hidden-controls rapid double-Back tests, five visible-controls rapid double-Back tests, five normal Back tests, and regression checks remain PENDING.
- No application data, provider accounts, credentials, devices, source code, Git state, release, or deployment was modified by this validation attempt.

## 2026-10-17 - Sports V6.5.3 rapid Back transition ownership (uncommitted)

- Git recovery preflight passed on `codex/dev-rescue-bridge` at `9fb917427c4fe6420fe96c9a2fbff94fdfeededf`. `git fsck --full --no-reflogs` reported only the eight previously documented dangling objects; no missing, corrupt, or broken objects.
- Root cause: the fullscreen destination's `BackHandler` is disposed before the restored Sports destination's `BackHandler` is attached. A second physical Back arriving in that NavHost transition gap bypasses both destination-owned callbacks and reaches the Activity fallback. The existing origin guard was valid but had no registered callback capable of consuming the event during that gap.
- Added a root-scoped `OnBackPressedCallback` transition catcher in `WatchioNativeApp.kt`. Destination callbacks retain priority. The catcher consumes only the already-armed, origin-scoped trailing Back during the existing 250 ms protection window; otherwise it temporarily disables itself and delegates to the current destination or normal Activity fallback. No timeout increase, navigation redesign, or permanent Back block was added.
- Added JVM regression coverage for a rapid Back received without an origin handler, one-shot consumption, and expiry/delegation of a later deliberate Back.
- Focused `LivePlaybackCloseGuardTest`: PASS. Full JVM suite: 1,931/1,931 PASS across Debug, Local, Release, and UITEST. `lintDebug`: PASS with 0 errors and the existing 29 warnings. `assembleDebug`, `assembleUitest`, `assembleUitestAndroidTest`, and `git diff --check`: PASS.
- Connected instrumentation and Samsung S22 physical validation: PENDING. Current task requires fresh user approval before any device access, installation, or interaction. No device was accessed.
- Existing five `SportsScreenComposeTest` device failures remain PENDING fresh connected execution; source compiles, but no device pass is claimed.
- Files changed by V6.5.3: `native-android/app/src/main/java/com/iamskorpz/watchioiptv/ui/WatchioNativeApp.kt`, `native-android/app/src/test/java/com/iamskorpz/watchioiptv/LivePlaybackCloseGuardTest.kt`, and this existing handoff.
- Protected updater manifest remains `AB1963BA44FBFDAFDC37EC60C6DADBDCF1D53E59F153CABE9E882026D83A94BB`. Provider accounts, app data, Room v7, Media3, signing, remotes, branches, and existing Sports changes were preserved. Nothing staged, committed, pushed, released, installed, or deployed.

## Mandatory agent standards

Before any analysis, edit, build, test, installation, or device access, read and follow root [`WATCHIO_AGENT_STANDARDS.md`](WATCHIO_AGENT_STANDARDS.md) and root [`AGENTS.md`](AGENTS.md) completely. The standards define Caveman source verification, concise communication, protected project state, explicit device permission, honest acceptance reporting, Git/release approval boundaries, and required handoff updates.

## 2026-10-16 - Coding agent standards (documentation only)

- Added root `WATCHIO_AGENT_STANDARDS.md` with mandatory session-start checks, verified Caveman source/install rules, token-efficient communication, protected identity/data controls, narrow-change rules, explicit device permission, honest `PASS`/`FAIL`/`PENDING` reporting, Git/release approval boundaries, and handoff requirements.
- Linked the standards from root `AGENTS.md` and this handoff without removing existing content.
- Repository verified as `IAMSKORPZ/Watchio-IPTV`, active rescue worktree, branch `codex/dev-rescue-bridge`, HEAD `9fb917427c4fe6420fe96c9a2fbff94fdfeededf`, origin `https://github.com/IAMSKORPZ/Watchio-IPTV.git`.
- Current state after documentation edits: 47 tracked status entries, 752 untracked files (including the new standards file), 0 staged files.
- Protected manifest SHA-256 verified unchanged: `AB1963BA44FBFDAFDC37EC60C6DADBDCF1D53E59F153CABE9E882026D83A94BB`.
- Documentation inspection/link checks: PASS. `git diff --check`: PENDING because Git reported missing object `7a3b970dcb8bf162398dc72aef7f9db120c3a751`; no repair attempted because this task forbids destructive or unrelated repository operations.
- Product code changed: NO. Builds/tests run: NO. Devices accessed: NO. Caveman installed/changed: NO. Staged/committed/pushed/released/deployed: NO.

## Historical Current-State Snapshot - 2026-10-15

This section records the project state on 2026-10-15. It no longer overrides the latest authoritative state above.

### Repository state

| Item | Verified value |
|---|---|
| Canonical repository | `IAMSKORPZ/Watchio-IPTV` |
| Origin | `https://github.com/IAMSKORPZ/Watchio-IPTV.git` |
| Active worktree | Rescue worktree containing this file |
| Active branch | `codex/dev-rescue-bridge` |
| HEAD | `9fb917427c4fe6420fe96c9a2fbff94fdfeededf` |
| `origin/dev` | `9fb917427c4fe6420fe96c9a2fbff94fdfeededf` |
| `origin/main` | `9fb917427c4fe6420fe96c9a2fbff94fdfeededf` |
| Latest commit | `Record Watchio IPTV v0.1.7 release` |
| Modified tracked files | 47 |
| Untracked files | 751 (`git ls-files --others --exclude-standard`) |
| Collapsed `git status --short` entries | 545 |
| Staged files | 0 |
| Working tree | Intentionally dirty; preserve every tracked change and untracked evidence file |

Counts are a verified snapshot. Recalculate before future work. Never delete files to restore these numbers.

### Current acceptance status

| Area | Result | Current fact |
|---|---|---|
| Sports V6.2 | IMPLEMENTED / LOCALLY VALIDATED | Matching moved off Main; provider indexes/caches and compact controls added |
| Sports V6.3 | IMPLEMENTED | UK broadcaster and EPL matching foundation; physical pass exposed missing team candidates and Back failure |
| Sports V6.4 | IMPLEMENTED | Real catalogue patterns identified; physical team candidates still absent |
| Sports V6.5 | IMPLEMENTED | Complete active-provider catalogue now feeds Sports; EPG optional for discovery |
| Sports V6.5.1 | FAILED PHYSICALLY | Rapid Back returned to Home |
| Sports V6.5.2 | **FAILED PHYSICALLY** | Rapid hidden-controls Back failed 0/5 and exited Watchio to Samsung launcher |
| Normal Sports Back | PASS | Returns to Sports with date/filter context |
| EPL matching | PASS | Newcastle and Aston Villa team channels found as unverified/POSSIBLE |
| Local JVM suite | PASS | 1,923/1,923 |
| Lint | PASS WITH WARNINGS | 0 errors and 29 warnings; never claim zero warnings |
| Navigation instrumentation | PASS | 10/10 |
| Sports instrumentation | FAIL | 30/35; five failures remain |
| Public stable | UNCHANGED BY SPORTS | v0.1.7 |
| Next task | SPORTS V6.5.3 | Diagnose physical Back dispatch and fix five Sports Compose failures |

Do not describe Sports V6.5.2 as stable, accepted, or ready to commit.

## Sports V6.2 through V6.5.2 progression

### Sports V6.2 — performance and compact layout

- Moved expensive matching, normalization, EPG indexing, and catalogue work off Main.
- Added provider-scoped channel indexing and match-cache reuse.
- Preserved date-switch cancellation and persistent V6 caches.
- Added compact date controls and horizontally scrollable competition chips.
- Reduced control-stack height so fixtures start higher.
- Local gates passed. Physical S22 lag and row-count improvement were not yet proven.

### Sports V6.3 — UK broadcaster and EPL foundation

- First S22 acceptance confirmed fixture loading and UK broadcaster matching.
- EPL team channels were not detected physically.
- Sports player Back navigation failed.
- Added EPL category/team matching with conservative aliases.
- Separated UK broadcaster and EPL team-channel groups.
- EPG remained mandatory for `VERIFIED`; team-name evidence remained `POSSIBLE`.

### Sports V6.4 — real provider discovery

- Inspected the preserved provider catalogue snapshot read-only.
- Found 178 live categories and approximately 11,055 channels.
- Identified `UK | EPL HUB` and `<team> - EPL Premier League` patterns.
- Expanded EPL category recognition and safe team/fixture parsing.
- Added separate broadcaster, team-channel, and match-specific groups.
- Physical V6.4 testing still failed to display EPL team candidates.

Evidence:

- [Provider discovery report](evidence/sports-v64-provider-discovery/SPORTS_PROVIDER_DISCOVERY.md)
- [V6.4 S22 evidence](evidence/sports-v64-s22-acceptance/)

### Sports V6.5 — complete provider catalogue pipeline

- Root cause: Sports depended on a TV Guide-derived projection instead of the complete provider catalogue.
- `TvGuideRepository.liveCatalogueForProvider` now supplies the complete active-provider live catalogue.
- EPG remains optional for discovery and required for verification.
- Team channels without EPG rows can reach matching.
- Sports match-cache model/fingerprint advanced to 65.
- Removed duplicate player-local Back ownership.

Physical result:

- `UK | EPL HUB` recognized.
- Newcastle and Aston Villa EPL team channels found.
- UK broadcaster group worked.
- Intermittent Back navigation escaped Watchio.
- Some streams were unavailable; availability did not count as verification.
- TV Guide playback remained unverified.

Evidence: [V6.5 S22 evidence](evidence/sports-v65-s22-acceptance/)

### Sports V6.5.1 — close guard and explicit origins

- Added `LivePlaybackCloseGuard` against duplicate player-close callbacks.
- Added explicit Sports, Live TV, and TV Guide origins.
- Added missing-stack restoration and corrected TV Guide route handling.
- Normal Sports Back passed, but rapid Back returned to Home.
- Live TV, Movies, and Series Back passed.
- Sports Compose instrumentation had six failures.

Evidence: [V6.5.1 S22 evidence](evidence/sports-v651-s22-acceptance/)

### Sports V6.5.2 — parent return guard

- Added parent-owned `LivePlaybackReturnBackGuard`.
- Intended to consume one trailing Back during a 250 ms window.
- Added navigation tests, D-pad refresh activation, and stale lazy-list/focus test updates.
- Preserved EPL matching, Media3, provider isolation, and origin restoration.

Physical result: **FAIL**.

- Rapid hidden-controls Back: 0/5 PASS.
- Measured request gaps: 111–201 ms.
- Every attempt exited Watchio to Samsung launcher.
- Normal Sports Back: PASS.
- EPL matching: PASS.
- Navigation instrumentation: 10/10 PASS.
- Sports instrumentation: 30/35 PASS.
- Combined connected result: 40/45 PASS.

Evidence:

- [V6.5.2 implementation report](evidence/sports-v652-navigation-fix/SPORTS_V652_NAVIGATION_FIX.md)
- [V6.5.2 lint report](evidence/sports-v652-lint-cleanup/SPORTS_V652_LINT_CLEANUP.md)
- [V6.5.2 S22 report](evidence/sports-v652-s22-acceptance/SPORTS_V652_S22_ACCEPTANCE.md)

## Current Sports functionality

Working and retained:

- Football fixtures, date selection, and competition filtering.
- Provider-scoped discovery from the complete active-provider catalogue.
- EPG-independent discovery with EPG-dependent verification.
- EPL HUB recognition and EPL team-channel matching.
- Separate UK broadcaster, team-channel, and match-specific groups.
- Candidate confidence/evidence labels and Media3 playback integration.
- Normal Sports playback return.
- Previously accepted Live TV, Movies, and Series playback returns.

Verified EPL fixture:

- Newcastle United FC vs Aston Villa FC.
- Premier League, 17 October 2026 at 17:30.
- Provider category: `UK | EPL HUB`.
- Channels: `Newcastle United - EPL Premier League` and `Aston Villa - EPL Premier League`.
- Both remain `TEAM CHANNEL - UNVERIFIED` and `POSSIBLE` without EPG proof.
- UK broadcaster example: `Sky Sports Main Event FHD`.

Never treat a playable stream, team name, or fixture metadata as verified broadcast evidence.

## Historical defect - rapid Back navigation

Reproduction:

1. Open Sports.
2. Select Newcastle United FC vs Aston Villa FC.
3. Open an EPL team channel.
4. Enter fullscreen player.
5. Wait approximately 900 ms.
6. Confirm controls are hidden.
7. Send two rapid Back presses.

Expected: return once to Sports and remain inside Watchio.

Actual: Watchio exits to Samsung launcher. Result: FAIL 0/5 with 111–201 ms request gaps.

The 250 ms parent guard failed physically. Do not increase its timeout without identifying the mechanism.

Sports V6.5.3 must investigate Android Back dispatch, `OnBackPressedDispatcher`, Compose `BackHandler`, NavHost lifecycle, destination transitions, Activity finishing, task-stack behavior, guard registration/disposal, and physical-versus-instrumentation ordering.

## Test discrepancy and remaining failures

- JVM: 1,923/1,923 PASS.
- Navigation instrumentation: 10/10 PASS.
- Sports instrumentation: 30/35 PASS.
- Physical rapid Back: 0/5 PASS.

Helper/navigation tests do not reproduce physical Android Back dispatch. Automated PASS is not physical proof.

Five Sports Compose failures remain:

- `unavailableLiveFixtureShowsDisabledNoChannelAction`
- `refreshActionSupportsDpadEnter`
- `candidatePlayInvokesExistingChannelCallback`
- `dpadTraversalMovesAcrossCompetitionFilters`
- `broadcasterTeamAndFixtureChannelsUseSeparateCompactGroups`

Investigate each. Do not ignore, remove, or weaken tests to obtain a passing count.

## Lint and latest validated build

- Original `lintDebug`: 63 warnings, 0 errors.
- Current `lintDebug`: 29 warnings, 0 errors.
- Resolved: 34 warnings.
- Remaining: 27 dependency/toolchain notices, one required HTTP IPTV compatibility warning, and one intentional landscape warning.
- Do not suppress warnings merely to claim zero.

Latest gates:

- Focused Sports/navigation: PASS.
- Full JVM: 1,923/1,923 PASS.
- `assembleDebug`, `assembleLocal`, `assembleUitest`, `assembleUitestAndroidTest`: PASS.
- `lintDebug`: PASS with 29 warnings.
- `git diff --check`: PASS.

Latest physical S22 APK:

- Package: `com.iamskorpz.watchioiptv.debug`.
- Version: `0.1.7-debug`; version code 20.
- SHA-256: `CDE52994BD71D844B82FBEC3D517F8D8A848F2A02B31D6DE442E7A4E0D45329E`.
- Installed in place; user/provider/session data preserved.
- Build is not physically accepted or stable.

## Football V7 roadmap — planned only

Potential providers: Sportmonks, API-Football/API-Sports, football-data.org, TheSportsDB, and OpenLigaDB.

Planned capabilities: Settings provider management, official signup links, user-supplied keys, secure storage, real connection tests, primary/fallback routing, capability detection, rate-limit handling, normalized fixtures/scores, metadata, and provider-aware caching.

Football V7 is not implemented. Verify current free-tier terms and coverage first. Never bundle private keys. Football metadata does not prove IPTV broadcast availability.

Do not begin Football V7 before the rapid Back defect is resolved unless the user explicitly changes priorities.

## Historical recommendation - Sports V6.5.3

1. Diagnose physical Back ordering at Activity/NavHost level.
2. Fix the root cause without another arbitrary timeout.
3. Resolve all five Sports Compose failures.
4. Preserve current EPL matching and confidence rules.
5. Run local validation first.
6. Obtain explicit device authorization before another install or physical test.

## Current protection rules

- Protected file: `native-android/update/update.json`.
- Required SHA-256: `AB1963BA44FBFDAFDC37EC60C6DADBDCF1D53E59F153CABE9E882026D83A94BB`.
- Native Android only. Room remains v7 with existing migrations. Media3 remains the only player engine.
- Preserve package/signing identities, accounts/provider isolation, Quick Login encryption, managed endpoints, active/switch-server behavior, Xtream behavior, user data, update mechanisms, and release channels.
- Never reset, rebase, clean, stash, discard, stage, commit, push, release, clear data, uninstall, modify MAIN/backend/website, or access devices without explicit authorization.
- Future device work must specify the exact authorized ADB serial.

> **READ THIS FILE COMPLETELY BEFORE MAKING ANY CHANGE.**

## Sports V2 Phase 1 — Completed 2026-10-03

Sports V2 Phase 1 is complete on `codex/dev-rescue-bridge`.

- Feature commit: `be3627b`
- Push target: `origin/dev`
- Starting baseline: `b84460df3ee5488340031ea13b01b417392d7391`
- Room schema: upgraded additively from v6 to v7
- Migration: `MIGRATION_6_7` creates only `sports_fixture_cache` and its indexes; existing provider, credential, catalogue, EPG, favourites, history, and settings data remain untouched.
- Domain: vendor-neutral fixture, team, competition, status, score, event, broadcast, provenance, freshness, and snapshot models under `feature/sports/v2`.
- Sources: capability-aware `FixtureSource` and `BroadcastSource` interfaces with typed success, no-data, rate-limit, authorization, availability, network, parse, and unsupported results.
- Cache: Room-backed normalized fixture cache keyed by `source + sourceFixtureId`, range replacement, freshness states, stale/expired offline fallback, and centralized TTL policy.
- football-data.org: new V2 adapter maps current response fields into V2 without changing the existing Sports path or SecretStore credential handling.
- Existing Sports UI: unchanged and still uses the original `SportsRepository`, `SportsViewModel`, `SportsScreen`, and `SportsChannelMatcher`.
- Validation: focused Sports V2 tests passed; full JVM suite passed with 1,495 executions across Debug, Local, Release, and UITEST; `lintDebug`, `assembleDebug`, `assembleUitest`, `assembleUitestAndroidTest`, and `git diff --check` passed.
- Migration device proof: `SportsCacheMigrationTest` passed 1/1 on authorized Samsung S22 using replacement installs only. Existing manual app/provider data was not cleared or uninstalled.
- Protected rescue manifest SHA-256: `AB1963BA44FBFDAFDC37EC60C6DADBDCF1D53E59F153CABE9E882026D83A94BB`.
- BRAVIA and AFTT: untouched.
- API-22/AFTT compatibility work remains PARKED in its separate worktree and must not be accidentally merged into DEV.

Intentionally not implemented: API-Football, SoccersAPI, TheSportsDB, Sportmonks, broadcaster matching, provider-channel matching V2, EPG verification V2, Sports UI redesign, live polling, or a Watchio backend.

Next planned Sports task: **SPORTS V2 PHASE 2 — API-FOOTBALL EXPERIMENTAL SOURCE**.

This `AGENT_HANDOFF.md` is the authoritative current handoff for the active rescue/dev worktree.

The older file:

```text
native-android/docs/AI_HANDOFF.md
```

is historical/stale for current development and **MUST NOT** override this file.

---

## Current Status At A Glance

| Area | Status | Current fact |
|---|---|---|
| Branch / Base | PASS | `codex/dev-rescue-bridge` at `9fb917427c4fe6420fe96c9a2fbff94fdfeededf`; `origin/dev` matches |
| Live TV NOW, NEXT & LATER | READY FOR REVIEW (UNCOMMITTED) | Programme info moved from channel rows to right-side EpgPanel. ChannelRow is compact (logo + number + name + star). EpgPanel shows pink NOW label, title, time range, progress bar, NEXT, LATER on channel highlight. Validated on S22. Uncommitted per user instruction. |
| DNS Login Removal | COMPLETE / PUSHED | Committed (`e44923f`) and pushed to `origin/dev` |
| Settings Gear Refinement | COMPLETE / PUSHED | Committed (`fa7c77b`) and pushed to `origin/dev` |
| Icon Redesign & Refinements | COMPLETE / PUSHED | Committed (`3789c5f`) and pushed to `origin/dev` |
| TV Guide / Player / EPG Categories | COMPLETE / PUSHED | Committed (`8dd6ff3`) and pushed to `origin/dev`; accepted by user |
| Tracked working tree | MODIFIED (UNCOMMITTED) | Feature implementation uncommitted for user review per explicit instruction |
| JVM tests | PASS | All unit tests pass across debug, local, release, uitest variants (`.\gradlew.bat test`) |
| Lint / build gates | PASS WITH WARNINGS | Latest `lintDebug` has 0 errors and 29 documented warnings; required builds pass |
| Android TV / BRAVIA | DEFERRED / UNTOUCHED | TV unavailable; `192.168.1.49:5555` untouched |
| Rescue bridge manifest | PROTECTED | SHA-256 `AB1963BA44FBFDAFDC37EC60C6DADBDCF1D53E59F153CABE9E882026D83A94BB` verified unchanged |
| Public stable | UNCHANGED BY SPORTS | `v0.1.7`; current Sports work remains uncommitted |
| Next update | BLOCKED | Sports V6.5.3 rapid Back root-cause investigation |

---

## Repository / Git State

| Item | Verified value |
|---|---|
| Worktree | Rescue worktree containing this file |
| Branch | `codex/dev-rescue-bridge` |
| `HEAD` | `9fb917427c4fe6420fe96c9a2fbff94fdfeededf` |
| `origin/dev` | `9fb917427c4fe6420fe96c9a2fbff94fdfeededf` |
| `origin/main` | `9fb917427c4fe6420fe96c9a2fbff94fdfeededf` |
| Latest commit subject | `Record Watchio IPTV v0.1.7 release` |
| Tracked working tree | 47 modified tracked files; uncommitted Sports/lint/handoff work |
| Untracked files | 751 files, including intentional evidence and new Sports sources/tests; preserve all |

Untracked `s22-*`, `tvguide-*`, `watchio-*` evidence files are intentional and **MUST NOT** be blindly staged, committed, cleaned, or deleted.

---

## Live TV NOW, NEXT & LATER — Completed Implementation (Uncommitted for Review)

### Architecture & Scope
1. **Core Domain & Models (`LiveTvModels.kt`):**
   - Extended `LiveTvNowNext` with timestamps and additional programme fields:
     - `nowStartEpochMs: Long?`, `nowEndEpochMs: Long?`
     - `nextStartEpochMs: Long?`, `nextEndEpochMs: Long?`
     - `laterTitle: String?`, `laterStartEpochMs: Long?`, `laterEndEpochMs: Long?`
     - Helper properties: `hasNow`, `hasNext`, `hasLater`, `hasAny`.

2. **EPG Matching & Deduplication (`EpgChannelMatcher.kt`, `TvGuideRepository.kt`):**
   - Extracted `EpgMatchIndex` into `com.iamskorpz.watchioiptv.data.epg.EpgMatchIndex` as a shared public class.
   - Refactored `TvGuideRepository` to use the shared index, avoiding duplicate matching logic.
   - Matches by exact EPG channel ID, sanitized name, alphanumeric name, and fuzzy matching while enforcing strict provider isolation.

3. **Pure Calculator (`EpgNowNextCalculator.kt`):**
   - Pure function `calculate(programmes, nowEpochMs)` with zero Android/database dependencies.
   - Filters valid programmes (`endEpochMs > startEpochMs`).
   - Identifies active `NOW` programme (`start <= now < end`), choosing the latest start time if overlaps exist.
   - Identifies `NEXT` programme (earliest programme strictly starting after current programme start, or after `now` if no current programme).
   - Identifies `LATER` programme (earliest programme strictly starting after `NEXT` programme start).
   - Computes progress fraction: `((now - start) / (end - start)).coerceIn(0f, 1f)`.
   - Handles gaps, out-of-order lists, single-programme schedules, and missing programmes gracefully.

4. **Batch Data Fetching (`LiveTvRepository.kt`):**
   - Added `nowNextForChannels(providerId, channels, nowEpochMs): Map<String, LiveTvNowNext>`.
   - Queries EPG channels once, matches IDs, and batches queries in chunks of 500 EPG channel IDs.
   - Runs on injected `CoroutineDispatcher` (defaults to `Dispatchers.IO`), allowing mock/test dispatchers.
   - `nowNext(channel, nowEpochMs)` reuses `nowNextForChannels` for consistency.

5. **State Management & Periodic Ticker (`LiveTvViewModel.kt`):**
   - Added `channelProgrammes: Map<String, LiveTvNowNext> = emptyMap()` to `LiveTvUiState`.
   - Implemented `loadChannelProgrammes(providerId, channels)` triggered on category selection, search filtering, EPG refresh, and initial load.
   - `startEpgTicker`: Refreshes `nowNext` and visible channel batch every 60 seconds.
   - Lifecycle safe: `channelProgrammesJob` cancelled on `leaveLiveTv()` and `pauseForBackground()`.

6. **UI Rendering & TV Accessibility (`LiveTvScreens.kt`):**
   - Passed `channelProgrammes` map and 1-based channel numbering to `ChannelRow`.
   - Redesigned `ChannelRow`:
     - Channel badge with logo, fallback number, and channel name.
     - **NOW** section: Bold title, start-end time (`HH:mm - HH:mm`), thin primary progress bar.
     - **NEXT** section: `NEXT` badge, formatted start time and title (`HH:mm • Title`).
     - **LATER** section: `LATER` badge, formatted start time and title (`HH:mm • Title`) (omitted if not available).
     - **Fallback**: "No programme information" displayed when no EPG match or programme data exists.
     - Accessibility & D-pad: The entire `ChannelRow` card remains the sole clickable/focusable item; inner text elements do not steal focus.
   - Updated `EpgPanel` and `ChannelOptionsDialog` to show formatted times and LATER programme.

### Validation Results
- **Unit Tests:**
  - `EpgNowNextCalculatorTest.kt`: 7 unit tests verifying normal sequence, end boundary, gaps, overlaps, missing programmes, later detection, and progress calculation. All passed.
  - `LiveTvBrowsingStateTest.kt`: Updated `FakeLiveTvRepo` to override `nowNextForChannels`. All passed.
  - `.\gradlew.bat test`: All 1187 unit tests passed across debug, local, release, uitest variants.
- **Lint:**
  - `.\gradlew.bat lintDebug`: 0 errors. Passed.
- **Compilation / Assembly:**
  - `.\gradlew.bat assembleDebug`: Passed.
- **Device Verification (Samsung Galaxy S22):**
  - Installed debug APK via ADB (`adb install -r app-debug.apk`).
  - Navigated to Live TV: Verified NOW with progress bar, NEXT with start time, LATER with start time, fallback on channels without EPG.
  - Switched categories: Verified programmes updated correctly.
  - Selected channel: Verified playback tuned smoothly.
  - Saved screenshots: `s22-live-now-next-channels.png`, `s22-live-now-next-category-changed.png`, `s22-live-now-next-playing.png`.
- **Rescue Manifest Protection:**
  - `native-android/update/update.json` SHA-256 `AB1963BA44FBFDAFDC37EC60C6DADBDCF1D53E59F153CABE9E882026D83A94BB` verified untouched.
- **Git State:**
  - Branch: `codex/dev-rescue-bridge`
  - All changes uncommitted in working tree for user physical review (no commits or push made).

---

## Theme Builder Phase 2 — Completed Implementation

Theme Builder Phase 2 is **COMPLETE / ACCEPTED / COMMITTED / PUSHED TO origin/dev**:

- **Commit SHA:** `2384698ea94ddea751a9ac896e28c7c9345822e2`
- **Commit Subject:** `Complete application-wide theme integration`
- **Scope:** 20 files changed, 633 insertions(+), 216 deletions(-)

### Accepted Architecture & Scope:

- **App-wide semantic theme integration:** All screens use semantic tokens (Home, Live, Movies, Series, Search, Sports, Settings, Notifications, Updates, TV Guide).
- **Shared/global components:** Page headers, cards, buttons, dialogs, modals, and lists consume active `WatchioTheme`.
- **Global background:** Normal decorative gradient/background lives at root `WatchioAppBackground`. Screen-level layers omit duplicate opaque backgrounds unless semantically required.
- **Transparent page headers:** `WatchioPageHeader` renders over global/artwork context without duplicate background bars.
- **Artwork-readable typography:** Detail headers for Movies and Series use dedicated `artworkTextPrimary` and `artworkTextSecondary` for high readability over posters/backdrops.
- **Independent Card / Panel / Control outline semantic roles:**
  - `CARD`: genuine media and library cards only (`cards.outlineWidthDp`).
  - `PANEL`: container surfaces only (`surfaces.outlineWidthDp`).
  - `CONTROL`: interactive buttons, search fields, chips, action items (`controls.outlineWidthDp`).
  - `FOCUS`: distinct focused state outline (`focus.outlineWidthDp`), independent of normal outlines.
- **Zero-width outline omission:** When an outline width is `0.dp`, `Modifier.border` is omitted entirely to prevent hairline borders.
- **Watchio Default invariants:** Normal Card, Panel, and Control outlines are `0.dp`. Focus styling remains distinct. Custom themes can independently customize outlines.
- **Player OSD:** Player controls and overlays use semantic player tokens; actual video pixels remain unthemed.
- **Blur rendering:** Intentionally deferred; not enabled.

---

## Validation Summary

### 1. Automated Gates (All Passed)

| Gate | Command | Result |
|---|---|---|
| JVM Tests | `.\gradlew.bat test` | PASS (1187 / 1187) |
| Lint | `.\gradlew.bat lintDebug` | PASS |
| Assemble Debug | `.\gradlew.bat assembleDebug` | PASS |
| Assemble Local | `.\gradlew.bat assembleLocal` | PASS |
| Assemble Uitest | `.\gradlew.bat assembleUitest` | PASS |
| Assemble Uitest Test | `.\gradlew.bat assembleUitestAndroidTest` | PASS |
| S22 Full Instrumentation | `.\gradlew.bat connectedUitestAndroidTest` | PASS (247 / 247 passed, 0 failed, 0 errors, 11m 53s) |
| Git whitespace/conflict check | `git diff --check` | PASS (clean exit 0) |

*Note on S22 Instrumentation History:* Earlier runs failed due to environmental instability (device screen timeout/lock, portrait rotation lock, and third-party background memory pressure). Once stabilized (screen stay-on, landscape locked, keyguard dismissed, heavy social apps force-stopped), the unchanged 247-test suite completed 100% clean on the authorised Samsung S22 test device. No test or production code modifications were needed.

### 2. S22 Physical Theme Builder Acceptance (All Passed)

- **Card-only:** Movie cards outlined (~2dp), Series cards outlined, library cards outlined, header controls unaffected, panels unaffected. PASS.
- **Panel-only:** Intended panels outlined (~2dp), cards unaffected (0dp), controls unaffected (0dp). PASS.
- **Control-only:** Intended controls outlined (~2dp), header controls outlined, cards unaffected (0dp), panels unaffected (0dp). PASS.
- **Focus:** Focus treatment remains clearly visible and distinct from normal outlines. PASS.
- **Light Theme Regression:** Series artwork header readable, Movie artwork header readable, Back icon visible with correct button contrast. PASS.
- **Watchio Default Restoration:** Watchio Default active. Normal card, panel, and control outlines absent. Zero hairline borders. Focus styling visible. PASS.

### 3. Android TV / BRAVIA Physical Acceptance

- **Status:** **DEFERRED / NOT COMPLETED**
- **Device:** `192.168.1.49:5555`
- **Rule:** Do NOT claim Android TV Theme Builder acceptance passed. TV is unavailable. Do NOT connect or query until user explicitly authorizes.

---

## Rescue Bridge Protection — Critical

> **RESCUE BRIDGE PROTECTION: `native-android/update/update.json` MUST NOT CHANGE.**

`native-android/update/update.json` intentionally rescues old public v0.1.1/v0.1.2 clients that mistakenly query the DEV updater endpoint. It advertises public stable `v0.1.4` while retaining `channel = dev`.

| Item | Value |
|---|---|
| Required SHA-256 | `AB1963BA44FBFDAFDC37EC60C6DADBDCF1D53E59F153CABE9E882026D83A94BB` |
| Genuine DEV backup | Preserved external security-backup location |

Do not restore, regenerate, reformat, replace, change channel, or merge-overwrite the rescue manifest.

---

## Public Stable Release

| Item | Value |
|---|---|
| Release | `v0.1.4` |
| Package | `com.iamskorpz.watchioiptv` |
| Version name | `0.1.4` |
| Version code | `17` |
| APK SHA-256 | `6354657B34B9B069C53AA44DD6C93EFEFEA2014C583FBCE423E7778118B58C05` |
| Signer SHA-256 | `8A:76:E2:0B:7C:B2:E1:68:12:F5:05:12:75:A3:D1:12:FC:FB:AB:7C:24:24:C5:E8:97:F5:58:87:6B:CC:6F:F0` |
| Release commit | `a0e5bafce943eebecbaeb03e0122ba7c2e0c62e5` |

Do not publish, rebuild, or modify the public stable release during active development.

---

## Package Identities & Signing

| Variant | Package | Purpose |
|---|---|---|
| PUBLIC | `com.iamskorpz.watchioiptv` | Production release |
| DEV | `com.iamskorpz.watchioiptv.debug` | Manual dev APK on real devices |
| LOCAL | `com.iamskorpz.watchioiptv.local` | Local build variant |
| UITEST | `com.iamskorpz.watchioiptv.uitest` | Isolated automated UI testing |
| UITEST TEST | `com.iamskorpz.watchioiptv.uitest.test` | Test runner instrumentation |

*Notice:* Do NOT use `com.watchioiptv.nativeapp.debug` from the stale `AI_HANDOFF.md`. Never regenerate keystores or allow signer crossover.

---

## Core Invariants

1. **Room Schema:** Remains v6. No entity, index, schema, migration, or DB version changes without explicit need and authorization.
2. **Media3 Architecture:** Media3 / ExoPlayer is the only playback engine. Preserve single app-scoped `WatchioPlayerManager` architecture.
3. **Provider Isolation:** Selected-provider state, active-server state, server switching, Xtream login, and managed endpoint behavior must remain intact.
4. **Quick Login Security:** ECDH, HKDF, AES-GCM, secure storage, same-WiFi validation, expiry, and two-phase sync must be preserved. Never put passwords in QR codes.
5. **Credentials & Secrets:** Never commit API secrets or tokens. Keep credentials out of logs, docs, tests, screenshots, and reports.
6. **Device Safety:** Never clear app data or destructively uninstall without explicit user approval.

---

## NEXT UPDATE — SPORTS BROADCAST / WHERE TO WATCH

- **Status:** **PLANNED / NOT STARTED**
- **Rule:** **DO NOT START IMPLEMENTATION FROM THIS DOCUMENTATION TASK.** Implementation must be separately authorized.

### 1. Product Goal

For football fixtures displayed in Watchio:
1. Identify legitimate official broadcaster / TV-station information for the fixture (e.g. UK: Sky Sports Main Event, TNT Sports 1; US: NBC, Peacock).
2. Match those broadcaster names against channels already present in the active user's own IPTV/provider catalogue.
3. Allow the user to "Watch Now" or tune directly to their provider channel when a match is found.

**Strict Boundaries:**
- Watchio **MUST NOT** supply or bundle streams.
- Watchio **MUST NOT** scrape pirate stream sites or illegal link aggregators.
- Watchio **MUST NOT** automatically inject broadcaster streams.
- Watchio remains strictly a player/client that plays only user-supplied provider/local streams.

### 2. High-Level Data Flow

```text
Fixture (from football-data.org)
    │
    ▼
Broadcaster Candidates / "Where to Watch" (from official broadcaster API)
    │
    ▼
Broadcaster Name Normalization (aliases, region tags, HD/UHD stripping)
    │
    ▼
Provider Channel Matcher (match against active user's provider channels)
    │
    ▼
EPG Match Verifier (optional confirmation against provider EPG schedule)
    │
    ▼
Confidence Assessment (Confirmed / Likely / Possible / No Match)
    │
    ▼
UI Action: "Watch on [User's Channel Name]" (when confidence sufficient)
```

### 3. Proposed Component Architecture

```text
SportsRepository
    └── Provides fixtures, scores, league standings (existing football-data.org)

BroadcastRepository
    └── Fetches legitimate broadcaster candidates per fixture / region (new provider-agnostic layer)

ProviderChannelMatcher
    └── Matches normalized broadcaster names against the user's active provider channel catalogue

EpgMatchVerifier
    └── Verifies fixture / teams / timing against provider channel's EPG guide data for confidence scoring
```

*Architectural Invariant:* Do not tightly couple broadcaster data to `football-data.org`. Keep `BroadcastRepository` provider-agnostic so broadcaster data providers can be swapped or multi-sourced.

### 4. Existing Sports Source

Watchio currently uses `football-data.org` for fixtures and scores. Do **not** replace it merely to add broadcaster data. Broadcaster lookup should be an orthogonal layer attached to fixture identity.

### 5. Broadcast Provider Research Targets (For Next Phase)

- **Primary Prototype Target:** **Sportmonks Football API — TV Stations**
  - Website: <https://www.sportmonks.com/football-api/>
  - Documentation: <https://docs.sportmonks.com/v3/endpoints-and-entities/endpoints/tv-stations>
- **Secondary Comparison Target:** **SoccersAPI — Where to Watch**
  - Documentation: <https://docs.soccersapi.com/guides/recipes/>
- **Other Considerations:** SportLens, API-Football / RapidAPI TV station endpoints.

*Requirements to verify during research:* Current pricing, free-tier limits, rate limits, UK/global coverage depth, licensing, and whether fixture-to-broadcaster mapping is included or requires higher tiers.

### 6. WhatsApp Channel Reference

User provided public WhatsApp channel: <https://whatsapp.com/channel/0029VaFM0nnKAwEqi972yU0n>
- **Purpose:** Informational product reference only (shows what daily broadcaster mappings look like).
- **CRITICAL RULE:** **DO NOT** scrape WhatsApp. Do **NOT** build browser automation, WhatsApp API integrations, or fragile web scrapers. Production Watchio must use structured, licensed APIs.

### 7. Channel Matching Requirements

Matching broadcaster names to IPTV provider channels must handle diverse naming conventions:
- **Normalization:** Case folding, whitespace trimming, punctuation stripping (`&` vs `and`), separator normalization (`|`, `-`, `:`).
- **Resolution/Quality Suffixes:** Strip or normalize `HD`, `FHD`, `UHD`, `4K`, `HEVC`, `50FPS`, `RAW`.
- **Country/Region Prefixes:** Handle `UK:`, `UK |`, `US:`, `US |`, `EN -`, etc., while preserving regional intent.
- **Broadcaster Aliases:** E.g., `Sky Sports Main Event` == `Sky Main Event` == `SS Main Event`. `TNT Sports 1` == `TNT 1` == former `BT Sport 1`.
- **False-Positive Prevention:** Avoid over-normalizing (e.g. `Sky Sports Premier League` must not match `Sky Sports Football` or `Sky Sports Main Event`).

### 8. Confidence Model

Evidence signals:
1. **API Signal:** Official API lists Broadcaster X for fixture in country Y.
2. **Channel Name Signal:** User's provider contains channel matching Broadcaster X.
3. **EPG Signal (Optional):** Provider channel's EPG at fixture kickoff lists matching teams/event.

*Confidence Levels:*
- **Confirmed:** Broadcaster match + EPG schedule match.
- **Likely:** Broadcaster name match with high string-similarity / known alias.
- **Possible:** Partial/generic match (e.g. main channel without region specificity).
- **No Match:** Broadcaster carries fixture, but user has no corresponding channel.

*Safety Rule:* Never auto-tune or auto-play ambiguous or low-confidence matches.

### 9. Sports UI Direction

- In Fixture Details / Match View:
  - Display "Where to Watch" section grouped by country/region.
  - Highlight user's matching channels: *"Available on your provider: [Channel Name]"*.
  - Provide "Watch Channel" action button (only when channel exists in user's active provider).
  - If no channel match: display broadcaster info with *"No matching channel in your playlist"*.

### 10. Security & Performance Constraints

- **Security:** Do **not** hardcode private paid API keys in the APK. If a paid API is selected, evaluate proxy/backend architecture or secure secret injection. Do not log provider credentials.
- **Performance:**
  - Avoid N+1 network requests (batch fixture broadcaster lookups where supported).
  - Cache broadcaster mappings with daily/fixture TTL.
  - Failures must be nonfatal (if broadcaster API is down, fixtures still display normally).
  - Heavy channel matching and EPG scans must execute off the main thread with indexing/caching.

### 11. Future Sports Test Plan (To Be Implemented Later)

- Unit tests for `BroadcastRepository` parser and error handling.
- Unit tests for `ProviderChannelMatcher` (exact match, aliases, HD/FHD stripping, prefix stripping, collision prevention, region handling).
- Unit tests for `EpgMatchVerifier` (matching program titles against teams, kickoff time window tolerance).
- Fallback tests (broadcaster API down, empty provider playlist, provider switching).
- Compose tests for "Where to Watch" fixture UI component.

### 12. Required Next Action

The **FIRST** task of the Sports update must be:
**RESEARCH + READ-ONLY ARCHITECTURE AUDIT**

1. Audit existing `SportsRepository`, `SportsUiState`, and `SportsScreen.kt`.
2. Audit `football-data.org` integration and fixture model structures.
3. Audit provider channel models (`LiveTvChannel`) and database queries.
4. Audit EPG data structures and retrieval mechanisms (`LiveTvNowNext`, `TvGuideRepository`).
5. Research Sportmonks and SoccersAPI TV stations endpoints (pricing, rate limits, sample payloads).
6. Create detailed architectural design document before writing code.

---

## Build & Test Environment

Set environment before running Gradle:

```powershell
$env:JAVA_HOME="$env:USERPROFILE\.jdks\jbr-21.0.11"
$env:ANDROID_HOME="$env:LOCALAPPDATA\Android\Sdk"
$env:ANDROID_SDK_ROOT=$env:ANDROID_HOME
```

Target S22 device:

```powershell
$env:ANDROID_SERIAL='<authorised-s22-adb-serial>'
```

Gates:

```powershell
.\gradlew.bat test
.\gradlew.bat lintDebug
.\gradlew.bat assembleDebug
.\gradlew.bat assembleLocal
.\gradlew.bat assembleUitest
.\gradlew.bat assembleUitestAndroidTest
.\gradlew.bat connectedUitestAndroidTest
```

*Never* use `connectedDebugAndroidTest` for automation.

---

## TV Guide — Phase TVG-1: Foundation + Core Visual Redesign

**Status: COMPLETE — not yet committed to `origin/dev`**

Changes implemented:

- **Header:** TV Guide now uses `WatchioPageHeader` — identical header implementation to Movies, Series, Live TV.
- **Date/refresh strip removed:** The NOW / TODAY / date row and REFRESH button are no longer rendered. Internal 7-day date logic and `TvGuideTimeline.nowLineOffsetDp()` preserved.
- **NOW line preserved:** Pink vertical `NowLine()` composable remains visible in the programme timeline. `timelineScrollRequest` defaults to `TimelineScrollRequest.Now` so the NOW line is visible and the timeline auto-scrolls to current time on mount.
- **Category picker:** Horizontal scrollable chip row below header. Tapping opens `TvGuideCategoryPickerDialog`.
- **Hero section:** Compact hero (reduced height). Removed right-side channel logo/artwork panel. Mini-player occupies left 60% of hero.
- **WATCH LIVE button removed:** No longer rendered in hero description row. Tap mini-player to enter fullscreen directly.
- **Grid density:** Row height reduced to show 4–5 channel rows on S22 landscape. Programme cell text scaled accordingly.
- **Semantic theme tokens:** All TV Guide composables consume `WatchioTheme` colour/typography tokens.

---

## TV Guide — Phase TVG-2: Player Fix Pass

**Status: COMPLETE — not yet committed to `origin/dev`**

### Files Changed

| File | Change |
|---|---|
| `ui/components/WatchioPlayerSurface.kt` | New file: lifecycle-aware mini-player surface |
| `feature/player/WatchioFullscreenPlayerScreen.kt` | Controls fix: tap, D-pad, auto-hide, focus blocking |
| `core/player/Media3WatchioPlayerManager.kt` | `attachSurface`: blocks focus on `PlayerView` |
| `feature/tvguide/TvGuideScreen.kt` | WATCH LIVE removed; `timelineScrollRequest` defaults to Now; `onWatchLive` fallback |

### Root Causes Fixed

1. **Fullscreen small-rectangle bug:** `TvGuideScreen` stays on NavHost backstack; `WatchioPlayerSurface.update` lambda was re-attaching `PlayerView` to mini-player container on every recompose, stealing it from fullscreen. Fix: lifecycle-aware `isResumed` gate — when not resumed, AndroidView not composed, fallback shown instead.
2. **Controls not reappearing:** Native `FrameLayout`/`PlayerView` were focusable, stealing focus when Compose controls were removed; `onPreviewKeyEvent` never received events; touch consumed by AndroidView blocked Compose `clickable`. Fix: `isFocusable=false`/`descendantFocusability=FOCUS_BLOCK_DESCENDANTS` on all containers + transparent Compose `pointerInput` overlay + consume both `KeyDown`+`KeyUp` in hidden state.

### WatchioPlayerSurface.kt (new)

- Lifecycle observer via `LocalLifecycleOwner`: on `ON_PAUSE`/`ON_STOP`/dispose calls `playerManager.detachSurface(currentContainer)`.
- When `!isResumed`: AndroidView not composed; fallback `Box(color=Black)` shown.
- AndroidView `FrameLayout`: `isFocusable=false`, `isFocusableInTouchMode=false`, `descendantFocusability=FOCUS_BLOCK_DESCENDANTS`.
- Zero-width border: uses `.then(if (focused) Modifier.border(...) else Modifier)` pattern — no hairline on unfocused.

### WatchioFullscreenPlayerScreen.kt

- Added `restartAutoHideTimer()` / `showControls()` / `hideControls()` helpers (via `lastInteractionEpochMs` pattern driving `LaunchedEffect`).
- `onPreviewKeyEvent` hidden-state handling:
  - UP/DOWN (Live): `triggerChannelSwitch()`, consumes KeyDown+KeyUp.
  - LEFT/RIGHT (seekable): `triggerSeek()`, consumes KeyDown+KeyUp.
  - CENTER/Enter/NumPadEnter/Space: `showControls()` on KeyDown, consumes both.
  - Other: `false` (pass through).
- Transparent tap `Box` with `pointerInput { detectTapGestures { onTap { ... } } }` placed after AndroidView — tap toggles controls.
- Removed `.clickable {}` from root `Box`.
- AndroidView `FrameLayout`: `isFocusable=false`, `isFocusableInTouchMode=false`, `descendantFocusability=FOCUS_BLOCK_DESCENDANTS`.

### Automated Gate Results (TVG-2)

| Gate | Result |
|---|---|
| `.\gradlew.bat test` | PASS |
| `.\gradlew.bat lintDebug` | PASS |
| `.\gradlew.bat assembleDebug assembleLocal assembleUitest assembleUitestAndroidTest` | PASS |
| `.\gradlew.bat connectedUitestAndroidTest` | PASS — 260 / 260, 0 failed |
| `adb install -r app-debug.apk` | SUCCESS |
| SHA-256 of `update.json` | `AB1963BA44FBFDAFDC37EC60C6DADBDCF1D53E59F153CABE9E882026D83A94BB` ✓ |

### S22 Physical Evidence (TVG-2)

| File | Content |
|---|---|
| `s22-live-tvguide.png` | TV Guide loaded with 4+ channel rows, mini-player present, no WATCH LIVE button |
| `s22-fullscreen-active.png` | Fullscreen player fills `[0,0][2340,1080]`, controls visible (Channels/Play/Audio/Subtitles/Aspect/Settings), channel info overlay |
| `s22-fullscreen-active.xml` | UI dump confirms `exo_content_frame` + `SurfaceView` at full device bounds, no small rectangle |
| `s22-controls-hidden.png` | After tap: controls hidden — no control text elements in UI dump |
| `s22-controls-shown.png` | After second tap: controls reappear (Play, Favourite, content metadata visible) |
| `s22-back-from-fullscreen.png` | Back navigation returns to app normally |

### S22 Physical Verification Summary (TVG-2)

1. **Fullscreen fills screen:** `SurfaceView` bounds `[0,0][2340,1080]` — no small rectangle. ✓
2. **Controls on entry:** Channels, Play, Previous, Next, Audio, Subtitles, Aspect, Settings all present. ✓
3. **Tap hides controls:** Single tap on video area hides all control overlays. ✓
4. **Tap shows controls:** Second tap restores controls and content metadata. ✓
5. **Back navigation:** Returns to previous screen in NavHost. ✓
6. **No WATCH LIVE button:** Hero description row in TV Guide shows no WATCH LIVE action. ✓
7. **Mini-player to fullscreen:** Tapping mini-player transitions to fullscreen player. ✓

---

## Final Handoff Summary

```text
THEME BUILDER PHASE 2:              COMPLETE / COMMITTED / PUSHED (2384698)
TV GUIDE / PLAYER / EPG CATEGORIES: COMPLETE / ACCEPTED / COMMITTED / PUSHED (8dd6ff3)
DEV HEAD:                          8dd6ff313ef3002928e92a94833ab80f09268d2b
origin/dev:                        8dd6ff313ef3002928e92a94833ab80f09268d2b
TRACKED WORKING TREE:              CLEAN (handoff records post-push verification)
S22 AUTOMATED SUITE (FULL):        PASS (262 / 262, 0 failed, 11m 47s)
S22 PHYSICAL ACCEPTANCE:           PASS (User accepted all TV Guide, Player, EPG flows)
ANDROID TV PHYSICAL THEME BUILDER: DEFERRED / UNTOUCHED
RESCUE BRIDGE:                     PROTECTED / UNCHANGED (AB1963BA44FBFDAFDC37EC60C6DADBDCF1D53E59F153CABE9E882026D83A94BB)
PUBLIC STABLE:                     UNCHANGED v0.1.4
NEXT ACTION:                       START SPORTS AUDIT (read-only architecture audit)
NEXT UPDATE:                       SPORTS BROADCAST / WHERE TO WATCH
SPORTS IMPLEMENTATION:             NOT STARTED
SAFE TO START SPORTS AUDIT:        YES (clean dev base)
SAFE TO START SPORTS CODE:         NO (audit and design review required first)
```

---

## TV Guide — Video Surface + Initial NOW Regression Pass (2026-09-27)

**Status: IMPLEMENTED AND TARGET-VALIDATED — not committed or pushed**

### Final fixes

- `Media3WatchioPlayerManager.attachSurface()` now replaces retained preview sizing with `FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT)` on every attachment, including same-parent updates, and requests/invalidate layout on both container and `PlayerView`.
- The first attempted generic `ViewGroup.LayoutParams` was rejected during S22 physical verification with `ClassCastException` in `FrameLayout.measureChildWithMargins`; it was corrected before final validation.
- TV Guide initial horizontal positioning is deferred until real guide state finishes loading, then scrolls to NOW once. The placeholder window can no longer consume the initial NOW request.
- Loaded selection now retains a programme only when it exists on the selected channel; otherwise it selects the live programme, then the first real programme.

### Validation

| Check | Result |
|---|---|
| JVM tests | PASS |
| `lintDebug` | PASS |
| `assembleDebug` | PASS |
| `assembleLocal` | PASS |
| `assembleUitest` | PASS |
| `assembleUitestAndroidTest` | PASS |
| `git diff --check` | PASS |
| Targeted TV Guide S22 instrumentation | PASS — 14 / 14 |
| Full isolated S22 instrumentation | 258 / 260 PASS; two unrelated `AppearanceComposeTest` preview-visibility assertions failed |
| Rescue manifest SHA-256 | `AB1963BA44FBFDAFDC37EC60C6DADBDCF1D53E59F153CABE9E882026D83A94BB` — unchanged |

### S22 physical result

- Exact target: authorised Samsung S22 test device (`SM-S901B`).
- Debug APK installed with replacement only; no uninstall or data clear.
- Guide initial viewport: PASS — NOW line visible near the current time immediately after load.
- Preview activation: PASS — first channel activation enters the mini-player without the former sizing crash.
- Moving-video surface fill: NOT VERIFIED — sampled provider channels remained buffering/reconnecting or returned logo fallback.
- Fullscreen moving-video fill and controls cycle: NOT VERIFIED in this pass because sampled provider content was unavailable.
- Evidence: `s22-tv-guide-now-video-surface.png`, `s22-tv-guide-preview-full-surface.png`, `s22-tv-guide-preview-second-channel.png`.
- BRAVIA: NOT TOUCHED.

## Shared Video Surface Root-Cause Fix Pass (2026-09-27)

**Status: IMPLEMENTED AND VALIDATED - not committed or pushed**

### Root cause and fix

- The retained Media3 `PlayerView` used the default `SurfaceView`; reparenting it between Compose preview and fullscreen containers could retain stale geometry.
- Preview surfaces inherited fullscreen Zoom/Fill, cropping mini previews.
- A background preview could reclaim the singleton player after fullscreen attached it.
- The shared view now uses a `TextureView`, match-parent dimensions, and FIT base resize mode.
- Preview always uses FIT. Fullscreen uses the selected scaling mode and owns the shared surface until detached.
- Reattachment resets match-parent `FrameLayout.LayoutParams`, requests layout, and invalidates.

### Files changed by this pass

- `native-android/app/src/main/java/com/iamskorpz/watchioiptv/core/player/WatchioPlayerManager.kt`
- `native-android/app/src/main/java/com/iamskorpz/watchioiptv/core/player/Media3WatchioPlayerManager.kt`
- `native-android/app/src/main/java/com/iamskorpz/watchioiptv/ui/components/WatchioPlayerSurface.kt`
- `native-android/app/src/main/java/com/iamskorpz/watchioiptv/feature/live/LiveTvScreens.kt`
- `native-android/app/src/main/java/com/iamskorpz/watchioiptv/feature/player/WatchioFullscreenPlayerScreen.kt`
- `native-android/app/src/main/java/com/iamskorpz/watchioiptv/feature/tvguide/TvGuideScreen.kt`
- `native-android/app/src/main/res/layout/watchio_player_view.xml`
- `native-android/app/src/androidTest/java/com/iamskorpz/watchioiptv/PlayerSurfaceInstrumentedTest.kt`
- `AGENT_HANDOFF.md`

### Validation

| Check | Result |
|---|---|
| JVM tests | PASS |
| `lintDebug` | PASS |
| `assembleDebug` | PASS |
| `assembleLocal` | PASS |
| `assembleUitest` | PASS |
| `assembleUitestAndroidTest` | PASS |
| `git diff --check` | PASS |
| Targeted S22 instrumentation | PASS - 15 / 15 |
| Rescue manifest SHA-256 | `AB1963BA44FBFDAFDC37EC60C6DADBDCF1D53E59F153CABE9E882026D83A94BB` - unchanged |

The combined Gradle run emitted a recoverable Kotlin incremental-cache daemon warning, fell back automatically, and completed successfully with exit code 0.

### S22 physical verification

- Device: authorised Samsung S22 test device (`SM-S901B`).
- Debug app installed with replacement only; no uninstall or data clear.
- Live TV mini preview: PASS - real moving Sky Cinema video, correctly fitted and not cropped.
- Live TV fullscreen: PASS - real moving video fills the intended area; no top-left strip.
- TV Guide fullscreen: PASS - real moving Sky Cinema video through the Guide route, correctly framed.
- TV Guide mini-preview moving video: PARTIAL - sampled Guide channel buffered; no screenshot proves moving pixels inside the small Guide box.
- Movie playback: NOT VERIFIED - sampled title remained on centered buffering/fallback.
- Series playback: NOT VERIFIED - no reliable moving sample completed.
- BRAVIA: NOT TOUCHED.

### Evidence added (untracked)

- `s22-player-fix-live-screen.png`
- `s22-player-fix-live-fullscreen-corrected.png`
- `s22-player-fix-guide-preview-corrected.png`
- `s22-player-fix-guide-fullscreen-corrected.png`
- `s22-player-fix-movie-playback-corrected.png`

### Safety

- Commit: NO.
- Push: NO.
- BRAVIA touched: NO.
- App data cleared: NO.
- App uninstalled: NO.
- Existing dirty work and evidence preserved.

## EPG Categories Entry Screen Pass (2026-09-27)

**Status: IMPLEMENTED AND VALIDATED - not committed or pushed**

### Flow and behavior

- Home `TV GUIDE` now opens `EPG CATEGORIES`.
- Selection opens existing TV Guide with optional stable `categoryId` route argument.
- `TvGuideViewModel` applies initial category on entry; in-guide controls remain free afterward.
- Natural back stack: Home, EPG Categories, TV Guide.
- Existing direct Guide route remains supported through optional argument default.

### Data and UI

- Active-provider `LiveTvRepository.categories()` and `channels()` supply categories and real counts; no programme query.
- Shows `ALL CHANNELS`, `FAVOURITES`, then provider categories in repository order. Entry screen excludes `HISTORY`.
- Selected-provider Flow reload prevents cross-provider/stale data.
- Shared `WatchioPageHeader`, semantic theme colors, existing `WatchioCard` focus styling.
- Two columns at width >= 700dp; one column below. Initial focus requests ALL CHANNELS. Touch and OK share action.

### Files created

- `native-android/app/src/main/java/com/iamskorpz/watchioiptv/feature/tvguide/EpgCategoriesScreen.kt`
- `native-android/app/src/androidTest/java/com/iamskorpz/watchioiptv/EpgCategoriesComposeTest.kt`

### Files modified

- `native-android/app/src/main/java/com/iamskorpz/watchioiptv/ui/WatchioNativeApp.kt`
- `native-android/app/src/main/java/com/iamskorpz/watchioiptv/feature/tvguide/TvGuideViewModel.kt`
- `AGENT_HANDOFF.md` in place

### Validation

| Check | Result |
|---|---|
| Full JVM tests | PASS |
| `lintDebug` | PASS |
| `assembleDebug` | PASS |
| `assembleLocal` | PASS |
| `assembleUitest` | PASS |
| `assembleUitestAndroidTest` | PASS |
| Targeted EPG Categories + TV Guide instrumentation | PASS - 15 / 15 |
| `git diff --check` | PASS |
| Rescue manifest SHA-256 | `AB1963BA44FBFDAFDC37EC60C6DADBDCF1D53E59F153CABE9E882026D83A94BB` - unchanged |

### S22 physical verification

- Device: authorised Samsung S22 test device (`SM-S901B`) only.
- Replacement install only; no uninstall/data clear.
- Home to EPG Categories, header, two-column layout, real counts, special/provider entries: PASS.
- Initial visible focus ALL CHANNELS: PASS.
- D-pad Right/Down + OK opened `UK | QUALIFIERS`: PASS.
- Existing Guide opened filtered and at NOW: PASS.
- Back returned to EPG Categories: PASS.
- `UK | MOVIES` also opened correctly; internal selector remained usable: PASS.
- Favourites displayed actual count `0`; separate empty-favourites Guide selection not physically completed.
- Evidence: `s22-epg-categories.png`, `s22-epg-categories-back.png`, `s22-epg-category-guide-filtered.png`, `s22-epg-category-all-guide.png`, `s22-epg-category-favourites-guide.png`.
- BRAVIA: NOT TOUCHED.

### User-accepted playback state & final verification

User physically accepted current TV Guide preview/fullscreen, Live TV, Movies, Series, and player control recovery, EPG Categories navigation, and TV Guide density/now-line alignment.

Final pre-commit validation results:
- **Branch:** `codex/dev-rescue-bridge`
- **Base HEAD:** `2384698ea94ddea751a9ac896e28c7c9345822e2` (matches `origin/dev`)
- **JVM tests:** PASS (1187 / 1187)
- **Lint / build gates:** PASS (`lintDebug`, `assembleDebug`, `assembleLocal`, `assembleUitest`, `assembleUitestAndroidTest`, `git diff --check`)
- **S22 Full Connected UITEST:** PASS — 262 / 262 passed, 0 failed, 0 errors (11m 47s) on the authorised Samsung S22 test device.
- **Rescue manifest SHA-256:** `AB1963BA44FBFDAFDC37EC60C6DADBDCF1D53E59F153CABE9E882026D83A94BB` (verified unchanged)
- **BRAVIA:** Untouched (`192.168.1.49:5555`)
- **Public main:** Untouched (`0364d249ee513f0e814ca8163707e8c2ba47210c`)
- **Evidence files:** Retained untracked
- **Commit/Push authorization:** Explicitly authorized by user for completed TV Guide / Player / EPG Categories work

### Final Commit & Push Verification

- **Commit SHA:** `8dd6ff313ef3002928e92a94833ab80f09268d2b`
- **Commit Subject:** `Complete TV Guide, player and EPG categories improvements`
- **Files Committed:** 23 files (16 tracked modifications, 6 new source/test/resource files, `AGENT_HANDOFF.md`)
- **Push Target:** `origin/dev`
- **Push Result:** SUCCESS (`2384698..8dd6ff3 codex/dev-rescue-bridge -> dev`)
- **HEAD SHA:** `8dd6ff313ef3002928e92a94833ab80f09268d2b`
- **origin/dev SHA:** `8dd6ff313ef3002928e92a94833ab80f09268d2b` (matches HEAD)
- **origin/main SHA:** `0364d249ee513f0e814ca8163707e8c2ba47210c` (completely unchanged)
- **Working Tree:** Source tree clean. Untracked physical evidence preserved.
- **Public Releases/Tags:** None created.
- **Rescue Manifest SHA-256:** `AB1963BA44FBFDAFDC37EC60C6DADBDCF1D53E59F153CABE9E882026D83A94BB` (verified unchanged after push)

## 2026-09-27 — Watchio DNS Login + managed endpoint relocation (uncommitted)

### Baseline and scope

- Branch remains `codex/dev-rescue-bridge`; HEAD remains `8dd6ff313ef3002928e92a94833ab80f09268d2b`.
- Existing TV Guide/player/EPG Categories work was preserved.
- Managed endpoint source changed from `https://iamskorpz.github.io/Watchio_Website/img/watchio_endpoints.json` to `https://raw.githubusercontent.com/IAMSKORPZ/Watchio_Website/main/2711/WCIT/RTA/SREDIVORP/watchio_endpoints.json`.
- Live check on 2026-09-27: the requested new raw URL returned HTTP 404. It must be published at that exact path before fresh installs can load the catalogue.

### DNS Login architecture

- Added a Watchio-native `DNS LOGIN` option from the existing Xtream screen and a dedicated Username + Password screen with no URL field.
- Stage 1 resolver contract is strict Watchio JSON: POST `{ "username": "...", "app": "watchio", "platform": "android" }`; entered password is never represented in, or sent by, the resolver API.
- Accepted responses: version 1 `ok` with managed `endpointId` or `{id,url}`, `not_found`, and safe `error` handling.
- Managed IDs resolve against the downloaded Watchio endpoint catalogue. Disabled/unknown IDs are rejected. Direct URLs are normalized with the existing endpoint rules; blank, malformed, unsupported, credential-bearing, query-bearing, and fragment-bearing URLs are rejected, while valid ports are preserved.
- Stage 2 feeds the resolved endpoint into the existing `XtreamRepository` / `player_api.php` authentication and two-phase import. Provider creation and credential storage occur only after successful Xtream authentication. Managed provider IDs, provider isolation, active-provider selection, active-server state, and switch-server behavior remain on the existing architecture.
- Existing managed Xtream login, Quick Login, M3U URL, local M3U, and saved accounts remain unchanged.
- No XOLO/no1apps protocol, endpoint, obfuscation, keys, fields, or fallback was added.

### Backend status

- `DYNAMIC WATCHIO DNS RESOLVER BACKEND STILL REQUIRED.`
- No production resolver URL is configured (`WATCHIO_DNS_RESOLVER_URL` is intentionally empty), so DNS Login fails closed with `DNS Login is not available yet. Please use Xtream login.`
- Required backend: a real HTTPS POST service implementing the contract above. GitHub/raw GitHub cannot provide it. Do not configure a URL until that service exists and is tested.

### Validation

- Focused resolver/endpoint JVM tests: PASS.
- Full `test`: PASS.
- `lintDebug`: PASS, zero errors.
- `assembleDebug`, `assembleLocal`, `assembleUitest`, `assembleUitestAndroidTest`: PASS.
- `git diff --check`: PASS.
- One Kotlin incremental-cache registration warning occurred during the combined gate run; Gradle fell back to non-incremental compilation and the complete build finished successfully.
- S22 target: authorised Samsung S22 test device / `SM-S901B` only.
- Targeted `ProviderFormComposeTest`: first run found SIGN IN skipped the new DNS button; focus edge fixed. Clean rerun PASS: 5/5.
- Replacement-installed debug APK on S22 and launched it. Existing saved provider/session remained present, proving app data was preserved. No uninstall or data clear.
- Automated S22 UI verified username/password-only DNS form, password masking, no URL field, and D-pad traversal. Real successful DNS resolution was not testable because no backend exists. Manual credential entry was intentionally not performed, so keyboard-dismiss and live Xtream login remain physical-user acceptance items.
- BRAVIA untouched. No credentials captured in evidence or logs.
- Rescue manifest SHA-256 before/after: `AB1963BA44FBFDAFDC37EC60C6DADBDCF1D53E59F153CABE9E882026D83A94BB`.

### Modified source/test files in this pass

- `native-android/app/src/main/assets/watchio_endpoints.json`
- `native-android/app/src/main/java/com/iamskorpz/watchioiptv/core/di/AppContainer.kt`
- `native-android/app/src/main/java/com/iamskorpz/watchioiptv/data/xtream/WatchioDnsResolver.kt` (new)
- `native-android/app/src/main/java/com/iamskorpz/watchioiptv/data/xtream/WatchioEndpointManager.kt`
- `native-android/app/src/main/java/com/iamskorpz/watchioiptv/data/xtream/XtreamRepository.kt`
- `native-android/app/src/main/java/com/iamskorpz/watchioiptv/feature/provider/XtreamProviderViewModel.kt`
- `native-android/app/src/main/java/com/iamskorpz/watchioiptv/ui/WatchioNativeApp.kt`
- `native-android/app/src/test/java/com/iamskorpz/watchioiptv/WatchioDnsResolverTest.kt` (new)
- `native-android/app/src/test/java/com/iamskorpz/watchioiptv/WatchioEndpointManagerTest.kt`
- `native-android/app/src/androidTest/java/com/iamskorpz/watchioiptv/ProviderFormComposeTest.kt`
- `AGENT_HANDOFF.md` updated in place.

**COMMIT/PUSH REQUIRES EXPLICIT USER APPROVAL. No commit and no push were performed.**

### Commit authorization — 2026-09-27

- User explicitly authorized committing the validated DNS Login client and `/2711` remote configuration migration.
- Target branch: `origin/dev` from local `codex/dev-rescue-bridge`.
- `origin/main` must remain `0364d249ee513f0e814ca8163707e8c2ba47210c` and untouched.
- Rescue manifest SHA-256 verified before staging: `AB1963BA44FBFDAFDC37EC60C6DADBDCF1D53E59F153CABE9E882026D83A94BB`.
- Untracked screenshots, XML, logs, and other evidence remain excluded and preserved.

## 2026-09-27 — `/2711` announcements + managed endpoint locations (uncommitted)

### Canonical production locations

- Announcements: `https://raw.githubusercontent.com/IAMSKORPZ/Watchio_Website/main/2711/JFO/YLT/announcements.json`
- Managed endpoints: `https://raw.githubusercontent.com/IAMSKORPZ/Watchio_Website/main/2711/WCIT/RTA/SREDIVORP/watchio_endpoints.json`
- Removed Android use of old announcements location: `https://raw.githubusercontent.com/IAMSKORPZ/Watchio-IPTV/main/announcements/announcements.json`.
- Old GitHub Pages endpoint location remains removed from Android sources.

### Compatibility and HTTP validation

- Both raw URLs returned HTTP 200 on 2026-09-27.
- Both responses parsed as JSON and were not GitHub HTML pages.
- Announcement feed matches existing `version` + `announcements[]` parser contract. Existing optional `enabled` and `expiresAt` support remains compatible; UI and cached-feed fallback are unchanged.
- Endpoint feed matches existing `version` + `endpoints[]` parser contract with `id`, `url`, `priority`, and `enabled`.
- DNS Login retained unchanged. Endpoint ID lookup continues using the managed endpoint catalogue. Resolver remains fail-closed until a real HTTPS dynamic backend exists. Password never goes to resolver.
- No GitHub authentication, token, API key, private credentials, or user/provider credentials added.

### Validation

- Focused `AnnouncementRepositoryTest`, `WatchioEndpointManagerTest`, and `WatchioDnsResolverTest`: PASS.
- Full `test`: PASS.
- `lintDebug`: PASS, zero errors.
- `assembleDebug`, `assembleLocal`, `assembleUitest`, `assembleUitestAndroidTest`: PASS.
- `git diff --check`: PASS.
- Authorised Samsung S22 test device: replacement install PASS; app startup PASS; saved provider/session preserved; Notifications inbox loaded production announcement entries. No uninstall or data clear.
- Managed endpoint HTTP/schema validation passed directly. Existing active server remained `MediaTitans`; no credentials were entered or exposed.
- BRAVIA untouched.
- Rescue manifest SHA-256 before/after: `AB1963BA44FBFDAFDC37EC60C6DADBDCF1D53E59F153CABE9E882026D83A94BB`.

### Files added to existing dirty change set by this pass

- `native-android/app/src/main/java/com/iamskorpz/watchioiptv/data/announcements/AnnouncementData.kt`
- `native-android/app/src/test/java/com/iamskorpz/watchioiptv/AnnouncementRepositoryTest.kt`
- `AGENT_HANDOFF.md` updated in place.

**COMMIT/PUSH REQUIRES EXPLICIT USER APPROVAL. No commit and no push were performed.**

## 2026-09-27 — DNS Login and `/2711` migration commit/push verification

- User authorization received.
- Source commit: `72df69e827952ef6529cd475eb35c0813f8a4c09` — `Complete Watchio remote config migration and DNS login client`.
- Source commit included 13 intended source, resource, test, and handoff files only.
- Source commit pushed normally to `origin/dev`; no force push.
- Follow-up commit updates this handoff with final immutable source commit and push state.
- `origin/main` remained `0364d249ee513f0e814ca8163707e8c2ba47210c` and untouched.
- Rescue manifest SHA-256 after source commit/push: `AB1963BA44FBFDAFDC37EC60C6DADBDCF1D53E59F153CABE9E882026D83A94BB`.
- Security review found no real usernames, passwords, provider credentials, private URLs, GitHub tokens, API keys, accidental logs, or local-machine secrets in committed files. Fake test values only.
- Untracked screenshots, XML files, logs, and evidence remained unmodified and uncommitted.
- BRAVIA untouched. No release or tag created.

## 2026-09-27 — TV/remote login keyboard dismissal fix (uncommitted)

### Root cause and implementation

- Login forms relied on the platform IME and normal navigation Back handling while leaving the active Compose text field focused. TV/Samsung IMEs can consume Back themselves or keep their IME view reported as present after hiding, leaving remote focus trapped or causing the next Back to be swallowed.
- Added one shared `DismissImeBeforeNavigationBack` controller for Xtream, DNS Login, M3U URL, and Local M3U forms. It uses actual IME inset height, clears text focus, hides the keyboard, restores focus to the form action, and tracks whether the current IME session has already consumed Back. The next Back then performs normal screen navigation.
- Quick Login remains unchanged because it has no text entry/IME.
- Password fields remain masked. No credentials were logged or added to tests.

### Files changed in this pass

- `native-android/app/src/main/java/com/iamskorpz/watchioiptv/ui/WatchioNativeApp.kt`
- `native-android/app/src/androidTest/java/com/iamskorpz/watchioiptv/ProviderFormComposeTest.kt`
- `AGENT_HANDOFF.md` updated in place.

### Validation

- Focused `ProviderFormComposeTest` on authorised S22: PASS, 7/7. Covers Xtream and DNS first-Back IME dismissal, restored D-pad focus, and normal subsequent Back navigation.
- Full `test`: PASS.
- `lintDebug`: PASS, zero errors.
- `assembleDebug`, `assembleLocal`, `assembleUitest`, `assembleUitestAndroidTest`: PASS.
- `git diff --check`: PASS before this handoff update; rerun after update required and recorded in final report.
- Authorised Samsung S22 test device: replacement install PASS; no uninstall/data clear. Existing saved provider/session preserved.
- Exact final debug build physical Xtream flow: keyboard opened; first Back closed it and stayed on login; focus returned to the form action; keyboard did not immediately reopen; D-pad could re-enter an input and reopen the IME; second Back with the IME closed returned to Provider Management. DNS equivalent covered by the 7/7 connected test and its first-Back physical check.
- Mobile behavior preserved by scoped form-level handling; normal touch/IME field behavior and existing IME actions were not changed.
- BRAVIA untouched.
- Rescue manifest SHA-256 before implementation: `AB1963BA44FBFDAFDC37EC60C6DADBDCF1D53E59F153CABE9E882026D83A94BB`; final verification recorded in final report.

**No commit and no push were performed.**

### Keyboard fix commit/push record

- Validated source/test/handoff commit: `8f35f3248abdd84dec40e13bc64fbbfb7fae95d3` — `Fix TV login keyboard dismissal and focus handling`.
- Push to `origin/dev`: PASS. No force push, rebase, tag, or release.
- Validation retained: focused S22 tests 7/7 PASS; JVM tests, `lintDebug`, `assembleDebug`, `assembleLocal`, `assembleUitest`, `assembleUitestAndroidTest`, and `git diff --check` PASS.
- Rescue manifest SHA-256 after commit/push: `AB1963BA44FBFDAFDC37EC60C6DADBDCF1D53E59F153CABE9E882026D83A94BB`.
- BRAVIA untouched. S22 app data and saved provider/session preserved.

## 2026-09-27 — Automatic device/input detection (uncommitted)

### Architecture and behavior

- Existing `InputMode.Auto`, `InputMode.Touch`, and `InputMode.TvRemote` persistence remains authoritative. No preference key, Room schema, or migration changed.
- Added one shared detector using `UiModeManager`, television UI mode, Leanback, television feature, touchscreen availability, smallest-width tablet classification, and supplemental Amazon/Fire TV model signals.
- Supported classifications: phone, tablet, Android/Google TV, Fire TV, and other TV-style/non-touch devices.
- `Auto` resolves phone/tablet to Touch and all TV classes to TV Remote. Explicit Touch or TV Remote remains a persisted manual override and is never reset when screens reopen.
- First-run device screen shows `Detected: ...`, visually marks detected choice, and puts initial remote focus on it when Compose is in keyboard input mode. Explicit left/right focus links make remote traversal deterministic. Selecting detected choice preserves `Auto`; selecting opposite choice saves manual override.
- Settings Input Mode screen remains available, shows current detection, and keeps Auto/TV Remote/Touch controls.
- Fullscreen player and root TV Back behavior now reuse shared detector instead of duplicate partial TV checks.

### Files changed

- `native-android/app/src/main/java/com/iamskorpz/watchioiptv/core/device/DeviceInputDetector.kt` (new)
- `native-android/app/src/main/java/com/iamskorpz/watchioiptv/feature/bootstrap/BootstrapViewModel.kt`
- `native-android/app/src/main/java/com/iamskorpz/watchioiptv/feature/player/WatchioFullscreenPlayerScreen.kt`
- `native-android/app/src/main/java/com/iamskorpz/watchioiptv/ui/WatchioNativeApp.kt`
- `native-android/app/src/test/java/com/iamskorpz/watchioiptv/DeviceInputDetectorTest.kt` (new)
- `native-android/app/src/test/java/com/iamskorpz/watchioiptv/BootstrapViewModelTest.kt`
- `native-android/app/src/androidTest/java/com/iamskorpz/watchioiptv/DeviceModeComposeTest.kt` (new)
- `AGENT_HANDOFF.md` updated in place.

### Validation

- Focused detector/bootstrap JVM tests: PASS. Covers television UI mode, Leanback, television feature, Fire TV primary/fallback, phone, tablet, automatic first-run mode, and persisted manual override.
- Device-mode Compose test on authorised S22: PASS, 2/2. Covers detected Touch and TV initial focus plus D-pad Right and Enter manual override activation.
- Full `test`: PASS.
- `lintDebug`: PASS, zero errors.
- `assembleDebug`, `assembleLocal`, `assembleUitest`, `assembleUitestAndroidTest`: PASS.
- S22 final replacement install: PASS. Settings showed `Detected: Mobile / Touch` with Auto selected. Manual TV Remote override selected and survived process restart. Auto restored afterward. Existing saved `Admin` provider/session remained present after final APK install. No uninstall or data clear.
- TV/Fire classification: covered by pure JVM tests; no physical TV used.
- Rescue manifest SHA-256 remained `AB1963BA44FBFDAFDC37EC60C6DADBDCF1D53E59F153CABE9E882026D83A94BB` before implementation and after S22 validation.
- BRAVIA untouched. No commit or push.

### Automatic device/input detection commit and push record

- Validated source/test/handoff commit: `9a83d1814d5f402bd92e11589f65f1557b189839` - `Add automatic device and input detection`.
- Push to `origin/dev`: PASS. No force push, rebase, tag, or release.
- Validation retained: focused detector/bootstrap JVM tests PASS; S22 device-mode Compose tests 2/2 PASS; full `test`, `lintDebug`, `assembleDebug`, `assembleLocal`, `assembleUitest`, `assembleUitestAndroidTest`, and `git diff --check` PASS.
- S22 replacement install PASS; existing provider/session preserved; no uninstall or data clear.
- Rescue manifest SHA-256 after source commit/push: `AB1963BA44FBFDAFDC37EC60C6DADBDCF1D53E59F153CABE9E882026D83A94BB`.
- `origin/main` remained `0364d249ee513f0e814ca8163707e8c2ba47210c` and untouched.
- BRAVIA untouched. Untracked evidence preserved.

## 2026-09-27 - Remove redundant Live TV category Search

### Root cause and implementation

- The redundant Search item was not a repository or synthetic category. It was a hardcoded `OutlinedTextField` labelled `Search categories` above the Live TV category rail.
- Removed only that category-filter field and its reserved vertical space. Category rail now renders repository categories directly in existing order.
- Preserved ALL CHANNELS, FAVOURITES, HISTORY, genuine provider categories, counts/filtering behavior, selection IDs, focus requesters, category-to-content focus transfer, and saved browsing state.
- Genuine provider categories named `Search` remain visible because no category name or ID filtering/removal was added.
- Existing top-right `Search Live TV` action and search overlay remain unchanged.

### Files changed

- `native-android/app/src/main/java/com/iamskorpz/watchioiptv/feature/live/LiveTvScreens.kt`
- `native-android/app/src/androidTest/java/com/iamskorpz/watchioiptv/LandscapeResponsiveComposeTest.kt`
- `native-android/app/src/androidTest/java/com/iamskorpz/watchioiptv/HomeComposeTest.kt`
- `AGENT_HANDOFF.md` updated in place.

### Validation

- Focused `LiveTvBrowsingStateTest`: PASS.
- Focused S22 UITEST: PASS, 5/5. Covered absent category Search, preserved special/provider categories including provider category named Search, top-right search overlay, whole-catalog results, result selection, category D-pad activation/focus transfer, and Home-to-Live navigation.
- Full `test`: PASS.
- `lintDebug`: PASS, zero errors.
- `assembleDebug`, `assembleLocal`, `assembleUitest`, `assembleUitestAndroidTest`: PASS.
- Physical S22 replacement install: PASS; no uninstall/data clear. Existing `Admin` provider/session preserved. Category Search absent; ALL CHANNELS, FAVOURITES, HISTORY, and provider categories visible; top-right Search opened, accepted text, returned real results, selected a result, closed cleanly, and retained ALL CHANNELS context.
- Physical playback route was exercised with real provider channels, but sampled channels remained Buffering/Reconnecting; moving-video playback is NOT VERIFIED, not treated as app failure.
- Physical Back dismissed keyboard first and then closed Search, returning to Live TV with category context intact.
- Evidence added untracked: `s22-live-no-category-search.png`, `s22-live-search-category-removed-1.png`, `s22-live-search-category-removed-2.png`, `s22-live-search-result-playback.png`.
- BRAVIA untouched. Rescue manifest unchanged.

### Commit and push

- Feature commit: `a2fb414157909a1938c5b0330e57e401ba81ca34` (`Remove redundant Live TV Search category`).
- Pushed exclusively to `origin/dev`: PASS; `origin/dev` matched feature commit after fetch.
- `origin/main` remained `0364d249ee513f0e814ca8163707e8c2ba47210c` and untouched.
- No force push, rebase, tag, or release. BRAVIA remained untouched.
- Untracked evidence preserved. Correct Git untracked count: 239; earlier 243 figure included four tracked modifications in total status entries.

## 2026-09-27 - Home Settings and Coming Soon update (uncommitted)

### Implementation

- Replaced Home header Playlist/Profiles action with Settings, retaining its 52dp size, position, semantic control styling, touch action, focusability, and existing Settings route.
- Replaced lower Home Settings tile with a non-interactive `Coming Soon` tile using the existing TV/guide placeholder icon, unchanged tile size, and theme-aware styling.
- Coming Soon exposes descriptive semantics but no click action or focus target, so it cannot open an empty screen or trap TV focus.
- Provider/profile management remains available through Settings > Provider Management. Existing provider/session behavior is unchanged.

### Files changed

- `native-android/app/src/main/java/com/iamskorpz/watchioiptv/ui/WatchioNativeApp.kt`
- `native-android/app/src/androidTest/java/com/iamskorpz/watchioiptv/HomeHeaderActionsComposeTest.kt`
- `native-android/app/src/androidTest/java/com/iamskorpz/watchioiptv/HomeComposeTest.kt`
- `AGENT_HANDOFF.md` updated in place.

### Validation

- Focused S22 UITEST classes `HomeHeaderActionsComposeTest` and `HomeComposeTest`: PASS, 9/9. Covers header Settings size/accessibility/focusability/touch activation, Settings navigation, Back to Home, and Coming Soon having no click action.
- Full `test`: PASS.
- `lintDebug`: PASS, zero errors.
- `assembleDebug`, `assembleLocal`, `assembleUitest`, `assembleUitestAndroidTest`: PASS.
- Physical S22 replacement install: PASS; no uninstall/data clear. Header Settings and non-clickable Coming Soon rendered correctly. Header Settings opened existing Settings; Provider Management remained present; Back returned Home. Saved `Admin` provider/session remained present.
- BRAVIA untouched.
- Rescue manifest SHA-256 remained `AB1963BA44FBFDAFDC37EC60C6DADBDCF1D53E59F153CABE9E882026D83A94BB`.
- Commit: NO. Push: NO.

### Home update commit and push record

- Validated source/test/handoff commit: `79f08aa0d3edf8a745af223ab238a7702dc1ee29` - `Update Home header Settings and Coming Soon tile`.
- Push to `origin/dev`: PASS. No force push, rebase, tag, or release.
- `origin/main` remained `0364d249ee513f0e814ca8163707e8c2ba47210c` and untouched.
- Rescue manifest SHA-256 after source commit/push: `AB1963BA44FBFDAFDC37EC60C6DADBDCF1D53E59F153CABE9E882026D83A94BB`.
- BRAVIA untouched. Untracked evidence preserved.

## 2026-09-27 - Application icon redesign and category rail refinements

### Implementation

- Centralized vector icon system in `ui/icons/WatchioIcons.kt`:
  - Distinct colorful section identities on Home: Live TV blue television (`#2563EB`), Movies purple clapperboard (`#7C3AED`), TV Shows orange panel layout (`#EA580C`).
  - Football green trophy (`#16A34A`), Settings slate gear (`#64748B`), Favourites red heart (`#DC2626`), Search cyan magnifier (`#0891B2`), Coming Soon pink sparkle (`#DB2777`), History teal clock (`#0D9488`).
  - Replaced Settings icon with a canonical 6-tooth gear/cogwheel in `WatchioIcons.kt` (`WatchioIconKind.Settings`), and reused it in `WatchioFullscreenPlayerScreen.kt` (`PlayerIconKind.Settings`).
  - Replaced Home primary cards, Home header actions, TV Guide, Coming Soon, and Settings category cards with reusable icon identities without changing button/card dimensions, actions, focus, navigation, or accessibility descriptions.
- Removed decorative icons beside category labels throughout:
  - Live TV (`CategoryRow` in `LiveTvScreens.kt`)
  - Movies (`MovieCategoryRow` in `MoviesScreens.kt`)
  - TV Shows (`SeriesCategoryRow` in `SeriesScreens.kt`)
  - Cleared decorative icons from Favourites, History, Search, and provider categories.
  - Preserved category text labels, item padding/spacing, selection highlighting, item counts, filtering, and focus transfer navigation intact.
  - Preserved actual top-right Search buttons and search icons across all screens (`LiveSearchIconButton`, `MoviesSearchIconButton`, `SeriesSearchIconButton`).

### Files changed

- `native-android/app/src/main/java/com/iamskorpz/watchioiptv/ui/icons/WatchioIcons.kt` (new centralized vector icon system)
- `native-android/app/src/main/java/com/iamskorpz/watchioiptv/ui/WatchioNativeApp.kt`
- `native-android/app/src/main/java/com/iamskorpz/watchioiptv/feature/live/LiveTvScreens.kt`
- `native-android/app/src/main/java/com/iamskorpz/watchioiptv/feature/movies/MoviesScreens.kt`
- `native-android/app/src/main/java/com/iamskorpz/watchioiptv/feature/series/SeriesScreens.kt`
- `native-android/app/src/main/java/com/iamskorpz/watchioiptv/feature/player/WatchioFullscreenPlayerScreen.kt`
- `native-android/app/src/test/java/com/iamskorpz/watchioiptv/WatchioIconsTest.kt` (new)
- `native-android/app/src/androidTest/java/com/iamskorpz/watchioiptv/HomeComposeTest.kt`
- `native-android/app/src/androidTest/java/com/iamskorpz/watchioiptv/LandscapeResponsiveComposeTest.kt`
- `AGENT_HANDOFF.md` updated in place.

### Validation

- Unit tests (`WatchioIconsTest`): PASS (2/2; identities, approved colors, and Settings slate identity color).
- Full JVM test suite (`.\gradlew.bat test`): PASS (1187 / 1187).
- Lint (`.\gradlew.bat lintDebug`): PASS (zero errors).
- Build assemblies (`assembleDebug`, `assembleLocal`, `assembleUitest`, `assembleUitestAndroidTest`): PASS.
- S22 connected UITEST:
  - `HomeComposeTest`: PASS (5/5).
  - `LandscapeResponsiveComposeTest#categoryRailsInLiveMoviesAndSeriesHaveCleanLabelsWithoutDecorativeIcons`: PASS (1/1; verifies category rails render clean labels without decorative icons and top-right search buttons remain present).
- `git diff --check`: PASS (zero whitespace/conflict errors).
- Rescue manifest `update.json` SHA-256: `AB1963BA44FBFDAFDC37EC60C6DADBDCF1D53E59F153CABE9E882026D83A94BB` (verified unchanged).
- BRAVIA device `192.168.1.49:5555`: untouched.

### Icon redesign commit and push record

- Feature commit: `3789c5f94131bf8c0207ea2a20786f7eb310590f` - `Redesign Watchio icons and refine category navigation`.
- Push to `origin/dev`: PASS. No force push, rebase, tag, or release.
- `origin/main` remained `0364d249ee513f0e814ca8163707e8c2ba47210c` and untouched.
- Rescue manifest SHA-256 after source commit/push: `AB1963BA44FBFDAFDC37EC60C6DADBDCF1D53E59F153CABE9E882026D83A94BB`.
- BRAVIA untouched. Untracked evidence preserved.

## 2026-09-27 - Watchio Settings gear icon refinement

### Implementation

- Refined Settings icon geometry in `ui/icons/WatchioIcons.kt` (`WatchioIconKind.Settings`):
  - Replaced stroked wireframe gear outline with a solid 6-tooth mechanical cogwheel.
  - Used `PathFillType.EvenOdd` with defined trapezoidal teeth (`rOuter = unit * 0.44f`, `rRoot = unit * 0.31f`, tooth tip half-angle 11.0°, flank angle 6.5°).
  - Clean circular cutout bore hole in center (`rHole = unit * 0.14f`).
  - Filled style renders sharp, unmistakable gear across Home top header action (`WatchioIconKind.Settings`) and fullscreen player controls (`PlayerIconKind.Settings`).

### Files changed

- `native-android/app/src/main/java/com/iamskorpz/watchioiptv/ui/icons/WatchioIcons.kt`
- `AGENT_HANDOFF.md` updated in place.

### Validation

- Full JVM test suite (`.\gradlew.bat test`): PASS (1187 / 1187).
- Lint (`.\gradlew.bat lintDebug`): PASS (zero errors).
- Build assembly (`assembleDebug`): PASS.
- S22 physical replacement install: PASS (`adb install -r native-android\app\build\outputs\apk\debug\app-debug.apk`); no uninstall or data clear.
- S22 physical screen captures:
  - Home top-right action bar: Clean, unmistakable solid gear icon.
  - Fullscreen player controls: Clean, sharp white gear icon.
- `git diff --check`: PASS (zero whitespace/conflict errors).
- Rescue manifest `update.json` SHA-256: `AB1963BA44FBFDAFDC37EC60C6DADBDCF1D53E59F153CABE9E882026D83A94BB` (verified unchanged).
- BRAVIA device `192.168.1.49:5555`: untouched. Untracked evidence preserved.

### Settings gear refinement commit and push record

- Feature commit: `fa7c77bc1b69733c30ea515d18ba84dfd02cf1f7` - `Refine Watchio Settings gear icon`.
- Push to `origin/dev`: PASS. No force push, rebase, tag, or release.
- `origin/main` remained `0364d249ee513f0e814ca8163707e8c2ba47210c` and untouched.
- Rescue manifest SHA-256 after source commit/push: `AB1963BA44FBFDAFDC37EC60C6DADBDCF1D53E59F153CABE9E882026D83A94BB`.
- BRAVIA untouched. Untracked evidence preserved.

## 2026-09-27 - Watchio DNS Login button removal from Xtream login screen

### Implementation

- Completely removed the `DNS LOGIN` button from the Xtream login screen (`XtreamProviderScreen` in `ui/WatchioNativeApp.kt`):
  - Removed `onDnsLogin` callback navigation from `composable("providers/xtream/add")`.
  - Removed `onDnsLogin: () -> Unit` parameter from `XtreamProviderScreen`.
  - Removed `dnsLoginFocus` FocusRequester.
  - Removed `XtreamLoginAction` for `DNS LOGIN` (`testTag("xtream-dns-login")`).
  - Rewired D-Pad navigation for predictable vertical focus:
    - `connectFocus` down navigation points directly to `quickLoginFocus`.
    - `quickLoginFocus` up navigation points directly to `connectFocus`.
  - Cleaned and balanced button spacing: replaced awkward gap with clean `Spacer(Modifier.height(8.dp))` between `QUICK LOGIN` and `Cancel`.
- Preserved underlying DNS Login implementation:
  - `composable("providers/dns/add")` route preserved.
  - `DnsLoginScreen` composable preserved.
  - `XtreamProviderViewModel.connectDns` backend logic preserved.
  - `WatchioDnsResolver` and unit tests in `WatchioDnsResolverTest.kt` preserved.
  - All saved accounts, credentials, provider configurations, and user data remain intact.

### Files changed

- `native-android/app/src/main/java/com/iamskorpz/watchioiptv/ui/WatchioNativeApp.kt`
- `native-android/app/src/androidTest/java/com/iamskorpz/watchioiptv/ProviderFormComposeTest.kt`
- `AGENT_HANDOFF.md` updated in place.

### Validation

- Full JVM test suite (`.\gradlew.bat test`): PASS (1187 / 1187 passed).
- Lint (`.\gradlew.bat lintDebug`): PASS (zero errors).
- Build assembly (`assembleDebug`, `assembleUitest`, `assembleUitestAndroidTest`): PASS.
- S22 connected UITEST (`connectedUitestAndroidTest`):
  - `ProviderFormComposeTest`: PASS (7 / 7 passed, 0 failed; asserted absence of `xtream-dns-login` and clean D-pad traversal).
- S22 physical device verification:
  - Installed debug APK with `adb install -r native-android\app\build\outputs\apk\debug\app-debug.apk` (no uninstall or data clear).
  - Captured on-device screenshots (`s22-login-verified.png`, `s22-login-full.png`): confirmed `DNS LOGIN` button is completely removed, "or" divider sits cleanly between `SIGN IN` and `QUICK LOGIN`, and `Cancel` is evenly spaced.
  - D-pad bidirectional traversal physically verified on S22: `SIGN IN` <-> `QUICK LOGIN` <-> `Cancel` with no skipped steps or stuck focus.
  - Quick Login navigation verified working on device (`s22-quicklogin-screen.xml`).
  - Cancel navigation verified returning to Home screen.
- `git diff --check`: PASS (zero whitespace/conflict errors).
- Rescue manifest `update.json` SHA-256: `AB1963BA44FBFDAFDC37EC60C6DADBDCF1D53E59F153CABE9E882026D83A94BB` (verified unchanged).
- BRAVIA device `192.168.1.49:5555`: untouched. Untracked evidence preserved.

### DNS login removal commit and push record

- Feature commit: `e44923f5caf77528b3d0b287f3ba6f689addd288` - `Remove DNS Login button from Xtream login screen`.
- Push to `origin/dev`: PASS. No force push, rebase, tag, or release.
- `origin/main` remained `0364d249ee513f0e814ca8163707e8c2ba47210c` and untouched.
- Rescue manifest SHA-256 after source commit/push: `AB1963BA44FBFDAFDC37EC60C6DADBDCF1D53E59F153CABE9E882026D83A94BB`.
- BRAVIA untouched. Untracked evidence preserved.

## 2026-09-28 - Live TV NOW / NEXT / LATER release validation

### Implementation

- Added shared indexed EPG matching and NOW/NEXT/LATER calculation for Live TV.
- Live TV loads programme data in batches for visible channels and refreshes progress on a 60-second lifecycle-aware ticker.
- The compact channel rail remains unchanged; the selected channel drives a separate CURRENT PROGRAMME panel with NOW, NEXT, LATER, progress, time and missing-EPG fallback states.
- Programme matching remains provider-scoped. Channel focus does not start playback; existing playback selection remains intact.
- Reused the shared EPG match index in TV Guide to avoid duplicate matching logic.
- Corrected one stale Compose assertion to match the accepted missing-EPG wording, `No programme information`.

### Validation

- Full JVM tests: PASS.
- `lintDebug`: PASS (zero errors).
- `lintRelease`: PASS (zero errors).
- `assembleDebug`: PASS.
- `assembleRelease`: PASS.
- `assembleLocal`: PASS.
- `assembleUitest`: PASS.
- `assembleUitestAndroidTest`: PASS.
- Focused S22 isolated Compose tests: PASS (5/5) after correcting the stale missing-EPG text assertion.
- S22 physical acceptance already completed for compact rows, focused-channel updates, category changes and playback route; evidence remains untracked (`s22-live-now-next-channels.png`, `s22-live-now-next-category-changed.png`, `s22-live-now-next-playing.png`).
- `git diff --check`: PASS.
- Rescue manifest SHA-256 before release preparation: `AB1963BA44FBFDAFDC37EC60C6DADBDCF1D53E59F153CABE9E882026D83A94BB`.
- Release convention audit: current public release is `v0.1.4` / code 17, so the next public release is `v0.1.5` / code 18; canonical asset name remains `Watchio-IPTV.apk`.
- Expected public signing certificate remains `8A:76:E2:0B:7C:B2:E1:68:12:F5:05:12:75:A3:D1:12:FC:FB:AB:7C:24:24:C5:E8:97:F5:58:87:6B:CC:6F:F0` and must be verified on the final APK before publication.
- BRAVIA untouched. App data preserved. Untracked evidence preserved.

### Live TV feature commit record

- Feature commit: `b65ad56e7bead82e34074f6c9791484095b96446` - `Add Live TV now next and later programme details`.
- Intended push target: `origin/dev` only.

## 2026-09-28 - Home focus highlight and announcement Dismiss readability fixes (uncommitted)

### Bug 1 - Home primary-card focus

- Root cause: `WatchioCard` already supplied the shared focus border, scale, glow, and focused surface, but `HomePrimaryCard` painted an opaque full-card gradient and child surfaces over that mechanism. The previous overlay restored four-sided visibility but remained a separate thin edge border, so it could not match TV Guide's Control-role focus frame and visible focused-surface spacing.
- Fix: removed the large-card-only border overlay. `HomePrimaryCard` now uses the same `WatchioCard` Control-role focus mechanism as `HomeSecondaryPill`/TV Guide. Its original gradient is inset by the configured theme focus-outline width only while focused, exposing the shared focused surface as the same rounded inner spacing while the shared wrapper supplies ring width, colour, corner radius, scale, and glow. Touch actions, dimensions, identity colours, navigation order, refresh controls, and routes are unchanged.

### Bug 2 - Announcement Dismiss text

- Root cause: the Dismiss action used the Primary button variant. Primary keeps `selectedButtonText`, while a focused card uses the darker `focusedSurface`; this produced dark text on a dark focused surface.
- Fix: Dismiss now uses the existing Secondary button variant, which uses theme `buttonText`/`buttonSurface` tokens and remains readable in normal and focused states. Dismiss callback, Back behavior, focus trap, and touch behavior are unchanged.

### Files changed

- `native-android/app/src/main/java/com/iamskorpz/watchioiptv/ui/WatchioNativeApp.kt`
- `native-android/app/src/main/java/com/iamskorpz/watchioiptv/feature/startup/StartupNotifications.kt`
- `native-android/app/src/androidTest/java/com/iamskorpz/watchioiptv/HomeComposeTest.kt`
- `native-android/app/src/androidTest/java/com/iamskorpz/watchioiptv/StartupNotificationsComposeTest.kt`
- `AGENT_HANDOFF.md`

### Validation

- Full JVM test suite: PASS.
- `lintDebug`: PASS, zero errors.
- `assembleDebug`, `assembleUitest`, and `assembleUitestAndroidTest`: PASS.
- Focused isolated S22 UITEST: PASS, 2/2. Covers Live TV -> Movies -> Series D-pad focus traversal, Series activation, Back-to-Home focus restoration, Dismiss focusability, Dismiss touch activation, and callback behavior.
- S22 replacement install: PASS; no uninstall or data clear. Existing provider/session preserved.
- S22 comparison/validation: replacement install PASS with provider/session preserved. Captured TV Guide's working focus frame before the correction (`s22-tv-guide-focus-reference2.png`) and confirmed the implementation now routes large cards through that exact shared Control-role wrapper. Focus traversal/restoration and exclusive focus passed isolated S22 instrumentation 2/2. Final large-card screenshot capture remained limited because the physical S22 correctly stayed in touch input mode; no false D-pad visual claim is recorded.
- Announcement modal behavior was exercised on the physical S22 through isolated UITEST; no production announcement state or content was changed.
- `git diff --check`: PASS.
- Rescue manifest SHA-256: `AB1963BA44FBFDAFDC37EC60C6DADBDCF1D53E59F153CABE9E882026D83A94BB`.
- MAIN untouched. BRAVIA untouched. Untracked evidence preserved. No commit or push.

## 2026-09-28 - Home focus follow-up investigation (blocked; not fixed)

- The prior Home-focus completion claim is withdrawn. Repeated physical S22 captures still show no white frame on Live TV despite Android UIAutomator reporting the Live TV node focused.
- Proven physical state: focused node content description `LIVE TV, Updated last: 9:04 pm`, bounds `[108,286][784,921]`, `focusable=true`, `focused=true`; screenshot `s22-home-focus-live-final-mechanism.png` still has no visible frame.
- Input mode was not the blocker: real ADB D-pad key events moved Android focus onto the Live TV card. The temporary Activity/input-mode recovery experiment was removed.
- Rendering/modifier ordering remains implicated: TV Guide/Refresh transparent content exposes the shared `WatchioCard` focus treatment, while the large primary cards use a full-size gradient/content structure. However, speculative custom overlays, hard-coded strokes, single-target click handling, and large-card-only focus overrides did not satisfy physical acceptance and were removed as required.
- The existing diagnostic semantics test (`WatchioFocusVisualActive`) and prior primary-card Control-role/inset work remain uncommitted, but they are not sufficient proof of visible output.
- Physical results: Live TV FAIL; Movies NOT RE-VERIFIED; Series NOT RE-VERIFIED; TV Guide reference PASS from existing evidence. Required four-capture acceptance is incomplete.
- Task status: BLOCKED / NOT FULLY VERIFIED. No fix claim. Full validation gates were not rerun because no accepted root-cause fix was retained.
- Latest replacement install used only the authorised Samsung S22 test device; app data/session preserved. BRAVIA untouched.
- Rescue manifest SHA-256 remains `AB1963BA44FBFDAFDC37EC60C6DADBDCF1D53E59F153CABE9E882026D83A94BB`.
- No commit, push, release, tag, MAIN change, uninstall, or data clear.

## 2026-09-29 - Large Home focus-ring rendering continuation (blocked; candidate rejected)

- Reproduced on authorized S22 with real D-pad events. Android focus moves through Live TV, Movies, and Series, but no thick white frame appears.
- Explicit outer/inner content separation was tested: `WatchioCard` remained outer owner; gradient moved into an inner clipped box. Physical result exposed only thin normal top/bottom outline on Movies/Series, not the focused white ring.
- Moving the existing border into Material `Surface.border` and padding shared card content was also tested. Physical result remained unchanged.
- UIAutomator evidence shows the physically focused node is an outer clickable/focusable wrapper with empty description while the child carrying Watchio card semantics remains unfocused. Thus `collectIsFocusedAsState()` does not activate the shared visual state on the physical path, despite Android focus acquisition.
- Removing/reordering the redundant explicit `focusable` was tested and rejected: startup action activation or D-pad traversal regressed. Those changes and all rendering candidates were removed.
- No candidate met acceptance. Retained source remains prior uncommitted state; Announcement Dismiss fix unchanged.
- Candidate gates: JVM `1347/1347` PASS, `lintDebug` PASS, `assembleDebug` PASS, `assembleUitest` PASS, `assembleUitestAndroidTest` PASS, `git diff --check` PASS. These do not override failed physical acceptance.
- Physical results: Live TV FAIL; Movies FAIL; Series FAIL; TV Guide existing reference PASS. Required four-state acceptance not achieved.
- Evidence preserved untracked, including `s22-home-focus-live-nested-final.png`, `s22-home-focus-movies-nested-final.png`, `s22-home-focus-series-nested-final.png`, and related candidate captures/XML.
- Rescue manifest SHA-256 remains `AB1963BA44FBFDAFDC37EC60C6DADBDCF1D53E59F153CABE9E882026D83A94BB`.
- BRAVIA and MAIN untouched. No commit, push, release, tag, uninstall, or data clear.

## 2026-09-29 - Large Home focus owner mismatch fixed and physically accepted

### Root cause and fix

- Confirmed root cause: `WatchioCard` composed `Modifier.clickable(...)` and then a second explicit `focusable(...)`. Physical D-pad focus landed the redundant focus target, while the state used for the shared `WatchioCard` visual treatment did not represent that authoritative target.
- Removed the redundant explicit `focusable`; `WatchioCard` now has one effective interactive focus target owned by its existing clickable path.
- `WatchioCard` observes that target with `onFocusChanged`, so the same physical focus state drives scale, glow, focused surface, diagnostic semantics, and focus frame.
- Focus frame remains shared and theme-driven. The existing `WatchioCard` border is rendered as a topmost inset overlay so full-card gradient content cannot obscure it. No Home-specific or hard-coded white border was added.
- `HomePrimaryCard` now delegates focus requester, semantics, touch activation, and D-pad activation directly to `WatchioCard`, matching the coherent TV Guide path. No outer competing focus/click node remains.
- Announcement Dismiss text-colour fix remains unchanged.

### Physical S22 acceptance

- Device: authorised Samsung S22 test device (`SM-S901B`). Replacement install only; provider/session and app data preserved.
- Real D-pad focus and `DPAD_CENTER`:
  - Live TV visual focus PASS; activation opened Live TV once PASS.
  - Movies visual focus PASS; activation opened Movies once PASS.
  - Series visual focus PASS; activation opened Series once PASS.
  - TV Guide reference focus PASS; activation opened EPG Categories once PASS.
- Repeated traversal showed one moving ring, no stuck ring, no missing ring, and no neighbouring-card activation.
- Evidence preserved untracked:
  - `s22-focus-live-pass3.png`
  - `s22-focus-movies-pass.png`
  - `s22-focus-series-pass.png`
  - `s22-focus-tvguide-pass.png`
  - route XML: `s22-focus-live-open.xml`, `s22-focus-movies-open.xml`, `s22-focus-series-open.xml`, `s22-focus-tvguide-open.xml`

### Validation

- Focused S22 Compose test `homePrimaryCardsKeepVisibleDpadFocusAndRestoreLiveFocus`: PASS (1/1).
- Full JVM tests: PASS (1347/1347, zero failures/errors/skips).
- `lintDebug`: PASS, zero errors. Required isolated one-worker run after two combined Gradle batches stalled without results.
- `assembleDebug`: PASS.
- `assembleUitest`: PASS.
- `assembleUitestAndroidTest`: PASS.
- `git diff --check`: PASS.
- Rescue manifest SHA-256: `AB1963BA44FBFDAFDC37EC60C6DADBDCF1D53E59F153CABE9E882026D83A94BB`.
- BRAVIA untouched. MAIN untouched. Untracked evidence preserved. No commit, push, release, tag, uninstall, or data clear.

### DEV commit and push

- Feature commit: `00a984b2203ffb54cef613f4509508e3919fdb1c` - `Fix TV focus indicators and announcement dismiss styling`.
- Push target: `origin/dev` only.
- Push verification: PASS; feature commit matched `origin/dev` after fetch.
- Validation at commit time: focused S22 tests 2/2 PASS; JVM tests 1347/1347 PASS; `lintDebug`, `assembleDebug`, `assembleUitest`, `assembleUitestAndroidTest`, and `git diff --check` PASS.
- Rescue manifest SHA-256: `AB1963BA44FBFDAFDC37EC60C6DADBDCF1D53E59F153CABE9E882026D83A94BB`.
- MAIN and BRAVIA remained untouched. No release or tag was created. Untracked evidence remained uncommitted.

## 2026-10-03 - v0.1.6 updater reconciliation and release-candidate validation

- Starting DEV: `060a221417526fc000142b77fa81d48834ded6d1`; starting MAIN: `f97b7a141469d9119535b1fe89e2d5b60ff08027`.
- Reviewed MAIN release-line commits before reconciliation. Reusable common baseline now includes build-variant update-channel bindings, explicit update repository channel/manifest injection, `UpdateArtifactValidator`, package/SHA validation, cached verified APK reuse, and isolated UITEST fixtures/tests.
- Variant contract verified from generated BuildConfig: Debug=`dev`, Release=`stable`, Local=`local` with updates disabled, UITEST=`uitest` fixture URI.
- Approved DEV focus fix `00a984b2203ffb54cef613f4509508e3919fdb1c` and Announcement Dismiss Secondary styling are preserved.
- Release candidate metadata: `versionName=0.1.6`, `versionCode=19`; package remains `com.iamskorpz.watchioiptv`.
- Release APK preflight: 4,603,532 bytes; SHA-256 `282D7681C87B0935198FA1F65D40883CCB6F62B21DA7BF4638C3683798E3B726`.
- v0.1.6 signer SHA-256 `8A:76:E2:0B:7C:B2:E1:68:12:F5:05:12:75:A3:D1:12:FC:FB:AB:7C:24:24:C5:E8:97:F5:58:87:6B:CC:6F:F0` exactly matches public v0.1.5.
- JVM tests: PASS 1403/1403. `lintDebug`, `lintRelease`, `assembleDebug`, `assembleRelease`, `assembleLocal`, `assembleUitest`, `assembleUitestAndroidTest`, and `git diff --check`: PASS.
- Current S22 RC run unavailable because the authorized S22 was offline. Exact approved UI code retains prior physical PASS evidence; no fresh physical claim is made.
- Protected rescue manifest SHA-256 remains `AB1963BA44FBFDAFDC37EC60C6DADBDCF1D53E59F153CABE9E882026D83A94BB`.
- BRAVIA untouched. Existing evidence preserved. No secrets exposed.
- Target pushes: reconciled baseline to `origin/dev`, exact approved source promotion to `origin/main`, then public `v0.1.6` release.

### v0.1.6 publication and synchronized baseline

- DEV reconciliation/application-baseline commit: `c921d9b6f473b259488a856b47dceecbe2b69eaf` (`Reconcile updater architecture for v0.1.6`).
- MAIN promotion: safe fast-forward to the exact `c921d9b6f473b259488a856b47dceecbe2b69eaf` application baseline; no rebase or force push.
- Stable release commit: `4615a201f67c42ffeeee26835c9d8231b0653dcf` (`Prepare stable v0.1.6 release`).
- Tag: `v0.1.6`, verified at `4615a201f67c42ffeeee26835c9d8231b0653dcf`.
- Release: `Watchio IPTV v0.1.6` at `https://github.com/IAMSKORPZ/Watchio-IPTV/releases/tag/v0.1.6`.
- APK: `Watchio-IPTV.apk`, 4,603,532 bytes, SHA-256 `282D7681C87B0935198FA1F65D40883CCB6F62B21DA7BF4638C3683798E3B726`.
- Production signer matches v0.1.5 exactly: `8A:76:E2:0B:7C:B2:E1:68:12:F5:05:12:75:A3:D1:12:FC:FB:AB:7C:24:24:C5:E8:97:F5:58:87:6B:CC:6F:F0`.
- Live immutable and permanent-latest APK downloads both match the published SHA-256 and report package `com.iamskorpz.watchioiptv`, version `0.1.6`, code 19.
- Live Stable manifest: PASS (`stable`, v0.1.6/code 19, exact APK SHA). A public v0.1.5/code 18 installation evaluates as update available.
- DEV binding: PASS (`dev` URL/channel). Protected legacy rescue manifest remains active at v0.1.4/code 17; current code 19 DEV builds will not downgrade. Local updates remain disabled; UITEST remains isolated at `watchio://uitest/update.json`.
- Final synchronization plan: fast-forward DEV to this post-release handoff state so DEV and MAIN share one application/updater architecture baseline. Build variants—not accidental branch divergence—own channel selection.
- Fresh S22 RC validation was unavailable because the authorized device was offline. Previously accepted exact focus/Dismiss implementation evidence remains preserved; BRAVIA untouched.
- Protected rescue manifest SHA-256 after release: `AB1963BA44FBFDAFDC37EC60C6DADBDCF1D53E59F153CABE9E882026D83A94BB`.

## 2026-10-03 - Announcements Inbox and archive workflow accepted

- Completed the Announcements redesign with Inbox and Archived Inbox views, persistent archive/restore actions, and responsive touch and TV/D-pad behavior.
- Archive state is stored independently in DataStore. Read/unread and dismissed state remain unchanged when an announcement is archived or restored.
- Archived announcements are excluded from the unread badge and startup popup while existing expiry, disabled, update-type, and non-dismissible behavior remains intact.
- Feature commit: `c78bf8826335e79075e6482856b9a6bbb12c45eb` (`feat(announcements): add inbox and archive workflow`).
- Full JVM tests: PASS, 1427/1427 with zero failures, errors, or skips.
- `lintDebug`: PASS with zero errors. `assembleDebug`: PASS. `git diff --check`: PASS.
- Authorized S22 replacement install and smoke test: PASS. Existing app data and provider session remained available. Inbox, Archived Inbox, tab switching, details, scrolling, and Back passed without a crash.
- User manual visual acceptance: PASS.
- API-22/AFTT compatibility work remains PARKED in a separate compatibility worktree and must not be merged accidentally.
- Public release remains v0.1.6. No v0.1.7 release is authorized.
- Protected rescue manifest remains unchanged at SHA-256 `AB1963BA44FBFDAFDC37EC60C6DADBDCF1D53E59F153CABE9E882026D83A94BB`.
- Push target: `origin/dev` only. MAIN, BRAVIA, AFTT, release state, tags, signing, and version metadata remain untouched.

## 2026-10-03 - Sports V2 Phase 2 API-Football source

- Added experimental API-Football support through the Phase 1 vendor-neutral `FixtureSource` architecture. Existing football-data.org remains the default; source selection requires an explicit internal/test configuration and does not change the current Sports UI.
- API client uses the official `https://v3.football.api-sports.io/` endpoint, Retrofit/OkHttp, `x-apisports-key`, UTC fixture queries, API error-envelope handling, paging DTOs, daily/per-minute quota headers, `Retry-After`, and typed unauthorized, rate-limited, network, unavailable, malformed, and no-data results.
- API-Football key storage uses the existing encrypted `SecretStore` boundary under `sports.api_football.api_key`. No key is stored in source, BuildConfig, domain/cache objects, logs, or committed fixtures. Network diagnostics log only masked request method/URL and never headers.
- `ApiFootballFixtureSource` capabilities: date/range fixtures, fixture by source ID, and live fixtures. API DTOs remain isolated from domain models.
- Normalization covers source-scoped fixture/team/competition/event identities; UTC `Instant` kickoff; venue; raw and normalized state; elapsed minute; current, halftime, full-time, extra-time, and penalty scores; goal/card/substitution/VAR/unknown events; provenance/fetch time; and empty broadcast data when unknown.
- Status mapping covers `TBD`, `NS`, `1H`, `HT`, `2H`, `ET`, `BT`, `P`, `SUSP`, `INT`, `FT`, `AET`, `PEN`, `PST`, `CANC`, `ABD`, `AWD`, `WO`, and `LIVE`, with unknown values safely normalized to `Unknown`.
- Central competition catalogue contains API-Football IDs for Premier League, UEFA Champions League, Championship, La Liga, Bundesliga, Serie A, and Ligue 1. Split seasons use their starting year; DTO season data is parsed but is not added to the Phase 1 domain because that model has no season field.
- Reused Room v7 Sports cache and existing TTL policy. Added single-fixture lookup/upsert and live retrieval/persistence without a new table or migration. Source identity remains `api-football:<upstream-id>` and is never inferred equivalent to a football-data.org identity.
- Comparison mode was intentionally deferred: no duplicate production calls and no premature cross-source fixture reconciliation.
- Synthetic focused API-Football/Sports V2 tests: PASS. Full JVM suite: PASS, 1,571/1,571 with zero failures, errors, or skips. `lintDebug`, `assembleDebug`, `assembleUitest`, `assembleUitestAndroidTest`, and `git diff --check`: PASS.
- Live API smoke test not run: no API-Football key was securely available in the development environment. S22 testing not run because this phase has no user-visible behavior. BRAVIA and AFTT untouched.
- Feature commit: `aefbff133760f56fdbf0fdfe5072778f45298904` (`feat(sports): add API-Football v2 source`). Push target: `origin/dev` only.
- Room remains v7. Protected rescue manifest remains unchanged at SHA-256 `AB1963BA44FBFDAFDC37EC60C6DADBDCF1D53E59F153CABE9E882026D83A94BB`. Existing 427 untracked evidence files remain preserved.
- API-22/AFTT compatibility work remains PARKED in a separate compatibility worktree.
- Next planned Sports task: `SPORTS V2 PHASE 3 — BROADCAST DATA PROOF`, evaluating SoccersAPI and TheSportsDB through `BroadcastSource` before ProviderChannelMatcher V2.

## 2026-10-04 - Sports V2 Phase 3 broadcast data proof

- Added independent `SoccersApiBroadcastSource` and `TheSportsDbBroadcastSource` implementations behind the existing vendor-neutral `BroadcastSource` boundary. Public sports metadata remains separate from private provider channels, EPG, credentials, and playable streams.
- Current SoccersAPI v2.2 contract verified against official documentation: `https://api.soccersapi.com/v2.2/`, `user` plus `token` query authentication, date broadcast schedules using `broadcast?t=schedule&include=tvs`, 100-item pagination, fixture/channel/country metadata, `401` invalid credentials, `403` plan/league restrictions, and `429` allowance exhaustion. Free accounts carry Standard broadcast datasets but are limited to three dashboard-selected leagues and a daily allowance.
- Current TheSportsDB contract verified against official documentation: free v1 uses an API key in the URL path, `eventsday.php` for fixture candidates, and `lookuptv.php` for event broadcasts. Free limits are three day events, two event-TV rows, and 30 requests/minute. Free API use is for development and cannot be used to publish an app-store app; no public development key was embedded. V2 uses an `X-API-KEY` header but is premium-only.
- SoccersAPI username/token and TheSportsDB key use dedicated existing `SecretStore` namespaces. Query credential diagnostics were already masked; masking now also removes v1 API keys embedded in `/api/v1/json/{key}/...` paths. No credentials enter domain/cache objects or logs.
- Cross-source reconciliation uses source-scoped IDs only as evidence, never as equivalent IDs. Candidate matching requires ordered home/away teams, competition, and kickoff within 15 minutes. Exact direct-name/time matches and strong alias/tolerance matches are explicit; reversed teams, wrong competition/date, and ambiguous candidates are rejected without attaching broadcasts.
- Team normalization is conservative and covers only required proof aliases. Broadcaster normalization uses Unicode, case, whitespace, and punctuation only; it does not strip HD/FHD/UHD/4K/VIP/RAW/BACKUP markers.
- Country normalization maps UK/United Kingdom/Great Britain to `GB`, US variants to `US`, uppercases other two-letter ISO codes, and preserves England/Scotland/Wales/Northern Ireland as `GB-ENG`, `GB-SCT`, `GB-WLS`, and `GB-NIR`. Unknown values are retained unchanged.
- `SportsBroadcastEvidence` records source broadcaster identity, source fixture ID, reconciliation confidence, original country/region, and fetch time. Aggregation preserves multiple broadcasters, merges genuine same-name/same-country duplicates across sources, combines evidence, retains same broadcaster in different countries, and keeps distinct channels/disagreements separate.
- `BroadcastRepository` uses SoccersAPI as primary evidence and TheSportsDB as secondary/fallback evidence. It handles primary/secondary success, no-data, disagreement, rate limiting, unavailable sources, and stale fallback.
- Broadcast cache is fixture-scoped and source-scoped process memory with fetched/expiry timestamps. TTLs are 8 hours for far-future, 1 hour inside 24 hours, 30 minutes near kickoff, 1 hour live, and 24 hours completed. Persistent broadcast caching would require a deliberate Room v8 migration, so Room remains v7 and no migration was added.
- Synthetic focused broadcast tests: PASS. Full JVM suite: PASS, 1,667/1,667 with zero failures, errors, or skips. `lintDebug`, `assembleDebug`, `assembleUitest`, `assembleUitestAndroidTest`, and `git diff --check`: PASS.
- SoccersAPI live proof not run: credential unavailable. TheSportsDB live proof not run: no securely configured publishable credential; public development key intentionally not used. No physical device test was needed because Sports UI remains unchanged.
- Decision gate: **E — implementation works, but live evidence is insufficient because credentials were unavailable.** Do not start Phase 4 against real users until a small credentialed broadcast coverage proof succeeds and TheSportsDB production licensing is resolved.
- ProviderChannelMatcher V2 and EPG verifier V2 remain unimplemented. Existing Sports UI, playback, football-data.org default behavior, API-Football, provider isolation, version/signing/release state, and update channels remain unchanged.
- Feature commit: `bb6f16e51394299be8ed302c01f8a474dc67dcc2` (`feat(sports): add broadcast data sources`). Push target: `origin/dev` only.
- Protected rescue manifest remains unchanged at SHA-256 `AB1963BA44FBFDAFDC37EC60C6DADBDCF1D53E59F153CABE9E882026D83A94BB`. Existing 427 untracked evidence files remain preserved. API-22/AFTT compatibility work remains PARKED; BRAVIA and AFTT untouched.
- Conditional next task: `SPORTS V2 PHASE 4 — PROVIDER CHANNEL MATCHER + EPG VERIFICATION`, only after credentialed live broadcaster proof establishes usable coverage.

## 2026-10-04 - Sports V2 Phase 3.5 live SoccersAPI coverage proof

- Ran a credentialed live proof against only selected SoccersAPI leagues: Premier League `583`, Championship `574`, and UEFA Champions League `539`. All three league records and current seasons were accessible. Credentials remained local, encrypted, unprinted, and outside Git.
- Used 15 API requests. Final reported allowance was 85 requests remaining; no `429` or other rate-limit response occurred.
- Examined nine fixture-specific broadcast samples, three per league. All nine returned broadcaster data and UK/home-nation records. Examples included Sky Sports Main Event, Sky Sports Premier League, Sky Sports Football, Sky Sports+, TNT Sports channels, NOW, SKY GO Extra, HBO Max, BBC Radio 5 Live, and TalkSport records.
- Country metadata was detailed and generally usable. Great Britain records used `cc=gb`; one England record used `cc=en`. International channel records were extensive. Distinct channels survived and exact duplicate records were absent in selected samples.
- Live fixture identity, ordered teams, competition, kickoff, and source fixture IDs matched Phase 3 reconciliation inputs. Identical live candidates resolve as `EXACT`; existing alias and 15-minute tolerance coverage remains `STRONG`; ambiguous and no-match candidates remain blocked by focused tests.
- Found and fixed one genuine country-normalization bug: SoccersAPI `cc=en` previously normalized to `EN` instead of `GB-ENG`. Added minimal mapping and regression assertion.
- Decision: **A - STRONG**. Real fixture-specific UK broadcaster coverage is sufficient to begin ProviderChannelMatcher V2 with provider-channel and EPG verification fallbacks. Recommended Phase 4 inputs remain `SportsFixture`, `SportsBroadcast[]`, active provider channels, and EPG programmes.
- Canonical broadcaster aliases are feasible, but aliases must preserve distinct services/channels and distinguish TV, streaming, and radio records rather than collapsing by brand.
- Focused SoccersAPI source, reconciliation, repository, credential-store, and new normalization tests: PASS. Full JVM suite, `lintDebug`, `assembleDebug`, `assembleUitest`, `assembleUitestAndroidTest`, and `git diff --check`: PASS.
- Protected rescue manifest remains unchanged at SHA-256 `AB1963BA44FBFDAFDC37EC60C6DADBDCF1D53E59F153CABE9E882026D83A94BB`. MAIN, API-22 worktree, BRAVIA, AFTT, releases, versions, signing, and updater manifests remained untouched.

## 2026-10-04 - Sports V2 Phase 4 complete experience

- Completed the one-path Sports V2 experience: API-Football when securely configured and healthy, football-data.org fallback, cached fixture presentation, official broadcast lookup, active-provider channel matching, EPG verification, confidence ranking, explicit channel selection, and the existing Live TV/Media3 playback route.
- Added a strict versioned bundled broadcaster-alias catalogue and deterministic `ProviderChannelMatcherV2`. Normalization handles Unicode, separators, country prefixes, quality/codec labels, backup/raw/VIP penalties, and numbered-channel conflicts. Linear TV is matchable; streaming and radio records remain metadata only.
- EPG verification independently scores team aliases, competition, and timezone-safe kickoff proximity while rejecting a clearly conflicting fixture. Confidence is classified as VERIFIED, STRONG, or POSSIBLE; generic sports naming alone never creates a recommendation.
- Active-provider isolation is retained. Multiple legitimate broadcasters remain available, obvious provider variants are bounded and deterministically ranked, and no provider credentials or stream URLs enter Sports domain records.
- Removed the obsolete heuristic `SportsChannelMatcher`; V2 is the sole user-visible candidate path.
- SoccersAPI date schedules now use a 30-minute date cache so fixture cards do not duplicate schedule requests. Broadcast cache remains process-memory; Room remains v7.
- Sports UI now includes competition filters, compact responsive fixture cards, team-logo fallback, scheduled/live score and minute states, UK/home-nation broadcaster labels, explicit channel chooser, neutral unavailable/no-match states, and refresh-with-cached-content behavior. Playback requires an explicit action and reuses the existing Live TV route.
- Added minimal Sports Data settings for secure SoccersAPI username/token entry. Stored secrets are never redisplayed. API-Football remains optional; football-data.org remains functional fallback.
- Full JVM suite: PASS, 1,683/1,683 with zero failures, errors, or skips. `lintDebug`, `assembleDebug`, `assembleUitest`, `assembleUitestAndroidTest`, and `git diff --check`: PASS.
- Authorized S22 isolated Sports Compose class: PASS, 15/15 after correcting one test-only duplicate-text assertion. Replacement debug install: PASS; existing provider/session preserved. Sports opened without crash and empty/date navigation rendered correctly. Seven adjacent days contained no fixtures, so real broadcaster candidates and real playback were not physically verifiable in this pass; deterministic candidate/playback callback coverage passed.
- Evidence added as untracked files and intentionally excluded from Git. All 427 pre-existing untracked evidence files remain preserved.
- Protected rescue manifest remains unchanged at SHA-256 `AB1963BA44FBFDAFDC37EC60C6DADBDCF1D53E59F153CABE9E882026D83A94BB`.
- API-22/AFTT compatibility work remains PARKED. The customer reports the experimental API-22 build works, but compatibility promotion/reconciliation has not been performed.
- MAIN, API-22 worktree, BRAVIA, AFTT, releases, tags, version metadata, signing, package IDs, update channels, and Room schema were untouched. Push target: `origin/dev` only.
- Feature commit `fb99e109074f12ab8d8d4a5b81d9549199b5cb5b` (`feat(sports): complete sports v2 experience`) pushed successfully to `origin/dev`.

## 2026-10-04 - Sports UX redesign and match reminders

- Previous Sports V2 UI failed user acceptance. Backend matching, EPG verification, source fallback, caching, provider isolation, polling, and Media3 playback architecture remain intact.
- Replaced repeated-only date navigation with a clear selected-date control. Pressing the center date opens a responsive calendar with month navigation, visible today/current selection, direct date selection, touch support, one focus target per day, standard Watchio focus framing, and Back-to-dismiss behavior. Previous/next day shortcuts remain.
- Simplified selected-date content: compact competition filters, cleaner fixture hierarchy, prominent scheduled/live/final state, explicit `NOTIFY ME`/`NOTIFICATION ON`, and Watch actions only where appropriate. Empty dates show a clear `NO MATCHES ON THIS DATE` state without removing date context.
- Match reminders use DataStore, so Room remains v7 and no database migration is required. Reminder identity is source plus upstream fixture ID; persisted snapshots contain only safe fixture metadata and never credentials, provider details, or stream URLs.
- WorkManager schedules one unique reminder approximately five minutes before kickoff. Jobs survive process/device restart through WorkManager persistence. Toggling off cancels work; duplicate scheduling uses unique replacement; refreshed kickoff changes reschedule; postponed/cancelled/finished fixtures are suppressed or completed.
- A dedicated `Watchio Sports` Android notification channel handles background reminders. Android 13+ permission is requested from `NOTIFY ME`; denial does not break in-app reminders. Notification taps open Sports. No broad alarm or minute polling was added.
- Foreground Sports alerts are local, separate from AnnouncementRepository/inbox/archive/badges. Alert-time availability is resolved through current broadcasts, current active provider channels, EPG verification, and Sports V2 confidence. VERIFIED/STRONG expose `WATCH NOW`; POSSIBLE uses `CHOOSE CHANNEL`; no match shows neutral availability text. Raw playback URLs are never persisted.
- Added deterministic reminder tests for five-minute calculation, persistence, toggle/cancellation, duplicate prevention, kickoff rescheduling, cancelled/live/finished handling, and safe snapshot content. Updated Sports Compose coverage for calendar opening, month navigation, date selection, Back dismissal, reminder action/state, and existing fixture/channel behavior.
- Full JVM suite: PASS, 1,699/1,699 with zero failures, errors, or skips. `lintDebug`, `assembleDebug`, `assembleUitest`, `assembleUitestAndroidTest`, and `git diff --check`: PASS. S22 isolated Sports class: PASS, 19/19.
- Authorized S22 replacement install: PASS; provider/session preserved. Redesigned empty-date shell and calendar were physically inspected. Initial calendar cell truncation was found physically and corrected with dedicated compact focusable day cells; all dates then rendered. Live fixtures were unavailable, so real reminder firing and real `WATCH NOW` playback remain pending user/fixture acceptance; synthetic flows are covered.
- Protected rescue manifest remains unchanged at SHA-256 `AB1963BA44FBFDAFDC37EC60C6DADBDCF1D53E59F153CABE9E882026D83A94BB`. Pre-existing evidence remains untracked and preserved.
- API-22/AFTT compatibility work remains PARKED. Customer reports experimental API-22 build works, but promotion/reconciliation remains incomplete. MAIN, BRAVIA, AFTT, releases, tags, versions, signing, package IDs, updater manifests, and update channels remain untouched. Push target: `origin/dev` only.
- Feature commit `50a1f84e25353c354fc58181dd39f444514d67e7` (`feat(sports): redesign navigation and add match reminders`) pushed successfully to `origin/dev`.

## 2026-10-04 - Sports themed actions, explicit playback, and 15-minute reminders

- Changed the single reminder lead-time configuration from five to fifteen minutes. New reminders use the central `SportsReminderRepository.LEAD_TIME`; reconciliation also reschedules persisted reminders whose old trigger no longer matches the current rule, even when kickoff itself is unchanged.
- Reused Watchio theme components for date navigation, filters, cards, reminder actions, unavailable states, channel chooser text, and playback actions. Previous/date/next now share standard themed control styling; no Sports-only black button styling was added.
- Competition filters now use responsive lazy-row spacing: short lists center within the available Sports area, while long lists retain horizontal scrolling with start/end padding. Selected state remains owned by `WatchioChip`; focus remains an independent Watchio focus state.
- Removed playback semantics from the fixture card. Playback matching now starts only from an explicit action: live fixtures show `▶ WATCH LIVE`, scheduled fixtures with broadcaster data show `CHOOSE CHANNEL`, and live fixtures with unavailable broadcaster data show disabled `NO CHANNEL FOUND`. VERIFIED/STRONG candidates expose `▶ WATCH LIVE`; POSSIBLE candidates retain chooser wording; multiple candidates use the existing provider-isolated chooser and existing Live TV/Media3 route.
- Fixture action layout stacks on narrow content widths and stays right-aligned/compact on wider phone, tablet, and TV widths. Reminder state uses icon plus text, not color alone.
- Added/updated Compose coverage for centered short filters, scrollable long filters, first/last reachability, D-pad traversal, touch scrolling, explicit playback, no card playback, VERIFIED/STRONG/POSSIBLE behavior, and disabled unavailable state. Updated reminder tests to the 15-minute rule.
- Full JVM suite: PASS, 1,699/1,699 with zero failures, errors, or skips. `lintDebug`, `assembleDebug`, `assembleLocal`, `assembleUitest`, `assembleUitestAndroidTest`, focused Sports compilation, and `git diff --check`: PASS.
- S22 device validation was unavailable in this pass: the authorised Samsung S22 test device was not connected; only offline `emulator-5554` appeared. No replacement install, instrumentation, or physical UI validation was claimed. Existing provider/session data was untouched.
- Protected rescue manifest remains unchanged at SHA-256 `AB1963BA44FBFDAFDC37EC60C6DADBDCF1D53E59F153CABE9E882026D83A94BB`. MAIN, Room v7, API-22 worktree, BRAVIA, AFTT, releases, tags, versions, signing, updater manifests, and update channels remain untouched. Existing untracked evidence remains preserved.
- Feature commit `7041dfdd396a9a4924ce931baa7a4dfd4aed084d` (`fix(sports): polish themed actions and playback UX`) pushed successfully to `origin/dev`. Physical S22 acceptance remains the only outstanding validation because the authorized device was offline.

## 2026-10-04 - Global Search V2

- Audit found a useful existing base: Global Search already used active-provider-scoped local Room catalogues, one ViewModel, 250ms job cancellation, grouped Live/Movies/Series results, Watchio cards, and existing Live/Movie/Series navigation routes. Weak points were SQL-substring candidate filtering, limited punctuation handling, no fuzzy matching, no recents, no explicit state model, no provider-switch invalidation, and a blank empty-query screen.
- Search V2 retains local catalogue access and Room v7. No provider network request occurs per keystroke. One shared repository searches only the captured active provider, and ViewModel observes provider changes, cancels obsolete work, clears stale results, reloads provider-scoped recents, and checks query/scope/provider before publishing results.
- Central normalization now handles case, Unicode diacritics, whitespace, punctuation, apostrophes, separators, common country prefixes, quality suffixes, and meaningful numbers. Display names remain untouched.
- Deterministic ranking is exact, prefix, token-prefix, contains, then conservative bounded edit-distance fuzzy. One-character queries allow exact/prefix behavior only; short substring/fuzzy matches are suppressed. Stable provider order breaks equal-rank ties, and stable provider/type/content identity removes only proven duplicates.
- Global Search uses local Xtream/M3U catalogues on `Dispatchers.IO`; result limits remain bounded. No EPG-title search was added because current EPG access would require repeated per-channel lookups or new indexed/schema work. Per-screen Live/Movies/Series UX remains unchanged; broad normalization concepts are shared, but Global Search-specific country/quality stripping was deliberately not forced into local category searches.
- Added provider-scoped local recent queries, maximum 10, newest first, normalized deduplication, select/remove/clear-all, and persistence through private app `SharedPreferences`. Only query text is stored; no credentials, provider URLs, stream URLs, keys, or result metadata.
- UI now has themed Search Home recents, clear-all/removal controls, explicit idle/searching/results/no-results/error states, readable query-specific no-results messaging, grouped Live TV/Movies/Series presentation, artwork fallbacks, a visible Live `WATCH` cue, and existing Watchio focus/card styling. Existing route activation and back-stack state preserve query/results/focus where Compose navigation retains the destination.
- Added JVM coverage for Unicode/punctuation/apostrophe/hyphen/country/quality/number normalization, exact-to-fuzzy ordering, short-query safety, fuzzy positive/negative behavior, and deterministic deduplication. Added Room/instrumentation coverage for provider switching/isolation, local fuzzy/punctuation lookup, 30,000-row bounded results, and scoped recents. Added Compose coverage for Search Home, recents, clear-all, grouped results, activation, no-results, and focus-without-activation.
- Full JVM suite: PASS, 1,715/1,715 with zero failures, errors, or skips. `lintDebug`, `assembleDebug`, `assembleUitest`, `assembleUitestAndroidTest`, focused Search compilation, and `git diff --check`: PASS.
- Authorized S22 went offline before Search instrumentation/physical validation; only offline `emulator-5554` appeared. No alternate device was targeted. Replacement install, real-catalogue Search inspection, activation, Back/query restoration, and recents physical acceptance remain pending. Existing session/provider data was not cleared or uninstalled.
- Sports V2 UI remains user accepted; real timed-reminder/live-playback acceptance remains opportunistic. API-22 compatibility work remains PARKED; customer previously reported experimental API-22 build works. Quick Login redesign remains next after Search; Settings Input redesign remains after Quick Login.
- Protected rescue manifest remains unchanged at SHA-256 `AB1963BA44FBFDAFDC37EC60C6DADBDCF1D53E59F153CABE9E882026D83A94BB`. MAIN, BRAVIA, AFTT, API-22 worktree, Room schema, releases, tags, versions, signing, package IDs, and update channels remain untouched. Existing evidence remains untracked and preserved.
- Feature commit `66d3662443f08860fb252cdac07da52fd7226ac2` (`feat(search): overhaul global search experience`) pushed successfully to `origin/dev`. Physical S22 acceptance remains pending because the authorized device disconnected before instrumentation/install.

## 2026-10-04 - Search modal focus and Movies ranking correction

- Root cause of both giant search-panel focus outlines: Global Search and Movies Search used the interactive `WatchioCard` component as their outer structural dialog surface. That component owns focus-border semantics, so descendant focus could produce a modal-sized focus frame. Both structural shells now use neutral themed Material `Surface` containers; only actionable fields, buttons, filters, and result cards retain focus behavior.
- Root cause of Movies Search result mismatch: the Movies-tab runtime path bypassed Global Search V2 ranking and used DAO substring results in provider order. Movies Search now loads the active provider's local movie catalogue and applies the same title-only exact, prefix, token-prefix, contains, and conservative fuzzy rank classifier used by Global Search. Genre, plot, cast, category, and other metadata do not influence title relevance.
- Added a synthetic `cars` regression proving `Cars` ranks first, `Cars 2`/`Cars 3` rank as strong prefixes, `Riding in Cars with Boys` follows, `Scars of Dracula` is rejected, and Movies-tab ordering equals Global Search ordering for the same catalogue.
- Expanded Compose coverage proving both outer panels and results/grid containers do not own focus, Movies Search field/Close/Clear/result controls remain focusable, result focus does not activate content, and explicit activation still opens the existing details callback.
- Focused JVM tests: PASS. Full JVM suite: PASS, 1,719/1,719 with zero failures, errors, or skips. `lintDebug`, `assembleDebug`, `assembleUitest`, `assembleUitestAndroidTest`, and `git diff --check`: PASS.
- Authorized S22 isolated Global Search and Movies Search tests: PASS, 2/2. Replacement debug install: PASS; existing provider/session remained present. Physical screenshots confirmed both modal shells render without the giant outer focus outline and the active search field alone receives the focus frame. Automated ADB text injection queued duplicate characters in the real Movies field, so real-provider `cars` ordering and manual result traversal/activation remain pending user physical acceptance; deterministic ranking and isolated focus/activation tests passed.
- Safe reportable evidence remains untracked: `s22-global-search-focus-fix.png`. Movies screenshots containing the real provider catalogue remain private, untracked, and must not be shared. Existing evidence files remain preserved.
- Protected rescue manifest remains unchanged at SHA-256 `AB1963BA44FBFDAFDC37EC60C6DADBDCF1D53E59F153CABE9E882026D83A94BB`. MAIN, BRAVIA, AFTT, API-22 worktree, Room schema, releases, tags, versions, signing, package IDs, updater manifests, and update channels remain untouched. Changes remain uncommitted and unpushed for review.

### Movies Search poster-layout acceptance adjustment

- User physical acceptance confirmed the `cars` ranking and both modal-focus fixes, but rejected the shallow clipped Movies Search poster viewport.
- Movies Search now uses nearly the full available modal height, compact 36dp header/action rows, a 48dp search field, reduced outer/gap padding, and a responsive 100dp adaptive grid. Existing `MovieCard` remains authoritative, retaining its 2:3 poster, crop behavior, rating overlay, title region, and individual Watchio focus frame.
- Added Compose regression proof for a non-focusable but vertically scrollable result grid, 2:3 portrait poster geometry, useful poster height, full first-poster visibility after IME dismissal, multiple-result layout, focus without activation, and explicit activation. Existing modal-focus and ranking coverage remains intact.
- Full JVM suite: PASS, 1,719/1,719 with zero failures, errors, or skips. `lintDebug`, `assembleDebug`, `assembleUitest`, `assembleUitestAndroidTest`, and `git diff --check`: PASS. Authorized S22 focused Search tests: PASS, 2/2.
- Authorized S22 replacement debug install: PASS; existing provider/session preserved. Movies Search is open on the S22 for user visual acceptance. Private real-catalogue screenshots remain untracked and must not be shared.
- Protected rescue manifest remains unchanged at SHA-256 `AB1963BA44FBFDAFDC37EC60C6DADBDCF1D53E59F153CABE9E882026D83A94BB`. No commit or push was performed. MAIN, BRAVIA, AFTT, API-22 worktree, releases, versions, signing, and updater files remain untouched.

## Movies search catalogue and readability follow-up (2026-10-04)

- Fixed `WatchioSearchTextField` to use Watchio semantic text, cursor, label, border, and container colours. Typed search text is now readable on the dark Movies search panel.
- Fixed Movies search state races: provider/category refresh jobs can no longer replace an active search, stale category results are cleared immediately, and late results are applied only to the matching query.
- An active Movies search always queries the complete selected provider movie catalogue; the selected category is retained only as browsing context.
- Added an explicit `Searching…` state so a large catalogue scan does not briefly present stale results or a false zero-result message.
- S22 replacement install preserved the existing provider/session. Physical check with `union` returned 13 matching catalogue results while `JUST RELEASED HOLLYWOOD` remained selected; typed text was white and readable.
- Validation: targeted movie ranking test PASS; full `test`, `lintDebug`, `assembleDebug`, `assembleLocal`, `assembleUitest`, and `assembleUitestAndroidTest` PASS; `git diff --check` PASS.
- S22 only. BRAVIA untouched. No commit or push. Untracked evidence preserved.
- Protected rescue manifest SHA-256: `AB1963BA44FBFDAFDC37EC60C6DADBDCF1D53E59F153CABE9E882026D83A94BB`.

### Final acceptance correction

- S22 review accepted poster direction: portrait 2:3 cards, responsive grid, poster-only focus, and expanded results area remain intact.
- Query clipping root cause was the Movies overlay forcing Material `OutlinedTextField` to `48.dp`, below its supported single-line content height. Field now uses `56.dp`; `cars`, uppercase text, numbers, descenders, cursor, label, and theme colours remain within the control.
- Category-scope root cause was ViewModel search still travelling through category-shaped `moviePage(category, query)` calls while category reload jobs could replace search state. Repository now owns dedicated `searchMovies(providerId, query)` with no category parameter.
- Search candidates are every Room movie belonging to current active provider, then filtered defensively by provider and ranked through shared SearchRelevance rules. UI category remains selected and is reloaded when query clears.
- Provider changes are rechecked before results publish, preventing stale-provider results. Result count and lazy grid now use the same complete ranked result list; no hidden `take(120)` subset.
- Regression proof covers ACTION/FAMILY/DRAMA/ALL category matrix, `Cars`/`Cars 2`/`Cars 3` before weaker `Riding in Cars with Boys`, Global Search ranking parity, and second-provider exclusion.
- Focused S22 Compose tests: 2/2 PASS after accounting for IME animation. Final JVM: 1,727/1,727 PASS. `lintDebug`, `assembleDebug`, `assembleUitest`, `assembleUitestAndroidTest`, and `git diff --check`: PASS.
- Physical S22: replacement install preserved session/provider; complete `cars` query text visibly renders without clipping. Cursor and final real-catalogue result completion still require user acceptance because later automation was interrupted by pre-existing playback navigation.
- Room remains v7. BRAVIA/AFTT untouched. No commit or push.

## 2026-10-09 - Movies Search performance optimisation

- User physically accepted Movies Search correctness, full active-provider catalogue scope, category independence, readable query text, poster layout, and focus behavior. Remaining reported blocker was very slow real-catalogue search performance.
- Profiling found Movies-tab search bypassed the existing `MovieCatalogCache`: every debounced query reloaded and materialised every provider movie from Room, rebuilt display models, then repeated Unicode normalization and tokenization for every title. A preserved privacy-safe S22 database snapshot contained 36,973 movies; reading an equivalent full projection took 323.514ms on the development host before Android model conversion/ranking. No private titles or provider identifiers were emitted.
- Pre-fix synthetic ranking-only timings for 30,003 candidates were: exact 128.134ms, prefix 136.228ms, contains 149.850ms, fuzzy 172.689ms, and no-match 152.360ms. These exclude Room and entity conversion.
- Movies Search now reuses the existing provider-scoped in-memory catalogue snapshot. Normalized title and token data are prepared once per snapshot, and warm queries perform no Room query or repeated title normalization. ViewModel starts a background snapshot warmup after normal Movies content loads.
- Post-fix synthetic timings for 30,003 candidates were: one-time snapshot preparation 150.924ms; warm exact 11.000ms, prefix 22.205ms, contains 10.834ms, fuzzy 48.709ms, and no-match 8.889ms. Ranking semantics and the existing 500-result logical limit remain unchanged.
- Cache invalidation remains wired to Xtream/M3U movie refresh callbacks. Provider changes use independent snapshots; refresh invalidation rebuilds the snapshot. Cache contains movie navigation/display models plus normalized title metadata only and remains process-memory only.
- Movies query debounce is 200ms. `collectLatest`, category-job cancellation, provider/query rechecks, and search-state guards prevent obsolete work or stale provider/category results from publishing.
- Added regression coverage for 1,000/10,000/30,000 synthetic catalogues, exact/prefix/contains/fuzzy/no-match profiles, rapid `c`/`ca`/`car`/`cars` debounce, prepared snapshot reuse, provider isolation, and refresh invalidation. Existing Cars/Global Search parity tests remain intact.
- Full JVM suite: PASS, 1,735/1,735 with zero failures, errors, or skips. `lintDebug`, `assembleDebug`, `assembleLocal`, `assembleUitest`, and `assembleUitestAndroidTest`: PASS. `git diff --check`: PASS.
- Authorized S22 was advertised by mDNS but rejected both direct and service-name ADB connection attempts. No install, focused instrumentation, live debug timing, or post-fix physical performance acceptance was possible in this pass. Existing app data/provider session were untouched. BRAVIA and AFTT were not accessed.
- Room remains v7. Protected rescue manifest remains unchanged at SHA-256 `AB1963BA44FBFDAFDC37EC60C6DADBDCF1D53E59F153CABE9E882026D83A94BB`. Existing untracked evidence remains preserved. No stage, commit, or push was performed.

## 2026-10-10 - Movies Search progressive/cancellable ranking follow-up

- Real S22 profiling against 37,002 active-provider movies proved the provider-scoped catalogue cache was warm and Room was no longer the delay: catalogue access was 0.121-0.213ms. Before this follow-up, `cars` ranking took 236.611ms; a five-character query took 632.138ms. Rapid typing also allowed obsolete CPU-bound ranking passes to continue despite `collectLatest`, competing with the final query.
- Movies Search now publishes deterministic exact/prefix/token-prefix/contains results first for queries of at least five normalized characters, then completes conservative fuzzy ranking. Strong results retain the same order when fuzzy results arrive. The debounce is 100ms instead of 200ms.
- Ranking is now cooperative-cancellable during the catalogue scan. It avoids provider-filter copies, per-item prepared-search wrapper allocation, fuzzy `Sequence`/temporary-list creation, and repeated title word splitting. Precomputed normalized title/word data remains provider-scoped and refresh-invalidated.
- Privacy-safe UI timings record query length, cache state, candidate/result counts, ranking phase, first-card latency, completion latency, and first-poster latency. No title, provider identifier, credential, URL, or other provider information is logged. Poster success is measured independently and remains asynchronous; poster loading does not gate result-card publication.
- Post-fix synthetic debug timings for 30,003 candidates: one-time snapshot 162.886ms; warm exact 13.938ms, prefix 28.760ms, contains 11.814ms, fuzzy 45.398ms, and no-match 17.410ms. These are JVM measurements, not claimed S22 UI latency.
- Regression coverage includes progressive strong/final ordering, rapid typing/debounce, Global Search ranking parity, full-provider category independence, provider isolation, prepared-cache reuse, and cache invalidation.
- Full JVM suite: PASS, 1,739/1,739 with zero failures, errors, or skips. `lintDebug`, `assembleDebug`, `assembleLocal`, `assembleUitest`, `assembleUitestAndroidTest`, and `git diff --check`: PASS.
- Authorized S22 replacement debug install: PASS; app data was not cleared or uninstalled. Focused connected tests passed 10/10: all eight `MoviesRepositoryInstrumentedTest` cases and two Movies Search Compose cases. Real-device testing used 37,005 active-provider movies. Warm catalogue access was 0.075-0.140ms; final-query strong ranking was 113.430ms, complete fuzzy ranking 170.170ms, complete results 395ms after input, first cards 431ms, and first poster callback 369ms. A second warm run measured first cards at 548ms and complete results at 493ms. The approximately 150ms first-card target was not met.
- Cold process-start testing found the remaining major defect: opening Movies Search before warmup completed rebuilt the 37,005-item prepared catalogue in 14,169.078ms. Cold complete results appeared at 14,779ms, first cards at 14,840ms, and first poster callback at 14,914ms. No data was cleared; cold state came only from force-stopping/restarting the debug process. Progressive strong results were calculated but Compose did not display cards before the final fuzzy state replaced them, so progressive rendering is not yet effective on-device. Evidence `s22-movies-search-performance-final.png` remains untracked. BRAVIA/AFTT were not accessed.
- Room remains v7. Protected rescue manifest remains unchanged at SHA-256 `AB1963BA44FBFDAFDC37EC60C6DADBDCF1D53E59F153CABE9E882026D83A94BB`. All untracked evidence remains preserved. Nothing was staged, committed, or pushed.

## 2026-10-11 - Unified Search V3 implementation and validation

- Live TV, Movies, Series, and Global Search now use one active-provider-only `SearchRepository` snapshot, shared title normalization/ranking, deterministic ordering, cooperative cancellation, and progressive strong-then-fuzzy results. Search remains independent from each browse screen's selected category; closing Search restores browse context.
- Room search projections now load only fields required by Search. Snapshot preparation no longer performs expensive display-title cleaning for every catalogue item; display cleanup runs only for selected results. Snapshot invalidation remains wired to Xtream/M3U catalogue refreshes and provider identity. Room stays schema v7.
- Home starts provider-scoped Search prewarming in the background as soon as provider state is ready. Cold preparation for the real 60,940-item combined catalogue measured 11,281.6ms on S22, but no longer waits for Search to open after normal Home dwell. Warm `cars` Movies search over 37,005 movies measured 71.2ms strong ranking, 77.2ms fuzzy completion, first poster 288ms, first cards 309ms, and complete results 379ms. The approximately 150ms first-card target was not reached.
- Movies retains its accepted 56dp field, responsive 2:3 poster grid, poster-only focus, complete provider catalogue, category restoration, and Cars ranking. Series uses the same poster Search UI and opens existing series details. Live TV uses readable channel rows and routes selection through existing channel/playback state. Global Search retains scope filters, grouped results, and recents while using the same repository and ranking.
- Added regression coverage for shared progressive results, final ranking parity, provider isolation/switching, cache invalidation, rapid typing, category independence, result activation, empty states, and single channel activation targets. Focused Search JVM tests passed. Full JVM suite passed 1,739/1,739: Debug 433, Local 433, Release 433, UITEST 440. `lintDebug`, `assembleDebug`, `assembleLocal`, `assembleUitest`, `assembleUitestAndroidTest`, and `git diff --check` passed.
- Authorized S22 focused Search instrumentation passed 7/7. Replacement debug install passed without uninstall or data clearing; existing provider/session remained present. Physical S22 verification confirmed Movies real-provider results and details routing, Series real-provider results and details/episodes routing, and Global grouped Movies results and details routing. Live search produced real provider results in logs and automated UI coverage passed, but physical moving-video playback was not reverified in this Search pass.
- Evidence `s22-unified-search-home.png`, `s22-unified-search-movies.png`, `s22-unified-search-movies-results.png`, `s22-unified-search-live-results.png`, and `s22-unified-global-results.png` remains untracked. Existing evidence remains preserved.
- Protected rescue manifest remains unchanged at SHA-256 `AB1963BA44FBFDAFDC37EC60C6DADBDCF1D53E59F153CABE9E882026D83A94BB`. MAIN, BRAVIA, AFTT, API-22 worktree, releases, tags, versions, signing, package IDs, updater manifests, and update channels remain untouched. Nothing was staged, committed, or pushed.

## 2026-10-11 - P0 TV remote login keyboard and focus fix

- Root cause: the existing login Back safeguard depended on `WindowInsets.ime`. Some TV keyboards render as overlays without a reliable IME inset, allowing first Back to navigate away while keyboard interaction was active. Password `Done` also called authentication directly instead of closing the keyboard and placing focus on the Login action. M3U URL fields lacked an explicit remote focus and IME action chain.
- Xtream, DNS Login, and M3U URL forms now record explicit TV Centre/Enter keyboard requests as a fallback to IME visibility. First Back hides the keyboard, clears text-field focus, keeps the form open and restores visible focus to Sign In/Login/Connect. A later Back follows normal navigation. Values remain in ViewModel form state and the keyboard can be reopened.
- Xtream Provider Name and Username retain `Next`; DNS Username retains `Next`; password `Done` now dismisses the keyboard and focuses Login without auto-submitting. M3U Provider Name and Playlist URL use `Next`; Custom User-Agent uses `Done` and focuses Connect. Login still requires an explicit Centre/Enter/click, preserving validation and avoiding automatic or duplicate submissions.
- Xtream has no user-entered server URL by current managed-endpoint design. DNS Login remains username/password only. Quick Login has no text keyboard and was unchanged. Authentication, endpoint selection, credential encryption, password masking, provider isolation, and session persistence were unchanged.
- Focused S22 `ProviderFormComposeTest`: PASS, 10/10. Coverage includes full Xtream D-pad traversal, single activation, text retention, lower-control reachability, DNS traversal, real-inset Back behavior, missing-inset TV fallback, and Xtream/DNS Done-to-Login without submission. S22 Search V3 regression instrumentation: PASS, 7/7.
- Full JVM suite: PASS, 1,739/1,739. `lintDebug`, `assembleDebug`, `assembleLocal`, `assembleUitest`, `assembleUitestAndroidTest`, and `git diff --check`: PASS. Final S22 replacement debug install passed; no uninstall or data clear, existing provider/session preserved.
- Physical TV remote acceptance: PASS. The user confirmed the corrected login keyboard/focus flow works on both the authorized TV and Firestick. No device was modified during the commit/push pass.
- Unified Search V3 feature commit: `a2489ea6f1209d8f82b4d1937b447bf98547a8a2` (`feat(search): unify live movies series and global search v3`).
- TV remote login fix commit: `2aa8a4625004bcefdce904095b008a34ebbb7115` (`fix(login): restore tv remote keyboard and focus navigation`).
- Push target: `origin/dev` only. MAIN must remain untouched; no force push, rebase, tag, or release.
- Room remains v7. Protected rescue manifest remains unchanged at SHA-256 `AB1963BA44FBFDAFDC37EC60C6DADBDCF1D53E59F153CABE9E882026D83A94BB`. Unified Search V3 remains preserved and passing. MAIN, API-22 worktree, signing, versions, package IDs, releases, tags, and updater configuration remain untouched. Existing untracked evidence remains preserved.

## 2026-10-11 - Quick Login V2 architecture audit (approval gate)

- Audited the existing pairing protocol, LAN transport, ViewModel, phone scanner, TV UI, provider import path, tests, manifest, dependencies, and repository-hosted web/config surfaces. No product source was changed.
- Current Quick Login is peer-to-peer over the local network. The TV creates an ephemeral TCP listener on `ServerSocket(0)` and displays a QR invitation containing protocol version, private LAN address, ephemeral port, 128-bit UUID session identifier, two-minute expiry, and ephemeral P-256 receiver public key. The QR contains no provider credentials.
- The signed-in Android phone scans the QR using Google Code Scanner, loads the selected Xtream provider credentials from `ProviderCredentialStore`, derives an AES-256 key using ephemeral P-256 ECDH plus HKDF-SHA256, encrypts credentials with AES-GCM, and posts the encrypted envelope directly to the TV. The TV validates session/version/expiry, decrypts once, consumes the in-memory session, then imports through the existing two-phase Xtream provider flow and secure credential storage.
- Existing flow supports Xtream providers only, including managed-endpoint mode. It does not support DNS Login or M3U transfer. It has no remote backend, public activation URL, short pairing code, web/mobile activation page, server polling, server-enforced expiry, server-side one-time redemption, rate limiting, brute-force controls, device account confirmation, or cross-network pairing.
- Security strengths: ephemeral P-256 keys, HKDF-SHA256, AES-GCM authentication, fresh session IDs, two-minute local expiry, one-time in-memory consumption, local-network source/destination checks, bounded payload and I/O timeouts, redacted credential `toString`, and no credentials in QR or diagnostic markers.
- Security/reliability gaps relative to V2 requirements: the trusted-backend requirements cannot be met client-side; the TV listener uses cleartext HTTP carrying an application-encrypted payload; sender trust depends on physically scanning the TV public key; malformed attempts are not rate-limited; expiry/cancellation are local only; there is no explicit approval step beyond scanning; sleep/background/router isolation can break direct LAN delivery; state/status modeling is too coarse; only Xtream can be transferred.
- Requested short-code plus phone-web activation is therefore a new backend/security architecture, not a safe UI-only revision. Required decisions include activation domain, authenticated phone identity, credential handling boundary, whether the backend may ever receive provider credentials, device/session binding, code entropy and format, expiry, attempt limits, atomic one-time redemption, confirmation UX, encrypted payload retention/deletion, audit policy, abuse controls, and migration/fallback policy.
- Safe proposed architecture: retain current encrypted LAN QR flow as legacy/fallback; add a versioned pairing repository abstraction; implement V2 only after a trusted backend contract is approved; keep credentials end-to-end encrypted to the TV's ephemeral public key so the backend stores only opaque ciphertext; use a high-entropy server token behind a human-readable code; require explicit phone confirmation; enforce expiry, rate limits, cancellation, and atomic redemption on the backend; poll with lifecycle-aware bounded backoff; import through existing provider/auth/SecretStore boundaries.
- Existing Quick Login JVM tests passed 32/32 with zero failures, errors, or skips. Full JVM, lint, builds, instrumentation, and physical device testing were not run because implementation stopped at the required architecture/security approval gate.
- Protected rescue manifest remains unchanged at SHA-256 `AB1963BA44FBFDAFDC37EC60C6DADBDCF1D53E59F153CABE9E882026D83A94BB`. Starting HEAD remained `3f3f7bf8ebd3acb1fce39b2f5e8a957e55fe1681`; MAIN and API-22 worktree were untouched; 483 untracked evidence files were preserved; no device was accessed; nothing was staged, committed, pushed, tagged, or released.
- Blocker: approve backend ownership/security model and activation website scope before implementing Quick Login V2 code-entry, polling, or web activation. UI-only improvements to the current LAN QR screen can be implemented separately without claiming V2 backend guarantees.

## 2026-10-11 - Public Watchio IPTV v0.1.7 release completed

- Promoted the verified DEV history to MAIN by fast-forward only. Quick Login V2 remains audit-only and is not included as product functionality.
- Public version is `0.1.7`, versionCode `20`, package `com.iamskorpz.watchioiptv`.
- GitHub release: `https://github.com/IAMSKORPZ/Watchio-IPTV/releases/tag/v0.1.7`. Published APK `Watchio-IPTV.apk` is 4,718,832 bytes with SHA-256 `89D086CCACF9230FC26AD7AF001F0C8A392B3D6CA17B3BD1D707C391BC7521B9`.
- Production signer remained `8A:76:E2:0B:7C:B2:E1:68:12:F5:05:12:75:A3:D1:12:FC:FB:AB:7C:24:24:C5:E8:97:F5:58:87:6B:CC:6F:F0`. Immutable-tag and permanent-latest downloads matched the accepted APK bytes.
- GitHub public-release dry run `38162950696` passed tests, `lintRelease`, release assembly, package/version verification, certificate verification, and artifact upload.
- Local full validation passed after repairing generated-output attributes: Debug 433/433, Local 433/433, Release 433/433, UITEST 440/440; `lintDebug` zero issues; `assembleDebug`, `assembleLocal`, `assembleUitest`, and `assembleUitestAndroidTest` passed.
- Windows build root cause was 2,784 read-only entries under generated `native-android/app/build`; stopping the Gradle daemon and clearing only read-only attributes inside that generated directory resolved `AccessDeniedException`. No source, ACL, or unrelated process change was used.
- Stable updater now advertises channel `stable`, version `0.1.7`, code `20`, and the exact accepted APK SHA. Live updater JSON and downloaded APK checksum were verified. Stable manifest SHA changed deliberately from `00C0B89C8D11AD098B53E9251688456B216116CC82BE545FED012089E8C17CBB` to `498BCDD5872F93FEFBB71C39913C9E656BB48B3D3408AA035BC6BA0C30700AB4`.
- Production announcement ID `watchio-v0-1-7-major-update-2026-10-11` was published through the configured Watchio_Website feed only after stable updater verification. Live feed returned HTTP 200, valid JSON, one exact entry, and newest ordering. Website commit: `aaef249c84c439e2fa7c877b8f527cece870719f`.
- DEV and MAIN were synchronized by fast-forward. Protected DEV rescue manifest remained SHA-256 `AB1963BA44FBFDAFDC37EC60C6DADBDCF1D53E59F153CABE9E882026D83A94BB`. All 483 untracked evidence files were preserved. No device, user data, signing identity, release asset, tag history, or provider session was modified during completion.

## 2026-10-11 - Sports Settings V3 and broadcast matching (uncommitted)

- Starting branch/HEAD: `codex/dev-rescue-bridge` at `9fb917427c4fe6420fe96c9a2fbff94fdfeededf`; `origin/dev`, `origin/main`, and stable v0.1.7 were unchanged.
- Audit confirmed four real adapters only: football-data.org and API-Football for fixtures/status/team/league data; SoccersAPI and TheSportsDB for official broadcast coverage. All require user-supplied credentials for production use. No paid/default key was added. Sportmonks and Watchio API remain unsupported because no functional adapter/backend exists.
- Added Sports Settings V3 persisted configuration for provider enable/disable, priority, capability preference, refresh interval, connection testing, redacted diagnostics, and provider-scoped manual broadcaster/channel mappings. Credentials remain exclusively in existing encrypted `SecretStore`; stored secret values are never redisplayed or written to diagnostics.
- Existing football-data.org form/validator remains. API-Football, SoccersAPI, and TheSportsDB now have secure BYO credential controls. Connection tests use the real adapters and classify connected/no-data, invalid, rate-limited, and unavailable outcomes.
- Fixture source selection now follows enabled priority and preserves safe fallback. Broadcast source order follows settings; disabling sources is respected. Cache refresh can be capped to 15/30/60 minutes without changing Room v7.
- ProviderChannelMatcherV2 now supports more country prefixes, strict single-typo conservative alias matching, quality suffixes, and saved manual mappings. Manual mappings are isolated to the active IPTV provider and ignored when their channel ID disappears. EPG conflict rejection remains authoritative. User-visible confidence is `VERIFIED`, `POSSIBLE`, or no match; suggestions show broadcaster/region/quality and evidence reasons.
- Fixture channel dialog now shows fixture identity, readable evidence, EPG title, confidence, and quality while retaining explicit existing Live TV/Media3 playback callbacks.
- Focused JVM Sports Settings/matcher/repository tests passed. Full JVM suite passed `1775/1775` with zero failures/errors/skips. `lintDebug`, `assembleDebug`, `assembleLocal`, `assembleUitest`, `assembleUitestAndroidTest`, and `git diff --check` passed. Sports Settings Compose coverage was updated and compiled; connected instrumentation and physical acceptance were not run because no device access was authorized.
- Limitations: standings have no implemented adapter; TheSportsDB production licensing/account suitability remains the user's responsibility; SoccersAPI/TheSportsDB connection proof needs valid user credentials and an available fixture; live-score/status capability choices are stored but those fields remain coupled to the selected fixture adapter response; no new backend or undocumented endpoint was invented.
- Protected rescue manifest remains SHA-256 `AB1963BA44FBFDAFDC37EC60C6DADBDCF1D53E59F153CABE9E882026D83A94BB`. Room remains v7. MAIN, stable v0.1.7, API-22 worktree, versions, signing, releases, tags, update channels, BRAVIA, and all user/device data remain untouched. Existing evidence remains untracked. Nothing was staged, committed, or pushed.

## 2026-10-12 - Sports Settings V3 credential configuration improvements (uncommitted)

- All four implemented Sports providers now expose visible purpose, supported-feature, access-plan, configured-state, enable/disable, priority, real connection-test, removal, and official `Get API Key` information. Credential inputs remain masked where secret: football-data.org API key, API-Football key, SoccersAPI token, and TheSportsDB key. SoccersAPI correctly retains its current two-part `user` plus `token` authentication; the account user remains readable while the token is masked.
- Official registration/access destinations are football-data.org `https://www.football-data.org/client/register`, API-Football `https://dashboard.api-football.com/register`, SoccersAPI `https://admin.soccersapi.com/register`, and TheSportsDB `https://www.thesportsdb.com/api.php`. They open through Android's external browser resolution. If no browser exists, Watchio copies the public URL to the platform clipboard and reports that fallback; no credential is embedded in any URL.
- TheSportsDB copy explicitly distinguishes limited free API access from user-supplied supporter/premium production credentials and does not configure or imply a paid plan. SoccersAPI copy explicitly warns that broadcast access needs a supported paid plan.
- SoccersAPI and TheSportsDB connection tests now call their own authenticated adapters directly instead of depending on a football-data.org fixture. Successful status requires a successful real HTTP response. Invalid credentials, quota/rate limit, unavailable/network failure, parse failure, and unsupported SoccersAPI subscription tier are distinct outcomes. No provider secret is exposed in UI state or diagnostics.
- Focused Sports JVM tests passed, including current SoccersAPI `user`/`token` request shape, unsupported-tier handling, direct TheSportsDB key validation, official-link metadata, and existing Sports Settings behavior. Full Gradle gates passed: `test`, `lintDebug`, `assembleDebug`, `assembleLocal`, `assembleUitest`, and `assembleUitestAndroidTest`. `git diff --check` is recorded after the final handoff update.
- Live provider connection results were not claimed because no user Sports API credentials were supplied. Physical S22 acceptance remains pending as requested. No device, BRAVIA, app data, account, or provider session was touched.
- Protected DEV rescue manifest remains SHA-256 `AB1963BA44FBFDAFDC37EC60C6DADBDCF1D53E59F153CABE9E882026D83A94BB`. Room remains v7. MAIN, stable v0.1.7, versions, signing, releases, tags, and updater channels remain untouched. Existing untracked evidence remains preserved. Nothing was staged, committed, or pushed.

## 2026-10-12 - Sports Settings V4 simplification (uncommitted)

- Replaced the single oversized Sports Data page with a compact Sports Settings landing page containing only Football Data, TV Broadcasts, and Advanced Settings. Internal Back navigation returns through the originating section before leaving Sports Settings.
- Football Data now lists football-data.org and API-Football. TV Broadcasts now lists SoccersAPI and TheSportsDB with the plain-language explanation that broadcaster services help Watchio find channels showing football matches. Every provider opens a dedicated compact detail screen containing capabilities, access-plan guidance, configured state, separate live-test state, required credential inputs, Get API Key, Save & Test, enable/disable where applicable, Test Connection for saved credentials, and Remove Key.
- Removed duplicate football-data.org configuration from the visible UI. Fixed malformed em-dash/ellipsis strings and replaced ambiguous configured-only connection copy with `saved, not tested`, `verified`, or a specific failure state.
- Advanced Settings now owns provider priority, capability routing, manual channel mappings, refresh timing, and diagnostics. Manual mappings use a dedicated lazy list, remain scoped to the active IPTV provider, hide the full channel catalogue until a two-character search, and cap each rendered result page at 50 matches.
- Existing SecretStore credentials, provider preferences, capability routing, manual mappings, matching logic, Room v7, Media3, accounts, sessions, signing, versions, and updater channels remain unchanged. Save & Test now saves through the existing credential store and immediately invokes the existing real adapter connection test; no fake success path was added.
- Final JVM suite passed 1,791/1,791 across Debug, Local, Release, and UITEST variants. Added regression coverage proving a stored football-data.org key is reported as configured but not live-verified. `lintDebug`, `assembleDebug`, `assembleLocal`, `assembleUitest`, `assembleUitestAndroidTest`, and `git diff --check` passed. Focused `SettingsMenuComposeTest` passed 7/7 on authorized Samsung S22 only.
- Debug APK replacement install on S22 passed and preserved the existing provider/session. Physical UI navigation covered landing, both data-provider lists, all four provider detail screens, every Advanced section, Back navigation, landscape layout, compact action sizing, and lazy manual-mapping entry. No real API credential was entered or removed, so live connection success/failure remains unverified in this pass.
- Fresh evidence is in `evidence/sports-settings-v4/`, including 12 screen captures and `00-contact-sheet.png`. Earlier baseline remains in `evidence/sports-ui-ux-audit/`. No secrets or stream URLs appear in the new evidence.
- Protected DEV rescue manifest remains SHA-256 `AB1963BA44FBFDAFDC37EC60C6DADBDCF1D53E59F153CABE9E882026D83A94BB`. MAIN, public v0.1.7, BRAVIA, Firestick, versions, signing, releases, tags, and app data remain untouched. Nothing was staged, committed, or pushed.
# Sports broadcaster discovery investigation and fix (2026-10-12)

- Branch/HEAD remained `codex/dev-rescue-bridge` / `9fb917427c4fe6420fe96c9a2fbff94fdfeededf`; work remains uncommitted.
- Confirmed the reported fixture as Sabah FC vs SK Slavia Praha, UEFA Champions League league phase, 13 October 2026, UEFA match ID `2049579` (18:45 listed by UEFA). The source-specific football-data/API-Football ID was not exposed by the supplied screenshot and was not read from encrypted device credentials.
- Live privacy-safe TheSportsDB free-key check: `eventsday.php?d=2026-10-13&s=Soccer` returned three events but no Sabah/Slavia event. `lookuptv.php?id=584911` returned HTTP 200 with the documented two free rows. Therefore the named fixture fails at TheSportsDB event coverage before TV lookup; this is not evidence that the saved key is invalid.
- Root cause: settings `Working` previously tested only `eventsday.php`; both adapters collapsed fixture mismatch and matched-event/no-TV rows into `NoData`; repository/UI collapsed all outcomes into `Broadcast information unavailable`; active-provider channel matching was not evaluated for card status; SoccersAPI empty schedules could stay cached for 30 minutes after credential/settings changes.
- TheSportsDB connection test now exercises its documented TV lookup endpoint. Empty TV validation data no longer reports connected. HTTP 400/401 is authentication failure; 403 is unsupported tier.
- Typed outcomes now preserve: no broadcaster data, fixture not matched, unsupported subscription, authentication failure, network failure, service failure, broadcaster found/no active-provider channel, and channel match available.
- Fixture reconciliation remains strict on team order, competition, and 15-minute kickoff tolerance, with conservative aliases for `Sabah FK/FC`, `SK Slavia Praha`, and `Slavia Prague`.
- Fixture cards now distinguish `No broadcaster data available` from `Broadcaster found, but no matching channel`, plus specific diagnostic states. No broadcaster or channel is invented.
- Active IPTV matching still uses only the selected provider, existing aliases/region normalization/manual mappings/EPG evidence, and VERIFIED/STRONG/POSSIBLE rules.
- Broadcast cache plus SoccersAPI schedule cache are invalidated after broadcaster credential removal/save and relevant Sports settings changes. No unrelated app data is cleared.
- Added/updated regression coverage for fixture aliases/identity safety, empty TV data, fixture mismatch, free-plan TV endpoint validation, plan/auth/network distinctions, cache invalidation, provider matching, and separate UI messages.
- Validation: focused broadcaster tests PASS; full JVM suite PASS; `lintDebug`, `assembleDebug`, `assembleLocal`, `assembleUitest`, `assembleUitestAndroidTest`, and `git diff --check` PASS.
- Physical validation: NOT RUN. This task supplied no fresh device authorization. S22/BRAVIA/Firestick untouched.
- Protected `native-android/update/update.json` SHA-256 remains `AB1963BA44FBFDAFDC37EC60C6DADBDCF1D53E59F153CABE9E882026D83A94BB`.
- Limitation: real broadcaster-to-IPTV success for Sabah vs Slavia cannot be claimed because TheSportsDB supplies no matching event/broadcaster data for it, and no authorized-device/provider validation was performed.

## Sports V5 - UK broadcaster discovery and EPG matching (2026-10-12)

- Branch/HEAD: `codex/dev-rescue-bridge` / `9fb917427c4fe6420fe96c9a2fbff94fdfeededf`.
- Preserved all existing dirty Sports V3/V4 work and untracked evidence. No staging, commit, push, release, or device access.
- Root cause: official broadcaster sources and provider EPG matching were separate. An empty, unmatched, unsupported-tier, or unavailable broadcaster response ended discovery before the active provider EPG could identify a match-specific channel.
- Added strict provider-scoped EPG fallback in `EpgFixtureDiscovery.kt`. It requires both team aliases, kickoff overlap/proximity, and at least one team in the programme title. Description-only, one-team, wrong-time, cross-provider, and tied ambiguous matches are rejected.
- Discovery order is official broadcaster data first, provider EPG second. Manual mappings still require official broadcaster evidence and remain provider scoped.
- Added explicit `OFFICIAL_BROADCASTER` / `PROVIDER_EPG` candidate evidence and `EPG_MATCH_AVAILABLE` UI state. Cards now distinguish an EPG match from no broadcaster data and from a broadcaster with no provider channel. Candidate playback still uses the existing Live TV callback.
- One guide window is loaded for each fixture batch. Candidate reuse is keyed by provider and fixture. Sports credential/settings changes invalidate official and discovery caches. Fresh Sports loads re-read current EPG data.
- Added UK linear aliases for BBC One, BBC Two, ITV1, ITV4, and S4C. Existing Sky Sports, TNT Sports, and Premier Sports aliases remain.
- API-Football audit: current adapter already uses `https://v3.football.api-sports.io/fixtures`, `x-apisports-key`, date/range parameters, and typed auth/quota/network/parse failures. No credential or device access was used, so no user-account live request was claimed.
- SoccersAPI audit/fix: replaced deprecated `user` + `token` query authentication with current `Authorization: Bearer <API key>`. Settings now request one masked API key. SecretStore reads the new key and safely falls back to the legacy saved token; a new save removes legacy username/token keys.
- TheSportsDB remains supplementary. A successful service test does not claim fixture broadcaster coverage. Empty TV data remains `NoBroadcasterData`; free/premium plan limits remain visible.
- Fixture evidence retained: Sabah FK vs SK Slavia Praha is UEFA Champions League, football-data.org fixture `2049579`, scheduled 2026-10-13. No real broadcaster/channel success is claimed without third-party data and an active-provider EPG match.
- Added/updated regression coverage for verified/possible EPG discovery, team aliases, GMT/BST/DST instants, missing/incorrect/ambiguous data, provider isolation, bearer auth, legacy credential migration, UI evidence, and playback action availability.
- Focused JVM tests: 31/31 PASS.
- Full JVM suite: 1,827/1,827 PASS.
- `lintDebug`: PASS, zero errors.
- `assembleDebug`: PASS.
- `assembleLocal`: PASS.
- `assembleUitest`: PASS.
- `assembleUitestAndroidTest`: PASS.
- `git diff --check`: PASS.
- Connected/physical validation: NOT RUN. No fresh device authorization was provided. S22, BRAVIA, and Firestick were untouched.
- Protected `native-android/update/update.json` SHA-256: `AB1963BA44FBFDAFDC37EC60C6DADBDCF1D53E59F153CABE9E882026D83A94BB` (unchanged).
- Remaining limitation: real match-specific broadcaster and IPTV-channel success needs physical testing with current third-party plan access, populated active-provider EPG, and playable provider content.

## Sports V6 - persistent broadcaster and match caching (2026-10-12)

- Preserved the complete uncommitted Sports V3/V4/V5 work. No staging, commit, push, release, reset, rebase, data clearing, uninstall, or physical-device access.
- Confirmed lag causes: broadcaster sources were called sequentially per fixture; broadcaster cache was memory-only; app restart/date revisits lost results; each date load rebuilt provider guide data before matching; match results were memory-only; UI received broadcaster results only after the whole date batch finished.
- `BroadcastRepository` now performs the two configured broadcaster-source requests concurrently off the main thread and deduplicates concurrent source+fixture requests with keyed mutexes.
- Added `PersistentSportsBroadcastCache`, stored in app-private SharedPreferences as bounded JSON. It persists official broadcaster data, evidence, timestamps, expiry, and explicit negative results. It never stores credentials, provider URLs, stream URLs, or playback headers.
- Added `PersistentSportsMatchCache`, scoped by active provider and fixture. It persists matched channel identifiers, evidence source, confidence, reasons, state, EPG fingerprint, retrieval time, and expiry. Channel IDs are restored only against the current active-provider guide.
- EPG fingerprint covers current provider channel/EPG IDs plus programme IDs/times. Changed EPG data invalidates persisted match results automatically. Provider changes cannot reuse another provider's matches.
- Both persistent caches are capped at 1,000 entries and remove expired rows during use. No Room schema or migration changed; Room remains v7.
- Cache lifetimes: completed/cancelled 24h; normal future data 6h; within 2h 15m; live 3m; negative broadcaster results 30m. Failed refreshes retain valid stale positive broadcaster data within the existing 24h fallback window.
- Date loads publish each fixture's result progressively. Rapid date changes cancel obsolete ViewModel work while completed persistent cache writes remain reusable.
- Added selected-date `REFRESH`. It preserves displayed data while refreshing, bypasses relevant broadcaster/match cache reads, deduplicates concurrent source requests, and does not clear other dates/providers.
- Added redacted diagnostics: cache hits/misses, API call count, duplicate requests prevented, last broadcaster lookup duration, and last EPG index duration. No secrets or URLs are logged.
- Deterministic concurrency measurement: two synthetic 100ms broadcaster sources complete in 100ms virtual time after parallelization; the previous sequential structure required 200ms. Warm date revisits issue zero broadcaster API calls while cache is fresh.
- Added JVM tests for concurrent deduplication, negative-cache reuse/forced refresh, concurrent source timing, TTL policy, provider isolation, bounded cleanup, EPG matching, and existing error fallback.
- Added isolated UITEST instrumentation coverage proving broadcaster and provider-match caches survive new cache instances and remain provider scoped. This test was compiled but not connected-run because no fresh device authorization was provided.
- Focused JVM/cache tests: PASS.
- Full JVM suite: 1,847/1,847 PASS.
- `lintDebug`: PASS, zero errors.
- `assembleDebug`: PASS.
- `assembleLocal`: PASS.
- `assembleUitest`: PASS.
- `assembleUitestAndroidTest`: PASS.
- `git diff --check`: PASS.
- Protected manifest SHA-256 remains `AB1963BA44FBFDAFDC37EC60C6DADBDCF1D53E59F153CABE9E882026D83A94BB`.
- Physical S22 responsiveness and real-network before/after timing remain pending fresh authorization.

## Sports V6.2 - loading pipeline and compact layout (2026-10-13, uncommitted)

- Confirmed the remaining ANR mechanism: `SportsViewModel` launches repository work on Main; after suspended data calls returned, EPG fingerprinting, provider-channel normalization, `conservativeAliasMatch`, and EPG discovery resumed on Main. Matching normalized and regex-scanned the full active-provider catalogue again for each broadcaster and fixture.
- `SportsRepository.schedule`, broadcaster matching, EPG indexing, cache restoration, and candidate discovery now run on an injected `Dispatchers.Default` dispatcher. Fixture loops check coroutine cancellation, so rapid date changes stop obsolete work. Existing persistent Sports V6 fixture/broadcast/match caches and force-refresh policy remain unchanged.
- `ProviderChannelMatcherV2` now builds one provider-scoped index per loaded guide. Channel names are normalized once, channel/programme data is reused, and broadcaster aliases select a small token-indexed candidate set before exact/fuzzy verification. Regex instances are reused; phrase checks and numeric comparisons no longer allocate per-candidate regex scans.
- `EpgFixtureDiscovery` now builds one normalized programme index per guide and reuses it across fixtures. Provider isolation, kickoff windows, team evidence, ambiguity rejection, VERIFIED/POSSIBLE rules, and active-provider playback candidates remain unchanged.
- Progressive broadcaster results remain visible. ViewModel publishes the first fixture immediately, then batches updates in groups of four, reducing full-screen state emissions without waiting for the complete date.
- Sports date controls are one centered `44dp` row: compact previous, selected date, and next controls. Competition filters are one `40dp` horizontal row, use the theme pink accent for selection, truncate at `190dp`, remain horizontally scrollable, and scroll the selected chip into view. D-pad focus and Enter/OK remain semantic click actions.
- Code-based layout delta before the fixture list is `24dp` saved in normal state and about `47dp` while refreshing. Date/filter stack changed from about `108dp` to `92dp`; top/header spacing saves another `8dp`. Physical row-count confirmation remains pending.
- Privacy-safe JVM measurements: 10,001-channel provider index build `97.3931ms`; 100 indexed matches `22.4304ms` total with one candidate. 2,000-programme EPG index build `53.3297ms`; 25 indexed discoveries `647.5816ms` total. These desktop JVM measurements prove pruning/reuse, not S22 latency.
- Focused Sports JVM tests passed. Full `test`, `lintDebug`, `assembleDebug`, `assembleLocal`, `assembleUitest`, and `assembleUitestAndroidTest` passed. Compose tests for compact height, selection, scrolling, D-pad, and refresh semantics compile; connected execution was not run because this task did not authorize physical-device access.
- Protected manifest remains SHA-256 `AB1963BA44FBFDAFDC37EC60C6DADBDCF1D53E59F153CABE9E882026D83A94BB`. Room remains v7. MAIN, public v0.1.7, Media3, signing, providers, accounts, app data, and caches remain untouched. Nothing was staged, committed, pushed, or released.
- Do not claim the S22 lag is physically fixed until a fresh authorized replacement install confirms responsive loading, rapid date navigation, cached revisits, and visible match-row gain.

## Sports V6.3 - UK broadcasters and EPL team channels (2026-10-13, uncommitted)

- Root cause: the provider index retained channel category IDs but not category names, and provider matching ran only after official broadcaster data succeeded. EPL categories and team channels were therefore invisible to Sports discovery.
- Provider indexes now resolve active-provider category IDs to names once. EPL detection accepts only the approved normalized category names and never depends on a fixed category ID.
- Premier League fixtures now match both participating teams against exact, conservative team aliases inside the indexed EPL category. Dynamic exact team names support promoted/new clubs without relying on a fixed league-member list; curated aliases cover common abbreviations.
- Ambiguous `United`/`City` names and women, youth, academy, reserve, highlights, and club-TV variants are rejected. Non-Premier-League fixtures and non-EPL categories cannot create team-channel candidates.
- Team channels remain `POSSIBLE` and display `TEAM CHANNEL - UNVERIFIED` unless provider EPG evidence confirms both teams and kickoff. Team names alone never produce `VERIFIED` status.
- Official UK broadcaster matching remains separate and uses the existing Sky Sports, TNT Sports, BBC, ITV, and Premier Sports alias catalogue. No broadcaster coverage is invented.
- Candidate UI now groups `UK broadcasters` and `EPL team channels` in one compact, lazy dialog. Existing channel objects and playback callbacks remain unchanged, preserving Media3, headers, authentication, server switching, and provider isolation.
- V6.3 changes the Sports match-cache fingerprint to include matcher version, category names, channel names, and category IDs. This invalidates stale empty V6.2 matches without clearing unrelated data.
- Performance: a 10,001-channel index built in `171.6172ms`; 100 broadcaster matches took `36.4547ms`; 100 EPL team matches took `22.0772ms` (`0.2208ms` each) on the desktop JVM. Team matching reuses the indexed EPL subset instead of scanning 10,000 channels per fixture.
- Focused Sports/broadcast JVM tests passed. Full JVM suite passed `1,879/1,879`: Debug `468`, Local `468`, Release `468`, UITEST `475`.
- `lintDebug` passed with zero issues. `assembleDebug`, `assembleLocal`, `assembleUitest`, and `assembleUitestAndroidTest` passed. Compose coverage for broadcaster/team grouping compiled; no connected tests ran because physical-device access was forbidden.
- Physical playback, provider-specific EPL category coverage, and real EPG verification remain pending authorized device testing. No S22, BRAVIA, Firestick, emulator, app data, credentials, or provider session was accessed.
- Protected manifest SHA-256 remains `AB1963BA44FBFDAFDC37EC60C6DADBDCF1D53E59F153CABE9E882026D83A94BB`. Room remains v7. MAIN, public v0.1.7, backend, website, Media3, signing, versions, releases, tags, and update channels remain untouched. Nothing was staged, committed, pushed, or released.

## Sports V6.4 - real provider discovery and intelligent matching (2026-10-13, uncommitted)

- Used the existing local S22 Room snapshot read-only; no device or provider network was accessed. Inspected only category/channel display metadata: 178 live categories and 11,055 live channels. The sanitised local report is `evidence/sports-v64-provider-discovery/SPORTS_PROVIDER_DISCOVERY.md`.
- Discovery found 32 broad sports-like categories, 10 strict football-context categories, and 126 channels inside those strict football contexts. Real patterns include `UK | EPL HUB`, 20 `<team> - EPL Premier League` entries, UK broadcaster quality variants, two-team fixture names with optional date/time, and generic numbered event banks.
- Root cause of the V6.3 miss: EPL category detection used an exact allowlist, while team matching required the entire normalized channel name to equal a team alias. The real `UK | EPL HUB` category and competition suffix could never pass.
- Category recognition now uses bounded football tokens/phrases with contextual country prefixes while rejecting replay, highlights, women, youth, academy, and reserve contexts. Team matching accepts only known EPL/competition suffix tokens; unrelated trailing content and club-TV variants remain rejected.
- Added indexed match-specific channel discovery. It requires both fixture teams, an explicit `v`/`vs`/`versus`/spaced-hyphen separator, and a football-context category. Generic numbered slots and one-team names are not assigned to fixtures. Match-specific and team channels remain unverified unless EPG confirms both teams and kickoff.
- Candidate UI now keeps `UK broadcasters`, `EPL team channels`, and `Match-specific channels` separate and renders only non-empty groups. Existing active-provider channel identity and Media3 playback callbacks remain unchanged.
- Sports playback origin now travels as a fullscreen route argument (`sports`, `tv-guide`, or `live`) instead of transient shared state. Back therefore targets the preserved originating route without changing Live TV, Movies, or Series behavior. Physical confirmation remains pending fresh device authorization.
- V6.4 bumps only the internal Sports match fingerprint seed from 63 to 64, invalidating stale empty matcher cache entries without clearing unrelated user data or changing Room v7.
- Performance: 10,001-channel index build `127.5294ms`; 100 official broadcaster matches `23.1941ms`; 100 EPL team matches `23.4696ms` on desktop JVM. Matching reuses provider-scoped subsets and does not rescan the full catalogue per fixture.
- Focused Sports tests passed; Compose/instrumentation sources compiled. Full JVM suite passed `1,899/1,899`: Debug `473`, Local `473`, Release `473`, UITEST `480`. `lintDebug`, `assembleDebug`, `assembleLocal`, `assembleUitest`, `assembleUitestAndroidTest`, and `git diff --check` passed. A transient Windows generated-JAR lock was cleared by stopping the task-scoped Gradle daemon; the clean serial rerun passed.
- Physical validation was not run because V6.4 supplied no fresh device authorization. S22, BRAVIA, Firestick, accounts, sessions, credentials, and app data were untouched.

## Sports V6.5 - provider catalogue pipeline and player navigation repair (2026-10-14, uncommitted)

- V6.4 S22 acceptance proved two production failures: Newcastle/Aston Villa EPL team channels were absent despite existing in the active provider catalogue, and one fullscreen Back action could pop past Sports or Live TV to Home/launcher.
- Catalogue evidence confirmed `UK | EPL HUB` plus both real team channels exist in the preserved provider database. Source inspection also confirmed TV Guide normally retains channels without EPG rows, so EPG-row filtering alone was not the physical cause. The confirmed weak boundary was Sports indexing a derived TV Guide projection with no production-boundary proof that the complete provider catalogue reached matching. V6.5 adds `TvGuideRepository.liveCatalogueForProvider`, which reads the complete active-provider live catalogue independently of EPG availability. Sports merges optional guide/EPG metadata onto that complete catalogue before indexing.
- Channels without an EPG ID, current programme, or any EPG rows now remain eligible for EPL and fixture-name discovery. EPG remains verification-only. Original `LiveTvChannel` identity, provider ID, category ID, playback metadata, and Media3 path remain intact.
- Match-cache fingerprint seed is now `65` and includes the direct provider catalogue/category snapshot. This invalidates incomplete V6.4 match entries only; provider databases, fixtures, broadcast caches, sessions, settings, favourites, and unrelated data are untouched.
- Added Room-backed instrumentation regression coverage using `UK | EPL HUB`, `Newcastle United - EPL Premier League`, and `Aston Villa - EPL Premier League` with no EPG rows. Both channels reach `ProviderChannelMatcherV2` and remain `POSSIBLE`/unverified.
- Player navigation root cause was duplicate fullscreen Back ownership: `WatchioFullscreenPlayerScreen` handled the same action through both `BackHandler` and raw Back/Escape preview-key logic. Raw duplicate handling was removed; one `BackHandler` now owns controls/dialog dismissal and route closure. Existing origin-aware navigation remains responsible for Sports, Live TV, TV Guide, Movies, and Series return routes.
- Focused Sports tests and debug compilation passed. Full JVM `test` passed. `lintDebug`, `assembleDebug`, `assembleLocal`, `assembleUitest`, `assembleUitestAndroidTest`, Compose test compilation, and `git diff --check` passed.
- Physical acceptance remains pending. No APK was installed and no physical device was accessed for V6.5. Protected manifest SHA-256 remains `AB1963BA44FBFDAFDC37EC60C6DADBDCF1D53E59F153CABE9E882026D83A94BB`. Nothing was staged, committed, pushed, or released.
- Protected manifest SHA-256 remains `AB1963BA44FBFDAFDC37EC60C6DADBDCF1D53E59F153CABE9E882026D83A94BB`. MAIN, public v0.1.7, backend, website, signing, versions, releases, tags, and updater channels remain untouched. Nothing was staged, committed, pushed, or released.

## Sports V6.5.2 - rapid Back ownership and instrumentation repair (2026-10-15, uncommitted)

- Reviewed `evidence/sports-v651-s22-acceptance/14-rapid-ready.xml`, `15-rapid-back.xml`, and `15-rapid-back.png`. The player controls were already hidden. Back 1 closed fullscreen; Back 2 arrived about 80 ms later on restored Sports and popped Sports to Home. The player-local close guard was correct but had already left composition.
- Added parent-scoped `LivePlaybackReturnBackGuard`. Fullscreen close arms an origin-specific, single-use 250 ms protection window. Restored Sports, Live TV, or TV Guide consumes one rapid trailing Back. The guard then clears. A normal Back after expiry remains functional.
- Preserved `LivePlaybackCloseGuard`, visible/hidden player-control behavior, origin fallback restoration, Media3, Movies, Series, background handling, Sports fixture context, and all EPL matching logic.
- Fixed the real refresh D-pad activation gap for Enter, numpad Enter, and D-pad center. Activation occurs once on key-up. Touch and disabled states remain unchanged.
- Diagnosed the other five Sports test failures as stale semantics/viewport timing: disabled child text, changed fixture-identity title, lazy reminder row, focus-driven competition scrolling, and lazy candidate groups. Assertions now target the real action nodes or scroll into view. No test was removed, ignored, or weakened.
- Added guard tests for an 80 ms rapid Back, single consumption, expiry, and origin isolation. Added navigation-harness coverage for rapid return protection and normal Back after expiry.
- Focused guard tests: 6/6 PASS. Full JVM suite: 1,923/1,923 PASS (Debug 479, Local 479, Release 479, UITEST 486).
- `lintDebug`: PASS, zero errors; 63 warnings. `assembleDebug`, `assembleLocal`, `assembleUitest`, `assembleUitestAndroidTest`, Compose instrumentation compilation, and `git diff --check`: PASS.
- Connected instrumentation and physical acceptance: PENDING. Task explicitly prohibited S22, BRAVIA, Firestick, emulator, and all physical-device access.
- Evidence report: `evidence/sports-v652-navigation-fix/SPORTS_V652_NAVIGATION_FIX.md`.
- Protected manifest SHA-256 remains `AB1963BA44FBFDAFDC37EC60C6DADBDCF1D53E59F153CABE9E882026D83A94BB`. Room remains v7. Nothing was staged, committed, pushed, or released.
# 2026-10-15 — Sports V6.5.2 lint cleanup and S22 acceptance

- Lint cleanup reduced `lintDebug` from 63 warnings to 29 with zero errors. Fixed KTX, Compose modifier/naming, recomposition, overdraw, resource-density, backup-rule, version-catalog, and package-query warnings. No suppressions/baselines/check disabling. Remaining warnings: 27 dependency/toolchain advisories, cleartext IPTV compatibility, and intentional landscape behavior.
- Local validation: focused Sports/navigation PASS; full JVM 1,923/1,923 PASS; `lintDebug`, `assembleDebug`, `assembleLocal`, `assembleUitest`, `assembleUitestAndroidTest`, instrumentation compilation, and `git diff --check` PASS.
- Exact S22 replacement install PASS for `com.iamskorpz.watchioiptv.debug` `0.1.7-debug` code 20. APK SHA-256 `CDE52994BD71D844B82FBEC3D517F8D8A848F2A02B31D6DE442E7A4E0D45329E`. Existing first-install timestamp/provider/session preserved; no uninstall/data clear.
- EPL regression: Newcastle vs Aston Villa, 17 Oct 2026 17:30 found. Newcastle and Aston Villa EPL team channels both present as POSSIBLE / TEAM CHANNEL - UNVERIFIED. Sky Sports Main Event FHD present separately as POSSIBLE. Normal two-step player Back PASS with Sports/date/filter context preserved.
- Physical rapid hidden-controls Back: **FAIL 0/5**. Timed two-Back requests 111-201 ms apart left Watchio and exposed Samsung launcher every attempt. Do not accept or commit V6.5.2 navigation guard as verified.
- Isolated S22 instrumentation: LivePlaybackNavigationComposeTest 10/10 PASS; SportsScreenComposeTest 30/35 PASS; combined 40/45. Five failures recorded in `evidence/sports-v652-s22-acceptance/SPORTS_V652_S22_ACCEPTANCE.md`.
- Remaining playback origins/background/expiry checks are PENDING because testing stopped after repeatable critical failure. No current-session Watchio crash/ANR observed.
- Protected rescue manifest SHA-256 remains `AB1963BA44FBFDAFDC37EC60C6DADBDCF1D53E59F153CABE9E882026D83A94BB`.
- No staging, commit, push, release, MAIN change, or unauthorized device access. BRAVIA untouched.

## Sports V6.5.4 - Back navigation root-cause pass (2026-10-17, uncommitted)

- Verified the authorised Samsung S22 test device, model `SM-S901B`. Replacement debug installs preserved `firstInstallTime=2026-09-14 23:02:57`; no uninstall or data clear.
- Temporary debug-only tracing proved two distinct timing defects. During the Sports-to-player handoff, Back changed `live -> sports`, then the trailing event reached Sports about 220 ms later while the guard was never armed. From fullscreen with controls hidden, close began at elapsed time `24024787`; the trailing event reached Sports at `24025047` (260 ms later), after the 250 ms guard that had started before destination restoration.
- Narrow fix keeps Sports ownership while a requested Sports channel is still initializing and delays/re-arms the unchanged 250 ms single-use guard when the origin destination is actually restored. No timeout increase and no additional overlapping Back catcher. Added a JVM guard regression test. Temporary logging was removed.
- Full JVM suite: 1,935/1,935 PASS. `lintDebug`, `assembleDebug`, `assembleLocal`, `assembleUitest`, `assembleUitestAndroidTest`, and `git diff --check`: PASS.
- Connected S22 instrumentation: 40/45 PASS. Same five pre-existing Sports Compose failures remain: unavailable action enabled assertion, refresh D-pad callback, duplicate fixture-title matcher, off-viewport C7 filter, and off-viewport team-channel assertion.
- Physical evidence before the final lifecycle-timed fix reproduced the failure and established root cause. Attempts after the fix could not be counted reliably because stream/player readiness varied and setup Back sometimes ran on Sports instead of fullscreen. Required 5 hidden + 5 visible + 5 normal trials therefore remain NOT VERIFIED. No false PASS recorded.
- Protected manifest SHA-256: `AB1963BA44FBFDAFDC37EC60C6DADBDCF1D53E59F153CABE9E882026D83A94BB`. No staging, commit, push, release, credential change, or other-device access. Final decision: PARTIAL pending controlled physical acceptance.

## Sports V6.5.4 - final S22 physical acceptance (2026-10-17, FAIL)

- Verified only the authorised Samsung S22 test device, model `SM-S901B`. Existing installed debug package remained `0.1.7-debug` / code 20; no reinstall was needed.
- Navigated Home -> Sports -> 24 October -> Aston Villa FC vs Manchester City FC -> `Aston Villa - EPL Premier League`. Media3 initialized and real moving Sky Sports Premier League video was visually confirmed. Provider playback readiness therefore passed; unavailable-stream behavior was not involved.
- Hidden-controls rapid double-Back failed on the first valid trial: start was stable fullscreen moving video with no controls overlay; two Back inputs were requested 150 ms apart; actual final destination was Watchio Home. Watchio did not exit to Samsung launcher. Evidence screenshots remain preserved outside the repository.
- Per explicit stop-on-first-valid-failure rule, hidden trials ended at 0/1, visible-controls remained 0/5 NOT TESTED, normal single-Back remained 0/5 NOT TESTED, and broader Sports/Live TV regressions were not continued. No crash or ANR attributable to Watchio was found.
- App data remained preserved: `firstInstallTime=2026-09-14 23:02:57`; version/signing/package unchanged. No provider, playlist, credential, or setting was modified.
- Protected manifest SHA-256 remains `AB1963BA44FBFDAFDC37EC60C6DADBDCF1D53E59F153CABE9E882026D83A94BB`; `git diff --check` passed; zero staged files. No code change, commit, push, release, deployment, uninstall, data clear, or other-device access occurred in this acceptance pass.
- Final physical decision: **FAIL**. V6.5.4 does not meet the required 15/15 acceptance criterion.

## Sports V6.5.5 - permanent rapid double-Back fix and S22 acceptance (2026-10-17, later committed locally)

- Temporary debug-only tracing on the authorised S22 proved the remaining root cause. Back 1 closed fullscreen and restored Sports; Back 2 arrived during the Navigation transition while `sports` was `STARTED` but `live/fullscreen` was still present in `NavController.visibleEntries`. The Sports handler therefore treated the trailing event as an intentional Sports Back and popped to Home. This was transition ownership, not duplicate dispatch, provider playback failure, or a missing timer arm.
- The narrow fix adds `isLivePlaybackReturnTransition`: restored Sports consumes Back while the outgoing fullscreen destination remains visible. Once fullscreen leaves visible entries, deliberate Sports Back works normally. No timeout was increased, no delay or global Back lock was added, and no overlapping catcher was introduced. Existing origin-aware restoration, player cleanup, Media3, and Sports state remain intact.
- Added JVM regressions proving Sports consumes Back during the visible fullscreen return transition and permits normal Back after fullscreen leaves visible entries. Temporary trace code and logging were removed before final validation.
- Full JVM suite: 1,943/1,943 PASS. `lintDebug`, `assembleDebug`, `assembleLocal`, `assembleUitest`, `assembleUitestAndroidTest`, focused navigation tests, and `git diff --check`: PASS.
- Connected S22 instrumentation: 40/45 PASS. The same five known Sports Compose failures remain; no new navigation failure was introduced.
- Physical S22 acceptance used real moving video from Sports -> 24 Oct -> Aston Villa FC vs Manchester City FC -> `Aston Villa - EPL Premier League`. Hidden-controls rapid double-Back: 5/5 PASS. Visible-controls rapid double-Back: 5/5 PASS. Normal single-Back: 5/5 PASS. Every trial returned to Sports, never Home or launcher. Effective rapid-event spacing was approximately 120-340 ms across captured trials.
- Regression checks: Sports date/fixture/channel context preserved; EPL team channels accessible; Live TV opens and returns to Home normally; no Watchio crash, ANR, or unexpected Activity exit observed. Existing provider/session/app data remained preserved; no uninstall or data clear.
- Final debug APK: `native-android/app/build/outputs/apk/debug/app-debug.apk`, 32,113,704 bytes, SHA-256 `4B218A6B574985A742930FE01BB2B56A4CC97171A9B1A1538801407C7A42862C`.
- Protected manifest SHA-256 remains `AB1963BA44FBFDAFDC37EC60C6DADBDCF1D53E59F153CABE9E882026D83A94BB`. Branch/HEAD remain `codex/dev-rescue-bridge` / `9fb917427c4fe6420fe96c9a2fbff94fdfeededf`. Nothing was staged, committed, pushed, released, or deployed; no other device was accessed.
- Final decision: **PASS** for V6.5.5 physical Back-navigation acceptance. The five pre-existing Sports Compose instrumentation failures remain tracked separately.

## Sports V6.5.5 - Compose UI corrections (2026-10-17, later committed locally)

- Preserved the validated V6.5.5 Back-navigation implementation byte-for-byte. Its tracked diff SHA-256 remains `FBD40761FBF8891EDD31EE04F0C47975463636739E71B81B81204F8843BC8D2D`; the 250 ms guard and all Back ownership remain unchanged.
- The apparent untracked-file discrepancy was counting only: normal porcelain collapsed untracked directories into 499 entries, while `--untracked-files=all` confirmed all 752 individual files remain present.
- Fixed disabled control accessibility at the shared `WatchioCard` boundary. A disabled card exposes Compose `disabled()` semantics only when it represents an interactive control; existing opacity and absence of click handling remain unchanged.
- Competition chips now bring themselves fully into the horizontal viewport when D-pad focus reaches a partially/off-screen item. Selection changes only on OK/click; short-list centering, touch scrolling, order, and boundaries remain unchanged.
- Added stable candidate-dialog title, candidate-row, and confidence-label tags. Tests now disambiguate the legitimate duplicate fixture/programme title and verify each lazy broadcaster/team/fixture group immediately at its own viewport position.
- Refresh D-pad coverage now explicitly requests keyboard input mode, waits for settled focus, asserts focus ownership, sends `DirectionCenter`, and verifies exactly one callback. Production refresh key handling did not require modification.
- All five formerly failing tests passed individually. Full `SportsScreenComposeTest`: 35/35 PASS. Combined `LivePlaybackNavigationComposeTest` plus Sports batch: 45/45 PASS, zero skipped.
- Full JVM suite: 1,943/1,943 PASS. `lintDebug`, `assembleDebug`, `assembleLocal`, `assembleUitest`, `assembleUitestAndroidTest`, and `git diff --check`: PASS.
- Authorised Samsung S22 test device verified as `SM-S901B`. Updated debug APK installed with `adb install -r`; `firstInstallTime=2026-09-14 23:02:57` remained unchanged. New APK SHA-256: `7546DDD6DD2F010B0D8CF8FC398651D750996EA4B8C37938ED1363D9165F5C9A`.
- Focused physical regression: Sports fixtures loaded through 24 October; competition D-pad traversal remained responsive; focused refresh activated through remote OK and remained on Sports; EPL team-channel group and chooser remained accessible; Live TV opened; no crash or ANR occurred. No unavailable live fixture was present for a real disabled-action physical trial; disabled behavior is covered by the passing connected test.
- The full 15-trial Back suite was not repeated on this new APK. The frozen navigation code is unchanged, the 10 navigation instrumentation tests passed inside the 45-test batch, and no unexpected Home navigation appeared during focused checks. Do not describe the new APK as independently completing 15/15 physical Back acceptance.
- Protected manifest remains SHA-256 `AB1963BA44FBFDAFDC37EC60C6DADBDCF1D53E59F153CABE9E882026D83A94BB`. Room v7, Media3, providers, credentials, sessions, playlists, MAIN, signing, versions, and updater channels remain untouched. Nothing was staged, committed, pushed, released, or deployed.
# Provider connectivity and single download queue (2026-10-30)

- Implemented one shared managed-provider health model separating selected endpoint, endpoint connectivity, authentication, streaming availability, and privacy-safe failure class.
- Restoring a selected endpoint now reports `Not checked`; it no longer claims an unverified endpoint is online.
- Managed endpoint connection attempts now use two bounded attempts with 250 ms backoff before failover. Authentication rejection still fails immediately and never rotates endpoints.
- HTTP 401/403 remains an account rejection. Other HTTP failures are temporary endpoint failures, preventing false inactive-account states.
- Home and Provider Management now consume the same health source. Labels distinguish `selected`, `Connected`, `Connection issue`, `Verified`, `Rejected`, `Available`, `Playback issue`, and `Not checked`.
- Remote Media3 first-frame/error callbacks update streaming health without logging URLs, headers, credentials, or provider data. Offline/local playback does not affect provider health.
- Media3 download concurrency changed from two to one globally. Existing singleton DownloadManager, FIFO queue, persistent index, pause/resume/retry/cancel/delete, duplicate prevention, movie queue, episode queue, and season queue remain intact.
- Root-cause note: simultaneous downloads could compete for provider/network capacity, but no physical/provider proof was authorised in this pass. The single queue removes app-created parallel transfers; it does not claim to fix provider-side stream limits.
- Focused endpoint/download policy tests: 45/45 PASS.
- Full JVM XML result: 2,107 tests, 0 failures, 0 errors, 0 skipped.
- `lintDebug`, `assembleDebug`, `assembleLocal`, `assembleUitest`, `assembleUitestAndroidTest`: PASS.
- `git diff --check`: PASS.
- Protected `native-android/update/update.json` SHA-256: `AB1963BA44FBFDAFDC37EC60C6DADBDCF1D53E59F153CABE9E882026D83A94BB`.
- Original 768 untracked files preserved. Zero staged files. No commit, push, release, branch change, app-data change, or device access.
# S22 build/install request blocked (2026-10-30)

- Requested target: Samsung Galaxy S22 `SM-S901B`, package `com.iamskorpz.watchioiptv.debug`.
- `adb devices -l` showed only `emulator-5554 offline`; no authorised/online S22 was visible.
- Required stop condition triggered before build. No APK built, inspected, installed, or launched in this pass.
- No device was accessed. No app data, accounts, downloads, provider settings, or network state changed.
- Branch/HEAD remained `codex/dev-rescue-bridge` / `ce075929c8b67a71c404bd86ee69437161224532`; zero staged files and all 768 untracked files remained.
- Protected updater manifest remained `AB1963BA44FBFDAFDC37EC60C6DADBDCF1D53E59F153CABE9E882026D83A94BB`.
- No commit, push, merge, release, uninstall, or data clear.
# S22 provider/download build smoke validation (2026-10-30)

- Verified only authorised Samsung Galaxy S22, model `SM-S901B`; offline emulator was ignored.
- Built `native-android/app/build/outputs/apk/debug/app-debug.apk` successfully.
- APK: `com.iamskorpz.watchioiptv.debug`, `0.1.7-debug`, version code `20`, SHA-256 `CE0DAB0479951D6B81F3A7D25F33102B2104DE73F2B3A53F0951C577EAA360B6`.
- In-place `adb install -r` passed. No uninstall, downgrade flag, or data clear. `firstInstallTime=2026-09-14 23:02:57` remained unchanged.
- Cold launch passed in 2.277 seconds. Room v10 opened without migration/identity crash. Logcat showed no Watchio fatal exception or ANR.
- Existing app-private state remained present after install: five database files and 130 offline-media files. No download was started, paused, cancelled, retried, or deleted.
- Non-destructive UI smoke checks passed for Home, Downloads, Account Information, and Provider Management. No provider setting or account was changed. App left installed and open on Home for manual testing.
- Branch/HEAD remained `codex/dev-rescue-bridge` / `ce075929c8b67a71c404bd86ee69437161224532`; zero staged files and all 768 untracked files remained.
- Protected updater manifest remained `AB1963BA44FBFDAFDC37EC60C6DADBDCF1D53E59F153CABE9E882026D83A94BB`.
- No commit, push, merge, release, other-device access, uninstall, or data clear.

# Downloads deletion navigation fix (2026-10-30)

- Fixed the deleted-details dead end. Downloads navigation now waits until the repository/Room stream confirms removal before leaving movie, episode, season, or TV-show details.
- Successful movie deletion returns to Downloads > Movies and restores focus to the nearest remaining poster. The last movie uses the normal redesigned empty-library state.
- Episode deletion stays in the season when episodes remain; removing the last episode returns to the show when another season remains, otherwise to Downloads > TV Shows.
- Season deletion returns to show details when another downloaded season remains; deleting the last season or whole show returns to Downloads > TV Shows.
- Stale movie/show/season detail destinations self-correct only after a settled download snapshot; the full-screen "no longer available" state is no longer the post-delete path.
- Synchronous deletion dispatch failures keep the current details screen and show a useful error dialog.
- Added TV-show deletion confirmation, nearest-item focus restoration, and centered icon/title/description empty states while retaining category controls.
- Added regression coverage for movie deletion, last movie, episode deletion, last episode/season, whole-show deletion, failure handling, stale routes, empty-state copy, and restored poster focus.
- Focused `DownloadsViewModelTest` and UITEST Android-test compilation: PASS. Full JVM: 2,135 tests, 0 failures, 0 errors, 0 skipped. `lintDebug`, `assembleDebug`, `assembleLocal`, `assembleUitest`, `assembleUitestAndroidTest`, and `git diff --check`: PASS.
- No physical-device validation was authorised or performed. Phone/tablet/TV physical deletion acceptance remains pending.
- Protected `native-android/update/update.json` SHA-256 remains `AB1963BA44FBFDAFDC37EC60C6DADBDCF1D53E59F153CABE9E882026D83A94BB`.
- Existing dirty work and all untracked evidence were preserved. Nothing was staged, committed, pushed, merged, released, installed, uninstalled, or cleared.

# S22 Downloads deletion-fix build and safe validation (2026-11-01)

- Verified only authorised Samsung Galaxy S22: model `SM-S901B`, hardware serial `R5CT83DSMZW`, wireless ADB serial `adb-R5CT83DSMZW-Pw1ptV._adb-tls-connect._tcp`. Sony and offline emulator were not accessed.
- Built current dirty-worktree DEV APK successfully from the source containing the Downloads deletion-navigation fix. APK: `native-android/app/build/outputs/apk/debug/app-debug.apk`, package `com.iamskorpz.watchioiptv.debug`, `0.1.7-debug`, version code `20`, 32,952,674 bytes, SHA-256 `228445464B9125388E960CD39E6A031E1A05FB45DF2CE155D231C28BAA1BB5ED`.
- In-place `adb install -r` passed. No uninstall, downgrade flag, data clear, or destructive recovery. `firstInstallTime=2026-09-14 23:02:57` remained unchanged.
- Cold launch passed in 1.516 seconds. Home and Downloads opened. Movies/TV Shows categories and improved Movies empty state were visible. Existing downloaded TV-show metadata/details opened; saved artwork was unavailable for that item, so the intended placeholder rendered. Back returned to Downloads, then Home. App was left open on Downloads for manual testing.
- Existing offline-media file count remained exactly 991 before and after validation. No download was deleted, cancelled, paused, resumed, retried, or started. Provider credentials/settings were untouched.
- Focused `DownloadsViewModelTest`: 10/10 PASS. `git diff --check`: PASS. Runtime log check: 0 fatal exceptions, 0 ANRs, 0 Room migration/identity errors.
- Destructive deletion acceptance remains manual/PENDING: movie, episode, last episode/season, whole show, stale details, failure path, and post-delete focus restoration were not physically triggered. Their automated coverage remains PASS.
- Protected `native-android/update/update.json` SHA-256 remains `AB1963BA44FBFDAFDC37EC60C6DADBDCF1D53E59F153CABE9E882026D83A94BB`. Branch/HEAD remain `codex/dev-rescue-bridge` / `ce075929c8b67a71c404bd86ee69437161224532`; zero staged files and all 768 untracked files remain. No commit, push, merge, release, branch change, reset, clean, stash, or rebase.

# Critical season-selection crash fix and S22 validation (2026-11-01)

- Captured an actual Watchio fatal exception on the authorised Samsung S22: `java.lang.IllegalStateException: Unable to load series details.` at `SeriesRepository.loadXtreamDetails(SeriesRepository.kt:441)`, caused by `retrofit2.HttpException: HTTP 451 Unavailable For Legal Reasons`. The exception escaped from `SeriesViewModel.refreshDetails()` on `Dispatchers.Main.immediate`.
- Proven race: the series route sets catalog details, then its `ON_RESUME` observer can invoke `refreshDetails()` while initial loading is still active. Initial loading already caught provider failures; resume refresh did not. The failure was therefore able to terminate Watchio instead of retaining cached details.
- Narrow fix adds the missing refresh error boundary. Failed refresh now keeps existing catalog/cached/offline details, stops loading, and exposes `Unable to refresh episodes from this provider.` Successful refresh clears the error and preserves selected season, tab, automatic-resume state, and episode-download metadata.
- Added regression coverage for refresh failure containment and cached-detail preservation. Expanded Downloads coverage for a single-episode season with missing title, description, poster, backdrop, and thumbnail metadata; destination, episode ordering, placeholder-safe metadata, and Back navigation are verified. Existing tests already cover multiple episodes, stale/deleted season routes, last episode/season deletion, and safe library fallback.
- Focused regression run: 12/12 PASS. Full JVM: Debug 534/534, Local 534/534, Release 534/534, UITEST 541/541; total 2,143 executions, zero failures/errors/skips. `lintDebug`, `assembleDebug`, `assembleLocal`, `assembleUitest`, `assembleUitestAndroidTest`, and `git diff --check`: PASS.
- Final DEV APK: package `com.iamskorpz.watchioiptv.debug`, `0.1.7-debug`, version code 20, SHA-256 `C94D9B6D6701E88961376AB36D9AC44EFAFBFDFD289E2302B96AA7A5B86A8D4D`.
- S22 replacement install passed with `adb install -r`. `firstInstallTime=2026-09-14 23:02:57` remained unchanged. Exact D-pad path Downloads -> TV Shows -> Ride or Die (2026) -> Season 1 opened the ordered one-episode list without a crash; Back returned to downloaded-show details. No fatal exception or ANR appeared after the season action.
- App-private offline-media file count remained exactly 991 before and after install/validation. No download was played, deleted, paused, resumed, cancelled, retried, or started. Provider accounts/settings and downloaded media were preserved. Only the S22 was targeted; Sony and tablet were untouched.
- Protected updater SHA-256 remains `AB1963BA44FBFDAFDC37EC60C6DADBDCF1D53E59F153CABE9E882026D83A94BB`. Zero staged files. No commit, push, merge, release, uninstall, data clear, destructive migration, branch switch, reset, clean, stash, or rebase.

# Offline Downloads V1 - S22 user acceptance and commit candidate (2026-11-01)

- User confirmed Offline Downloads V1 working on Samsung Galaxy S22. S22 user acceptance: **PASS**. This is phone acceptance only. Tablet, Android TV, Google TV, Sony BRAVIA, Fire TV, and Firestick acceptance of final combined build remain **PENDING**; earlier isolated Sony engine/UI checks do not replace final-platform acceptance.
- Implemented movie, individual-episode, and complete-season downloads. Media3 permits one active transfer globally; queued work, progress, pause, resume, retry, cancel, restart recovery, Room/Media3 reconciliation, and storage-reserve checks persist across app restarts.
- Downloads library provides offline Movies and TV Shows poster grids. App-private metadata/artwork supports movie, series, season, and episode details without provider access. Missing artwork/metadata uses safe placeholders. Completed content uses cache-only Media3 playback with no provider/network fallback.
- Download management includes movie, episode, season, and whole-series deletion with confirmation. Successful deletion returns to closest valid Downloads destination and restores nearby focus; failed deletion remains on details with an error. Stale routes safely fall back to show/category library.
- Provider stability work separates endpoint selection, connectivity, authentication, and playback health; avoids false inactive-account states, retries bounded temporary endpoint failures, and preserves authentication rejection handling. Automatic Content Sync dependencies preserve provider isolation and invalidate shared catalogue/Sports matching state without deleting offline records.
- HTTP 451 series-details failure is contained at `SeriesViewModel.refreshDetails()`: cached/offline details remain available and provider failure no longer terminates Watchio during resume/season navigation.
- Room database is **v10** with additive, non-destructive `MIGRATION_7_8`, `MIGRATION_8_9`, and `MIGRATION_9_10`; schemas 8, 9, and 10 are part of commit candidate. Offline records have no provider cascade and survive catalogue/provider removal.
- Limits: no Live TV download/recording; no DRM bypass; HLS/DASH downloads unsupported; progressive MP4/M4V and compatible MKV only; resume depends on source range support; provider authorization and available storage still govern transfer success; app-private downloads are removed by uninstall or app-data clear; genuinely absent metadata/artwork remains unavailable.
- Future work: final tablet/TV/Fire acceptance, long-running queue/storage-pressure testing, broader provider/range compatibility, download notifications/UX polish, and separately authorised HLS/DASH evaluation if licensing and Media3 requirements permit.

# Sony native backup transfer and playback acceptance (2026-11-27)

- Added a temporary, explicit, one-use LAN transfer for encrypted `.watchio` backups. Sessions use a random 256-bit authorization secret, HMAC-SHA256 request authentication, AES-256-GCM transfer encryption, five-minute expiry, eight-attempt limit, 15-second client timeout, 32 MiB import cap, and immediate listener shutdown after success or cancellation. No backup password, provider credential, URL, database, or arbitrary path is transferred.
- Added a standalone Java reference client and focused unit coverage for authenticated encrypted export, one-use shutdown, invalid authorization, valid import, and malformed-backup rejection. Existing backup crypto/store tests retain wrong-password, corrupted, truncated, unsupported-version, and oversized-input coverage.
- Sony BRAVIA 4K VH22 physical managed-backup flow: fresh encrypted backup creation PASS; wrong-password rejection PASS; correct-password preview PASS; restore confirmation/execution PASS. Preview reported 2 providers, 0 favourites, 1 history item, 2 EPG sources, and encrypted credentials. Full destination-only merge and every restored field were not independently reseeded and remain NOT VERIFIED.
- Secure off-device round trip used the user-facing transfer protocol, not ADB: Sony-to-computer PASS and computer-to-Sony PASS. Both copies were 12,157 bytes with SHA-256 `546A48A5741FA0A6FA535757B9BEACB5B9097D5CBE6925481D015C372E3D2E7D`. Imported backup passed format validation and restored through the TV UI.
- Physical playback: H264/AAC MPEG-TS rendered visible moving synthetic frames; HEVC Main 8-bit 1280x720/AAC initialized Sony hardware decoder `OMX.MTK.VIDEO.DECODER.HEVC` and rendered; English/Spanish audio tracks were discovered and selection changed; English subtitles were discovered, enabled, and rendered exact synthetic text at 00:02.033.
- Error handling: provider-offline restart routed to Account Check with Retry and no crash/ANR. Full HTTP 404/500, missing-segment, interrupted-stream, and rapid-switch matrix was not freshly completed in this pass; previous accepted evidence remains historical.
- Fresh validation: JVM `3577/3577` PASS; synthetic fixture `8/8` PASS; `lintDebug`, `lintRelease`, `assembleDebug`, `assembleLocal`, `assembleUitest`, `assembleUitestAndroidTest`, and `assembleRelease` PASS. Windows Gradle connected runner was blocked before tests by UTP `FileNotFoundException: Invalid file path` for the wireless serial. Direct instrumentation stalled for ten minutes after the app backgrounded, so no fresh instrumentation pass is claimed; prior Sony `17/17` remains historical.
- Sony cleanup PASS: original UITEST APK restored with SHA-256 `3F9C5DBD4E857BD957ED9CC423DBCF2294C7ACA2EAE817C95B7EE650B31115AD`; original isolated data restored with 24/24 files, zero missing, zero extra, and zero SHA-256 mismatches. Task fixture listeners and ADB reverse mappings were removed. Production Watchio and S22 were untouched.
- Latest-source S22 physical acceptance remains PENDING. DEV integration is locally reviewable after the secure-transfer commit, but production release remains NO-GO pending fresh phone regression and incomplete Sony failure-matrix evidence.

# Combined S22/Sony backup portability acceptance (2026-11-29)

- Authorised isolated package only: `com.iamskorpz.watchioiptv.uitest`. Production packages and data were not accessed.
- Samsung S22 and Sony BRAVIA each passed the selected backup/recovery/navigation suite `17/17`, `PlayerSurfaceInstrumentedTest` `1/1`, and `OfflineDownloadsMigrationTest` `4/4`.
- Fixed one test-only visibility defect by scrolling the SAF error assertion into view. No production behaviour changed.
- Added test-only cross-device portability coverage using real `ManagedBackupStore`, encrypted `.watchio` files, `SecureBackupTransferServer`, temporary Room/DataStore/SecretStore state, and every-field assertions.
- S22 to Sony encrypted transfer/restore: PASS. Backup SHA-256 `1963E1E72AABC66637333CF7F3B0038F48FBA9624ACAE0212F946B354DCC7581`.
- Sony to S22 encrypted transfer/restore: PASS. Backup SHA-256 `BE600687441FD6C5B35C0DF69B01007D406C3E3072042EC28C87328D7C234482`.
- Provider fields, credentials, favourites, history, EPG sources, theme, refresh interval, input mode, and destination-only provider/secret preservation all passed. Transfer was computer-mediated through the authenticated one-use protocol; ADB did not move backup files.
- Sony synthetic H264/AAC playback remained healthy. HTTP 404 produced the expected `Stream returned an HTTP error.` state without crash or ANR. Full fresh 500, interrupted-stream, missing-HLS-segment, and rapid-switch physical matrix remains NOT VERIFIED.
- Windows UTP root cause confirmed: the connected Sony `IP:port` serial generated an invalid Windows path. Explicit S22-only UTP execution passed `1/1`; Sony validation used direct instrumentation.
- Fresh final gates: `compileUitestAndroidTestKotlin`, `lintDebug`, and `assembleUitestAndroidTest` PASS; `git diff --check` PASS. Historical unchanged-production JVM result remains `3577/3577` PASS and was not rerun.
- Cleanup PASS. Both devices restored to their original isolated APKs and exact `49/49` data-path inventories. S22 APK SHA-256 `823EAEB58776206B38FEA8C50EA8CAD44B6AFFD0F63B54E2732C5E57CDDC1AB3`; Sony APK SHA-256 `3F9C5DBD4E857BD957ED9CC423DBCF2294C7ACA2EAE817C95B7EE650B31115AD`. Fixture processes and ADB reverse mappings were removed.
- Remaining acceptance: physical S22 SAF picker round trip, complete fresh Sony playback failure matrix, and manual audible audio-track confirmation. These block production release, not the local test-only portability commit.
- Protected `native-android/update/update.json` remains SHA-256 `1675DD8C82B446591C640F3BECB70CCB11524831ACFADF5B8A0D72A68A02C641`.
