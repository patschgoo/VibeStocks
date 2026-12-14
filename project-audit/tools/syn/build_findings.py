"""Synthesis: merge agents/*.json into FINDINGS.json with priority, final_status, status_reason, clusters."""
import json, sys, os
base = sys.argv[1]
fs = []
for n in ["A01_STRUCTURE", "A03_BEHAVIOR", "A04_PRODUCT_UX", "A10_RED_TEAM"]:
    fs += json.load(open(os.path.join(base, "agents", n + ".json")))["findings"]
by = {f["id"]: f for f in fs}

C, PC, M, R = "CONFIRMED", "PARTIALLY_CONFIRMED", "MERGED", "REJECTED"
S = {  # id: (priority, status, reason)
 "RED-001": ("P0", C, "Synthesis re-read evidence/A10/apk_signing_certs.txt: v0.1.13/14/15 carry three different 'CN=Android Debug' certificates created during each CI run; app/build.gradle.kts:24-25 signs release with signingConfigs.debug since the first commit and the workflow never restores a keystore, so every release ever published has its own key. Install refusal is standard Android behaviour (not reproduced on a device). Implementation bug inside D-04: the owner chose the debug key 'so it installs without extra setup'; a key that changes every build defeats that intent. Severity kept HIGH (small data set lost, but on every update for every user). Note: Android also refuses backup restore across signing keys, so Auto Backup does not save the watchlist either (platform knowledge, rung 5)."),
 "SYN-002": ("P1", C, "Synthesis finding; workflow read in full."),
 "SYN-001": ("P2", C, "Synthesis finding; no export exists (C3), restore across keys refused (platform knowledge, rung 5)."),
 "LOGIC-001": ("P1", PC, "Mechanism confirmed in code (YahooParser.kt:53 floors UTC seconds; exchange time zone never read) and by probes on real core classes (rung 3). Trigger (Yahoo stamps 1mo bars at exchange-local midnight) not observed; supported by A10's indirect check (EUNL 'Years up 88 %' in compare.png fits the shifted years, not the true ones) and by synthesis's own knowledge of Yahoo/yfinance behaviour. Type stays SUSPECTED_DEFECT, confidence MEDIUM (the screenshot check rests on recalled index returns). P1 because it is cheap to settle (record one real response in CI) and, if true, mislabels ~40 % of the universe and the benchmark. Fix caveat: the '+12 h' shortcut is only safe for 1mo bars (daily US bars stamped ~13:30 UTC would move to the next day); prefer meta.exchangeTimezoneName + ZoneId."),
 "LOGIC-011": ("P1", C, "Test inventory confirmed (22 tests, 4 files, no Scoring test, synthetic fixture). P1 because recorded real responses are the only way to settle LOGIC-001, LOGIC-002 and RED-002."),
 "ARC-001": ("P1", C, "Synthesis re-read MainActivity.kt:89-146 (Detail replaces the tab Scaffold; tabs are a plain when) and RankingScreen.kt:90-93 (scrollToItem(0) on entry). Proven from Compose semantics, rung 5. Absorbs UX-001."),
 "UX-002": ("P1", C, "RankingViewModel.kt:66,99 confirmed: minYears=5 hides metrics.years<5 rows, search included; the added asset is unreachable without changing the History filter. Implementation bug inside D-12, not against it."),
 "UX-003": ("P1", C, "Confirmed from code: Row.error = e.message (RankingViewModel.kt:156), no screen-level state. Absorbs ARC-008 (sealed error type, crumb risk) and the 'stale since' flag from LOGIC-007. Stays DESIGN_ISSUE with D-01: the data source is the owner's; the missing failure state is not. Preventive in owner text (rung 5)."),
 "UX-004": ("P1", C, "Seen in docs/screenshots/detail.png (+22.9 %/yr above Growth / yr +24.4 %). Both numbers are right by their own definition, so DESIGN_ISSUE, not 'really broken'. decision_ref cleared: D-05 is the score formula and is not touched. Absorbs LOGIC-010."),
 "RED-002": ("P1", PC, "Code path confirmed (currency copied verbatim, YahooParser.kt:33; plan amount 25-500 in listing currency). That Yahoo reports ULVR.L/AZN.L as 'GBp' is knowledge, not observed here. Implementation gap inside D-06 (no FX is the decision; pence-vs-pounds is unit handling, not FX). P1 as part of the same parser normalisation as LOGIC-001."),
 "LOGIC-002": ("P2", PC, "Inconsistency confirmed in code (SavingsPlan.kt:25, CrashTest raw rows vs toMonthEnds). Size of the effect depends on Yahoo's extra 'live' row (A2, not observed; the builder's own KDoc says extra rows occur). Fix only after LOGIC-001 (A10: under A1 the 'prefer bar on the 1st' rule fails)."),
 "ARC-002": ("P2", C, "Confirmed in RankingViewModel.kt:186-191 and Repository.kt:22."),
 "ARC-004": ("P2", C, "Confirmed: load() has no job handle or refreshing guard; Repository.kt:49 writeText is not atomic. Absorbs LOGIC-007."),
 "ARC-005": ("P2", C, "Confirmed at MainActivity.kt:94. Severity lowered MEDIUM->LOW (A10): it misleads but nothing breaks. Recommended fix keeps the 'Rank N' label and computes it over all scored assets, so no mockup is needed. Absorbs UX-012."),
 "ARC-011": ("P2", C, "Confirmed in scripts/screenshots.sh and workflow; same cluster as RED-001 (CI never checks what it ships)."),
 "LOGIC-005": ("P2", C, "Confirmed by probe P5 with the real format calls. Text-only fix that restores the intended sign/colour; no layout change."),
 "LOGIC-006": ("P2", C, "Confirmed in PriceChart.kt:88 (no min/max in the hover branch). One-line fix."),
 "UX-005": ("P2", C, "Seen in compare.png (MSFT -67 % since 1986 beside EUNL -19 % since 2009, bold 'best' marks). DESIGN_ISSUE; the currency half is D-06 and is only labelled, not converted."),
 "UX-006": ("P2", C, "Seen in etfs-trade-republic.png ('Broker: Trade R' cut at the edge; set dropdowns look unset). DESIGN_ISSUE, D-10 kept."),
 "UX-008": ("P2", C, "Seen in home.png and ranking screenshots; widths measured with real fonts (rung 3t)."),
 "UX-013": ("P2", C, "Confirmed at DetailScreen.kt:125-129; goes with UX-002 on decision item 2."),
 "UX-014": ("P2", C, "Confirmed from code: Locale.getDefault in PriceChart.kt:84, CrashScreen/SavingsScreen month names vs Locale.US elsewhere. Owner may read German (profile, UNCONFIRMED), which would make this visible to him. Text-only fix."),
 "UX-020": ("P2", C, "Roadmap item (EUR view), not a new direction. Large effort; P2 because the UX fixes and data correctness come first."),
 "RED-004": ("P2", C, "Workflow confirmed: release (make_latest) in the build job, no concurrency group; runs 11/12 overlapped per A10's runs list."),
 "RED-005": ("P2", C, "Confirmed: daily series read only by positiveDays and the detail chart's short ranges (YahooClient.kt:27-28, MetricsCalculator.kt:30-34). Halves first-launch requests; reduces rate-limit exposure under D-01."),
 "ARC-003": ("P3", PC, "runCatching catching CancellationException is established coroutine behaviour; the stale message itself was not reproduced."),
 "ARC-006": ("P3", C, "Confirmed in RankingViewModel.kt:173-175, 204-207."),
 "ARC-007": ("P3", PC, "Evidence corrected by synthesis: app/src/main/res/values-night/colors.xml DOES exist (window_bg #000000), so 'follow phone' dark mode is fine. The flash remains only when the in-app choice differs from the phone setting (dark in app + light phone -> grey flash; light in app + dark phone -> black flash). Scope narrower; still LOW."),
 "ARC-009": ("P3", C, "Confirmed; what to remember is an owner question."),
 "ARC-010": ("P3", C, "Confirmed (settings.gradle.kts and build.gradle.kts:5-7 duplicate the check)."),
 "ARC-012": ("P3", C, "Confirmed; housekeeping."),
 "ARC-013": ("P3", C, "Confirmed; do together with LOGIC-011."),
 "ARC-014": ("P3", C, "Confirmed; tiny today."),
 "ARC-015": ("P3", C, "Confirmed; R8 part touches D-04 and is an owner question."),
 "LOGIC-003": ("P3", C, "Behaviour confirmed by probe P3; it follows D-05, so it is a cost question for the owner, not a defect."),
 "LOGIC-004": ("P3", C, "Confirmed by probe P6 and seen in detail-crash-card.png (MSFT 1999-2014 fall named 'Financial crisis'). Logged weak spot of D-11; owner question. Absorbs UX-019."),
 "LOGIC-008": ("P3", PC, "Manifest confirmed (allowBackup=true, no rules). Today restore never happens because every release has a new signing key and Android refuses restore across keys (RED-001); becomes real once RED-001 is fixed. Restore not exercised."),
 "UX-007": ("P3", C, "Seen in ranking.png; placement only, D-10 kept. On decision item 4."),
 "UX-009": ("P3", C, "Confirmed from code; candidate for a later decision page."),
 "UX-010": ("P3", C, "Opportunity; later decision page with UX-009."),
 "UX-011": ("P3", C, "Confirmed; the undo snackbar rides on decision item 2."),
 "UX-015": ("P3", C, "Confirmed; owner picks one short/long form per term."),
 "UX-016": ("P3", C, "Confirmed from code; no visual change except target size."),
 "UX-017": ("P3", C, "Contrast computed from source colours; D-08 palette is the owner's, so only small steps are proposed."),
 "UX-018": ("P3", PC, "Measured with real Space Grotesk and Roboto 2 as a stand-in for the system font; not rendered on a device."),
 "RED-003": ("P3", C, "Confirmed in Models.kt:59-63 and RankingScreen.kt:162. Implementation of D-02 for added assets ('estimated' label stays)."),
 "RED-006": ("P3", C, "Confirmed in Scoring.kt:36-44 vs DetailScreen breakdown; follows D-05; display only."),
 "UX-001": (None, M, "Merged into ARC-001: same mechanism (Detail replaces the Scaffold + scroll-to-top on entry); ARC-001 also covers the Plan tab and detail state."),
 "UX-012": (None, M, "Merged into ARC-005: same code line MainActivity.kt:94."),
 "ARC-008": (None, M, "Merged into UX-003: same missing error model; UX-003 holds the user-visible evidence. Its sealed-error type and crumb-risk text are carried into UX-003's recommendation."),
 "LOGIC-010": (None, M, "Merged into UX-004: same two growth numbers; UX-004 also covers the total-return mismatch."),
 "LOGIC-007": (None, M, "Merged into ARC-004 (refresh stacking, non-atomic write). Its 'stale since' flag moved to UX-003."),
 "UX-019": (None, M, "Merged into LOGIC-004 (synthesis): same function CrashTest.name and same decision D-11; UX-019 is the visible MSFT example."),
 "LOGIC-009": (None, R, "Rejected as unreachable: old custom-asset data can only reach the current code through an in-place upgrade, and no in-place upgrade has ever been possible because every release is signed with a new key (RED-001; build config unchanged since 1dedb72, no keystore restored in CI); backup restore across keys is also refused. Once RED-001 is fixed, users start from a fresh install. The lesson (no prefs version marker) is kept in RC-05 and C2."),
}
merged_into = {"UX-001": "ARC-001", "UX-012": "ARC-005", "ARC-008": "UX-003", "LOGIC-010": "UX-004", "LOGIC-007": "ARC-004", "UX-019": "LOGIC-004"}

