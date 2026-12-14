# Phase 6 download validation

Use the existing isolated UITEST app and OfflineDownloadsEndToEndInstrumentedTest. The authorised fixture expects a 23,367,080-byte MP4 at the loopback URL on port 18765. Use only approved synthetic or redistributable media. Keep real providers, downloads and production packages outside this test.

Run the host transfer fixture:

```powershell
node native-android/testing/downloads/fixture.mjs benchmark
```

This streams a deterministic 16 MiB response over loopback. A full restart reads 16 MiB. A valid Range response after 4 MiB reads the remaining 12 MiB. A changed validator returns 200 and the fixture admits zero bytes to the partial. The host comparison excludes Media3, Android storage and real-network measurements. The timed comparison streams into a temporary file and verifies the published length. Timings include loopback and host file I/O.

For isolated device validation, serve the fixture with:

```powershell
node native-android/testing/downloads/fixture.mjs serve C:\fixtures\watchio-offline-fixture.mp4 slow
```

Choose normal, slow, ignore-range, changed, bad-range, truncated, auth or temporary mode. Use an approved isolated port mapping to the device. Test pause, app restart, normal resume, validated 206, server ignores Range, changed validator, malformed range, truncated body, 401, transient 503, cancellation, completion and cache-only playback. After an unsafe resume, confirm explicit Retry restarts the failed partial. Never use real downloads to test missing files or storage exhaustion.

Progressive movie and episode downloads keep one active Media3 transfer. A strong ETag, matching final resource, valid Content-Range and consistent total are required to reuse partial bytes. Missing validators, changed URLs or changed resources require a fresh transfer. Existing completed downloads require published cache coverage and matching span lengths for playback. These checks detect missing and short files. Same-length corruption requires a separate integrity mechanism.
