# 02 — Full audit (VibeStocks, baseline 8d483cb, v0.1.15)

Synthesis (SYN), fresh context, 2026-12-14. Source of truth for every field: `FINDINGS.json` (54 entries: 47 open, 6 merged, 1 rejected). Each finding there has evidence, recommendation, verification, `final_status` and `status_reason`.

Owner-facing labels: **really broken** = DEFECT / SUSPECTED_DEFECT; **preventive** = RISK; DESIGN_ISSUE, OPPORTUNITY and SUBJECTIVE are neither. The A04 draft called UX-004, UX-005, UX-006 and UX-008 "really broken". They are DESIGN_ISSUEs and are relabelled here and in every synthesis file.

## By category

| Category | Findings (open) |
|---|---|
| Release and CI | RED-001, SYN-002, SYN-001, RED-004, ARC-011, ARC-010, ARC-015 |
| Data correctness (Yahoo → metrics) | LOGIC-001, RED-002, LOGIC-002, LOGIC-011, LOGIC-003, LOGIC-004, RED-006 |
| Loading, errors, network | UX-003, ARC-004, RED-005, ARC-003, ARC-014 |
| Navigation and state | ARC-001, ARC-005, ARC-009, UX-006, UX-007 |
| Added assets | UX-002, UX-013, ARC-002, ARC-006, UX-011, RED-003 |
| Presentation, wording, locale | UX-004, UX-005, UX-008, UX-014, LOGIC-005, LOGIC-006, UX-015, UX-016, UX-017, UX-018, ARC-007, ARC-012, ARC-013, UX-009 |
| Persistence and backup | LOGIC-008 |
| Product opportunities | UX-020, UX-010, RED-005 |

## By priority

### P0

| ID | Type | Sev | Conf | Status | Decision | Title | Cluster |
|---|---|---|---|---|---|---|---|
| RED-001 | DEFECT | HIGH | HIGH | CONFIRMED | D-04 | Every release APK is signed with a different, freshly generated debug key, so no update installs over the previous version | RC-01 |

### P1

| ID | Type | Sev | Conf | Status | Decision | Title | Cluster |
|---|---|---|---|---|---|---|---|
| ARC-001 | DEFECT | MEDIUM | HIGH | CONFIRMED | – | Back from a detail page always lands at the top of the ranking; Plan tab choices reset on every tab switch | RC-04 |
| LOGIC-001 | SUSPECTED_DEFECT | MEDIUM | MEDIUM | PARTIALLY_CONFIRMED | – | Monthly bars of non-US listings are probably filed under the previous month (UTC day, exchange time zone ignored) | RC-02 |
| LOGIC-011 | OPPORTUNITY | MEDIUM | HIGH | CONFIRMED | – | Core tests miss the risky parts: no Scoring test, synthetic parser fixture, no test for raw-vs-month-end consumers | RC-02 |
| RED-002 | SUSPECTED_DEFECT | MEDIUM | MEDIUM | PARTIALLY_CONFIRMED | D-06 | London listings are priced in pence (GBp): the Savings plan then invests 25-500 pence a month and every amount reads like pounds; no guard against Yahoo's 100x unit glitches | RC-02 |
| SYN-002 | RISK | MEDIUM | HIGH | CONFIRMED | D-03 | CI never installs a new build over the previous one, so update breakage cannot be caught | RC-01 |
| UX-002 | DEFECT | MEDIUM | HIGH | CONFIRMED | D-12 | A stock or ETF added with 2–5 years of history vanishes from the ranking | RC-04,RC-05 |
| UX-003 | DESIGN_ISSUE | MEDIUM | MEDIUM | CONFIRMED | D-01 | No real error, offline or first-launch state: raw exception text per row, Home stays silent | RC-03 |
| UX-004 | DESIGN_ISSUE | MEDIUM | HIGH | CONFIRMED | – | Detail page shows two different growth rates and two total returns for the same asset | RC-06 |

### P2

