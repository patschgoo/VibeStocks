# A10 Red Team — VibeStocks (baseline 8d483cb)

Agent A10, prefix RED. New findings are in `A10_RED_TEAM.json` (RED-001..006). This file holds my challenges to the other agents' findings. I read every report and JSON, the evidence folders, all of `core/`, and the `app/` files involved (ViewModel, Repository, YahooClient, MainActivity, Detail, Compare, Savings, Crash, PriceChart, Home). I also read the workflow, `screenshots.sh`, `assets.json`, and the CI screenshots compare/home/detail-years.

## What I ran (rungs)
- **Release APK signatures (rung 2, real CI artifacts).** I downloaded the v0.1.13, v0.1.14 and v0.1.15 assets read-only through the GitHub REST API and parsed their v2 signing blocks with `tools/a10/apk_cert.py`. Each one has a different certificate (`evidence/A10/apk_signing_certs.txt`). I deleted the APKs afterwards and kept the DER certificates.
- **GitHub REST, Actions runs list (rung 5 + CI history).** Runs 11 and 12 overlapped.
- **CI screenshots (rung 2).** I used them as a numerical cross-check of LOGIC-001 (`evidence/A10/eunl_years_up.txt`).
- Everything else was traced from source (rung 5). I did not run gradle; A03's 22/22 local test pass stands.

## Challenges to existing findings

### LOGIC-001 (non-US monthly bars filed a month early): CONFIRM, and raise confidence
- **Code.** `parseChart` floors the UTC timestamp (`YahooParser.kt:53`). All monthly bucketing uses `LocalDate.ofEpochDay`: `toMonthEnds` (:71), `monthlyTable` (:83-87), `yearReturns` (:96), and labels in Chart, Crash and Savings. If a 1mo bar is stamped at local midnight on the 1st, a CET/CEST or JST bar lands on the last day of the previous month in UTC.
- **Effect if that holds.** For CET/JST every bar moves by exactly one month, with no collisions. Month cells and year labels are one month early. A "calendar year" becomes end-Jan to end-Jan. Max-drop values, CAGR, positive-month share and 5-year windows are index-based, so they barely move, and the score impact is small. The labels and year bars are what change. For London, the BST months (Apr–Oct) collide with the GMT months. `maxBy` drops the real March, Oct/Nov cells go empty, and there are 11 points a year. A03's P1 is right on this.
- **My view of Yahoo's stamping (from knowledge, NOT observed).**
  - Daily bars carry the session-open time (e.g. ~07:00/08:00 UTC for XETRA), so they bucket correctly.
  - For 1wk/1mo bars I believe Yahoo stamps 00:00 exchange-local time on the period start. For Europe that is 22:00/23:00 UTC the previous day. yfinance converts the index to the exchange time zone before it takes dates, which only matters if that is the case.
  - I put this at roughly 70 % likely.
- **Repo evidence.**
  - The parser fixture (`YahooParserTest.kt:12`) uses UTC-midnight stamps. It is synthetic: round prices, and adjclose ≠ close for an accumulating ETF. It neither supports nor refutes the claim.
  - No comment in the code addresses time zones.
  - **The CI screenshot supports A1.** `compare.png` shows EUNL.DE "Years up 88 %". With history from 2009 there are 16 full years (2010–2025), so 88 % = 14/16. MSCI World in EUR was negative in 2011, 2018 and 2022 (about −2.4 / −4.1 / −12.8 %; this is from my knowledge). Correct calendar years therefore give 13/16 = 81 %.
  - Re-cutting the years Feb–Jan, as A1 implies, flips 2011 and 2018 to slightly positive and 2015 to slightly negative. That gives 2 negative years, which is 88 %, exactly what the app shows.
  - Control: MSFT's year bars in `detail-years.png` match its published calendar returns (2013 +44 … 2024 +13), so the US alignment is right.
  - Details are in `evidence/A10/eunl_years_up.txt`. This is circumstantial and rests on index returns I recalled; it is not proof.
- **Verdict.** Keep it as SUSPECTED_DEFECT with confidence raised from MEDIUM to HIGH. Synthesis may keep MEDIUM if it discounts the recalled index data. Severity MEDIUM is right: about 40 % of the universe and the benchmark are affected, plus Home's "This year" for EU assets.
- **Qualification of A03's Compare remark.** The start is misaligned only when a US asset is the youngest. When the EU asset is youngest, `epochDay >= start` happens to pick the matching US month.

### LOGIC-002 (raw monthly vs month-ends): QUALIFY
- The code inconsistency is real (`SavingsPlan.kt:25`, `CrashTest.kt:64`, `CompareScreen.kt:131`, Sparkline).
- The "live row" assumption (A2) is plausible from knowledge, NOT observed. yfinance has an explicit repair for Yahoo appending the latest price as a separate row on 1wk/1mo requests. The builder's own KDoc (`MetricsCalculator.kt:66`) says extra rows were seen.
- Effect: one extra buy in the current month, and a double point at the end. Severity is LOW–MEDIUM.
- **Interaction nobody wrote down.** Under A1 + A2 for an EU asset, the current-month bar (stamped the last day of the previous month) and the live row (stamped today) fall into **different** months, so `toMonthEnds` cannot collapse them. The month table then shows last month's cell containing the month-to-date move, and the current month at ≈0 %. LOGIC-005 then prints that as "+0"/"-0".
- The fix order matters: time zone first (LOGIC-001), then normalise once. A03's "prefer the bar dated on the 1st" would not work under A1, because no EU bar is dated on the 1st.

