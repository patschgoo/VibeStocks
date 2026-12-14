# VibeStocks — audit brief for you

**How it's doing.** The app is in good shape for its age. The maths behind the score, the crash test and the savings plan is clean and tested, and all tests pass. The code is small and easy to change. The problems are at the edges: how updates reach your phone, how Yahoo's raw data is read, what you see while prices load, and a few screens that show numbers without saying what they're based on. No rewrite is needed.

## Really broken
- **Every update wipes the app.** Each release is signed with a new, random key. Your phone refuses to install it over the old version, so you have to uninstall first, and that deletes your watchlist and added stocks. Fixing it needs one last uninstall, because the old keys are gone.
- **Back loses your place.** You open #30 in the ranking, go back, and you're at the top again. The Plan tab also forgets your stock, amount and years whenever you switch tabs.
- **An added stock can disappear.** If it has 2–5 years of history, the default "History ≥ 5 y" filter hides it, even from search. Under 2 years, it opens to a red line with no chart.
- **Probably wrong months for European and Asian listings.** The months in the table and the "positive years" may each be shifted by one month. That is likely, but not proven: I couldn't reach Yahoo to check one detail. A one-off recording in the build settles it.
- **Probably pence shown as pounds** for the two London listings. A savings plan of "150" would then be £1.50. Same check.
- **Small ones:** on a German phone, German month names and commas get mixed in. Tiny losses show as a red "+0". The chart shows the wrong sign when you drag left of a pinned point.

## Preventive (not broken yet, worth doing)
- **No real "offline" or "Yahoo is busy" message.** A first launch without internet looks empty, or shows raw error text on every row. Old prices look current.
- **Refresh can be tapped repeatedly**, and each tap downloads everything again. That invites Yahoo to block you.
- **The build never tests an update**, only a fresh install. That is why the key problem went unnoticed.
- Half of all downloads are daily prices that only the detail page uses.

Design issues (not broken, but confusing): two different "per year" numbers on the detail page, filters you can't see are on, Compare putting different time periods side by side, and names cut off ("iShares Cor…").

## What I would do next
1. Fix the signing key (hours of work; one last uninstall for you).
2. Make the build install each new version over the previous one before publishing it.
3. Record real Yahoo data once, then fix months and pence if confirmed.
4. Keep your place when going back and switching tabs.
5. Loading and error status, plus never losing an added stock (needs your pick on the mockups).

## Questions only you can answer
1. **Keep one fixed key as a secret in GitHub?** Without it no update installs over the old one. *I recommend yes.* Nothing changes for you on the phone.
2. **Should a 2-year-old stock be able to score ~80?** Today it can, partly because one good year counts as "positive 5-year periods". *I recommend giving that part half marks until there are 5 years.*
3. **Crash names:** name a fall by the crisis it overlaps most, rather than the month it bottomed? Microsoft's 2000–2014 fall is called "Financial crisis" today, in your README. *I recommend yes* (card text mockup first).
4. **"Rank 28" on the detail page:** overall rank, or rank in the current filtered list? *I recommend overall; the label stays the same.*
5. **Remember the broker filter and compare list between launches?** *I recommend yes for those two.*
6. **One name per term** (always "Positive years", never "Years up")? *I recommend yes; you pick the words.*
7. **Turn on shrinking for a smaller download** (this touches your "no minify" choice)? *I recommend later, after the fixes above.*
8. **Your phone model and text size, and is it set to German?** That decides how much the cut-off text and the German month names matter. *Until you say, I assume a Pixel-size phone, normal text, English.*
9. **Quick yes/no, no mockup:** show "0" instead of a red "+0", English month names everywhere, and fix the chart's drag sign? *I recommend yes.*

## What I couldn't check
I couldn't build or run the app here: Google's Android download site and Yahoo are both blocked, and there is no phone or emulator. Instead:
- The tests and extra checks ran on the real maths code.
- I looked at the 13 screenshots your build takes on an emulator.
- I read the signing data of three real releases.
- Everything else comes from reading the code.

The update refusal itself is standard Android behaviour. The Yahoo details (months, pence) come from experience and one indirect clue in a screenshot, not from a live check.

## Decision page
Ready to pick: https://claude.ai/artifact/7rhtGwQdqmkYi6kMbGx1bN. Six items: one growth number, adding your own stock, loading status, the filter bar, a fair Compare table, and readable names. Only "adding your own stock" is really broken; the loading status is preventive; the other four are design issues.

| Topic | IDs |
|---|---|
| Updates / key | RED-001, SYN-001, SYN-002 |
| Months / pence | LOGIC-001, RED-002, LOGIC-011 |
| Back / tabs | ARC-001 |
| Added stock | UX-002, UX-013 |
| Small bugs | UX-014, LOGIC-005, LOGIC-006 |
| Offline / refresh | UX-003, ARC-004, RED-005 |
| Design issues | UX-004, UX-006, UX-005, UX-008 |
| Questions | RED-001, LOGIC-003, LOGIC-004, ARC-005, ARC-009, UX-015, ARC-015, UX-018, UX-014 |
