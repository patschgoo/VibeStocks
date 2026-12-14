# A04 — Full interface inventory (C10)

Baseline 8d483cb (v0.1.15). Built from source (MainActivity.kt, ui/*.kt). Rung per element: **2** = state seen in a CI emulator screenshot of the real app (docs/screenshots/*.png, Pixel 6, light unless noted), **3t** = text width measured with the real font files (tools/a04_textfit.py), **5** = source only. Status: OK / finding ID / BLOCKED (reason).
Function, connections, visuals, fit and settings were checked per element from source; "seen" only where rung 2 is named.
Single language (English) — the language column of C1 collapses to "EN, hard-coded"; mixed-locale output is UX-014.

## Global / navigation
| ID | Element | Rung | Status |
|---|---|---|---|
| G-01 | Bottom tab Home (start tab) | 2 (home.png) | OK |
| G-02 | Bottom tab Ranking | 2 (ranking.png) | OK; returning resets scroll — UX-001 |
| G-03 | Bottom tab Compare | 2 (compare.png) | OK |
| G-04 | Bottom tab Plan (screen titled "Savings plan") | 2 (savings-plan.png) | UX-015 (name) |
| G-05 | System back: Detail→list, Crash→Detail, other tab→Home, Home→exit (MainActivity.kt:90,104; DetailScreen.kt:75) | 5 | OK; back to Ranking lands at top — UX-001 |
| G-06 | Launch extras `theme`, `symbol`, `crash`, `tab`, `type`, `broker`, `compare` (MainActivity.kt:54,77-87,101) | 2 (all CI shots use them) | OK (CI only; `crash` needs `symbol`) |
| G-07 | Theme: follows phone until the user toggles; remembered in prefs "ui" (MainActivity.kt:54-69) | 2 (ranking-dark, detail-dark) | OK; toggle only on Ranking — UX-009 |
| G-08 | Status/nav bar icon style follows theme (MainActivity.kt:61-64) | 2 | OK |
| G-09 | First launch, no cache, no network | 5 | UX-003 |
| G-10 | Yahoo rate limit (HTTP 429 after 3 retries) | 5 | UX-003 |
| G-11 | Refresh fails, stale cache used silently (Repository.kt:51-54) | 5 | UX-003 |
| G-12 | Larger font scale 1.3× | 3t | UX-018 (few spots), names UX-008 |
| G-13 | Phone locale not English (dates/decimals) | 5 | UX-014 |
| G-14 | TalkBack / semantics | 5 | UX-016 |

## Home
| ID | Element | Rung | Status |
|---|---|---|---|
| H-01 | Title "Home" + subtitle | 2 | OK |
| H-02 | Watchlist cards row (horizontal) | 2 | UX-008 (names cut to "iShares Cor…") |
| H-03 | Watch card tap → Detail | 5 | OK |
| H-04 | Watch card "This year +x %" / "Loading…" / "No data" | 2 (loaded only) | OK |
| H-05 | Watchlist empty state text | 5 | OK (text accurate) |
| H-06 | Collections ×4 cards with member count → Ranking with that collection | 2 | UX-006 (count ≠ rows shown) |
| H-07 | Disclaimer | 2 | OK |
| H-08 | Loading state (no indicator on Home) | 5 | UX-003 |
| H-09 | Error/offline state (none) | 5 | UX-003 |

## Ranking
| ID | Element | Rung | Status |
|---|---|---|---|
| R-01 | Title "VibeStocks / Steady growers, ranked" | 2, 3t | OK (fits at 1.3×: 190.6 of 199 dp) |
| R-02 | Theme toggle sun/moon (has contentDescription) | 2 | OK; only here — UX-009 |
| R-03 | Refresh | 2 | OK; no result feedback — UX-003 |
| R-04 | Settings (gear) → Settings dialog | 2 (icon) / 5 | OK |
| R-05 | Add (+) → Add dialog | 2 (icon) / 5 | UX-002 |
| R-06 | Progress bar while refreshing | 5 | OK |
| R-07 | Search field (name/symbol/ISIN) | 2 | OK; no "no matches" state — UX-006 |
| R-08 | Type chips All / Stocks / ETFs | 2 | OK |
| R-09 | Watchlist chip (toggle) | 2 | OK |
| R-10 | Collection chips ×4 (toggle, horizontal scroll) | 2 | UX-006 (selected chip can be off-screen), UX-007 |
| R-11 | Sort dropdown (9 keys) | 2 (label) / 5 | OK; label hides nothing but active state not marked — UX-006 |
| R-12 | History dropdown 0/5/10/15/20 (default 5) | 2 | UX-002, UX-006 |
| R-13 | Broker dropdown Any + 27 | 2 (etfs-trade-republic: label cut "Broker: Trade R") | UX-006 |
| R-14 | Card row (rank, name, symbol·type·years, sparkline, sort stat, score ring) | 2, 3t | UX-008 (name), UX-016 (ring semantics) |
| R-15 | Classic row (score box) | 5, contrast | UX-017 (white on amber 4.24:1) |
| R-16 | Row loading state (spinner, "loading…") | 5 | OK |
| R-17 | Row error state (raw exception text) | 5 | UX-003 |
| R-18 | Row <2 y ("Less than 2 years of data", no rank) | 5 | OK in list; detail UX-013 |
| R-19 | Rows 2–5 y hidden by default History ≥ 5 y | 5 | UX-002 |
| R-20 | Empty result (filters match nothing) — only disclaimer shows | 5 | UX-006 |
| R-21 | Scroll position / auto scroll-to-top | 5 | UX-001 |
| R-22 | Settings dialog: List style Cards/Classic (Segmented) | 5 | OK; UX-016 (no selected semantics) |
| R-23 | Settings dialog: "How the score works" (dismiss slot) | 5 | UX-009 |
| R-24 | Settings dialog: Done | 5 | OK |
| R-25 | Info dialog "How the score works" | 5 | OK (text matches Scoring.kt & README) |
| R-26 | Add dialog: query field, 400 ms debounce, spinner | 5 | OK |
| R-27 | Add dialog: result rows (name, symbol·type·exchange) → add | 5 | UX-002 |
| R-28 | Add dialog: "Add as symbol" (adds as Stock) | 5 | OK (type guess documented nowhere; minor) |
| R-29 | Add dialog: "Nothing found" / "Search failed: <raw message>" | 5 | UX-003 |
| R-30 | Add dialog: Cancel / tip text | 5 | OK |
| R-31 | Disclaimer at list end | 2 (not in frame) / 5 | OK |

## Detail
| ID | Element | Rung | Status |
|---|---|---|---|
| D-01 | Back arrow | 2 | OK |
| D-02 | Star toggle (CD "Add to/Remove from watchlist") | 2 | OK |
| D-03 | Delete (custom assets only), no confirm | 5 | UX-011 |
| D-04 | Header: name, ISIN · currency · region | 2 | OK |
| D-05 | "Likely at N brokers: …" | 2 | OK |
| D-06 | Score ring + "Rank N" | 2 | UX-012 |
| D-07 | Loading / error / <2 y state (red text, nothing else) | 5 | UX-013, UX-003 |
| D-08 | Chart range segmented 1M…Max | 2, 3t | OK; UX-016 |
| D-09 | Price / With dividends toggle (default Price) | 2 | UX-004 |
| D-10 | Drag to read price | 5 | OK |
| D-11 | Tap two pins → change + per-year | 2 (detail-compare) | OK |
| D-12 | Readout header (price, date, change since …) | 2 | UX-004 |
| D-13 | Hint + log-scale note | 2 | OK |
| D-14 | Stat tiles Growth / yr · Years up · Max drop | 2, 3t | UX-004, UX-015, UX-018 (value at limit at 1.3×) |
| D-15 | Crash card: underwater chart, 4 crises, "See all N crashes" → Crash screen | 2 | UX-019 (D-11 naming), UX-016 (36 dp target) |
| D-16 | Crash card empty ("It never fell 15 % or more") | 5 | OK |
| D-17 | Key numbers (13 rows) | 2 | UX-015 (terms) |
| D-18 | Score breakdown bars | 2, 3t | OK |
| D-19 | Calendar years bars | 2, 3t | UX-018 ("+115 %" wraps at 1.3×) |
| D-20 | Every month table (h-scroll) | 2 | UX-017 (white 9 sp on mid fills 2.4:1) |
| D-21 | Where to buy list + estimate note | 5 | OK |
| D-22 | Footer: source, fetched date | 5 | UX-014 (locale date) |
| D-23 | No route to Compare / Savings plan from here | 5 | UX-010 |

## Crash test screen
| ID | Element | Rung | Status |
|---|---|---|---|
| C-01 | Back arrow / title / subtitle | 2 | OK |
| C-02 | Verdict card "x of y crashes fully recovered" + underwater chart | 2 | OK |
| C-03 | Legend (symbol, MSCI World, Time to recover) | 2, 3t | OK |
| C-04 | Episode rows: name, dates, Drop / MSCI World / Back in bars | 2 | UX-014 (dates), UX-017 (MSCI bar 2.05:1), UX-018 ("MSCI World" label clipped at 1.3×) |
| C-05 | Benchmark absent (EUNL.DE not loaded, or asset is EUNL.DE) | 5 | OK (legend hides) |
| C-06 | No episodes → "0 crashes of 15 % or more" | 5 | OK |
| C-07 | Footnote | 2 (not in frame) / 5 | OK |

## Compare
| ID | Element | Rung | Status |
|---|---|---|---|
| P-01 | Chosen chips (tap = remove) | 2 | OK |
| P-02 | + → AssetPicker "Add to compare" (hidden at 4) | 2 | OK |
| P-03 | Empty state ("Tap + and pick two…") | 5 | OK |
| P-04 | One asset ("Add at least one more") | 5 | OK |
| P-05 | "Loading prices…" (also shown forever if a chosen asset errored) | 5 | UX-003 (minor) |
| P-06 | Growth chart "1,000 invested in YYYY", log | 2 | UX-005, UX-017 (orange line 2.7:1) |
| P-07 | Table, bold = best | 2, 3t | UX-005, UX-018 (label col at 1.3× with 4) |
| P-08 | Symbol header tap → Detail (undiscoverable) | 5 | UX-010 |
| P-09 | Footnote | 2 (not in frame) | OK |
| P-10 | AssetPicker filter field / list / Cancel | 5 | OK |

## Savings plan (tab "Plan")
| ID | Element | Rung | Status |
|---|---|---|---|
| S-01 | Asset selector card → AssetPicker "Savings plan for" | 2 | OK |
| S-02 | Monthly amount slider 25–500 step 25 (in the asset's currency) | 2 | UX-020, UX-016 (slider reads %) |
| S-03 | Years segmented 5/10/15/20 | 2, 3t | OK |
| S-04 | Result card: worth, chart, paid in (dashed), gain | 2 | OK |
| S-05 | Tiles Hardest moment / Months below paid-in | 2, 3t | OK (fits at 1.3×: 156.9 of 157.7 dp) |
| S-06 | No data ("Loading prices…"/"No price data yet.") | 5 | UX-003 |
| S-07 | Plan null ("Not enough price history") / shorter-history note | 5 | OK |

## Gestures and scrolls
| ID | Element | Rung | Status |
|---|---|---|---|
| X-01 | Vertical scroll on every screen | 2 | OK |
| X-02 | Horizontal scroll: chip rows, dropdown row, watch cards, compare chips, month table | 2 | UX-006 (state off-screen) |
| X-03 | Chart drag / tap | 2 (tap) / 5 | OK |

Not applicable: widgets, notifications, shortcuts, tablet layouts, upgrade/migration UI, locked states — the app has none.
