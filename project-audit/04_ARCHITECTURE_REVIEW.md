# 04 — Architecture review

## Verdict
The architecture fits a ~3,500-line, single-developer app and should be kept as it is. `core` is pure Kotlin, fully separate from Android, and holds all the maths. It has 22 passing tests (run twice locally, by A01 through Gradle and by A03 with kotlinc, and green in CI run 15). `app` holds I/O, one ViewModel and the Compose screens. There is no dependency injection, no navigation library and no database, and none is needed. A01 proposed no framework additions and synthesis agrees.

The weaknesses are at the **edges**, not in the layering:

| Edge | Today | Target | Cluster |
|---|---|---|---|
| Release | Debug key regenerated on every CI run; release published before anything launched it | Secret-stored stable key; install-over-previous and launch check before "latest"; one concurrency group | RC-01 |
| Data intake | Parser takes the UTC day and the raw currency; every consumer repairs the series itself | Parser normalises once: exchange-local dates, one point per month, major currency units, outlier guard; tested on recorded real responses | RC-02 |
| Loading | One coroutine per asset writes into its own row; nobody owns "the load" | Load controller: one job, typed errors, counts, data age; daily data loaded lazily on Detail | RC-03 |
| Navigation | Detail replaces the tab scaffold; tabs are a plain `when` | `rememberSaveableStateHolder` per tab, Detail drawn on top; detail rank independent of Ranking filters | RC-04 |
| User data | Added assets built by hand; prefs split over two files with no version | One add/remove use case; one settings API in Repository; a prefs version key | RC-05 |

## Module boundaries
- **Keep** `core` free of Android. Move in the rules that decide what users see but are untested today: collection membership, sort comparators, the Compare growth series and number formatting (ARC-013, RC-06). Each one is a pure function and gets a one-file test.
- `Repository` should own *all* persistence, including theme and list style (today written by `MainActivity`, ARC-009). That gives backup rules and migrations a single place.

## Data flow (target)
Yahoo → `YahooClient` (typed errors) → `YahooParser.normalise` (zone, month-ends, units) → cache (atomic write; `cacheDir` or a stored `fetchedAt`, LOGIC-008) → `MetricsCalculator` / `Scoring` / `CrashTest` / `SavingsPlan` (all read the same month-end series) → load controller (status) → screens.

## Concurrency and performance
- `Semaphore(4)` plus 3 retries on 429 is reasonable. What is missing is ownership: stacked refreshes (ARC-004) and cancellation swallowed by `runCatching` (ARC-003). A small `suspendRunCatching` that rethrows `CancellationException` fixes both call sites.
- Compute cost is trivial. A03 measured 62 assets × compute+score at 31 ms on a desktop JVM. No performance work is needed beyond halving the requests (RED-005) and moving the universe load off the main thread (ARC-014). That matters only if the planned bigger universe arrives.

## Build and CI
- The conditional-AGP trick works and lets `:core` build without an SDK (verified). The check is duplicated, though, and skips `:app` silently (ARC-010). Fix it by logging the skip and keeping one detection.
- The toolchain is about two years old with no Dependabot (ARC-015). This is low risk now, but upgrades get bigger the longer it waits.
- The screenshot job is the only runtime check. Let it assert the UI before capturing (ARC-011) and add the upgrade check (SYN-002).

## Security
No secrets in the repo. HTTPS only, symbols URL-encoded, cache file names sanitised. The exported launcher activity accepts CI extras, which have harmless effects. Nothing to file beyond the signing key.

## What not to do
- No rewrite, no DI framework, no navigation library, no Room. They cost more than the problems they would solve at this size.
- Do not "fix" the score weights (D-05) or the data source (D-01). Bring cost questions to the owner instead (see 10).
