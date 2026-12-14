# 08 — Root-cause analysis

Six clusters cover 40 of the 54 findings. They are also the `clusters` array in `FINDINGS.json`. Most of the app is small, readable, and correct in its core maths. The problems collect at the edges: release, data intake, loading, navigation and user-added data. The middle has few.

## RC-01 — Release identity and the update path were never designed
- **Symptoms:** RED-001 (new signing key every release), SYN-001 (no way to carry data across a reinstall), SYN-002 (CI never installs over the previous version), RED-004 (release marked latest before anything launched it; no concurrency group), ARC-011 (screenshot job commits unchecked captures), LOGIC-008 (backup of the price cache), ARC-015 (no dependency updates).
- **Components:** `app/build.gradle.kts`, `.github/workflows/android.yml`, `scripts/screenshots.sh`, manifest backup flags.
- **Why it exists:** The pipeline was built to publish quickly from a phone-only workflow (D-03, D-04). Everything was checked on a fresh emulator, and a fresh emulator never shows an update problem. "Debug key" was taken to mean "a fixed key", but on throw-away CI runners it is a new key every time.
- **Fundamental fix:** Store one stable keystore as a repository secret and decode it before the build. In the emulator job, install the previous release, then install the new APK over it, launch it, and only then mark it latest. Add one concurrency group.
- **Made unnecessary:** Uninstall instructions in every release; an export feature built only to survive updates (SYN-001's export becomes optional).

## RC-02 — Yahoo data is not normalised at the boundary
- **Symptoms:** LOGIC-001 (UTC day instead of the exchange's day), LOGIC-002 (raw rows vs one point per month), RED-002 (pence shown as pounds), LOGIC-011 (tests use a hand-made UTC fixture).
- **Components:** `core/YahooParser.kt`, `MetricsCalculator.toMonthEnds`, `SavingsPlan`, `CrashTest`, Compare growth series, Sparkline.
- **Why it exists:** The parser was written against a synthetic US-style fixture. Every consumer then repairs the data in its own way, or doesn't. Without real recorded responses, no test can disagree.
- **Fundamental fix:** Normalise once in the parser/repository: exchange-local dates (`exchangeTimezoneName` → `ZoneId`), exactly one point per month, major currency units, and a guard against single-bar 100× outliers. Prove it against real responses for one US, one XETRA and one LSE symbol, recorded from a CI runner (which can reach Yahoo).
- **Order matters:** time zone first, then month normalisation (A10: under the time-zone bug, A03's "prefer the bar dated on the 1st" rule would find no such bar).
- **Made unnecessary:** Per-consumer `toMonthEnds` calls, per-screen currency fixes, the "bar on the 1st" heuristic.

## RC-03 — No load and error model between network and screens
- **Symptoms:** UX-003 (+ARC-008: raw exception text, Home silent, stale data silent), ARC-004 (+LOGIC-007: stacked refreshes, non-atomic cache writes), ARC-003 (cancellation caught as failure), RED-005 (half the requests fetch daily data that only Detail uses), ARC-014 (small main-thread I/O).
- **Why it exists:** Loading is "launch one coroutine per asset and write the result into its row". There is no object that owns the load as a whole, so nothing can say "12 of 62 failed", "you are offline", or "already refreshing".
- **Fundamental fix:** A small load controller in the ViewModel. It owns one job, maps errors to a few types (offline, rate-limited, not found, source changed), and keeps counts and data age. It feeds one status element (decision item 3). Fetch daily data lazily on Detail.
- **Made unnecessary:** Separate patches for the refresh guard, the progress bar, per-row error wording and search cancellation.

## RC-04 — Navigation by swapping composables, with Ranking filters as hidden global state
- **Symptoms:** ARC-001 (+UX-001: back to top, Plan resets), ARC-005 (+UX-012: rank follows hidden filters), ARC-009 (what is remembered is inconsistent), UX-006 / UX-007 (filters not visible), UX-002 (an added asset is hidden by the default History filter).
- **Why it exists:** `MainActivity` shows Detail *instead of* the tab scaffold, and filter state lives in a single shared `UiState` that every screen reads. Both choices were fine for a one-screen app. The app now has four tabs.
- **Fundamental fix:** Keep tabs alive with `rememberSaveableStateHolder` and draw Detail on top. Compute the detail rank over all scored assets. Show and reset filters on the Ranking tab (decision item 4). The owner decides which filters persist.
- **Made unnecessary:** Scroll-restore hacks, relabelling the rank, Plan-tab state workarounds.

## RC-05 — User-added assets are a second-class copy of the curated model
- **Symptoms:** UX-002 (vanishes), UX-013 (no chart when under 2 years), ARC-002 (a duplicate replaces the curated entry), ARC-006 / UX-011 (removal leaves leftovers, no undo), RED-003 (guessed broker segments), LOGIC-009 (rejected, but it shows that saved prefs carry no version marker).
- **Why it exists:** Adding creates an `Asset` by hand (no ISIN, region guessed from a dot) and drops it into the list. No single use case owns "add" and "remove".
- **Fundamental fix:** One add/remove use case. It dedupes against curated symbols, derives region and segment from the exchange suffix, opens the new asset (decision item 2), cleans watchlist and compare on remove with undo, and writes a prefs version key.

## RC-06 — No single place for wording, number formats and brand constants
- **Symptoms:** UX-004 (+LOGIC-010: two growth numbers on one screen), UX-014 (German months and commas on a German phone), UX-015 (glossary drift), LOGIC-005 ("+0" in red), ARC-012 (duplicated literals), ARC-013 (display rules untested in the UI layer), UX-016 / UX-017 / UX-018 (accessibility, contrast, fit).
- **Why it exists:** The app was built quickly in many single-screen passes. Every screen formats its own numbers and names its own concepts.
- **Fundamental fix:** One Format/Glossary/Brand module, with formatting moved to `core` so it can be unit-tested. Use `Locale.US` everywhere while the UI is English. One string per glossary term, picked by the owner. Colours come only from Theme.
- **Made unnecessary:** Screen-by-screen locale and sign fixes; duplicate colour and disclaimer strings.

## Not clustered (stand-alone)
LOGIC-003, LOGIC-004 and RED-006 are consequences of D-05 / D-11 and are questions for the owner. LOGIC-006 is a one-line bug. UX-005 and UX-020 belong to the currency decision (D-06). ARC-010 is build hygiene. UX-008, UX-009 and UX-010 are layout.
