# A03 Behavior — Logic, Security & Reliability, QA, Performance, Data Lifecycle

Agent A03 (combined A03+A07+A08+A06+A12), prefix LOGIC. Baseline 8d483cb. Findings in `A03_BEHAVIOR.json` (LOGIC-001..011).

## What I ran (verification rungs)
- `./gradlew :core:test`: run twice. Both failed: HTTP 429 from Maven Central, then `--offline` with a dependency missing from the cache (`evidence/A03/gradle_core_test_try1.log`, `…try2_offline.log`).
- **Rung 3 by another route:** the Gradle cache already held the Kotlin 2.1.0 compiler, the serialization plugin and kotlinx-serialization 1.7.3. `tools/a03/build.sh` compiles the real `core/src/main` and the repo's own `core/src/test` with them. It uses a small `kotlin.test` shim (`tools/a03/KotlinTestShim.kt`) and a reflection runner. **Result: 22/22 tests pass** (`evidence/A03/core_tests_local_kotlinc.log`). This agrees with CI run 15.
- `tools/a03/probes.sh` runs `Probes.kt` against the **real compiled core classes**, with Yahoo-shaped JSON going through `YahooParser`. Output is in `evidence/A03/probes_output.txt`. The probes depend on two **assumptions about Yahoo that I could not check here**: A1, monthly bars are stamped at exchange-local midnight on the 1st; A2, an extra "live" row can appear. The code's own comment states A2.
- Rungs reached: core math = 3. Chart, Format and Compare = 5 (traced from source, with format strings re-run in probe P5). Detail, Savings and Crash = 2 for the states in the CI screenshots I viewed (`detail.png`, `savings-plan.png`, `crash-test.png`). Network, cache and backup = 5.

## Core math review (end to end)
- **CAGR / total return.** Uses the first and last month-end, years = days/365.25. Monthly bars are dated on the 1st but close at month end, so the year count is overstated by up to 1 month. This changes CAGR by less than 0.1 pt for histories over 5 years. Not filed.
- **Steadiness R².** OLS of ln(close) on day, forced to 0 when the slope is ≤ 0. Correct.
- **Positive years.** Dec-to-Dec, with the partial-year rule from 0a06cb1. Correct for US listings and verified by the C4 sim. Wrong labels for non-US listings if A1 holds (**LOGIC-001**).
- **Positive months and 5-year windows.** Index-based. A gap in the data counts one multi-month return as a "month" and stretches a 60-point window (probe P4: 5.66 y). That needs a data gap, which is rare, so not filed.
- **Max drop / recovery.** Running peak on month-ends. Recovery counts rows. Consistent with CrashTest when both get the same series. They don't get the same series today (**LOGIC-002**).
- **Daily % positive.** ≥20 points, zero-return days excluded. Fine.
- **Scoring.** Weights match D-05 exactly (30/20/15/15/10/10). The history factor is clamped 0.85–1. 24 month-end points (1.92 y) get a score (**LOGIC-003**, decision D-05). Scoring has no unit test (**LOGIC-011**).
- **CrashTest.** Detects falls of ≥15 % and handles the open episode at the end correctly. Nested falls merge into one episode, which is reasonable. `worstFallBetween` gives one month of slack. Naming problems are **LOGIC-004** (decision D-11).
- **SavingsPlan.** Arithmetic is right: paid = n × amount, and the 1e-9 tolerances are fine. Buys are rows rather than months (**LOGIC-002**). The CI screenshot (Visa, 15 y, 150 USD) shows "27,000 paid, 1 of 180" and is internally consistent.
- **YahooParser.**
  - Nulls and non-positive/NaN values are dropped. Rows are deduplicated per day, keeping the last.
  - It prefers adjclose. `price` = quote.close, which is split-adjusted only.
  - A missing adjclose array falls back to close with price == close. Fine.
  - Currency comes from meta.
  - Timezone is handled wrongly (**LOGIC-001**).
- **Compare.** Normalises to 1,000 from the latest first date, using raw monthly rows. For EU and US assets mixed together, A1 would also misalign the start by a month. Mixing currencies is decision D-06.
- **Chart change / per year.**
  - Pinned change = v(b)/v(a)−1, and "/yr" only when the span is ≥1.5 y. Correct.
  - The hover branch is not ordered (**LOGIC-006**).
  - The header in Price mode disagrees with the Growth/yr tile (**LOGIC-010**, seen in the CI screenshot).
  - Pins aren't reset when `points` is recomputed for a new history. That could in theory index past the end, but I found no realistic path while the detail page is open. Not filed.

