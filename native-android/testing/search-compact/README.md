# Compact search host prototype

This directory is outside all Android source sets. Production uses Legacy search. The Phase 1.2 experimental route remains available.

Run with the existing Phase 1 SQLite fixtures, including the 10k fixture:

```powershell
.\Run.ps1 -Fixtures C:\workspace\watchio-phase11-host -Output C:\workspace\watchio-phase13-run
.\Run.ps1 -Fixtures C:\workspace\watchio-phase11-host -Output C:\workspace\watchio-phase13-legacy -LegacyModel
.\Run.ps1 -Fixtures C:\workspace\watchio-phase11-host -Output C:\workspace\watchio-phase13-low-heap -Sizes 500000 -Heap 128m
```

Use a fresh output directory for each compact run. The script compiles against the production normalizer and ranker, runs the existing posting relevance tests, checks the prior 329 ordered fixture queries, exercises the generation and recovery cases, then measures 100k, 250k and 500k. Fixture labels round up by one row. Time measurements use default SQLite JDBC settings, a 500-result window, 20 warm-ups and 30 samples. SQL projection hydration models app work. Android Room, rendering, D-pad input and Fire TV resource use require runtime measurements.

A provider and content-type scope owns one packed segment and one title B-tree. The B-tree yields exact and whole-title prefix results. Query-specific word-prefix, title gram, subtitle gram and fuzzy gram postings narrow later stages. Bucket collisions can add work. The existing ranker and literal checks determine membership. Posting slots are delta-encoded and private to the segment. Their canonical-order sequence lets the strong tiers stop at a fully ranked window after eligibility and deduplication. Fuzzy ranking uses a bounded heap. The stored fixture IDs remain distinct from internal slots.

Full generations are built in a sibling staging directory and published with one atomic move on the same filesystem. The complete-change-set experiment uses a separately ranked immutable overlay and an atomic in-process generation pointer. Its scope and revision checks exclude stale generations. The experiment uses explicit fixture edits, so canonical mutation tracking, persistent overlays, compaction and Android restart recovery are future integration work. Host checks exercise a truncated or corrupt segment, a SQLite quota error, scope mismatches, cancelled ranking, hidden hits, continuation and fallback to full scan.

Progressive mode hydrates exact and prefix hits before submitting remaining ranking to a worker. Its early results form a prefix of the final ranked window. Report overall first useful latency and the early-result subset separately. Misses are included in final latency. Cancellation measures cooperative acknowledgement during posting and ranking work, outside the native SQLite call.

Tracked native memory is JVM Native Memory Tracking committed memory excluding Java heap. It omits native allocations the JVM does not track, including the SQLite driver. The construction peak is sampled total JVM heap usage, including temporary allocations.
