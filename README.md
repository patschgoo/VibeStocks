# VibeStocks

An Android app that ranks stocks and ETFs by **steady long-term growth**: how fast they grew, and how
reliably they went up across days, months, years and 5-year periods, including how deep they fell in
crises and how long they took to recover.

> Display only. Not financial advice. Past performance does not predict future returns.

**[Download the latest APK](https://github.com/patschgoo/VibeStocks/releases/latest)**

| Home | Ranking | Detail | Compare | Savings plan | Crash test | Broker fees |
| --- | --- | --- | --- | --- | --- | --- |
| ![Home with watchlist and collections](docs/screenshots/home.png) | ![Ranking](docs/screenshots/ranking.png) | ![Detail](docs/screenshots/detail.png) | ![Compare screen](docs/screenshots/compare.png) | ![Savings plan](docs/screenshots/savings-plan.png) | ![Crash test](docs/screenshots/crash-test.png) | ![Brokers ranked by what one order costs](docs/screenshots/broker-fees.png) |

| ETFs at Trade Republic | Fee bar for the picked broker | Sorted by dividend yield | Dividend card | Crash test card | Compare two dates | Calendar years | Every month | Dark mode | Dark detail |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| ![ETFs filtered by Trade Republic](docs/screenshots/etfs-trade-republic.png) | ![Trade Republic's fees above the tabs](docs/screenshots/broker-fee-bar.png) | ![Ranking sorted by dividend yield](docs/screenshots/dividends-ranking.png) | ![Dividend card on Coca-Cola's page](docs/screenshots/dividends-detail.png) | ![Crash test card on the detail page](docs/screenshots/detail-crash-card.png) | ![Two dates compared on the chart](docs/screenshots/detail-compare.png) | ![Calendar years](docs/screenshots/detail-years.png) | ![Month-by-month table](docs/screenshots/detail-months.png) | ![Ranking in dark mode](docs/screenshots/ranking-dark.png) | ![Detail in dark mode](docs/screenshots/detail-dark.png) |

_Screenshots are taken automatically in an emulator with live data for every release._

## What you see

- **Home**: your watchlist as cards and six ready-made collections (never lost over 5 years, smoothest
  ride, quick to bounce back, shallow dips, steady dividend payers that raised their payout 10+ years in a
  row, and high dividends of 3 % or more). The same collections are one-tap chips above the ranking.
- **Ranked list** of ~60 curated stocks and ETFs (US and European large caps, popular UCITS ETFs, a few
  US-listed ETFs for comparison), with a 0–100 score. Two list styles in the settings: cards with a
  5-year mini chart and a score ring, or classic rows with every key figure in one line. Every row shows
  the dividend yield ("2.9 % div"), or "Reinvests" for funds that keep their income (Acc) and "No dividend"
  for stocks that pay none.
- **Sort** by score, growth per year, % positive years, % positive 5-year periods, % positive months,
  steadiness, smallest max drop, fastest recovery, history length, dividend yield or dividend growth.
  Sorted by dividends, the assets that pay nothing follow at the end under "Don't pay out".
- **Filter** by Stocks / ETFs, by one of 27 brokers, by your watchlist, by minimum history length, and
  by search (name, symbol, ISIN). Filters that are on are drawn dark, a line shows how many assets are
  shown, and Reset brings back the full list. Share classes (Acc, Dist, US-listed) show as small tags.
- **Broker fees**: the broker menu shows what a 1,000 € order costs at each broker and its savings plan
  fee, so you can compare while choosing. Once a broker is picked, a slim bar above the tabs keeps its
  fees in view; tap it (or Settings → Compare broker fees) for every broker ranked by what one order
  costs, switchable between 500 €, 1,000 € and 5,000 €, with savings plan, custody and the main catch.
- **Detail page** per asset:
  - interactive price chart (1M, 6M, 1Y, 3Y, 5Y, 10Y, Max): drag to read the price on any date, tap two
    dates to see the change between them (and per year). It starts on "With dividends", so its growth
    per year matches the Growth / yr tile; "Price" is one tap away
  - a dividend card: yield, cash per share over the last 12 months, how often it pays, how many years
    in a row it raised the payout, a bar per year for the last 10 years with the payout growth, and how
    much of the growth per year came from the price and how much from dividends
  - a crash test card: how far below its last high it was over time, and the deepest crises in one
    line each
  - all metrics and the score breakdown
  - a bar for every calendar year and a month-by-month table (every month of every year, color-coded)
  - where to buy it (estimated), cheapest broker first with the fee for a 1,000 € order
- **Watchlist**: star any asset, then filter the ranking to your stars.
- **Compare**: two to four stocks or ETFs side by side, as growth of the same 1,000 from a common start
  and a table that marks the best value in each row. The table uses the common period by default (switch
  to full history), and amounts show their currency.
- **Savings plan**: what a monthly amount over 5 to 20 years would have become on the real price history,
  with the hardest moment and how many months you were below what you paid in.
- **Crash test**: every fall of 15 % or more from a high, named by crisis (dot-com bubble, financial
  crisis, Covid crash, …), with how deep it went, how the MSCI World did over the same months and how
  long the way back took. Opens from the card on the detail page.
- **Dark mode** with a pure black background: follows your phone's setting, or switch it yourself with
  the sun/moon button at the top. The app remembers your choice.
- **Add anything**: search Yahoo Finance by name, symbol or ISIN and add the stock or ETF to the ranking.
  Its page opens right away; under 2 years of history it shows the chart with a "not scored yet" note.
  Adding and removing can be undone.
- **Offline and loading status**: a card on Home and Ranking shows loading progress, or how many assets
  couldn't load (by name, when only a few did) and the date of the saved prices, with Retry. Each failed
  row says why (for example "Couldn't load: HTTP 404"), and failures are logged under the tag `VibeStocks`. A first start without internet gets its
  own screen.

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
  asset for 24 hours and falls back to cached data when offline. Busy replies (429, 5xx) and timeouts are
  retried up to 3 times; if the daily series fails, the asset still loads from its monthly prices.
- End-of-day only, in each listing's own currency (a US stock in USD, a Xetra ETF in EUR). Currency
  moves are not included. London listings, which Yahoo quotes in pence, are shown in pounds.
- Each price is dated in its exchange's own time zone, so a Xetra or Tokyo month is not shifted into
  the month before.
- UCITS ETFs often have only 10–15 years of history; US stocks go back decades. Compare with the
  history filter in mind.
- Roche: its old non-voting shares (ROG.SW) stopped trading on 16 March 2026 and Yahoo no longer serves
  them. Their successor, the participation certificate ROP.SW, has too little history to score, so the
  app tracks the bearer share RO.SW (same company, long history).
- Max drop and recovery use monthly closes, so short intra-month dips are smoothed out.
- Dividends come with the same download (each cash payment per share, adjusted for splits). Yield = what
  was paid over the last 12 months divided by the latest price. "Raised in a row" compares the typical
  payment of each calendar year with the year before, so a payment that slips into January doesn't
  count as a cut. One-off special dividends (over 3x the usual payment) are left out, and the payout
  growth starts at the first year Yahoo lists in full. Withholding tax is not taken off.

## Broker availability (estimated)

Brokers like Trade Republic or Scalable Capital don't publish a machine-readable instrument list. So
each of the 27 brokers in [`assets.json`](app/src/main/assets/assets.json) lists the **segments** it
generally offers: US stocks, European stocks, UCITS ETFs, US-domiciled ETFs. An asset counts as
available when its segment is covered. Some brokers (eToro, Revolut, N26, Bitpanda, XTB) only offer a
selection, which the app marks. US-domiciled ETFs (SPY, QQQ, …) only show up at US brokers, since EU
retail brokers usually can't sell them (no PRIIPs KID).

Included: Trade Republic, Scalable Capital, finanzen.net zero, Smartbroker+, comdirect, Consorsbank, ING,
DKB, flatex, onvista bank (closed, shown greyed out), maxblue, S Broker, 1822direkt, Baader Bank, DEGIRO, Interactive Brokers,
LYNX, Saxo, Trading 212, XTB, Freedom24, eToro, Revolut, N26, Bitpanda, Robinhood (EU) and US brokers.
Always confirm in the broker's own app. ISINs are listed for convenience and should also be checked.

### Broker fees

Each broker in `assets.json` also has its fees, looked up by hand on **15 Dec 2026** (`feesChecked`) from
broker price lists and comparison sites (finalarm.de, capitalo.de, BrokerChooser and others). They are
for a buy order of a German or EU stock or ETF on the broker's usual exchange: a flat fee, a percentage
with minimum and maximum, a different fee for small orders, or a stepped price list (DKB). Spreads,
currency exchange on US stocks and some exchange fees come on top and are named in each broker's note.
Fees change a few times a year (the EU ban on payment for order flow moved several in summer 2026), so
check the broker's price list before opening an account.

## Roadmap

Next up: an MSCI World benchmark line on the chart and an EUR view for US stocks. Later: a much bigger ranked universe (S&P 500, DAX,
STOXX 600, ~300 ETFs) via a nightly ranking file, ETF facts (TER, size), sectors, and a
simple portfolio tracker.

## Build

- **Updates inside the app**: the app checks the Releases page when it opens. A card on Home (and the
  Settings dialog) says when a new version is ready; one tap downloads and installs it. On Android 12+
  it installs without Android's installer screen (the first in-app update still asks once; older phones
  confirm each time). The app restarts and says "Updated to …".
- **Download**: every push to `main` publishes a new version on the
  [Releases page](https://github.com/patschgoo/VibeStocks/releases/latest) with the APK attached.
  Open it on your phone and install (allow installs from unknown sources). Releases are meant to be
  signed with one fixed key, so a new version installs over the old one and keeps your watchlist and
  added assets. (Versions up to 0.1.17 used a different key each time: going from one of those to a
  newer version needs one last uninstall.)
- **Signing**: CI signs with the release key from the `RELEASE_KEYSTORE_B64` and `RELEASE_KEY_PASSWORD`
  repository secrets. Without them it falls back to a throwaway debug key and warns.
- **Locally**: open in Android Studio, or run `./gradlew :app:assembleRelease` with an Android SDK.
  `./gradlew :core:test` runs the scoring tests without an Android SDK.

Stack: Kotlin, Jetpack Compose (Material 3), OkHttp, kotlinx.serialization. minSdk 26 (Android 8).
Titles and big numbers use [Space Grotesk](https://github.com/floriankarsten/space-grotesk)
([SIL Open Font License](docs/licenses/SpaceGrotesk-OFL.txt)).
