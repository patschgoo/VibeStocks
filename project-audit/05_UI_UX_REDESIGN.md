# 05 — UI/UX redesign

Rungs: 13 states seen in CI emulator screenshots (rung 2); text fit measured with the app's real fonts (3t); everything else from source (5). Every change below needs the owner's pick on the decision page (items in `06_MOCKUP_INDEX.md`).

## What already works (keep)
- The look (D-08): emerald/mint, Space Grotesk titles, score rings, sparklines. It is consistent and calm, and it suits a long-term screener.
- The crash test card and full screen (D-11). It is the clearest answer to "how bad can it get?" and the strongest feature for this audience.
- Collections as one-tap questions on Home, and the bottom-tab structure (D-10).
- Plain-English copy and the "Display only" disclaimer.

## Where users stumble, in order of harm
1. **Updates wipe the app (RED-001).** This is not a screen problem, but it is the worst experience in the product: every update needs an uninstall and loses the watchlist. The fix is invisible (P0).
2. **Losing your place.** Back from Detail jumps to the top of the ranking, and the Plan tab forgets its choices (ARC-001). There is no visual change, only behaviour.
3. **The added asset vanishes** (UX-002) or opens to a red line (UX-013). Item 2. Really broken.
4. **First launch without network looks empty or cryptic** (UX-003). Item 3. Preventive.
5. **Two growth numbers on one screen** (UX-004). Item 1. Design issue.
6. **Hidden filters** (UX-006/007). Item 4. Design issue.
7. **Compare compares unequal periods** (UX-005). Item 5. Design issue.
8. **Cut-off names** (UX-008). Item 6. Design issue.

## Design direction
- **Show status, don't hide it.** One status element (item 3) and a "prices from <date>" line give the user trust that the numbers are current.
- **Every number states its basis.** That means the price vs dividends switch (item 1), the period used in Compare (item 5), the currency next to every amount (item 5 and later the EUR view, UX-020), and the short-history factor in the score breakdown (RED-006, after Q2).
- **Filters are visible state.** If a filter changes what you see, it is drawn as set and can be reset in one tap (item 4).
- **One word per idea.** Glossary cleanup (UX-015, Q6) and English number formats everywhere (UX-014).
- **Accessibility basics** at no visual cost: selected state on segmented controls, "Score 89 of 100" for TalkBack, 48 dp targets (UX-016). Contrast steps (UX-017) stay inside the D-08 palette.

## Later (not on the first page)
Detail shortcuts to Compare and Savings plan, plus an (i) for the score (UX-009/UX-010). Crash naming (LOGIC-004, after Q3). Fixes at 1.3× text (UX-018, after Q8).
