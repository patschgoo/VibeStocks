# 00 — Coverage registry

Writer: orchestrator only.

## Team (Small preset, per 05)
Project is small (~3,500 lines Kotlin, one app, two modules, English only, no backend), so:
- **Structure** — A01+A02+A09, prefix `ARC`, report `A01_STRUCTURE`. Owns C6.
- **Behavior** — A03+A07+A08+A06+A12, prefix `LOGIC`, report `A03_BEHAVIOR`. Owns C2, C3, C4, C5, C8.
- **Product & UX** — A04+A05+A11, prefix `UX`, report `A04_PRODUCT_UX`. Owns C1, C10; drafts decision-page items.
- **Red team** — A10, prefix `RED`, report `A10_RED_TEAM`.
- **Synthesis** — fresh context, prefix `SYN`.
- Design studio (decision page): orchestrator builds it after synthesis, only for UI items that survive, following the owner's mockup rules.

## Subsystems (final)
| Subsystem | Agent | Status | Rung | Notes |
|---|---|---|---|---|
| Metrics & scoring | Behavior | VERIFIED | 3 (22/22 core tests compiled locally with kotlinc from the Gradle cache; CI run 15 also green) | LOGIC-003, RED-006 |
| Crash test | Behavior + UX | VERIFIED (core) / INVESTIGATED (screen) | 3 / 2 | LOGIC-004 (D-11) |
| Savings plan | Behavior + UX | VERIFIED (core) / INVESTIGATED (screen) | 3 / 2 | LOGIC-002, RED-002 |
| Yahoo parsing & client | Behavior + Structure | VERIFIED (parser on synthetic input) | 3; Yahoo itself unreachable (5) | LOGIC-001 unconfirmed against live data |
| Repository & persistence | Behavior + Structure | INVESTIGATED | 5 | ARC-002, ARC-004, LOGIC-008 |
| State & navigation | Structure | INVESTIGATED | 5 | ARC-001, ARC-005, ARC-006 |
| Screens | Product & UX | INVESTIGATED | 2 for 13 CI-captured states, 5 otherwise | 104-element inventory |
| Universe & brokers | Behavior + Red team | INVESTIGATED | 5 (all 62 entries checked from knowledge) | RED-003 |
| Build/CI/release | Structure + Red team | VERIFIED (signing) | 2 (3 release APK certificates read) | RED-001, SYN-002, RED-004 |

## Check matrix (final)
| Check | Owner | Status | Evidence | Rung |
|---|---|---|---|---|
| C1 Languages & layout | Product & UX | VERIFIED (English only; text fit measured with real fonts at 1.0x and 1.3x) | evidence/A04/textfit.txt | 3t |
| C2 Migration | Behavior | INVESTIGATED (no version markers; LOGIC-009 later rejected) | evidence/A03/probes_output.txt | 3 |
| C3 Backup round-trip | Behavior | INVESTIGATED (no export; Auto Backup traced) | A03 report | 5 |
| C4 Long-run simulation | Behavior | VERIFIED (seed 42, 1,304 trading days) | evidence/A03/ | 3 |
| C5 Formatting & totals | Behavior | VERIFIED partly | evidence/A03/probes_output.txt | 3/5 |
| C6 Settings x surfaces | Structure | INVESTIGATED | agents/A01_STRUCTURE.md s5 | 5 |
| C7 Owner decisions | all; enforced in synthesis | DONE (no logged decision typed DEFECT) | FINDINGS.json decision_ref | - |
| C8 Previous audit | Behavior | N/A first audit; watchlist re-checked, all 5 fixes still in place | A03 report | 5 |
| C9 Verification ladder | all | DONE, rung per area above | 00_PROJECT_MAP.md s15 | - |
| C10 Interface inventory | Product & UX (+Structure connections) | DONE, 104 elements, none unchecked | evidence/A04/interface-inventory.md | 2/5 |

Languages x screens: English only, every screen at rung 2 (captured states) or 3t (measured text) or 5; see evidence/A04/textfit.txt.

Decision page (Gate 7): PASSED. Published https://claude.ai/artifact/7rhtGwQdqmkYi6kMbGx1bN, render-checked in headless Chromium (mockups/render-check/).