## Reliability, security, performance
- **Rate limiting.** Semaphore(4) for 62 assets × 2 requests, 3 retries with backoff on 429. Reasonable. Stacked refreshes and silent stale fallback are **LOGIC-007** (decision D-01).
- **Cache.**
  - 24 h TTL by mtime.
  - A corrupt or half-written file fails to decode, then the app refetches, then falls back to stale data or an error. No crash (probe C2: truncated file → JsonDecodingException, which is caught).
  - The stale fallback has no age limit.
- **Custom assets JSON in prefs.** A decode failure gives an empty list (runCatching), and the next add overwrites the prefs, so every custom asset is silently lost. A downgrade that brings an unknown enum value would cause the same. Rare. Noted, not filed.
- **Security.** No secrets, HTTPS only, and the symbol is URL-encoded. The cache file name is sanitised (`[^A-Za-z0-9._-]` → `_`), so there is no path traversal. Nothing to file.
- **Performance (P7).**
  - 62 × compute+score takes 31 ms on a desktop JVM. Decoding 62 cache files takes 162 ms (80 KiB each).
  - `compute` runs on the Main dispatcher after the IO switch, about 0.5–5 ms per asset on a phone, spread over 62 callbacks.
  - `UiState.visible` re-filters and sorts 62 rows on each recomposition, which is trivial.
  - The C4 sim's worst step was 12 ms for one asset.
  - No performance finding.

## Cross-cutting checks
- **C2 (saved data).**
  - The app saves three things with **no version markers**: prefs `vibestocks` (custom_assets JSON, watchlist set), prefs `ui` (theme, list), and the files `history/*.json`.
  - Model changes in git: PricePoint.price was added in 748ef8f; custom assets went from an explicit 3-broker list with name=symbol (1dedb72) to brokers=[] with a region (748ef8f).
  - Fixtures decoded with the current code:
    - An old cache file decodes OK. "Price" mode then shows adjusted closes until the refetch (≤24 h online). Not filed.
    - Unknown fields are ignored.
    - An old custom asset shows 1 broker instead of 27 (**LOGIC-009**).
  - No orphaned prefs keys found. Removing a custom asset leaves its symbol in the watchlist and compare list, but nothing renders them.
- **C3 (backup).** There is no export feature. Auto Backup has no rules, so prefs get backed up, which is good. The history cache is backed up too, and after a restore it is treated as fresh (**LOGIC-008**). No restore test was possible, so this is rung 5.
- **C4 (long-run sim).** `Probes.kt longRun`, seeded (seed 42). 1,304 trading-day steps from 2022-01-03 to 2026-12-31, crossing year ends and the 2024 leap day. Each step drives parse → metrics → score → crash → plan → table through the real code, with 8 invariants.
  - US, no live row: **all invariants held**.
  - US with a live row (A2): I5 broke at step 1 (2022-01-03): 60 buys over 59 months.
  - Europe/Berlin (A1): I4 broke at step 1 (2022-01-03): last full-year return −2.1 % vs truth −7.6 %. I7 also broke: the newest month-end fell in the previous year.
- **C5 (formatting).** Signs on rounded zero (**LOGIC-005**). The two "per year" values on one screen (**LOGIC-010**). `pct` switches to no decimals at ≥1,000 %, so 999.96 % prints as "1000.0 %" without a separator. Cosmetic, not filed. Money uses `Locale.getDefault()` in the chart but `Locale.US` in Savings and Compare: mixed separators in a non-US locale, which is A11's area. Totals:
  - Savings: paid = n × amount ✓ and value = Σ units × last close ✓.
  - Score: total = Σ parts × factor ✓ (C4 invariant I1).
- **C8 (regression watchlist; no earlier audit).**
  - Year stats for long histories (0a06cb1): still fixed. The test passes locally (rung 3).
  - Ranking scroll to top: the LaunchedEffect is still there (RankingScreen.kt:92). Rung 5.
  - Smart cast in chart range (4a61fd2): the local `val days` is still there, and CI run 15 compiled it.
  - Screenshot "not responding" dialogs (044483c): `hide_error_dialogs` and the CLOSE_SYSTEM_DIALOGS broadcast are still in scripts/screenshots.sh.
  - CI push race (run 12): mitigated by `git pull --rebase` before push. A small window remains, and there is no retry.

## Not verified / limits
- A1 and A2 are not confirmed. One recorded Yahoo response for a XETRA, an LSE and a US symbol, captured from a GitHub runner, would settle LOGIC-001 and LOGIC-002.
- I could not run anything on Android: Repository, prefs, backup and Compose behaviour are traced from source only.

## Owner questions
1. Should a 2-year-old asset be able to score ~80, with 15/15 for "positive 5-year periods" (D-05)?
2. Name crashes by the crisis they overlap most, rather than by trough month (D-11)?
3. Should the chart default to "With dividends" so its "/yr" matches Growth/yr?
