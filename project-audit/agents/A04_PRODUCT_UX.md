# A04 — Product & UX (UI/UX + Product Strategist + Languages & Content)

Agent A04, prefix UX. Baseline 8d483cb (v0.1.15). Checks owned: C1, C10.
Findings JSON: `agents/A04_PRODUCT_UX.json` (20 findings, validated). Inventory: `evidence/A04/interface-inventory.md`.

## What I inspected and how
- Source: `MainActivity.kt`, every file in `ui/`, plus `data/Repository.kt`, `data/YahooClient.kt` (for error states) and `core/CrashTest.kt` `name()` (for UX-019). README, `scripts/screenshots.sh`.
- All 13 CI screenshots in `docs/screenshots/` viewed (rung 2 for exactly those states: light ranking, ETFs+Trade Republic, MSFT detail ×5, crash screen, compare, savings plan, home with 2 stars, dark ranking, dark detail).
- Text fit: `tools/a04_textfit.py` measures strings with the app's real Space Grotesk files and Roboto 2 (downloaded to `tools/fonts/` as a stand-in for the Android system font; SemiBold approximated by Medium, so real widths are slightly larger). Calibrated against ranking.png: predicted name slot 199 dp vs ~188 dp visible text before the ellipsis. Output `evidence/A04/textfit.txt`. Rung 3t (measured, not rendered).
- Contrast: `tools/a04_contrast.py` → `evidence/A04/contrast.txt` (WCAG ratios from Theme.kt/Format.kt values).
- Not possible: running the app, TalkBack, font scale on a device, offline/429 behavior (rung 5 for those).

## Verification rungs
| Area | Rung |
|---|---|
| Captured screens (13 states) | 2 |
| Text fit at 1.0× / 1.3× | 3t (real fonts measured) — not rendered |
| Contrast | computed from source colors (rung 5 inputs, exact math) |
| Error/offline/first-launch/rate-limit, add/remove, back & scroll, dialogs, TalkBack | 5 |

## Findings (CRITICAL/HIGH first — there are none)
Really broken (DEFECT):
- **UX-001** MEDIUM — Back from a detail page always lands at the top of the ranking (state lost when Detail replaces the tab Scaffold; scroll-to-top effect fires on entry).
- **UX-002** MEDIUM — An added asset with 2–5 years of history disappears (default History ≥ 5 y), with no feedback.
- **UX-014** LOW — Non-English phone: German month names / decimal commas mixed into the English UI.

Design issues / risks:
- **UX-003** MEDIUM (D-01) — No real error/offline/first-launch state: raw exception text per row, Home silent, stale data silent.
- **UX-004** MEDIUM — Detail shows two growth rates (+22.9 %/yr chart vs +24.4 % tile) and two total returns for MSFT (seen).
- **UX-005** MEDIUM (D-06) — Compare table mixes windows (MSFT −67 % since 1986 vs EUNL −19 % since 2009) and currencies (seen).
- **UX-006** MEDIUM (D-10) — Active filters not visible ("Broker: Trade R" cut off, seen), no reset, no empty state; Home counts ≠ list.
- **UX-008** MEDIUM — Truncated names hide Acc/Dist, US-listed, "iShares Cor…" (seen + measured).
- **UX-007** LOW (D-10) — Filter header uses ~35 % of the screen.
- **UX-009** LOW — Score explanation, theme, settings, refresh, add only on Ranking; README "at the top".
- **UX-011** LOW RISK — Remove is one tap, no undo; star/compare entry left behind.
- **UX-012** LOW — "Rank N" on Detail follows the current filters/sort.
- **UX-013** LOW (D-05) — <2 y assets: Detail shows only a red line, no chart, though history exists.
- **UX-015** LOW — Glossary drift (Positive years/Years up/yrs up; Recovery ×5 names; Plan vs Savings plan).
- **UX-016** LOW — Semantics: Segmented has no selected state, ring reads a bare number, slider reads %, 36 dp target, hue-only sparklines.
- **UX-017** LOW (D-08) — Light-mode contrast: month cells 2.4:1, classic score box 4.2:1, compare orange 2.7:1, benchmark bar 2.05:1.
- **UX-018** LOW — 1.3×: "MSCI World" label clipped, "+115 %" wraps, StatTile at the limit.
- **UX-019** LOW (D-11) — MSFT 2000–2014 fall labelled "Financial crisis" on the card (logged weak spot; cost question only).