syn = [
 {"id": "SYN-001", "agent": "SYN", "title": "No way to carry the watchlist and added assets across a reinstall, and the RED-001 fix itself needs one last uninstall",
  "type": "RISK", "severity": "MEDIUM", "confidence": "MEDIUM",
  "locations": [{"path": "app/src/main/java/com/vibestocks/app/data/Repository.kt", "symbol": "watchlist / customAssets", "lines": "26-66"}, {"path": "app/src/main/AndroidManifest.xml", "symbol": "allowBackup", "lines": "7"}],
  "evidence": "There is no export/import (C3). Auto Backup is on, but Android refuses to restore data into an app signed with a different key, and every release so far has its own key (RED-001). The old debug keystores lived on throw-away CI runners and are gone, so a stable key cannot match any installed copy: every current user must uninstall once more when the stable key ships.",
  "problem": "Users lose their watchlist and added assets on every update today, and once more on the fix release. Nothing in the release notes warns them.",
  "root_cause": "RC-01: release identity was never designed; the app persists user data but has no way out.",
  "recommendation": "Ship the stable key (RED-001) soon, while the user base is tiny, and say in that release's notes: 'Last time: uninstall the old version first; your watchlist will need re-adding.' Optional later: a 'Copy watchlist' / 'Paste watchlist' text pair in Settings (needs mockup).",
  "expected_benefit": "Users know what will happen; after the switch, updates keep their data.",
  "effort": "S", "regression_risk": "None (release-notes text); export feature would need its own tests.",
  "verification": "After the stable-key release, install vN, star two assets, install vN+1 over it: stars kept.",
  "related": ["RED-001", "LOGIC-008", "RC-01"], "mockups": [], "decision_ref": "D-04"},
 {"id": "SYN-002", "agent": "SYN", "title": "CI never installs a new build over the previous one, so update breakage cannot be caught",
  "type": "RISK", "severity": "MEDIUM", "confidence": "HIGH",
  "locations": [{"path": ".github/workflows/android.yml", "symbol": "screenshots job", "lines": "50-83"}, {"path": "scripts/screenshots.sh", "symbol": "install", "lines": "1-30"}],
  "evidence": "The only place the APK runs is the emulator screenshot job, which installs the new APK onto a fresh emulator. No step downloads the previous release and runs 'adb install -r' over it, which is exactly the path RED-001 breaks. The release is already published before that job runs (RED-004).",
  "problem": "An update that refuses to install (signing, versionCode reset after a workflow rename, minSdk change) ships as 'latest' without any signal.",
  "root_cause": "RC-01.",
  "recommendation": "In the emulator job: download the latest published release APK (gh release download), install it, then 'adb install -r' the new APK and fail the job on INSTALL_FAILED_UPDATE_INCOMPATIBLE. Together with RED-004, publish the release only after this passes.",
  "expected_benefit": "Every future update is proven to install over the previous one.",
  "effort": "S", "regression_risk": "First run after the key switch must skip the check once (old key differs by design).",
  "verification": "Temporarily sign with a throw-away key in a branch run: job must fail.",
  "related": ["RED-001", "RED-004", "ARC-011", "RC-01"], "mockups": [], "decision_ref": "D-03"},
]
for f in syn: fs.append(f); by[f["id"]] = f

