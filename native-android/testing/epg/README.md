# EPG host fixtures

Run from the feature checkout:

```powershell
.\native-android\testing\epg\Run.ps1 -Output C:\workspace\watchio-epg-before -Baseline 891aa2e
.\native-android\testing\epg\Run.ps1 -Output C:\workspace\watchio-epg-after
node native-android/testing/epg/PublicationBenchmark.mjs 10000 100000 250000 500000
```

The parser fixture compiles both revisions against the same KXML implementation, uses a 128 MiB heap cap and emits three runs per size with a programme ID checksum. The generated XML includes Unicode-capable parser input, entities and a daylight-saving offset transition. The timings cover file reads and parsing, including ID generation. They exclude HTTP, decompression, Room and rendering.

The publication fixture uses the exported Room v10 schema and SQLite in memory. The paged model walks the old OFFSET queries and reinserts decoded rows. The set-based model executes the production publication statements. A deterministic current-programme lookup workload reports p50, p95 and p99. These microbenchmarks exclude Android dispatch, flash I/O and UI costs.

The script also runs XML safety checks and a 24-caller fixture against the production metadata request coordinator. The simulated upstream takes 40 ms. The fixture verifies the number of requests and reports host completion time. It does not measure Android Room, real providers or TMDB.

Pass -SampleHeap to the parser script to sample JVM heap every 5 ms and report the retained delta following a requested GC. Use a separate parser timing run for throughput, because sampling and collection affect measurements. The SQLite fixture reports staging time, row writes and allocated page bytes. Page bytes model the in-memory database footprint and exclude journal or flash overhead.
