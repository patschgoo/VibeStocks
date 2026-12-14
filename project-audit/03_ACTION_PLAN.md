# 03 — Action plan

Every code change needs the owner's go-ahead (owner profile §7). A UI change is built only after the owner has picked an option on the decision page ("awaiting pick, item N", see `06_MOCKUP_INDEX.md`). Effort: S = hours, M = days, L = weeks.

## P0 — do first

| # | Action | Findings | Depends on | Effort | Notes | Done when |
|---|---|---|---|---|---|---|
| 0.1 | **Stable signing key.** Generate one keystore once and store it base64-encoded as a repo secret. The workflow decodes it before `assembleRelease` (to `~/.android/debug.keystore`, or a release signingConfig that reads env vars). D-04 intent is kept: still no setup on the phone. The release notes of that one release say "uninstall the old version first, one last time; re-add your watchlist". | RED-001, SYN-001 | Owner OK on storing a secret (Q1) | S | The old keys are gone, so one final uninstall is unavoidable. The fewer releases before this, the fewer people it hits. | Two consecutive releases have the same certificate SHA-256 (`tools/a10/apk_cert.py`), and installing N+1 over N keeps the stars. |

## P1 — high-impact

| # | Action | Findings | Depends on | Effort | Notes | Done when |
|---|---|---|---|---|---|---|
| 1.1 | **Upgrade check in CI.** In the emulator job: install the latest published release, then `adb install -r` the new APK, then launch it. Fail on INSTALL_FAILED_UPDATE_INCOMPATIBLE. Skip once for the key-switch release. | SYN-002 (+RED-004 in 2.6) | 0.1 | S | Guards P0 forever. | A branch run signed with a throw-away key fails the job. |
| 1.2 | **Record real Yahoo responses** (1mo max + 1d 5y for MSFT, EUNL.DE, SAP.DE, ULVR.L) from a workflow_dispatch job into `core/src/test/resources`. Add a ScoringTest. | LOGIC-011 | — | S | Settles A1 (time zone), A2 (live row) and GBp in one go. | Fixtures committed; timestamps mod 86400 inspected and written in the test. |
| 1.3 | **Exchange-local dates in the parser.** Read `meta.exchangeTimezoneName` and bucket by `ZoneId` date. Do not use a blanket "+12 h" (it would break daily US bars). | LOGIC-001 | 1.2 confirms A1 | S | If 1.2 refutes A1, close LOGIC-001 as REJECTED. | EUNL.DE fixture: Jan bar files under January; the year bars match published calendar years; London has 12 month-ends a year. |
| 1.4 | **Major currency units.** GBp/GBX → GBP (÷100), ZAc, ILA likewise; drop a single bar ≥50× off that reverts. | RED-002 | 1.2 | S | Same parser change as 1.3. | ULVR.L fixture shows GBP; the Savings plan buys pounds. |
| 1.5 | **Keep the place on Back and on tab switch.** Use `rememberSaveableStateHolder` per tab and draw Detail over the tabs. Scroll to top only when a filter key actually changes. | ARC-001 | — | S | No visual change. | Scroll to row 30, open, back: still row 30. Plan picks survive a tab switch. |
| 1.6 | **Added asset is never lost** (UI: awaiting pick, **item 2**). Logic part needs no pick: exempt added assets from the History filter. | UX-002, UX-013, UX-011 | — | S | Pairs with 2.4. | Add a 3-year ETF: it is visible and opens. |
| 1.7 | **One growth number on Detail** (awaiting pick, **item 1**). | UX-004 | — | S | Recommended B = default "With dividends". | Readout "/yr" equals Growth / yr for MSFT. |
| 1.8 | **Loading and error status** (awaiting pick, **item 3**). Behind it: one load job (ignore or restart refresh while running), typed errors, counts, data age, atomic cache write (temp + rename). | UX-003, ARC-004 | — | M | The ARC-004 guard and atomic write need no pick; do them now. | Airplane mode at first launch shows the status card; triple-tapping Refresh makes one batch of requests. |

## P2 — worthwhile

