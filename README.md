# VibeStocks

An Android app that ranks stocks and ETFs by **steady long-term growth**: how fast they grew, and how
reliably they went up across days, months, years and 5-year periods, including how deep they fell in
crises and how long they took to recover.

> Display only. Not financial advice. Past performance does not predict future returns.

**[Download the latest APK](https://github.com/patschgoo/VibeStocks/releases/latest)**

| Ranking | ETFs at Trade Republic | Detail | Calendar years |
| --- | --- | --- | --- |
| ![Ranking](docs/screenshots/ranking.png) | ![ETFs filtered by Trade Republic](docs/screenshots/etfs-trade-republic.png) | ![Detail](docs/screenshots/detail.png) | ![Calendar years](docs/screenshots/detail-years.png) |

_Screenshots are taken automatically in an emulator with live data for every release._

## What you see

- **Ranked list** of ~60 curated stocks and ETFs (US and European large caps, popular UCITS ETFs, a few
  US-listed ETFs for comparison), with a 0–100 score.
- **Sort** by score, growth per year, % positive years, % positive 5-year periods, % positive months,
  steadiness, smallest max drop, fastest recovery or history length.
- **Filter** by Stocks / ETFs, by broker (Trade Republic, Scalable Capital, US broker only), by minimum
  history length, and by search (name, symbol, ISIN).
- **Detail page** per asset: log-scale price chart, all metrics, score breakdown and a bar for every
  calendar year.
- **Add your own** symbol (any Yahoo Finance symbol) with the brokers you know it's on.

## How the score works

| Part | Points | Measure |
| --- | --- | --- |
| Growth | 30 | CAGR (dividends reinvested). 0 %/yr = 0, 15 %/yr or more = full |
| Steadiness | 20 | R² of a straight-line fit to the log price: 1.0 = perfectly steady compounding |
| Positive years | 15 | Share of full calendar years that ended positive |
| Positive 5-year periods | 15 | Share of all rolling 5-year windows that ended positive |
| Positive months | 10 | 50 % = 0, 75 % or more = full |
| Max drop | 10 | 0 % drop = full, 60 % drop or worse = 0 |

Histories under 10 years are scaled down a little (×0.85 at 2 years up to ×1.0 at 10 years), because a
short track record proves less. Assets with under 2 years of data are not scored. The logic lives in
[`core/`](core/src/main/kotlin/com/vibestocks/core) and is unit tested.

## Data source and its limits

Prices come from **Yahoo Finance's public chart endpoint** (free, no API key):

- Monthly adjusted closes over the full history (for growth, years, months, 5-year windows, drops)
  plus daily closes for the last 5 years (for % positive days).
- It is **unofficial**: no guarantee, it can rate-limit or change without notice. The app caches each
  asset for 24 hours and falls back to cached data when offline.
- End-of-day only, in each listing's own currency (a US stock in USD, a Xetra ETF in EUR). Currency
  moves are not included.
- UCITS ETFs often have only 10–15 years of history; US stocks go back decades. Compare with the
  history filter in mind.
- Max drop and recovery use monthly closes, so short intra-month dips are smoothed out.

## Broker availability (approximate)

Trade Republic and Scalable Capital don't publish a machine-readable instrument list. Availability is
a **hand-curated flag per asset** in [`app/src/main/assets/assets.json`](app/src/main/assets/assets.json):
large-cap stocks and UCITS ETFs are marked as available at both; US-domiciled ETFs (SPY, QQQ, …) are
marked "US broker only", since EU retail brokers usually can't sell them (no PRIIPs KID). Always
confirm in the broker's own app. ISINs are listed for convenience and should also be double-checked.

## Build

- **Download**: every push to `main` publishes a new version on the
  [Releases page](https://github.com/patschgoo/VibeStocks/releases/latest) with the APK attached.
  Open it on your phone and install (allow installs from unknown sources).
- **Locally**: open in Android Studio, or run `./gradlew :app:assembleRelease` with an Android SDK.
  `./gradlew :core:test` runs the scoring tests without an Android SDK.

Stack: Kotlin, Jetpack Compose (Material 3), OkHttp, kotlinx.serialization. minSdk 26 (Android 8).