# field corrections
by["ARC-005"]["severity"] = "LOW"
by["UX-004"]["decision_ref"] = None
by["ARC-007"]["evidence"] += " [SYNTHESIS CORRECTION: values-night/colors.xml exists with window_bg #000000, so the flash happens only when the in-app theme differs from the phone's setting.]"
by["UX-003"]["recommendation"] += " (From ARC-008: map exceptions in Repository to a small sealed type: Offline, RateLimited, NotFound, SourceChanged. From LOGIC-007: carry 'stale since <date>' into Row.)"
by["LOGIC-001"]["recommendation"] += " [SYNTHESIS: the '+12 h' shortcut is safe only for 1mo bars; daily bars must not get it. Prefer meta.exchangeTimezoneName with ZoneId (DST-correct, fixes London collisions).]"

clusters = [
 {"id": "RC-01", "title": "Release identity and the update path were never designed", "finding_ids": ["RED-001", "SYN-001", "SYN-002", "RED-004", "ARC-011", "LOGIC-008", "ARC-015"],
  "fundamental_fix": "One stable signing key stored as a repo secret; CI proves the new APK installs over the previous release and launches before the release is marked latest; one concurrency group.",
  "fixes_made_unnecessary": ["Per-release uninstall instructions", "Any export feature built only to survive updates (SYN-001 export becomes optional)"]},
 {"id": "RC-02", "title": "Yahoo data is not normalised at the boundary", "finding_ids": ["LOGIC-001", "LOGIC-002", "RED-002", "LOGIC-011"],
  "fundamental_fix": "One normalisation step in YahooParser/Repository: exchange-local dates, one point per month, major currency units (GBp->GBP), outlier guard; checked against real responses recorded from a CI runner.",
  "fixes_made_unnecessary": ["Separate toMonthEnds calls in SavingsPlan/CrashTest/Compare/Sparkline", "A03's 'prefer the bar dated on the 1st' heuristic", "Per-screen currency workarounds for London listings"]},
 {"id": "RC-03", "title": "No load and error model between network and screens", "finding_ids": ["UX-003", "ARC-008", "ARC-004", "LOGIC-007", "ARC-003", "RED-005", "ARC-014"],
  "fundamental_fix": "A small load controller in the ViewModel: one running job, typed errors, counts (loaded/failed/stale), data age; daily series fetched lazily for the detail page.",
  "fixes_made_unnecessary": ["Per-row raw error strings", "Separate refresh-guard and progress-bar patches", "Ad-hoc cancellation fixes in search"]},
 {"id": "RC-04", "title": "Navigation by swapping composables, with Ranking filters as hidden global state", "finding_ids": ["ARC-001", "UX-001", "ARC-005", "UX-012", "ARC-009", "UX-006", "UX-007", "UX-002"],
  "fundamental_fix": "Keep tabs alive with a SaveableStateHolder (Detail drawn over them); rank computed independently of filters; filters visible and resettable on the Ranking tab only; decide which filters persist.",
  "fixes_made_unnecessary": ["Separate scroll-restore hacks", "Relabelling the rank", "Plan tab state workarounds"]},
 {"id": "RC-05", "title": "User-added assets are a second-class copy of the curated model", "finding_ids": ["ARC-002", "ARC-006", "UX-002", "UX-011", "UX-013", "RED-003", "LOGIC-009"],
  "fundamental_fix": "One add/remove use case: dedupe against curated symbols, derive region/segment from the exchange suffix, open the new asset, clean watchlist/compare on remove (with undo), add a prefs version key.",
  "fixes_made_unnecessary": ["Separate dedupe, compare-cleanup and broker-segment patches"]},
 {"id": "RC-06", "title": "No single place for wording, number formats and brand constants", "finding_ids": ["UX-004", "LOGIC-010", "UX-014", "UX-015", "LOGIC-005", "ARC-012", "ARC-013", "UX-017", "UX-018", "UX-016"],
  "fundamental_fix": "One Format/Glossary/Brand module (formatting in core so it is unit-tested; Locale.US everywhere while the UI is English; one string per glossary term; colours from Theme only).",
  "fixes_made_unnecessary": ["Screen-by-screen locale and sign fixes", "Duplicate colour literals and disclaimer strings"]},
]
cid = {}
for c in clusters:
    for i in c["finding_ids"]: cid.setdefault(i, []).append(c["id"])

