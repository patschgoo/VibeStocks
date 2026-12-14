# A01 — Structure (Architect + Code Engineer + Integration Engineer)

Agent: A01, prefix `ARC`. Baseline `8d483cb`. Findings: `agents/A01_STRUCTURE.json` (15 findings, validated with `python3 -m json.tool`).

## 1. What I inspected
- All of `app/src/main/java` (MainActivity, data/Repository, data/YahooClient, ui/* including RankingViewModel), `AndroidManifest.xml`, `res/values*`.
- `core/` sources at module-boundary level (Models, BrokerRules, UniverseParser, YahooParser). I left the math to Behavior.
- Build: `settings.gradle.kts`, `build.gradle.kts`, `app/` and `core/build.gradle.kts`, `gradle.properties`, wrapper (Gradle 8.14.3).
- CI: `.github/workflows/android.yml`, `scripts/screenshots.sh`, git log (22 commits), commit `0a06cb1` (ranking scroll fix).
- CI screenshot `docs/screenshots/detail.png` (shows "Rank 28", default filters).

## 2. What I ran
- `./gradlew :core:test`: attempt 1 failed with Maven Central HTTP 429 (`evidence/A01/core-test-attempt1.log`). Attempt 2 got **BUILD SUCCESSFUL, 22 tests, 0 failures** (CrashTest 5, Metrics 10, SavingsPlan 4, YahooParser 3; `evidence/A01/core-test-attempt2.log`, `core-test-summary.txt`). Side effect: Gradle wrote `core/build/` and `.gradle/` in the worktree. Both are git-ignored.
- `tools/a01_make_json.py` builds the findings JSON. It is not a product check.
- No app build (no SDK), no device, no Yahoo.

## 3. Architecture summary (verdict)
- **Module boundary.** `core` is clean: pure Kotlin, serialization only, tested. `app` holds I/O, state and UI. Some rules that decide what users see still sit in UI code with no tests: collection rules, sort tie-breaks and the compare growth series (ARC-013).
- **State.** One `AndroidViewModel` with one `StateFlow<UiState>`. Rows are replaced by symbol as each fetch finishes. `visible`/`members` are getters that recompute on every access. That is fine at about 60 rows. This design suits the app size, so I propose no DI or navigation library.
- **Navigation.** Navigation is plain state in `MainActivity` (`tab`, `selected`, and `showCrash` inside Detail). Back handling is correct: the crash screen's BackHandler, composed later, wins over Detail's; tabs go back to Home, then the app exits. The weak spot is that composables are swapped without a SaveableStateHolder (ARC-001).
- **Data layer.** Concurrency is **not** 60 parallel. `Semaphore(4)` caps it, and each asset makes 2 sequential requests (monthly max + daily 5y). OkHttp uses connect 15 s / read 30 s and no call timeout. A spoofed Chrome User-Agent is sent (needed per D-01). A 429 is retried 3× with linear backoff. Stale cache is the fallback on any error. The watchlist set is copied before it is changed, which avoids the classic `getStringSet` mutation bug. Gaps: no load ownership or dedupe (ARC-004), non-atomic cache writes (ARC-004), no error model (ARC-008), a `runCatching` that swallows cancellation (ARC-003), and small main-thread I/O (ARC-014).
- **Build trick.** AGP is put on the root classpath only when an SDK is detected. It works: verified, since `:core:test` ran here without an SDK. But the detection is duplicated and skips `:app` silently (ARC-010).
- **CI.** Test, build, release, then an emulator screenshot job. It works (run 15 green) but the screenshot job is fragile (ARC-011). Release signing with the debug key is D-04, not a defect.

## 4. Findings (details in JSON)
| ID | Type | Sev | Conf | One line |
|---|---|---|---|---|
| ARC-001 | DEFECT | MEDIUM | HIGH | Back from detail always returns to the top of the ranking. Plan tab choices reset on every tab switch. Detail scroll and chart range reset after the crash test. |
| ARC-005 | DESIGN_ISSUE | MEDIUM | HIGH | Detail "Rank N" uses the Ranking tab's hidden filters (search, collection, broker…), even when opened from Home or Compare. |
| ARC-004 | RISK (D-01) | MEDIUM | MEDIUM | Refresh is not guarded: every tap queues a full re-download, and duplicate fetches write the cache non-atomically. |
| ARC-008 | RISK (D-01) | MEDIUM | MEDIUM | No app-level failure state. Raw exception text appears per row when Yahoo blocks or the phone is offline. |
| ARC-002 | DEFECT (D-12) | LOW | HIGH | Adding an already-listed symbol replaces the curated entry. Its Delete button then removes the curated asset. |
| ARC-006 | DEFECT | LOW | HIGH | A removed added asset stays in the compare list, so with 4 compared the + button adds nothing. |
| ARC-007 | DEFECT (D-09) | LOW | MEDIUM | The window background is light grey in both themes, so dark mode flashes light at cold start. |
| ARC-003 | SUSPECTED_DEFECT | LOW | MEDIUM | A stale "Search failed: …cancelled" can appear in the Add dialog. |
| ARC-009 | DESIGN_ISSUE | LOW | HIGH | Settings live in two prefs files with two owners. Broker, sort, history filter and compare list are not remembered. |
| ARC-010 | DESIGN_ISSUE | LOW | HIGH | The SDK detection is duplicated, and `:app` is skipped silently. |
| ARC-011 | RISK (D-03) | LOW | HIGH | The screenshot job uses fixed sleeps, pixel taps and live data, with no assertion before committing. |
| ARC-012 | DESIGN_ISSUE | LOW | HIGH | Color literals, "EUNL.DE", labels and the disclaimer are duplicated. There is small dead code. Locale use is mixed. |
| ARC-013 | DESIGN_ISSUE | LOW | HIGH | Collection, sort and compare rules live in UI code with no tests. |
| ARC-014 | RISK | LOW | HIGH | Main-thread universe/prefs load, and a file stat runs in composition. |
| ARC-015 | RISK (D-04) | LOW | MEDIUM | The toolchain is about 2 years old, with no Dependabot. Actions are pinned by tag with write permission. The unminified extended-icons library ships. |

## 5. C6 — Settings × surfaces
Settings: **theme** (follow phone / dark / light; once toggled, there is no way back to "follow phone"), **list style** (Cards/Classic), and session-only filters: **sort, type, broker, history ≥, search, watchlist-only, collection**. There are no widgets, notifications, shortcuts, exports or tablet layout. Rung 5 (source) except where marked.

| Surface | Theme | List style | Filters (sort/type/broker/min years/search/watch/collection) |
|---|---|---|---|
| Ranking | OK (seen: ranking.png, ranking-dark.png, rung 2) | OK, the only list it applies to | OK by design |
| Home (watchlist cards, collections) | OK (Compose theme) | N/A: cards only. Settings text speaks only of "list" | Not applied (correct). But tapping a collection sets the Ranking filter, which persists |
| Detail | OK (seen: detail-dark.png, rung 2) | N/A | **Leaks: rank uses the filters (ARC-005)** |
| Crash test | OK. Verdict card dark in both themes by design | N/A | Not applied (correct) |
| Compare | OK. Colors 3–4 are fixed literals readable on both | N/A | Not applied. The picker shows all scored assets (correct) |
| Plan | OK. Result card dark in both by design | N/A | Not applied. Default pick is the first starred asset, else EUNL.DE |
| Dialogs (Settings, Info, Add, AssetPicker) | OK (M3 dialogs) | N/A | AssetPicker searches name/symbol but **not ISIN**, unlike the Ranking search (minor) |
| System bars | OK: LaunchedEffect(dark) restyles them | — | — |
| Window background / launch | **Not honored (ARC-007)** | — | — |
| Launcher icon | Static, fine | — | — |

Defaults: theme is absent on a fresh install and on upgrade, so the app follows the phone. List style is absent, which means Cards. Filters reset each launch (ARC-009). Discoverability: the theme switch and the Settings dialog exist **only in the Ranking top bar**. Home, Compare and Plan have no access, which is flagged to UX. The Settings description matches its behavior. Both settings are still used in code.

## 6. C10 — Connections (for A04's inventory)
| Action | Leads to | Data changed | Other screens updated? |
|---|---|---|---|
| Tab bar item | that tab | none | Ranking scroll and Plan picks are lost on leaving (ARC-001) |
| System back | Detail→previous tab; Crash→Detail; tab≠Home→Home; Home→exit | none | Ranking returns scrolled to top (ARC-001) |
| Ranking row / Home watch card / Compare table header | Detail | none | — |
| Star on Detail | stays | prefs `watchlist` + state | Home cards, Ranking star icon, Watchlist chip filter and Plan default update immediately (same StateFlow) |
| Delete on Detail (added assets only) | back to tab | prefs `custom_assets`, cache file deleted | Ranking/Home/Plan drop the row. **Compare keeps the symbol (ARC-006). Watchlist keeps it in prefs.** |
| Add dialog → hit / "Add as symbol" | stays on Ranking | prefs `custom_assets`, new fetch | Appears everywhere when loaded. **A duplicate curated symbol replaces the curated row (ARC-002)** |
| Refresh | stays | cache files rewritten | All screens update row by row. Repeated taps multiply requests (ARC-004) |
| Theme toggle | stays | prefs `ui/theme` | All Compose screens. Not the window background (ARC-007) |
| Settings → list style | stays | prefs `ui/list` | Ranking only (correct) |
| Settings → "How the score works" | Info dialog | none | — |
| Home collection card | Ranking tab with collection filter | VM collection | The filter stays on in Ranking and changes the Detail rank (ARC-005) |
| Ranking chips/dropdowns/search | stays | VM filter state | List scrolls to top (intended). Detail rank changes (ARC-005) |
| Compare + / chip × | picker / stays | VM compare list (not persisted) | — |
| Plan asset card / slider / years | picker / stays | Composable state only | Lost on tab switch (ARC-001) |
| Crash card "See every crash" | Crash screen | none | Back returns to Detail at top (ARC-001) |
| Launch extras (CI): theme, symbol, crash, tab, type, broker, compare | as named | `theme` extra overrides prefs while the activity lives | CI only. The activity is exported (launcher), so other apps could pass extras. Effects are harmless. |

## 7. Items for other specialists
- **Behavior (C5/LOGIC):** Locale is mixed. `PriceChart.kt:84` money and month names in Crash/Savings/PriceChart use `Locale.getDefault()`, while `pct`, Compare and Savings money use `Locale.US`. On a German phone, separators differ between screens. In detail.png the chart header says "+22.9 %/yr" (price only) while the tile says "Growth / yr +24.4 %" (with dividends): same screen, two different figures. Custom ETFs from search have `isin=null`, so `BrokerRules.segment` always returns ETF_UCITS, which gives wrong broker estimates for US ETFs such as SPY (D-02 implementation).
- **Behavior (C2/C3):** Prefs are split across `ui` and `vibestocks`. `removeCustom` leaves the watchlist entry. A fetch still in flight after a delete re-creates the deleted cache file.
- **UX:** The theme switch and Settings are only on the Ranking tab. "Add as symbol" always adds the asset as a Stock. Raw error texts appear in rows (ARC-008 needs a mockup). The rank label (ARC-005, mockup if relabelled).

## 8. Limitations and rungs
- core: **rung 3** (`:core:test` passed here: 22 tests).
- State, navigation, Repository, YahooClient: **rung 5** (source). ARC-001 is proven from Compose semantics, not observed on a device.
- Theme on Ranking and Detail: **rung 2** (CI screenshots). Window flash: rung 5.
- Build/CI: rung 5, plus a local run of the conditional-AGP path (rung 3 for "core builds without SDK"). CI history comes only from the owner profile (run 15 green; run 12 push race).
- Not verified: request counts and timing, APK size, Yahoo's current behavior.

## 9. Owner questions
1. Should the app remember the broker filter, sort and compare list between launches? (ARC-009)
2. Should the detail rank be the overall rank, or the rank in the current list? (ARC-005)
3. Once dark/light has been toggled, should there be a way back to "follow phone"? (D-09 looks complete as logged; this is only a question.)
4. D-04: is a smaller APK (R8) worth the minify step? (ARC-015)