| # | Action | Findings | Depends on | Effort |
|---|---|---|---|---|
| 2.1 | Normalise to one point per month once; Savings plan, Crash test, Compare and sparklines all use it. | LOGIC-002 | 1.3 | S |
| 2.2 | Filter bar that shows what is on (awaiting pick, **item 4**). | UX-006 (+UX-007) | — | S–M |
| 2.3 | Fair Compare table (awaiting pick, **item 5**). | UX-005 | 2.1 | M |
| 2.4 | One add/remove use case: dedupe against curated symbols, clean compare and watchlist on remove, region/segment from the exchange suffix. | ARC-002, ARC-006, RED-003 | — | S |
| 2.5 | Names you can tell apart (awaiting pick, **item 6**). | UX-008 | — | S |
| 2.6 | Release only after the launch and upgrade check; concurrency group; screenshot job asserts UI text before capturing; retried push. | RED-004, ARC-011 | 1.1 | S |
| 2.7 | Fetch daily prices lazily on Detail (halves first-launch requests). | RED-005 | 1.8 | M |
| 2.8 | Detail rank over all scored assets, same "Rank N" label. | ARC-005 | Q4 | S |
| 2.9 | Text fixes with no layout change: English month names and number format everywhere; "0" instead of "+0"/"-0 %"; chart hover sign. Owner yes/no in the brief. | UX-014, LOGIC-005, LOGIC-006 | — | S |
| 2.10 | EUR view (roadmap): convert with ECB reference rates, used first by Savings plan and Compare. | UX-020 | 2.3 | L |

## P3 — optional
ARC-003, ARC-006 (done within 2.4), ARC-007 (window background follows the in-app choice), ARC-009 (which filters to remember: Q5), ARC-010, ARC-012/ARC-013 (one Format/Glossary/Brand module, rules moved into core with tests), ARC-014, ARC-015 (Dependabot; R8 is Q7), LOGIC-003 (Q2), LOGIC-004 (Q3), LOGIC-008 (cache to cacheDir; do it once 0.1 ships), UX-007 (part of item 4), UX-009/UX-010 (later decision page), UX-015 (Q6), UX-016, UX-017, UX-018 (Q8), RED-006.

## Most valuable changes (ranked by value, not severity)
1. **Stable signing key (0.1).** Without it, every update costs every user their data. It takes hours.
2. **Upgrade check in CI (1.1).** Makes sure 1 never comes back. Tiny.
3. **Real recorded responses + parser normalisation (1.2–1.4, 2.1).** Decides whether ~40 % of the universe and the benchmark show the wrong months. Turns the test suite from synthetic to real.
4. **Back keeps your place (1.5).** It sits on the main browse loop, which runs dozens of times a session.
5. **Loading and error status (1.8).** The first launch, offline or rate-limited, is the moment a new user decides whether the app works.
6. **Added assets never vanish (1.6, 2.4).** "Add anything" (D-12) is a promise the app currently breaks quietly.
7. **One growth number (1.7).** Removes the most visible trust crack on the most visited screen.
8. **Fair Compare (2.3).** Today the bold "best" marks can point the wrong way.
9. **Lazy daily data (2.7).** Halves the load on an unofficial endpoint (D-01).
10. **EUR view (2.10).** The largest product gain for a European saver, already on the roadmap.

## Biggest missed opportunities (not raised by the team)
- **The release pipeline is the product's only delivery channel**, yet nothing in it tests what users actually do (update). SYN-002.
- **Recording Yahoo responses in CI** turns three "from knowledge" assumptions into facts at almost no cost. The team suggested it; synthesis makes it the first P1, because it gates three findings.
- **A "data as of" line is cheap trust.** Every screen already has the data age (cache mtime). Showing it removes the silent-stale problem even before the full status card.

## If I owned this project
- **Preserve:** the `core` / `app` split and the tested pure-Kotlin maths, the small dependency footprint, the single ViewModel (right for ~60 assets), the curated universe, the crash test (the strongest feature), the emulator screenshots, and the look (D-08).
- **Change:** treat release and data intake as the two "edges" that deserve engineering. That means a stable key with an upgrade check, plus a parser that normalises once against recorded real data. Give loading an owner object. Keep tabs alive.
- **Remove:** the daily-price bulk download; duplicate collection chips on Ranking, if the owner agrees (item 4 B); per-screen formatting.
- **Rebuild:** nothing. A rewrite is not justified: ~3,500 lines, clean boundaries, and the defects are local.
- **Direction:** "the trustworthy long-term screener for European savers". Next comes the EUR view, then the MSCI World benchmark line (roadmap), then ETF facts (TER). Hold back on a bigger universe until loading is lazy and the error model exists, because 10× the assets means 10× the rate-limit exposure (D-01).
