# 09 — Testing and verification

## What was run in this audit (C9 rungs)

| Area | Highest rung | Evidence |
|---|---|---|
| core maths (metrics, crash, savings, parser) | 3: 22/22 repo tests pass (Gradle, A01; kotlinc + shim, A03); probes and a seeded long-run simulation on the real compiled core classes | `evidence/A01/core-test-attempt2.log`, `evidence/A03/core_tests_local_kotlinc.log`, `evidence/A03/probes_output.txt` |
| Release APKs | 2: real v0.1.13/14/15 assets, signing blocks parsed | `evidence/A10/apk_signing_certs.txt`, `evidence/A10/*.der` |
| Screens | 2 for the 13 captured CI states; 3t for text fit (real fonts); 5 otherwise | `docs/screenshots/*.png`, `evidence/A04/textfit.txt`, `evidence/A04/contrast.txt`, `evidence/A04/interface-inventory.md` (104 elements) |
| Navigation, state, repository, network, backup | 5 (source) | agent reports |
| Yahoo behaviour (time stamps, live row, GBp) | not observed: knowledge plus one indirect screenshot check | `evidence/A10/eunl_years_up.txt` |
| Install refusal on update | not reproduced (standard Android behaviour) | — |

Cross-cutting checks: C1 (English only, matrix in A04), C2 (old fixtures decoded, A03), C3 (no export; backup rung 5), C4 (1,304-step seeded sim, A03), C5 (A03), C6 (A01 settings × surfaces), C7 (synthesis, 02), C8 (watchlist, 02), C10 (A04). Not available: Android SDK, emulator, device, Yahoo.

## Tests to add (in order)

| # | Test | Guards | Where | Pass criterion |
|---|---|---|---|---|
| 1 | Upgrade-install check in the emulator job | RED-001, SYN-002 | workflow | `adb install -r new.apk` over the latest release succeeds; the app launches (`pidof`) |
| 2 | Recorded real responses (MSFT, EUNL.DE, SAP.DE, ULVR.L; 1mo + 1d) | LOGIC-001, LOGIC-002, RED-002 | `core/src/test/resources` | Month labels match the exchange calendar; 12 month-ends per year for London; GBP units |
| 3 | `ScoringTest`: bounds 0–100, weights sum to 100, history factor at 2/6/10 y | LOGIC-011, D-05 | core | Values as in D-05 |
| 4 | Consumers on the same series: SavingsPlan / CrashTest fed a month with an extra row | LOGIC-002 | core | 180 buys = 180 distinct months |
| 5 | Format tests after moving `pct`/money/months to core: rounded zero, locale, ≥1,000 % | LOGIC-005, UX-014 | core | "0" neutral; English months under a German default locale |
| 6 | Collections / sort / Compare series as pure functions | ARC-013 | core | Fixed fixtures give fixed membership |
| 7 | Compose UI tests (first two): back from Detail keeps scroll; an added 3-year asset stays visible | ARC-001, UX-002 | app androidTest, run in the emulator job | List index unchanged; the row exists |
| 8 | Screenshot job asserts UI text before each capture; one 1.3× font-scale capture | ARC-011, UX-018 | screenshots.sh | Job fails if the text is absent |

## Verifying the P0 fix
1. Two consecutive CI releases report the same certificate SHA-256 (`python3 tools/a10/apk_cert.py`).
2. On a phone: install release N, star two assets, add one asset, install N+1 *without* uninstalling. Stars and the added asset are still there.
3. Test 1 above is green, and a branch run with a throw-away key turns it red.
