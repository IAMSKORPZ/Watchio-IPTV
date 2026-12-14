# Phase 5 playback validation

Use generated Watchio media and the isolated UITEST package. Keep any existing provider, downloads and production app data intact. Confirm the authorised device and isolated APK identity before any device action. The new PlayerRecoveryInstrumentedTest uses its own loopback server and an app-cache PCM/WAV file. It exercises successful audio startup, request replacement, 401 handling and surface release without writing provider or catalogue data.

## Reproduction

- Host: run PlaybackRetryPolicyTest, PlaybackEndpointRecoveryTest, PlaybackMediaSourceTest, VodResumePlaybackTest and LivePlaybackCloseGuardTest. The loopback retry test compares the Phase 4 outer policy with Phase 5 using identical scripted HTTP responses and a virtual backoff clock. It excludes Media3's internal media-source requests and wall-clock recovery.
- Device: run PlayerRecoveryInstrumentedTest and PlayerSurfaceInstrumentedTest in com.iamskorpz.watchioiptv.uitest.test. Use the isolated package only. On Windows, use the direct AndroidJUnitRunner if the TV serial generates an invalid UTP path.
- Generate original media with ../synthetic-media/generate-fixtures.ps1 and serve it with ../synthetic-media/fixture-server.py. Use an authorised fixture endpoint for that device. Add the synthetic playlist through the isolated app. The historical Sony seeding harness clears isolated data and is unnecessary for this procedure.

Repeat each cold and warm timing at least five times on Galaxy S22, Sony BRAVIA, Google TV and Fire OS where available. Record model, OS, firmware, app revision, transport and fixture. Keep playback and buffering settings fixed between revisions.

| Scenario | Procedure and acceptance |
|---|---|
| Live and VOD | Play MPEG-TS and HLS live, then MP4 and HLS VOD in movie and series routes. Confirm visible first frame or audible audio. Seek, leave and resume VOD. |
| Fast switching | Alternate live and guide channels quickly, including a delayed first request. Last selection wins. Warm switches reuse one player. |
| HTTP and interruption | Play the server's 500, interrupted transport, missing HLS segment and interrupted HLS routes. Restore upstream availability during a retry. Verify bounded recovery, no replay after pause or stop, and a clear terminal error if unavailable. Instrumentation covers 401. |
| Live window | Background or pause a rolling HLS stream until its original segment leaves the window. Confirm recovery uses the current live edge and remains bounded. |
| Tracks and decoding | Verify track and subtitle selection, seek, speed and scaling. Exercise H.264 and the existing HEVC fixture where available. Record the actual decoder, format and device capabilities. |
| Lifecycle and controls | Move between preview and fullscreen, rotate on mobile, background and foreground, sleep and wake, switch provider, and repeat exit and re-entry. Verify audio focus, remote navigation, resume position and focus restoration. |
| Load and soak | Play for 30 minutes, repeat while catalogue sync, EPG refresh and a download run, and compare startup, stalls, dropped frames and PSS. Check that released players and surfaces do not accumulate. |

For device comparisons record DNS/HTTP requests from the synthetic server, first-frame time from actual AnalyticsListener events, ready time separately, buffer durations, dropped frames and player creations/releases. Capture Java/native heap and PSS separately. Production uses its current local diagnostics configuration. Collect detailed traces only in an isolated diagnostic run and exclude provider URLs and credentials. Use the same fixtures and test sequence on both revisions.
