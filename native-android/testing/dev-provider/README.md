# Real-provider DEV smoke test

Use the isolated Local APK (`com.iamskorpz.watchioiptv.local`) on the S22, BRAVIA and Fire TV when available. Confirm the target and APK signature before installing over wireless ADB. Leave the public package installed. Enter authorised accounts directly on the device and keep credentials, URLs, screenshots containing account details and raw logs out of evidence.

| Area | Manual checks | Record |
| --- | --- | --- |
| Login | Fresh Xtream and Quick Login using the managed endpoint, plus M3U URL. Verify a managed DNS endpoint change is picked up. Restart and switch providers. | Outcome and stage of failure |
| Catalogue | Large initial import, unchanged refresh, changed refresh and network interruption mid-refresh. | Wall time, content counts and last usable catalogue |
| Search | Known exact, prefix, substring and typo matches. Repeat across Legacy, Indexed and Shadow, including provider isolation, rapid queries and pagination. | Result order, response time, index size and fallback |
| Live TV | Tune, switch channels rapidly, interrupt and restore network. Check EPG and Now/Next/Later. | Switch time, first frame, buffering and recovery |
| VOD | Start movie and series playback. Seek, switch audio/subtitles and resume after restart. | Playback and saved position |
| User data | Favourites, history and Continue Watching across restart and provider switch. | Persistence and provider isolation |
| Downloads | Queue, interrupt and retry a transfer. Play downloaded content with the network off. | Recovery, storage and offline playback |
| Backup | Create and restore a test backup inside Local. Verify playlists, settings and favourites. | Counts and restored settings |

Use `Set-SearchMode.ps1 -Device <wireless-host:port> -Mode Indexed` after the current playback, download or import completes. Reopen the Local app. Repeat with `Shadow` or `Legacy`. Legacy is the unset default. Rollback restarts Local and preserves its data. Progressive search is disabled.

Use the existing UITEST instrumentation for provider forms, Room, compact search, playback recovery, downloads and backup. The UITEST APK continues to use fixture endpoints. It cannot establish real provider compatibility.

## Diagnostics

Record elapsed times and result counts per device and scenario. Use `adb -s <device> shell dumpsys meminfo com.iamskorpz.watchioiptv.local` for Java heap, native heap and total PSS. For Android process failures, record the reason and timestamp from `dumpsys activity exit-info com.iamskorpz.watchioiptv.local` where supported. Capture only the search-specific measurement and shadow tags after confirming the logged fields are numeric or categorical. Record index bytes from the Local search measurement or on-device file sizes. Use a local stopwatch for import, first frame, switching, buffering, playback recovery, EPG and download recovery when device metrics are unavailable. Keep diagnostics local and record aggregate measurements only.
