# 07 — Feature recommendations

Ranked by value for the product the owner chose (D-05: a long-term screener, display only). Only roadmap items or direct consequences of findings appear here; no new product direction is invented. Every feature with UI needs a mockup the owner picks first.

| Rank | Feature | Why | Source | Effort | Prerequisite |
|---|---|---|---|---|---|
| 1 | **EUR view** (convert non-EUR histories with ECB reference rates; Savings plan and Compare first) | The target user saves in EUR (UCITS focus, 27 EU brokers). Today "150" means USD for Visa and EUR for EUNL, and Compare mixes both without a unit. | Roadmap; UX-020; D-06 | L | Data normalisation (RC-02), fair Compare (item 5) |
| 2 | **"Prices from <date>" status + retry** | Cheap trust. It also makes the unofficial source's failures visible (D-01). | UX-003 (item 3) | S–M | Load controller (RC-03) |
| 3 | **MSCI World benchmark line on the Detail chart** | The crash test already uses EUNL.DE. A line on the chart answers "better than just the index?" | Roadmap; UX-010 | M | Lazy daily data (RED-005) so the extra series costs nothing at startup |
| 4 | **Detail shortcuts: Compare / Savings plan** | Removes a five-step detour. | UX-010 | S | Later decision page |
| 5 | **ETF facts (TER, distribution)** | Cost matters as much as growth over 20 years. | Roadmap | M | Curated field in `assets.json` (no new source) |
| 6 | **Copy / paste watchlist** (plain text in Settings) | A safety net for reinstalling or a new phone. Optional once the stable key ships. | SYN-001 | S | — |

**Not recommended now:**
- A bigger universe via a nightly file (roadmap). Wait until loading is lazy and errors are typed. Ten times the assets on an unofficial endpoint (D-01) multiplies the rate-limit failures.
- A portfolio tracker (roadmap). It moves the app toward a trading/portfolio app, away from D-05. That is the owner's call, and it is not blocked by anything here.
