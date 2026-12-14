# 00 — Owner profile (VibeStocks)

Drafted by the orchestrator on 2026-12-14 from project memory (`vibestocks-app.md`, `mockup-rules.md`), the project instructions, the README and the git history. Entries marked `UNCONFIRMED` are guesses that became owner questions.

## 1. Owner and reports
- Owner: patschgo (GitHub `patschgoo`).
- Language for owner-facing text: English (all conversations, README and app UI are English). Source: chat history. The app name for the project is "Aktien" (German), so the owner likely reads German too — `UNCONFIRMED`.
- Technical level: plain language, short replies, sensible defaults over clarifying questions. Source: project memory.
- How decisions are sent: a pasted "Copy my decisions" string from a mockup page (`1: A, 2: keep today, notes: …`). Source: mockup-rules.md.

## 2. Environment and limits
- Audit runs in a cloud sandbox. Source: memory + this session.
- Cannot build the app here: `dl.google.com` (Android SDK, AGP) is blocked by the network policy. Cannot reach Yahoo Finance. No emulator/device.
- `:core` (pure Kotlin) can build here when Maven Central answers (it rate-limited with HTTP 429 during this audit).
- Real builds: GitHub Actions "Android build" on every push to main: `:core:test`, `:app:assembleRelease`, GitHub Release `v0.1.<run_number>`, then an emulator job (Pixel 6, API 34) that captures README screenshots with live data and commits them.
- Realistic rungs: core logic = 3 (tests here or in CI); UI = 2-ish via CI emulator screenshots in `docs/screenshots/` (seen in the app, but only the captured states) else 5 (source); data/network = 5.
- Secrets: none in repo; the release APK is signed with the debug key (deliberate, see D-04).

## 3. Target devices
- Android phones, minSdk 26, targetSdk 35. Portrait. No tablet layout.
- Owner's device: `UNCONFIRMED`. CI screenshots use Pixel 6 (1080×2400, ~411×915 dp). Mockup frames use phone portrait 390×844.

## 4. Languages and locale
- English only. Strings are hard-coded in Compose (no strings.xml translation). Source: code.
- Number formatting: see `ui/Format.kt`. Prices in each listing's own currency (no FX conversion — documented in README).
- Glossary (owner-facing words used in UI/README): Score, Growth per year, Steadiness, Positive years / months / 5-year periods, Max drop, Recovery, Watchlist, Collections, Compare, Savings plan, Crash test. Do not "fix" these.

## 5. Layout and text preferences
- No explicit rules logged. `n/a` beyond the mockup rules.

## 6. Mockup preferences
The owner's rules in `/channel_private/mockup-rules.md` (copied into `07` of the audit pack verbatim) apply in full: one published HTML artifact page per change request, Today/A/B/C frames side by side with red circles, compare view, "Choose your option" row with nothing pre-picked, notes box, sticky bottom bar with "Copy my decisions", render-checked in a headless browser before sending. Reference page: https://claude.ai/artifact/GokURShfv5wjUSYfrX255n. Mockups use the app's real look (`ui/Theme.kt`: emerald #0A7F5F light, mint #3DDC97 on pure black dark, Space Grotesk titles).

## 7. Process rules
- Mockup before any UI or feature change; no code change until the owner has picked. Source: project instructions + memory.
- Push straight to `main`, no pull requests. Source: project instructions.
- Every push to main publishes a GitHub Release with the APK (CI does it). Keep README and screenshots current. Source: project instructions.
- Delete mockup pages that are no longer needed after the work is merged (owner says "delete").
- Owner go-ahead needed for: any code change coming out of this audit.

## 8. Decision log

| ID | Date | Decision | Source | Scope | Audit rule |
|---|---|---|---|---|---|
| D-01 | Dec 2026 | Data from Yahoo Finance's free, unofficial v8 chart endpoint; no API key, no backend. | memory, README | whole app | Not a defect; reliability cost may be RISK with decision_ref. |
| D-02 | Dec 2026 | Broker availability is a hand-curated segment flag in `assets.json` (27 brokers), labelled "estimated". | memory, README | detail, filters | Not a defect. |
| D-03 | Dec 2026 | Push straight to main, no PRs; CI publishes a Release per push. | project instructions | process | Not a defect. |
| D-04 | Dec 2026 | Release APK signed with the debug key so it installs without setup; no minify. | app/build.gradle.kts comment | build | Not a defect; may be RISK with decision_ref. |
| D-05 | Dec 2026 | Product direction: long-term screener, not a trading app. Score = growth 30, steadiness 20, positive years 15, positive 5y 15, positive months 10, max drop 10; histories <10y scaled down; <2y not scored. | memory, README | scoring | Not a defect; formula weights are the owner's. |
| D-06 | Dec 2026 | Prices in each listing's own currency, no FX conversion (EUR view is on the roadmap). | README | whole app | Not a defect. |
| D-07 | Dec 2026 | Monthly closes for drops/recovery (intra-month dips smoothed). | README | metrics | Not a defect. |
| D-08 | 14 Dec 2026 | New look: brand colors, Space Grotesk, no dynamic color; detail look "A" kept. | memory, picks page | whole UI | Not a defect. |
| D-09 | 14 Dec 2026 | Dark mode switch (sun/moon), remembered in prefs; pure black dark mode. | memory, v0.1.12/14 | theme | Not a defect. |
| D-10 | 14 Dec 2026 (v0.1.14) | Bottom tabs Home/Ranking/Compare/Plan; Compare + Savings plan screens; collections (presets); settings dialog with list style Cards/Classic; wave icon (E). | memory, picks | navigation, UI | Not a defect. |
| D-11 | 14 Dec 2026 (v0.1.15) | Crash test: card B on detail, full screen A+C; falls ≥15 % from a high, named by trough date; MSCI World = EUNL.DE worst fall in same months. | memory, picks | crash test | Not a defect. Known weak spot logged by the builder: naming by trough date mislabels very long falls (MSFT 1999–2014 → "Financial crisis"). Implementation bugs are still defects. |
| D-12 | Dec 2026 | Universe ~60 curated assets + "add anything" via Yahoo search; bigger universe on the roadmap. | README | ranking | Not a defect. |
| D-13 | Dec 2026 | "Display only, not financial advice." | README | whole app | Not a defect. |

Roadmap ideas proposed but not yet confirmed (do not count as declined): MSCI World benchmark line, EUR view, bigger universe via nightly file, dividends/ETF facts, sectors, portfolio tracker.

## 9. Domain rules
- CAGR with dividends reinvested (adjusted closes). Positive year = full calendar year ended positive. Positive 5-year = rolling 5-year windows. Max drop = deepest fall from a running high on monthly closes. Recovery = time back to the old high.
- Savings plan: a fixed monthly amount invested on real history over 5–20 years.
- Not formally confirmed beyond the README — `UNCONFIRMED` in detail (e.g. buy day of month, fees: none).

## 10. Known history
- No earlier audit. Baseline 8d483cb.
- Regression watchlist: year stats for long histories (fixed 0a06cb1); ranking scroll position (0a06cb1); smart cast in chart range (4a61fd2); screenshot captures picking up system "not responding" dialogs (044483c); CI screenshot commit can fail on a push race (run 12).
- Persistence changes: prefs "ui" (theme, list style) added v0.1.12/14; history cache files in filesDir/history; watchlist/added assets in prefs "vibestocks".

## 11. Open owner questions
- Owner's own phone model and text size (`UNCONFIRMED`).
- Is English the only language wanted, or German too?