| ID | Type | Sev | Conf | Status | Decision | Title | Cluster |
|---|---|---|---|---|---|---|---|
| ARC-002 | DEFECT | LOW | HIGH | CONFIRMED | D-12 | Adding a symbol that is already in the curated list replaces the curated entry for the session; its Delete button then removes the curated asset | RC-05 |
| ARC-004 | RISK | MEDIUM | MEDIUM | CONFIRMED | D-01 | Refresh can be tapped repeatedly and each tap queues a full re-download of every asset; duplicate fetches write the same cache file concurrently | RC-03 |
| ARC-005 | DESIGN_ISSUE | LOW | HIGH | CONFIRMED | – | The detail page's 'Rank N' depends on whatever filters are set on the Ranking tab, even when the page is opened from Home or Compare | RC-04 |
| ARC-011 | RISK | LOW | HIGH | CONFIRMED | D-03 | README screenshot job relies on fixed sleeps, fixed pixel taps and live Yahoo data, and commits whatever it captured | RC-01 |
| LOGIC-002 | SUSPECTED_DEFECT | MEDIUM | MEDIUM | PARTIALLY_CONFIRMED | – | Savings plan, crash test, Compare and sparklines use the raw monthly series; metrics use one-point-per-month — the two can disagree | RC-02 |
| LOGIC-005 | DEFECT | LOW | HIGH | CONFIRMED | – | Small negative values show as '+0' in red month cells and as '-0 %' elsewhere | RC-06 |
| LOGIC-006 | DEFECT | LOW | HIGH | CONFIRMED | – | Chart header computes the change backwards when dragging left of a pinned point | – |
| RED-004 | RISK | LOW | HIGH | CONFIRMED | D-03 | CI marks a build 'latest' before anything has launched it, and overlapping runs are not serialised | RC-01 |
| RED-005 | OPPORTUNITY | MEDIUM | HIGH | CONFIRMED | D-01 | Half of all network requests download 5 years of daily prices that the ranking never uses | RC-03 |
| SYN-001 | RISK | MEDIUM | MEDIUM | CONFIRMED | D-04 | No way to carry the watchlist and added assets across a reinstall, and the RED-001 fix itself needs one last uninstall | RC-01 |
| UX-005 | DESIGN_ISSUE | MEDIUM | HIGH | CONFIRMED | D-06 | Compare table mixes time windows (and currencies) in one side-by-side table | – |
| UX-006 | DESIGN_ISSUE | MEDIUM | HIGH | CONFIRMED | D-10 | Active filters are hard to see, can be off-screen, and nothing says "no matches" | RC-04 |
| UX-008 | DESIGN_ISSUE | MEDIUM | HIGH | CONFIRMED | – | Truncated names hide what tells assets apart (iShares Core…, Acc/Dist, US-listed) | – |
| UX-013 | DESIGN_ISSUE | LOW | HIGH | CONFIRMED | D-05 | Assets with under 2 years of data open to a red one-liner and no chart | RC-05 |
| UX-014 | DEFECT | LOW | HIGH | CONFIRMED | – | On a non-English phone the app mixes languages and number formats | RC-06 |
| UX-020 | OPPORTUNITY | MEDIUM | HIGH | CONFIRMED | D-06 | Biggest product gap for a European long-term screener: amounts in mixed currencies (EUR view) | – |

### P3

| ID | Type | Sev | Conf | Status | Decision | Title | Cluster |
|---|---|---|---|---|---|---|---|
| ARC-003 | SUSPECTED_DEFECT | LOW | MEDIUM | PARTIALLY_CONFIRMED | – | Search in the Add dialog can show a stale 'Search failed: ... was cancelled' message | RC-03 |
| ARC-006 | DEFECT | LOW | HIGH | CONFIRMED | – | Removing an added asset leaves it in the compare list (and watchlist); with four compared, the + button then adds nothing | RC-05 |
| ARC-007 | DEFECT | LOW | MEDIUM | PARTIALLY_CONFIRMED | D-09 | Window background ignores the dark mode choice: light grey flash at start in dark mode | – |
| ARC-009 | DESIGN_ISSUE | LOW | HIGH | CONFIRMED | – | User choices are stored in two places by two owners, and several are not remembered at all (broker, sort, history filter, compare list) | RC-04 |
| ARC-010 | DESIGN_ISSUE | LOW | HIGH | CONFIRMED | – | Gradle 'skip :app without SDK' check is duplicated in two files and skips silently | – |
| ARC-012 | DESIGN_ISSUE | LOW | HIGH | CONFIRMED | – | Duplicated UI constants and small dead code across screens | RC-06 |
| ARC-013 | DESIGN_ISSUE | LOW | HIGH | CONFIRMED | – | Domain rules that decide what users see live in UI code and are untested (collections, sort, compare growth) | RC-06 |
| ARC-014 | RISK | LOW | HIGH | CONFIRMED | – | Small main-thread I/O: universe/prefs load on refresh and a file stat in every recomposition of the detail page | RC-03 |
| ARC-015 | RISK | LOW | MEDIUM | CONFIRMED | D-04 | Toolchain and libraries about two years old, no automated update checks; release built without R8 | RC-01 |
| LOGIC-003 | DESIGN_ISSUE | LOW | HIGH | CONFIRMED | D-05 | Short histories: 24 points (1.9 years) are scored, and the 5-year component is filled from one positive calendar year | – |
| LOGIC-004 | DESIGN_ISSUE | LOW | HIGH | CONFIRMED | D-11 | Crash names depend only on the trough month, so long or late-bottoming falls get the wrong crisis | – |
| LOGIC-008 | RISK | LOW | MEDIUM | PARTIALLY_CONFIRMED | – | Auto Backup copies the price cache; on restore it looks freshly downloaded for 24 h | RC-01 |
| RED-003 | DEFECT | LOW | HIGH | CONFIRMED | D-02 | Added assets get guessed broker segments: US-listed ETFs show as available at every EU broker, and Tokyo/Toronto/HK stocks count as European | RC-05 |
| RED-006 | DESIGN_ISSUE | LOW | HIGH | CONFIRMED | D-05 | Score breakdown does not add up to the score for histories under 10 years, and nothing says why | – |
| UX-007 | DESIGN_ISSUE | LOW | HIGH | CONFIRMED | D-10 | Ranking header (search + 3 chip rows) takes about a third of a Pixel 6 screen | RC-04 |
| UX-009 | DESIGN_ISSUE | LOW | HIGH | CONFIRMED | D-10 | Key controls and the score explanation are hard to find | – |
| UX-010 | OPPORTUNITY | MEDIUM | HIGH | CONFIRMED | – | Detail page has no way to Compare or plan this asset | – |
| UX-011 | RISK | LOW | HIGH | CONFIRMED | – | Removing an added asset is one tap with no confirm or undo; its star stays behind | RC-05 |
| UX-015 | DESIGN_ISSUE | LOW | HIGH | CONFIRMED | – | Same concepts carry different names across screens (glossary drift) | RC-06 |
| UX-016 | DESIGN_ISSUE | LOW | MEDIUM | CONFIRMED | – | Screen-reader semantics are thin (selected state, score, charts, slider) and a few targets are small | RC-06 |
| UX-017 | DESIGN_ISSUE | LOW | HIGH | CONFIRMED | D-08 | Some text and chart colors fall below WCAG contrast in light mode | RC-06 |
| UX-018 | DESIGN_ISSUE | LOW | HIGH | PARTIALLY_CONFIRMED | – | At 1.3× text a few labels clip or wrap | RC-06 |