Opportunities:
- **UX-010** MEDIUM — Compare / Savings plan buttons on Detail.
- **UX-020** MEDIUM (D-06) — EUR view is the most valuable roadmap item (Savings plan "150 USD", Compare "1,000" mixed EUR/USD).

## Product view (D-05: long-term screener)
- **Ranking + score**: the core, and it works; trust is weakened by UX-004 (two growth numbers), UX-012 (rank) and UX-006 (hidden filters).
- **Collections**: good shortcut ("what is steady?" in one tap). Shown twice (Home cards + Ranking chips); the chips cost list space (UX-007). D-10 kept as is.
- **Crash test**: the strongest feature for this audience; card + full screen read well (seen). Only the naming weak spot (UX-019).
- **Compare**: right idea, but the table compares unequal periods (UX-005) — fix before promoting it.
- **Savings plan**: very relevant for EU "Sparplan" users; currency is the gap (UX-020).
- **Monthly table / positive days**: detail for enthusiasts; not harmful, low value for the screener question. No change proposed.
- **Missing, by value**: (1) EUR view (roadmap), (2) data status you can trust (UX-003), (3) a quick "vs MSCI World" from Detail (UX-010; the roadmap benchmark line would cover it), (4) ETF cost (TER) from the roadmap "ETF facts". Not proposing new directions beyond the roadmap.
- **Confusing**: two growth numbers, filter state, "Rank", added assets vanishing.

## C1 — Languages and layout (single language EN)
| Screen | Fit 1.0× | Fit 1.3× | How checked |
|---|---|---|---|
| Home | names cut (UX-008) | names cut | seen (home.png) + measured |
| Ranking | names cut (UX-008), "Broker: …" off-edge (UX-006) | title fits 190.6/199 dp; names more cut | seen + measured |
| Detail | OK | StatTile at limit, YearBars "+115 %" wraps (UX-018) | seen + measured |
| Crash test | OK | "MSCI World" bar label clipped (UX-018) | seen + measured |
| Compare | OK | label column ellipsized with 4 assets | seen + measured |
| Savings plan | OK | OK (tile 156.9/157.7 dp) | seen + measured |
| Dialogs (settings, info, add, picker) | wrap freely | wrap freely | static |
- Hard-coded strings: all UI text is hard-coded in Compose (strings.xml holds only the app name). Acceptable for English-only; if German is wanted (open owner question), everything must move to resources first.
- Mixed language: UX-014. Terminology: UX-015. Stale references: README "sun/moon button at the top" (only on Ranking, UX-009); the info dialog, Home empty-state text, chart hints and README score table match the code.

## C10 — Interface inventory
`evidence/A04/interface-inventory.md`: 104 elements (G, H, R, D, C, P, S, X groups), each with rung and status; none unchecked; nothing BLOCKED except that all non-captured states are rung 5. No dead ends; reachability gaps are UX-009/UX-010; the "Compare symbol header → Detail" link exists but has no affordance.