out = []
for f in fs:
    p, st, why = S[f["id"]]
    f["priority"], f["final_status"], f["status_reason"] = p, st, why
    if f["id"] in merged_into:
        f["merged_into"] = merged_into[f["id"]]
    rel = list(f.get("related") or [])
    for c in cid.get(f["id"], []):
        if c not in rel: rel.append(c)
    if f["id"] in merged_into and merged_into[f["id"]] not in rel: rel.append(merged_into[f["id"]])
    f["related"] = rel
    f.setdefault("mockups", [])
    out.append(f)
missing = [i for i in by if i not in S]
assert not missing, missing
ids = set(by) | {c["id"] for c in clusters}
for f in out:
    bad = [r for r in f["related"] if r not in ids]
    if bad:
        print("dropping unresolved related refs", f["id"], bad)
        f["related"] = [r for r in f["related"] if r in ids]
order = {"P0": 0, "P1": 1, "P2": 2, "P3": 3, None: 4}
out.sort(key=lambda f: (order[f["priority"]], f["id"]))
json.dump({"audit_version": 6, "baseline_commit": "8d483cb", "findings": out, "clusters": clusters},
          open(os.path.join(base, "FINDINGS.json"), "w"), indent=2, ensure_ascii=False)
from collections import Counter
print(Counter(f["priority"] for f in out), Counter(f["final_status"] for f in out), len(out))
for f in out: print(f["priority"], f["id"], f["type"], f["severity"], f["final_status"], f["title"][:80])
