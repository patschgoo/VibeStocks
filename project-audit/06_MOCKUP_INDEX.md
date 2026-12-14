# 06 — Mockup index (decision-page items)

**Status:** the decision page has **not been built yet**. The orchestrator builds it after synthesis from this list. It follows the owner's mockup rules: one page; Today/A/B/C phone frames (390×844) side by side with red circles; a compare view; a "Choose your option" row with nothing pre-picked; a notes box; a sticky "Copy my decisions" bar; and a headless render check before sending. Use the app's real look: `ui/Theme.kt` (emerald #0A7F5F, mint #3DDC97 on pure black, Space Grotesk titles) and `ui/Components.kt` (VibeChip, Segmented, ScoreRing). Reference frames are the CI screenshots in `docs/screenshots/`.

Synthesis review of A04's seven drafts:
- Kept 6, merged 1. Draft 7 ("after adding") became item 2 and absorbed UX-013 and the undo part of UX-011.
- Draft 6 ("Detail shortcuts", UX-009/UX-010) was moved to a later page. It is an OPPORTUNITY / P3, and the page should stay at six items or fewer.
- Labels fixed. Only item 2 is "really broken" (UX-002 is a DEFECT). Item 3 is preventive. Items 1, 4, 5 and 6 are design issues, *not* "really broken" as the A04 draft said.
- Recommended options agree with A04 except item 6, which A04 split into two picks. It is reframed here as one option.

| # | Goal | Findings | Today | A | B | C | Recommend | Label |
|---|---|---|---|---|---|---|---|---|
| 1 | One growth number on the Detail page | UX-004 (incl. LOGIC-010) | Chart readout "+22.9 %/yr" (price only, the default) sits directly above the tile "Growth / yr +24.4 %" (with dividends) | Keep "Price" as the default. The readout gains a grey suffix "· price only", and the tile label becomes "Growth / yr (with dividends)" | The Price / With dividends switch defaults to **With dividends**, so the readout equals the tile. "Price" stays one tap away | Remove the "/yr" part from the chart readout. Only the tile states a yearly rate | **B** | Design issue |
| 2 | Adding (and removing) your own asset | UX-002, UX-013, UX-011 | Add dialog closes. If the asset has 2–5 years of data, it vanishes from the list (History ≥ 5 y). Under 2 years opens to a red line with no chart. Remove is one tap, no undo | Add dialog closes, a snackbar "Added Foo ETF · Open" appears; if a filter hides it, the list's last row says "1 hidden by History ≥ 5 y · Show" | Add dialog closes and **the new asset's Detail page opens straight away**. Under 2 years: chart and tables shown, with a neutral grey note "Not scored yet: needs 2 years of history". Remove: snackbar "Removed · Undo" | B, plus added assets are exempt from the History filter (shown with a small "added" tag) | **B** | Really broken |
| 3 | Loading and connection status | UX-003 (incl. ARC-008) | Offline or rate-limited: each row shows raw text like "HTTP 429 from Yahoo Finance"; Home shows nothing; old data looks current | Status card at the top of Home and Ranking (surfaceContainer, radius 18). While loading: "Loading prices · 34 of 62" + thin progress bar. On failure: "12 of 62 couldn't load. Showing saved prices from 13 Dec." + "Retry". Hidden when all is fine | A, plus a full-screen first-launch state when there is no saved data at all: wave icon, "No connection — VibeStocks needs the internet once to load prices", Retry | Only a small dot plus "Prices from 13 Dec" next to the title; tapping it opens a sheet with details and Retry | **B** | Preventive |
| 4 | A Ranking filter bar that shows what is on | UX-006, UX-007 | Set dropdowns look unset; "Broker: Trade R" is cut at the edge; no reset; the header takes about 35 % of the screen | Today's layout, but set dropdowns drawn as filled ink chips; a grey line "24 of 62 shown · Reset" above the list; chip rows collapse when scrolling down (search stays) | Search + one row: active filters as ink chips with "×" first ("ETFs ×", "Trade Republic ×"), then a "Filters" chip that opens a bottom sheet (type / history / broker / sort), then "Reset". Collection chips stay on Home only | A without the collapse | **A** (smallest change, keeps D-10) | Design issue |
| 5 | A fair Compare table | UX-005 | "1,000 became" uses the common start (2009), but Max drop, Recovery and the other rows use each asset's full history (MSFT −67 % since 1986 vs EUNL −19 % since 2009); bold "best" marks compare unequal periods; "1,000" has no currency | Header gains a grey line "Since 2009 (common start)"; every row except Score uses that window; Score gets a small "full history" tag; amounts show their currency ("7,337 EUR", "22,734 USD") | A Segmented control "Common period / Full history" above the table | Keep full history, remove the bold "best" marks, and add a per-row "since 1986 / since 2009" caption | **A** | Design issue |
| 6 | Names you can tell apart | UX-008 | Watch card reads "iShares Cor…" (EUNL, SXR8 and IS3N look the same); ranking cuts "(Acc)" and "(US-listed)" | Name on up to 2 lines on Home watch cards and Ranking cards; symbol under it | Keep 1 line; move "(Acc)", "(Dist)", "(US-listed)" into a small tag in the subtitle line (like the Classic list's ETF tag) | Watch cards as in A, Ranking as in B | **C** | Design issue |

Numbering for the action plan: "awaiting pick, item N" refers to the numbers above.

## Deferred to a later page (not on this one)
- Detail shortcuts "Compare" / "Savings plan" and an (i) next to the rank (UX-009, UX-010). Opportunity, P3.
- Crash naming by span (LOGIC-004, D-11) and the score-breakdown factor line (RED-006, D-05). The owner answers the decision question first (see 10).
- Contrast steps (UX-017, D-08 palette), glossary unification (UX-015), fixes at 1.3× text (UX-018). Small; worth showing once the owner's phone text size is known.

## No mockup needed (no visual or layout change)
ARC-001 (keep scroll and Plan choices), ARC-005 (rank over all assets, same "Rank N" label), LOGIC-006 (chart sign), UX-016 semantics. LOGIC-005 ("0" instead of a red "+0") and UX-014 (English month names) restore the intended text. They are listed in the owner brief for a yes/no instead of a mockup.

## Mockup paths
None yet. `mockups/` is empty. The orchestrator will add `mockups/decision-page.html` and `mockups/render-check/`.
