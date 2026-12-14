# 10 — Unresolved questions

## A. Questions only the owner can answer (each with a recommendation)

| Q | Question | Why it matters | Options | Recommendation | Findings |
|---|---|---|---|---|---|
| Q1 | May CI keep one fixed signing key as a GitHub secret? | Without a fixed key no update ever installs over the old one (D-04's intent was "installs without setup"). | (a) Secret-stored debug-style key; (b) proper release key with a password; (c) keep today | **(a)** — no change for you on the phone, one last uninstall | RED-001, SYN-001 |
| Q2 | Should a 2-year-old asset be able to score ~80 (D-05)? Today 24 monthly points are enough, and "positive 5-year periods" is filled from calendar years. | Young risers can outrank decades-long steady assets on Home/Compare/Plan. | (a) keep; (b) give the 5-year part a neutral half when there are fewer than 5 years; (c) require 3 years to score | **(b)** — small change, keeps your weights | LOGIC-003, RED-006 |
| Q3 | Name crashes by the crisis their whole fall overlaps most, instead of the bottom month (D-11)? | The README's own example (Microsoft 2000–2014) is labelled "Financial crisis". | (a) keep; (b) overlap rule, fallback "Drop of <start year>"; (c) show "Dot-com → financial crisis" for long falls | **(b)** — needs a mockup of the card text | LOGIC-004 |
| Q4 | Should "Rank N" on the detail page mean overall rank by score? | Today it follows the Ranking tab's hidden filters (search "microsoft" → "Rank 1"). | (a) overall rank; (b) rank in the current list, labelled so | **(a)** — same label, no mockup | ARC-005 |
| Q5 | Which choices should the app remember between launches? | Broker filter, sort and the compare list reset every launch. | (a) broker + compare list; (b) all filters; (c) none | **(a)** — the README pitches broker filtering | ARC-009 |
| Q6 | One short and one long name per glossary term (e.g. never "Years up", always "Positive years")? | Same idea has up to five names across screens. | (a) yes, you pick each; (b) leave | **(a)** | UX-015 |
| Q7 | Turn on code shrinking (R8) for a smaller APK (touches D-04 "no minify")? | APK is much larger than needed; R8 needs a rules check. | (a) later, after P0/P1; (b) never | **(a)** | ARC-015 |
| Q8 | Your phone model and text size? | Decides how much the 1.3× clipping and truncated names matter. | — | Tell us; until then we assume Pixel-size, normal text | UX-018, UX-008 |
| Q9 | Is your phone set to German? Do you want a German UI later? | A German phone gets German month names and commas mixed into the English UI today. | (a) English formats everywhere now, German later maybe; (b) German UI now | **(a)** — fix the mix now, decide German separately | UX-014 |
| Q10 | When you installed recent releases, did you have to uninstall first? | Confirms how much RED-001 has already hurt. | — | — | RED-001 |

## B. Technical unknowns (and how to settle them)

| Unknown | Settles | How |
|---|---|---|
| A1: Yahoo stamps 1mo bars at exchange-local midnight (22:00/23:00 UTC the day before for Europe) | LOGIC-001 | Record EUNL.DE / SAP.DE / ULVR.L 1mo responses from a CI runner (action 1.2); check `timestamp % 86400`. |
| A2: Yahoo appends a separate "live" row to 1mo series | LOGIC-002 | Same recording, taken mid-month. |
| LSE listings reported as "GBp" | RED-002 | Same recording, `meta.currency`. |
| Behaviour under 429 / offline at first launch | UX-003, ARC-004 | Emulator run with network off, and with a mock server returning 429 (CI). |
| Actual install refusal on update (RED-001) | RED-001 | Standard Android behaviour; reproduce on any phone by installing v0.1.14 then v0.1.15. |
| Window flash duration (ARC-007) | ARC-007 | Emulator cold start with the in-app theme opposite to the system theme. |

## C. Disagreements recorded
- **LOGIC-001 confidence.** A10 says HIGH; synthesis says MEDIUM. Point of disagreement: whether a screenshot cross-check that rests on recalled index returns counts as direct verification. Resolution: MEDIUM, P1, because it is cheap to settle with 1.2.
- **ARC-007.** A01 says no night colours exist. The file `values-night/colors.xml` exists. Resolution: narrower scope, PARTIALLY_CONFIRMED.
- **LOGIC-009.** A03 says it is a DEFECT. Synthesis rejected it as unreachable, because RED-001 means no upgrade ever carried old prefs.
