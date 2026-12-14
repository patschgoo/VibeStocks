# 00 — Project map (VibeStocks)

Orchestrator: Claude (Opus 5.5), 2026-12-14. Audit pack V6, Small preset.

## 1. Purpose
Android app that ranks ~60 curated stocks/ETFs (plus user-added ones) by steady long-term growth, with a 0–100 score, detail pages (chart, crash test, yearly/monthly tables, broker availability), Compare (2–4 assets), Savings plan simulation, watchlist and collections. Display only, not advice.

## 2. Stack
Kotlin 2.1.0, Jetpack Compose (BOM 2024.12.01, Material 3), AGP 8.7.3, compileSdk/targetSdk 35, minSdk 26, OkHttp 4.12, kotlinx.serialization 1.7.3, coroutines 1.9. Gradle wrapper. No DI, no navigation library, no database.

## 3. Structure
- `core/` — pure Kotlin JVM library, unit tested: `Models.kt`, `MetricsCalculator.kt`, `Scoring.kt`, `CrashTest.kt`, `SavingsPlan.kt`, `YahooParser.kt`, `UniverseParser.kt`; tests in `core/src/test` (4 files).
- `app/` — Android app: `MainActivity.kt` (tabs, theme, back handling, launch extras for CI), `data/Repository.kt` (assets.json, prefs, file cache), `data/YahooClient.kt` (OkHttp), `ui/*` (RankingViewModel, RankingScreen, DetailScreen, HomeScreen, CompareScreen, SavingsScreen, CrashScreen, PriceChart, MonthlyTable, Components, Theme, Format).
- `app/src/main/assets/assets.json` — curated universe + 27 brokers with segments.
- `scripts/screenshots.sh` — emulator capture script (fixed pixel taps, Pixel 6).
- `.github/workflows/android.yml` — test, build, release, screenshots.
- ~3,500 lines of Kotlin total.

## 4. Entry points
`MainActivity` (launcher). Launch extras used by CI: `theme`, `crash`, `symbol`, and others in MainActivity.

## 5. Architecture overview
Single activity, single `RankingViewModel` (AndroidViewModel) holding a `StateFlow<UiState>`; it loads the universe, fetches every asset's history in parallel via `Repository`, computes metrics/score in `core`, and the screens derive filtered/sorted rows. Navigation is state (enum `Tab` + selected symbol + crash flag) in MainActivity with BackHandler.

## 6. Modules and responsibilities
See 3. `core` = all math (metrics, score, crash episodes, savings plan, Yahoo JSON parsing). `app` = I/O, state, UI.

## 7. Dependencies
See 2. No analytics, no crash reporting.

## 8. Data flows
assets.json + prefs custom assets → Universe → per asset `Repository.history()` (file cache `filesDir/history/<SYMBOL>.json`, 24 h TTL, stale fallback on error) → `YahooClient` (v8 chart monthly full history + daily 5y; search endpoint) → `YahooParser` → `PriceHistory` → `MetricsCalculator` → `Scoring` → UiState rows → screens.

## 9. User workflows
Browse ranking (sort/filter/search/collections) → open detail → chart/crash test/tables → star to watchlist; Home (watchlist + collections); Compare 2–4; Savings plan; add any asset via Yahoo search; remove added asset; dark/light switch; settings dialog (list style).

## 10. External integrations
Yahoo Finance (unofficial, query endpoints). GitHub Actions + Releases.

## 11. Testing
`core` unit tests (Metrics, CrashTest, SavingsPlan, YahooParser). No app/UI tests. CI runs `:core:test`. Emulator screenshot job exercises launch paths only.

## 12. Build/run/test safely
`./gradlew :core:test` in the worktree `../audit-run` (no Android SDK needed). The app cannot be built here (dl.google.com blocked). Never run against anything with side effects; the app has no backend.

## 13. Baseline
- Commit `8d483cbdfd0f9a9800e334fe2baeefbaf741cabc` (main, "README: show the crash test card [skip ci]").
- `git status --porcelain` in the clone: clean. Audit worktree `/home/claude/audit-run` at the same commit; only `project-audit/` is added.
- Latest CI: run 15 (e66abc1) success incl. `:core:test`, release v0.1.15. Run 12 failed only at "Commit screenshots" (push race).

## 14. Unclear areas
- Yahoo endpoints' current behavior (cannot reach from sandbox).
- How the app behaves with ~60 parallel requests on first launch (rate limit).

## 15. Environment limits and expected rung (C9)
| Area | Limit | Expected rung |
|---|---|---|
| core logic | builds here if Maven Central answers (got HTTP 429 once); CI runs the tests | 3 |
| UI screens | no SDK/emulator here; CI emulator screenshots for 13 captured states in `docs/screenshots/` | 2 for captured states (viewed as images), 5 for the rest; 4 for mockups |
| Network/data | Yahoo unreachable | 5 (+ parser tests at 3) |
| Persistence | no device | 5, plus logic re-run of parsers at 3 |
| Build/CI | GitHub API readable | 5 + CI run history |

## 16. Languages and devices
English only, hard-coded strings. Android phones portrait; owner device unknown (CI uses Pixel 6).

## 17. Persisted data
- SharedPreferences `vibestocks`: `custom_assets` (JSON list of Asset via UniverseParser), `watchlist` (string set). No version marker.
- SharedPreferences `ui`: `theme` ("dark"/"light"/absent), `list` (list style). No version marker.
- Files `filesDir/history/<sanitized symbol>.json`: encoded PriceHistory, mtime = freshness. No version marker.
- `android:allowBackup="true"` with no backup rules → Android auto-backup includes prefs and the history cache.
- No export/import feature.