## Synthesis judgements that changed a specialist's position

- **RED-001 (P0).** Confirmed at the certificate level: three releases, three keys. The signing config has been the same since the first commit, and CI never restores a keystore, so every release has had its own key. This is an implementation bug inside D-04, not a challenge to it. The fix keeps a debug-style key. Added: Android refuses backup restore across keys, so Auto Backup does not rescue the watchlist (rung 5, platform knowledge). Also, the old keys are gone, so the fix release needs one last uninstall (SYN-001).
- **LOGIC-001.** Kept as SUSPECTED_DEFECT, confidence **MEDIUM**, not raised to HIGH. The mechanism is certain (rung 3). The trigger is Yahoo's stamping of monthly bars, which was not observed. A10's screenshot check is specific, but it rests on recalled index returns. Synthesis's own knowledge of Yahoo/yfinance points the same way. Priority P1, because settling it costs one recorded response. Fix caveat added: the "+12 h" shortcut must not touch daily bars.
- **ARC-007.** Evidence corrected. `values-night/colors.xml` exists (black). The flash only happens when the in-app theme differs from the phone setting. PARTIALLY_CONFIRMED, P3.
- **ARC-005.** Severity lowered to LOW. The recommended fix keeps the label, so no mockup is needed.
- **UX-004.** `decision_ref` D-05 removed (not related to the score formula).
- **LOGIC-008.** Not reachable today: restore across keys is refused. It becomes reachable once RED-001 is fixed, so it stays P3.

## Merged and rejected

| ID | Status | Into | Reason |
|---|---|---|---|
| UX-001 | MERGED | ARC-001 | Same mechanism. ARC-001 also covers the Plan tab and detail state. |
| UX-012 | MERGED | ARC-005 | Same code line (MainActivity.kt:94). |
| ARC-008 | MERGED | UX-003 | Same missing error model. UX-003 has the user-visible evidence. The sealed-error idea was carried over. |
| LOGIC-010 | MERGED | UX-004 | Same two growth numbers. UX-004 also covers total return. |
| LOGIC-007 | MERGED | ARC-004 | Same refresh stacking. The "stale since" flag moved to UX-003. |
| UX-019 | MERGED | LOGIC-004 | Same function and decision (D-11). Merged by synthesis. |
| LOGIC-009 | REJECTED | — | Unreachable. Old custom-asset data could only arrive through an in-place upgrade, and no in-place upgrade has ever been possible (RED-001). The lesson, a prefs version marker, is kept in RC-05. |

All five merges proposed by the red team were accepted. The surviving IDs are as proposed.

## C7 owner decisions

No finding types a logged decision as a DEFECT. DEFECTs with a `decision_ref` are bugs in how a decision was implemented: RED-001 (D-04), ARC-002 and UX-002 (D-12), ARC-007 (D-09), RED-003 (D-02). The cost-of-decision questions are LOGIC-003 (D-05), LOGIC-004 (D-11), UX-005 and UX-020 (D-06), ARC-015 (D-04, R8) and UX-007 (D-10). They are in `10_UNRESOLVED_QUESTIONS.md`.

## C8 regression watchlist (no earlier audit)

| Item | Result | Rung |
|---|---|---|
| Year stats for long histories (0a06cb1) | Still fixed. Test passes locally (22/22, two independent runs). | 3 |
| Ranking scroll to top (0a06cb1) | The effect is still there. Its side effect is ARC-001 (fires on return from detail). | 5 |
| Smart cast in chart range (4a61fd2) | Still present. CI run 15 compiled it. | 5 + CI |
| Screenshot "not responding" dialogs (044483c) | Mitigation still in screenshots.sh. | 5 |
| CI push race (run 12) | Mitigated by pull --rebase. A window remains, with no concurrency group (RED-004). | 5 + CI history |
