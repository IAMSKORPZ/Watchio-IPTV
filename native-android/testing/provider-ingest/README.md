# Provider ingest fixtures

Fixtures use synthetic IDs and URLs. They never open a real provider connection or access a user database.

```powershell
.\Run-M3uParser.ps1 -Output C:\workspace\watchio-m3u-parser
.\Run-XtreamDecode.ps1 -Output C:\workspace\watchio-xtream-decode
node --expose-gc --max-old-space-size=2048 .\M3uStagingBenchmark.cjs before
node --expose-gc --max-old-space-size=2048 .\M3uStagingBenchmark.cjs after
```

Run the M3U parser command from the Phase 2 parent and feature revisions with the same fixture files. It measures the actual Kotlin parser with a synthetic input stream and counts publications without retaining entries. The Xtream fixture compares the previous buffered JSON string and DTO list path with the current reader, using the same generated body, wire DTO and mapped output. Both report the median of three warmed runs and sampled JVM heap. Their measurements exclude network, Room and Android runtime costs.

The SQLite fixture uses Room v10's exported table and index declarations. The before path models the previous list comparison, delete and paged reinsert. The after path reads the actual DAO publication SQL. Staging and publication have separate timers. The heap sample is V8's JavaScript heap at publication, outside SQLite native allocations. The partial fixture changes one row, removes one, and adds one. It verifies final membership, rollback and database integrity. Set optional sizes on the command line to limit the run.

For network and generation contracts use the Android project's JVM suites. The isolated repository instrumentation fixtures cover actual Room publication and committed Xtream search IDs when an Android device is attached.

## Conditional playlist refresh

```powershell
node --expose-gc .\M3uStagingBenchmark.cjs sync-http 10000 100000 250000 500000
```

The loopback fixture runs one initial publication and two alternating unchanged HTTP 200 and 304 refreshes per size. Each trial reports transfer, local processing and end-to-end time, payload bytes, staged rows and canonical writes. The host uses a synthetic JavaScript parser, an in-memory SQLite database, source-extracted publication SQL and a simulated provider freshness write. The Android parser, Room, flash, settings writes and device memory are outside this timing. Compare the 200 and 304 trials on the same machine. Initial or changed refreshes and sources without a usable validator still follow the staged SQL diff.

The isolated M3U Android fixture verifies that 304 bypasses staging and preserves the search generation. It also checks that invalidating the generation forces an unconditional refresh. The EPG fixture checks concurrent joins and rejects a response from a replaced guide source.
