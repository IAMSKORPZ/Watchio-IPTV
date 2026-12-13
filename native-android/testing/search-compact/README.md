# Compact search validation

This directory holds the host harness and device validation instructions. Production uses Legacy search. The existing UITEST experimental controls select the Android compact backend.

Run with the existing Phase 1 SQLite fixtures, including the 10k fixture:

```powershell
.\Run.ps1 -Fixtures C:\workspace\watchio-phase11-host -Output C:\workspace\watchio-phase13-run
.\Run.ps1 -Fixtures C:\workspace\watchio-phase11-host -Output C:\workspace\watchio-phase13-legacy -LegacyModel
.\Run.ps1 -Fixtures C:\workspace\watchio-phase11-host -Output C:\workspace\watchio-phase13-low-heap -Sizes 500000 -Heap 128m
```

Use a fresh output directory for each compact run. The script compiles against the production normalizer and ranker, runs the existing posting relevance tests, checks the prior 329 ordered fixture queries, exercises the generation and recovery cases, then measures 100k, 250k and 500k. Fixture labels round up by one row. Time measurements use default SQLite JDBC settings, a 500-result window, 20 warm-ups and 30 samples. SQL projection hydration models app work. Android Room, rendering, D-pad input and Fire TV resource use require runtime measurements.

A provider and content-type scope owns one packed segment and one title B-tree. The B-tree yields exact and whole-title prefix results. Query-specific word-prefix, title gram, subtitle gram and fuzzy gram postings narrow later stages. Bucket collisions can add work. The existing ranker and literal checks determine membership. Posting slots are delta-encoded and private to the segment. Their canonical-order sequence lets the strong tiers stop at a fully ranked window after eligibility and deduplication. Fuzzy ranking uses a bounded heap. The stored fixture IDs remain distinct from internal slots.

Full generations are built in a sibling staging directory and published with one atomic move on the same filesystem. The complete-change-set experiment uses a separately ranked immutable overlay and an atomic in-process generation pointer. Its scope and revision checks exclude stale generations. The host harness uses explicit fixture edits. The Android sidecar lifecycle is covered in the device gate below. Host checks exercise a truncated or corrupt segment, a SQLite quota error, scope mismatches, cancelled ranking, hidden hits, continuation and fallback to full scan.

Progressive mode hydrates exact and prefix hits before submitting remaining ranking to a worker. Its early results form a prefix of the final ranked window. Report overall first useful latency and the early-result subset separately. Misses are included in final latency. Cancellation measures cooperative acknowledgement during posting and ranking work, outside the native SQLite call.

Tracked native memory is JVM Native Memory Tracking committed memory excluding Java heap. It omits native allocations the JVM does not track, including the SQLite driver. The construction peak is sampled total JVM heap usage, including temporary allocations.


## Android integration and device gate

The existing `watchio_search_experiment` preference uses `indexed` or `shadow` in the UITEST package only. Production uses Legacy. The compact postings kernel is shared by the host harness and the Android experimental backend. The host harness uses an entire fixture segment. Android uses bounded blocks in a private SQLite sidecar, with the existing Room hydration path for the ranked IDs.

The Android sidecar stages each full replacement beside the published file, then renames the closed database atomically. It validates a persisted catalogue fingerprint against Room on first use after restart. Known complete edits remove prior entries and append an immutable posting block in one transaction. The live series-details mutation supplies a complete single-series edit. Bulk and interrupted writes cause reconciliation. Provider removal retires the provider's published sidecar. A corrupted block triggers Legacy fallback and a later rebuild. Construction runs in bounded batches off the main thread and checks cancellation, catalogue revision and free space.

Use the matching isolated app and instrumentation APKs from the same build. Confirm the device serial and signing identity before using `adb install -r`. The isolated target is `com.iamskorpz.watchioiptv.uitest` and the runner is `com.iamskorpz.watchioiptv.uitest.test/androidx.test.runner.AndroidJUnitRunner`.

Run the repository integration fixture on the selected isolated device:

```powershell
adb -s <serial> shell am instrument -w -e class com.iamskorpz.watchioiptv.SearchAndMyListRepositoryTest com.iamskorpz.watchioiptv.uitest.test/androidx.test.runner.AndroidJUnitRunner
```

The optional Android measurement fixture uses a fresh file-backed Room database and synthetic catalogue in the isolated package. Use `searchRows` values of `100000`, `250000` or `500000`. Capture the `WatchioCompactMetrics` log for cold preparation, warm search with Room hydration, first useful and final progressive results, cancellation, index size, edit latency and sampled process memory. The earlier host p95 values measure the shared kernel with simulated hydration.

```powershell
adb -s <serial> shell am instrument -w -e class com.iamskorpz.watchioiptv.CompactSearchMeasurementTest -e searchRows 100000 com.iamskorpz.watchioiptv.uitest.test/androidx.test.runner.AndroidJUnitRunner
```

On S22, BRAVIA and Fire OS, capture the existing Legacy and Indexed search screens in the isolated package. Compare result accuracy, keyboard or remote input, focus restoration, rapid query changes and provider switching. Repeat during active playback and catalogue indexing. Verify the same search after restarting the isolated app and exercise the corruption and fallback fixtures. Record the device model and build, app memory and any stalls before approving activation.