### Duplicates: which ID survives
| Pair | Verdict | Survivor | Why |
|---|---|---|---|
| ARC-001 / UX-001 | MERGE UX-001 → ARC-001 | ARC-001 | Same mechanism (Detail replaces the Scaffold, plus the scroll-to-top effect). ARC-001 also covers the Plan-tab reset and the detail state. |
| ARC-005 / UX-012 | MERGE UX-012 → ARC-005 | ARC-005 | Same code line (`MainActivity.kt:94`). ARC-005 has the cross-tab examples. MEDIUM is a little high; I would say LOW–MEDIUM. |
| ARC-008 / UX-003 | MERGE ARC-008 → UX-003, same cluster | UX-003 | Same root (no error model). UX-003 holds the user-visible evidence (Home silent, Compare stuck on "Loading prices…" when a chosen asset errored). Carry ARC-008's sealed-error and crumb-risk text into the merged item. |
| LOGIC-010 / UX-004 | MERGE LOGIC-010 → UX-004 | UX-004 | UX-004 also covers the second total-return mismatch. UX-004's `decision_ref D-05` is a stretch; null fits better. |
| LOGIC-007 / ARC-004 | MERGE LOGIC-007 → ARC-004 | ARC-004 | Same refresh stacking. ARC-004 adds the progress-bar detail. LOGIC-007's "stale flag" belongs with UX-003. |

### Decision-log check (C7)
- No JSON finding types a logged decision as DEFECT. The DEFECTs that carry a `decision_ref` (ARC-002 D-12, ARC-007 D-09, UX-002 D-12) are implementation bugs inside the decision. That is fine.
- **Owner-facing wording violates 00.** In `A04_PRODUCT_UX.md` §decision-page drafts (lines 77–83), DESIGN_ISSUE items UX-004, UX-005, UX-006 and UX-008 are labelled "Really broken". Section 00 reserves that phrase for DEFECT/SUSPECTED_DEFECT. UX-005 is partly D-06 (mixed currencies), so calling it "really broken" edges toward reporting a decision as a defect. The synthesis should relabel these "design issue".
- A01 wrote "Release signing with the debug key is D-04, not a defect" (A01 md:23). The decision is fine, but the implementation produces a new key on every build, which is RED-001. That is a real defect hidden behind a decision label.
- D-11 looks outdated, not wrong: LOGIC-004 and UX-019 both show the known weak spot is very visible in the README. That one is for the owner.

## Independent search: what I checked and found nothing worth filing
- **"Per year" in the chart.** Monthly bars are dated on the 1st but hold the month-end close, so date spans and value spans line up within days. The `/yr` maths is correct. LOGIC-006 is the only bug there.
- **Savings plan.** It buys at each month's closing adjusted close. The current partial month is bought at today's price. Units × last adjusted close equals the real total-return value. Correct.
- **Crash benchmark alignment.** The `fromDay−31` slack lines EUNL up with the same months under either stamping. The benchmark is in EUR next to USD falls (D-06/D-11, not filed).
- **Score scaling.** Matches D-05. The only issue is the presentation, filed as RED-006.
- **Concurrency in RankingViewModel.** Beyond ARC-004, and ARC-003's cancellation, there is no lost-update path: `_state.update` is atomic, and a row removed mid-fetch is a no-op. Remove during an in-flight add can orphan one cache file; trivial.
- **Process death and rotation.** `selected`, `tab` and Plan fields are saveable. Filters and the compare list are lost (ARC-009). Orientation is not locked, but rotation keeps state.
- **CI.**
  - `[skip ci]` bot commits do not trigger releases (confirmed in the runs list).
  - Tags use run_number. That only collides if the workflow is renamed or recreated: softprops would then update the old release in place. Noted inside RED-004.
  - `versionCode = run_number`, so a reset would also block upgrades.
- **assets.json spot check (all 62, from knowledge).** Every ISIN and Yahoo symbol matches the named instrument (e.g. NOVO-B.CO DK0062498333, ULVR.L GB00B10RZP78, VWCE.DE IE00BK5BQT80, EQQQ.DE IE0032077012, ACN IE00B4BNMY34 with region US, which is correct for an NYSE listing). Types and segments are right for curated entries. The only data concern is the GBp unit of the two .L listings (RED-002).

## New findings (JSON)
- **RED-001** HIGH DEFECT (D-04): every release is signed with a fresh debug key, so updates cannot install over the old version, and uninstalling wipes the watchlist and added assets. Verified on three real releases.
- **RED-002** MEDIUM SUSPECTED_DEFECT (D-06): GBp pence units (Savings plan of "150 GBp" = £1.50), and no guard against 100× bars.
- **RED-003** LOW DEFECT (D-02): added US ETFs are shown at EU brokers, and non-EU suffixes are treated as EU.
- **RED-004** LOW RISK (D-03): the release is marked latest before any launch check, and there is no concurrency group.
- **RED-005** MEDIUM OPPORTUNITY (D-01): the daily 5-year request is only needed by the detail page; fetching it lazily halves the requests.
- **RED-006** LOW DESIGN_ISSUE (D-05): the breakdown bars do not add up to the score below 10 years (needs mockup).

## Limits
- I could not reach Yahoo. A1, A2 and the GBp currency are from knowledge, as stated.
- I did not install anything on a device; RED-001's consequence (update refused) is standard Android behaviour, not reproduced here.

## Owner questions
1. When you install a new release, do you have to uninstall first ("App not installed")? Your answer confirms how much RED-001 hurts.
2. RED-001 fix: keep a debug-style key, but stored as a GitHub secret so it stays the same?
3. D-11: keep trough-date naming now that it mislabels the README's main example?
