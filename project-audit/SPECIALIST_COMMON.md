# Common brief for every specialist (from the orchestrator)

- Repository (read-only): /home/claude/audit-run (git worktree of patschgoo/VibeStocks at baseline 8d483cb). Never modify anything outside /home/claude/audit-run/project-audit/. Do not commit, push, or touch git state. No network calls to Yahoo or GitHub writes.
- Audit pack: project-audit/AUDIT_PACK_V6.md. Read sections 00 (finding schema), 02 (your template), 04 (handoff), and the checks you own in 08. The finding schema and JSON format in 00 are mandatory. Leave priority/final_status/status_reason null. Validate your JSON with `python3 -m json.tool FILE > /dev/null`.
- Read project-audit/00_OWNER_PROFILE.md (decision log D-01..D-13 — a logged decision is never a DEFECT; set decision_ref) and 00_PROJECT_MAP.md first.
- Environment limits: no Android SDK (dl.google.com blocked), no emulator, no Yahoo access. `./gradlew :core:test` in /home/claude/audit-run may work if Maven Central is not rate-limiting (it returned HTTP 429 earlier; try at most twice, with `timeout 400`). CI run 15 at e66abc1 passed :core:test and built the APK. You may write small throwaway JVM/Kotlin or Python scripts under project-audit/tools/ — if gradle works, a test-scope Kotlin file can't be added to the repo, so prefer reasoning + Python re-implementation ONLY as a cross-check, clearly labelled (pack: a re-implementation proves nothing about the product by itself).
- CI emulator screenshots of the real app (Pixel 6, live data, v0.1.15) are in docs/screenshots/*.png — you can view them with the Read tool; that counts as "seen in the app" only for exactly those states.
- Verification rungs (C9): 1 device, 2 CI build installed, 3 tests/logic run locally, 4 headless render, 5 source only. Name the rung you reached per area; never overstate.
- Impact over quantity. No padding. Each finding needs evidence another engineer can check (file:line).
- Owner rule: any UI change needs a mockup the owner picks first — so recommendations that change UI must say "needs mockup". Don't invent new product directions without rationale.
- Your final message is your handoff (section 04 contents), concise (under ~700 words).