## Decision-page candidates
Look reference: Theme.kt (light bg #F3F5F9, white cards radius 18–22 dp, emerald #0A7F5F, ink #0F172A selected chips; dark pure black, cards #0E131C, mint #3DDC97), Components.kt (VibeChip pills, Segmented bar, ScreenTitle with Space Grotesk headline).

1. **One growth number on the Detail page** (UX-004) — *Problem:* chart says +22.9 %/yr, tile says +24.4 %. A: today. B: the Price/With dividends Segmented defaults to "With dividends"; readout then equals tile. C: keep "Price" default, readout line gets a grey suffix "· price only" and the tile label becomes "Growth / yr (with dividends)". **Recommend B.** Really broken (confusing today).
2. **Ranking filter bar that shows what is on** (UX-006, UX-007) — *Problem:* active filters invisible or off-screen; header eats a third of the screen. A: today. B: search field + one row: active filters as ink VibeChips with "×" first (e.g. "ETFs ×", "Trade Republic ×"), then "Filters" chip opening a bottom sheet holding type/history/broker/sort, then a "Reset" text button; collections stay on Home only. C: today's layout, but set dropdowns drawn as ink-filled chips, a grey "24 of 62 shown · Reset" line above the list, chip rows collapse when scrolling down. **Recommend C** (smaller, keeps D-10). Really broken (seen: "Broker: Trade R").
3. **Names you can tell apart** (UX-008) — *Problem:* "iShares Cor…" cards. A: today. B: Watch card name up to 2 lines (titleSmall), symbol in bodySmall grey under it, ScoreChip moved to the sparkline row; ranking card name up to 2 lines. C: keep 1 line, but move "(Acc)/(Dist)/(US-listed)" into a small secondaryContainer tag (like the Classic ETF/Stock tag) in the subtitle line. **Recommend B for watch cards, C for ranking.** Really broken (seen).
4. **Loading and error status** (UX-003) — *Problem:* offline/rate-limited first launch looks empty. A: today. B: a status card (surfaceContainer, radius 18) at the top of Home and Ranking: while loading "Loading prices · 34 of 62" with a LinearProgressIndicator; on failure an error-tinted icon, "12 of 62 couldn't load. Showing saved prices from 13 Dec." and a primary "Retry" text button; hidden when all is fine. C: B plus a full-screen first-launch state (no cache at all): wave icon, "No connection — VibeStocks needs the internet once to load prices", Retry button. **Recommend B (+C for the no-cache case).** Preventive (rung 5), but likely on first launch.
5. **Fair Compare table** (UX-005) — *Problem:* rows compare different periods. A: today + footnote. B: table header row gains a grey "Since 2009 (common start)" line; all rows except Score use that window; Score row gets a small "full history" tag; units added ("1,000 became" → values with EUR/USD suffix). C: a Segmented "Common period | Full history" above the table. **Recommend B.** Really broken (seen).
6. **Detail shortcuts and score help** (UX-009, UX-010) — *Problem:* no way to compare/plan from Detail; score unexplained there. A: today. B: under the header, a row of accent VibeChips "Compare", "Savings plan" (mint container), and a small (i) icon next to "Rank 28" opening "How the score works". C: same actions in a top-bar overflow menu (⋮) next to the star. **Recommend B.** Opportunity.
7. **After adding an asset** (UX-002) — *Problem:* the new asset can vanish. A: today. B: the Add dialog closes and the new asset's Detail opens immediately. C: stay on Ranking, show a snackbar "Added Foo ETF · Open"; if hidden by a filter, the list's last item reads "1 hidden by History ≥ 5 y · Show". **Recommend B.** Really broken (rung 5).

## Items for other specialists
- A03 (C5): locale mixing (UX-014); "1,000" amounts without currency (UX-005); Compare `bestOf` on unequal windows.
- A12: `removeAsset` leaves the symbol in the watchlist prefs and `state.compare` (UX-011).
- A06/A07: first-launch 124 requests behind Semaphore(4); behavior under 429 (UX-003 is the UI side only).
- A08: no UI tests; UX-001 scroll and UX-002 add flow are good first Compose tests; screenshot script could add a 1.3× font-scale capture (`adb shell settings put system font_scale 1.3`).

## Limitations
No device or emulator; TalkBack, font scaling and error states are reasoned from source. Text widths use Roboto 2 as a stand-in for the system font. Screenshots show live data from one CI run only.

## Owner questions
1. Your phone's text size (and model)? Decides how much UX-018/UX-008 matter.
2. Phone language German? Then UX-014 hits you directly.
3. Crash naming (D-11): keep trough-date names, or name long falls by span (UX-019)?
4. Should the glossary have one short form per term (e.g. "Positive years" everywhere, never "Years up")?
