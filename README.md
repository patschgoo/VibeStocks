<p align="center">
  <img src="docs/readme/banner.png" alt="VibeStocks: stocks and ETFs ranked by steady long-term growth" width="100%">
</p>

<p align="center">
  <a href="https://github.com/patschgoo/VibeStocks/releases/latest"><img src="https://img.shields.io/github/v/release/patschgoo/VibeStocks?label=download&color=3ddc97&labelColor=0e131c&style=for-the-badge" alt="Latest release"></a>
  <a href="https://github.com/patschgoo/VibeStocks/actions/workflows/android.yml"><img src="https://img.shields.io/github/actions/workflow/status/patschgoo/VibeStocks/android.yml?branch=main&label=build&labelColor=0e131c&style=for-the-badge" alt="Build"></a>
  <img src="https://img.shields.io/badge/Android-8%2B-3ddc97?labelColor=0e131c&style=for-the-badge&logo=android&logoColor=white" alt="Android 8+">
  <img src="https://img.shields.io/badge/Kotlin-Compose-9db0ff?labelColor=0e131c&style=for-the-badge&logo=kotlin&logoColor=white" alt="Kotlin + Jetpack Compose">
</p>

<table>
<tr>
<td width="300" align="center" valign="top">
  <img src="docs/screenshots/demo.gif" width="280" alt="Short demo: scrolling the ranking, opening an ETF, reading the chart, switching tabs">
</td>
<td valign="top">

### Find the steady growers

VibeStocks ranks **thousands of stocks and ETFs**, every ETF and nearly every share you can buy on
Xetra plus the US market, and anything you add, by **how fast and how reliably they grew**: up years, up months, every 5-year period, how deep they fell in crises and how
long the way back took. One score from 0 to 100, explained point by point.

- **Ranking** of thousands, with a score ring, 5-year mini chart and share price per asset. The whole page scrolls; a small scroll up brings search and filters back, and ↑ (or tapping Ranking again) jumps to the top
- **Price filter**: only shares up to, say, 50 € (with a reminder that savings plans buy fractions)
- **Detail page**: drag the chart (a bright marker, the rest greys out), compare two dates (the stretch between them is shaded), every year and month
- **Crash test**: each fall of 15 % or more, named (dot-com, 2008, Covid, …)
- **Dividends**: yield, payout growth, years raised in a row
- **Compare** up to four, side by side from the same start
- **Savings plan**: what a monthly amount would have become
- **Broker fees** for 27 brokers, and where each asset is available
- **Help built in**: a ? on Home, ⓘ next to every number, welcome pages on the first start
- **Analysts, earnings and news** on every stock: Buy/Hold/Sell counts, the average 12-month target with its range, how the mood changed and the latest up- and downgrades; the next results date, expected vs actual profit for the last 4 quarters and the forecast for the next 2 and the full years; English (Yahoo) or German (Google News) headlines
- **Hype check**: a % that lights up when a price runs far ahead of its usual pace and of the business behind it (6-month run-up, distance above its long-term average, trading volume, price vs sales, analysts' target, headline buzz). Red “Hype” tags in the ranking, and Filters → Hide hyped stocks
- **Outlook** out of 100: analysts' profit and sales forecasts, past beats, their mood and target, and the mood of recent headlines, honestly labelled as a summary, not a chance. Score, Hype and Outlook sit as three overlapping rings at the top of each stock's page
- **Coming up**: results with the profit forecast, dividend days, and deal or legal headlines of the last 30 days; every headline tagged Deal, Results, Legal or Product with a good/bad dot
- **Trend**: long term (price vs its 200-day average, 12 months vs the MSCI World) and, one tap away, short term (5 days, RSI, buy/sell pressure) with a plain warning
- **ETF holdings**: the biggest holdings on the page, and a What's inside screen with companies and sectors
- **Results dates** on watchlist cards and ranking rows (US companies from Nasdaq's earnings calendar every night)
- **Gold, crypto, currencies**: commodity ETCs (Xetra-Gold and co.), Bitcoin and Ether, the dollar, pound, franc and yen in euros, all scored and mixed into the ranking, each with its own chip and an honest warning
- **No derivatives**: leveraged, short and knock-out products are never ranked; search marks them red and says why
- **Beginner-friendly words**: “Pays out” instead of Dist, “Reinvests” instead of Acc, plain labels
  like “Deepest fall”; tap any underlined word or tag for what it means, or browse **Words explained**
  (38 words, from ISIN and .DE to TER and Class A vs C). A **Good to know** card on each page has tips
  that fit it, e.g. Alphabet Class A or C, Acc vs Dist and taxes, prices in dollars
- **Dark mode**, watchlist, offline cache, in-app updates

**[⬇ Download the latest APK](https://github.com/patschgoo/VibeStocks/releases/latest)**

<sub>Display only. Not financial advice. Past performance does not predict future returns.</sub>

</td>
</tr>
</table>

## Screenshots

<table>
<tr>
<td align="center" width="25%"><img src="docs/screenshots/home.png" width="200" alt="Home: watchlist and collections"><br><sub>Home: watchlist and collections</sub></td>
<td align="center" width="25%"><img src="docs/screenshots/ranking-dark.png" width="200" alt="Ranking with score rings"><br><sub>Ranking with score rings</sub></td>
<td align="center" width="25%"><img src="docs/screenshots/detail.png" width="200" alt="Detail: chart you can drag"><br><sub>Detail: chart you can drag</sub></td>
<td align="center" width="25%"><img src="docs/screenshots/detail-crash-card.png" width="200" alt="Crash test card"><br><sub>Crash test card</sub></td>
</tr>
<tr>
<td align="center" width="25%"><img src="docs/screenshots/compare.png" width="200" alt="Compare up to four"><br><sub>Compare up to four</sub></td>
<td align="center" width="25%"><img src="docs/screenshots/savings-plan.png" width="200" alt="Savings plan on real prices"><br><sub>Savings plan on real prices</sub></td>
<td align="center" width="25%"><img src="docs/screenshots/crash-test.png" width="200" alt="Every crash, named"><br><sub>Every crash, named</sub></td>
<td align="center" width="25%"><img src="docs/screenshots/broker-fees.png" width="200" alt="Brokers ranked by cost"><br><sub>Brokers ranked by cost</sub></td>
</tr>
<tr>
<td align="center" width="25%"><img src="docs/screenshots/dividends-ranking.png" width="200" alt="Sorted by dividend yield"><br><sub>Sorted by dividend yield</sub></td>
<td align="center" width="25%"><img src="docs/screenshots/dividends-detail.png" width="200" alt="Dividend card"><br><sub>Dividend card</sub></td>
<td align="center" width="25%"><img src="docs/screenshots/detail-years.png" width="200" alt="Every calendar year"><br><sub>Every calendar year</sub></td>
<td align="center" width="25%"><img src="docs/screenshots/detail-months.png" width="200" alt="Every month, color-coded"><br><sub>Every month, color-coded</sub></td>
</tr>
<tr>
<td align="center" width="25%"><img src="docs/screenshots/etfs-trade-republic.png" width="200" alt="ETFs at Trade Republic"><br><sub>ETFs at Trade Republic</sub></td>
<td align="center" width="25%"><img src="docs/screenshots/broker-fee-bar.png" width="200" alt="Fee bar for your broker"><br><sub>Fee bar for your broker</sub></td>
<td align="center" width="25%"><img src="docs/screenshots/welcome.png" width="200" alt="Welcome pages on the first start"><br><sub>Welcome on the first start</sub></td>
<td align="center" width="25%"><img src="docs/screenshots/help.png" width="200" alt="Help: topics and common questions"><br><sub>Help: topics and questions</sub></td>
</tr>
<tr>
<td align="center" width="25%"><img src="docs/screenshots/explain.png" width="200" alt="Tap ⓘ to see what a number means"><br><sub>Tap ⓘ: what a number means</sub></td>
<td align="center" width="25%"><img src="docs/screenshots/ranking.png" width="200" alt="Light mode"><br><sub>Light mode</sub></td>
<td align="center" width="25%"><img src="docs/screenshots/detail-light.png" width="200" alt="Light detail page"><br><sub>Light detail page</sub></td>
<td align="center" width="25%"><img src="docs/screenshots/price-filter.png" width="200" alt="Only shares up to 50 euros"><br><sub>Shares up to 50 €</sub></td>
</tr>
<tr>
<td align="center" width="25%"><img src="docs/screenshots/price-sheet.png" width="200" alt="Price filter with a slider"><br><sub>Price filter</sub></td>
<td align="center" width="25%"><img src="docs/screenshots/words.png" width="200" alt="Words explained: a plain-language word list"><br><sub>Words explained</sub></td>
<td align="center" width="25%"><img src="docs/screenshots/word.png" width="200" alt="Tap a tag like Pays out for its meaning"><br><sub>Tap a word for its meaning</sub></td>
<td align="center" width="25%"><img src="docs/screenshots/tips.png" width="200" alt="Good to know: tips for this stock"><br><sub>Good to know: tips</sub></td>
</tr>
<tr>
<td align="center" width="25%"><img src="docs/screenshots/commodities.png" width="200" alt="Commodities: gold, silver and futures-based ETCs"><br><sub>Commodities</sub></td>
<td align="center" width="25%"><img src="docs/screenshots/crypto-detail.png" width="200" alt="Bitcoin with its risk card"><br><sub>Bitcoin, with a risk card</sub></td>
<td align="center" width="25%"><img src="docs/screenshots/detail-analysts.png" width="200" alt="Analysts: ratings and price targets"><br><sub>Analysts</sub></td>
<td align="center" width="25%"><img src="docs/screenshots/detail-earnings.png" width="200" alt="Earnings: expected vs actual"><br><sub>Earnings</sub></td>
</tr>
<tr>
<td align="center" width="25%"><img src="docs/screenshots/detail-news.png" width="200" alt="News in English or German"><br><sub>News</sub></td>
<td align="center" width="25%"><img src="docs/screenshots/detail-trend.png" width="200" alt="Long and short term trend"><br><sub>Trend</sub></td>
<td align="center" width="25%"><img src="docs/screenshots/etf-inside.png" width="200" alt="What's inside an ETF"><br><sub>What's inside an ETF</sub></td>
<td align="center" width="25%"><img src="docs/screenshots/search-young.png" width="200" alt="Search shows young listings with an amber tag"><br><sub>Search finds young listings</sub></td>
</tr>
<tr>
<td align="center" width="25%"><img src="docs/screenshots/one-per-index.png" width="200" alt="One fund per index"><br><sub>One per index</sub></td>
<td align="center" width="25%"><img src="docs/screenshots/wrong-data.png" width="200" alt="A price history that looks wrong is not ranked"><br><sub>Wrong data: not ranked</sub></td>
<td align="center" width="25%"><img src="docs/screenshots/detail-hype.png" width="200" alt="Hype check: how far the price ran ahead"><br><sub>Hype check</sub></td>
<td align="center" width="25%"><img src="docs/screenshots/detail-outlook.png" width="200" alt="Outlook: forecasts and news out of 100"><br><sub>Outlook</sub></td>
</tr>
<tr>
<td align="center" width="25%"><img src="docs/screenshots/detail-coming.png" width="200" alt="Coming up: results, dividend days, deals"><br><sub>Coming up</sub></td>
<td align="center" width="25%"><img src="docs/screenshots/ranking-hype.png" width="200" alt="Fastest growers, hyped ones tagged red"><br><sub>Hype tags in the ranking</sub></td>
<td align="center" width="25%"><img src="docs/screenshots/ranking-scrolled.png" width="200" alt="Scrolled down: search and filters come back on a small scroll up"><br><sub>Whole page scrolls; filters return on scroll-up</sub></td>
<td></td>
</tr>
</table>

<sub>Taken automatically in an emulator with live data on every release.</sub>

## Install

1. Open the [latest release](https://github.com/patschgoo/VibeStocks/releases/latest) on your Android phone and download `VibeStocks-0.1.x.apk`.
2. Open it and allow installs from this source when Android asks.
3. That's it. From now on the app **updates itself**: when a new version is out, a card on Home (and
   the Settings dialog) offers it, and one tap downloads and installs it. On Android 12+ that happens
   without the installer screen after the first time. The app restarts and says "Updated to …".

Before a version is offered, the build installs it **over the previous release** on an emulator (the way
your phone updates) and checks it starts without crashing; only then is the release published. Signing
happens in its own step with the fixed release key, whose certificate is checked
(SHA-256 `ca0d2472…c5a7`), and each release lists the APK's SHA-256.

Your watchlist and added assets survive updates. (Coming from 0.1.17 or older? Uninstall once, those
used a different signing key.)

## Quick start

| I want to… | Do this |
| --- | --- |
| See the best steady growers | **Ranking** tab. Tap a row for its page |
| Only ETFs, or only what my broker sells | Chips **Stocks / ETFs** and the **broker** menu above the list |
| Find something specific | Search by name, symbol or ISIN. Not in the list? **+** adds any Yahoo Finance symbol |
| Keep an eye on a few | Tap the **star** on its page. They show on **Home** |
| See how bad it got in crises | On its page, the **Crash test** card. Tap it for every fall |
| Compare two or more | **Compare** tab, pick up to four |
| Check a monthly savings plan | **Plan** tab: amount, years, asset |
| Find the cheapest broker | **Settings → Compare broker fees** |
| Understand the score, or any number | The **?** on Home opens Help. On a detail page, tap **ⓘ** next to a number |
| Switch dark / light | The sun/moon button at the top |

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

## The big list

The ranking is worked out **on GitHub every night**, not on your phone: the
[Ranked list workflow](.github/workflows/ranking.yml) runs the [`ranker/`](ranker/src/main/kotlin/com/vibestocks/ranker)
module, which loads each asset's prices from Yahoo, scores it with the same engine as the app and publishes
one file (`ranking.json.gz`, about 1 MB) on the [data pre-release](https://github.com/patschgoo/VibeStocks/releases/tag/data).
The app downloads it at most every 6 hours (or when you tap refresh), so the whole list is there in seconds
and Yahoo never sees thousands of requests from one phone.

- **Every night**: the ~60 hand-picked assets, every ETF on Xetra (equity and bond, passive and active),
  the DAX, MDAX and SDAX, and every foreign share traded on Xetra (the big names of the US, Europe and
  Asia, in euros). That is everything you can buy on Germany's main exchange, so nearly all of it is
  also at Trade Republic and Scalable.
- **Commodities, coins and currencies**: every commodity ETC on Xetra (physical gold and silver tagged by
  metal, futures-based ones tagged “Rolls futures” because the monthly swap of contracts costs money),
  plus Bitcoin, Ether and four currencies priced in euros from the hand-picked list. Leveraged, short and
  knock-out products are left out on purpose. The file still marks commodities as ETFs and coins and
  currencies as stocks in its old field (`t`), with the real type in a new one (`kd`), so older app
  versions keep working.
- **The long tail, slowly**: every other common stock listed in the US and Germany's smaller shares,
  2,500 a night in turns (the ones never loaded first, then the oldest). The first full pass takes a few
  nights; after that each is a few days old at most.
- Lists come from Deutsche Börse's [all tradable instruments](https://www.xetra.com/xetra-en/instruments/instruments-traded-on-xetra)
  file and Nasdaq Trader's symbol directory. Companies already in the list through Xetra are left out of
  the US long tail.
- **Safety checks before publishing**: leveraged, short and knock-out products are left out by every name
  an asset has (Xetra's short one and Yahoo's long one, including LevDAX/ShortDAX), listings without a
  price for two months are dropped, and a list more than 20 % smaller than the published one is not
  published at all (the app also keeps its bigger saved list). The header shows the day of the prices.
- **Prices that can't be real** (a fund moving 3x in a month, a share quadrupling, a spike undone the next
  month, or growth with dividends far above what the price and the dividends explain) are marked in the
  file. The app doesn't score or rank them; search still finds them, with a red note. Yields over 25 % are
  treated as unknown.
- **One per index**: a chip in the ranking keeps only the best fund for each index (the S&P 500 comes
  from 20+ fund companies) and each company once.
- Open any asset and its full history loads on the spot, for the chart, crash test, dividends and
  calendar years. The hand-picked assets and the ones you add still load fully when the app starts.
- **Price per share**: tap **Filters** in the ranking for a slider (with a chart of how many assets cost
  what) and presets from 10 € to 250 €. Prices in other currencies are converted at the night's rate
  and shown with ≈. Savings plans at Trade Republic and Scalable buy parts of a share, so the filter
  matters for buying whole shares; the app says so once.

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

### Analysts, earnings, holdings and news

- **Analysts, earnings and ETF holdings** come from Yahoo's quoteSummary data, loaded on the phone when you
  open an asset and saved for a day. Yahoo wants a cookie and a small token ("crumb") for it, and in the EU
  it can put a consent page in front. The app asks you once ("Analysts and earnings need Yahoo's OK") and
  accepts it the way a browser would only after you tap Accept. It is unofficial and
  breaks more easily than prices; when it does, the page says so and offers Try again. European companies
  have fewer analysts, and Yahoo lists only an ETF's top 10 holdings and its sectors.
- **Earnings calls**: no free source has transcripts or recordings, so the app links to the company's investor page.
- **Headlines**: English from Yahoo's search (by symbol), German from Google News (by name, so now and then one is off-topic).
- **Hype check and outlook** are worked out on the phone from what is already there: prices and volume, Yahoo's sales
  growth, profit margin, forecasts and analyst figures, and headlines (plus an English Google News feed by name to
  compare this week's headline count with the weeks before). The nightly list only has prices, so the red tags in
  the ranking use the price signs alone. Neither is a forecast: hyped prices can keep rising, and the outlook is a
  summary of opinions that are often wrong. Deals are spotted by words in headlines, since no free source lists
  upcoming deals.
- **Results dates in lists** come from Nasdaq's public earnings calendar in the nightly run (US companies only);
  other companies get theirs once you open them.

## Brokers and fees (estimated)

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

**Broker fees**

Each broker in `assets.json` also has its fees, looked up by hand on **15 Dec 2026** (`feesChecked`) from
broker price lists and comparison sites (finalarm.de, capitalo.de, BrokerChooser and others). They are
for a buy order of a German or EU stock or ETF on the broker's usual exchange: a flat fee, a percentage
with minimum and maximum, a different fee for small orders, or a stepped price list (DKB). Spreads,
currency exchange on US stocks and some exchange fees come on top and are named in each broker's note.
Fees change a few times a year (the EU ban on payment for order flow moved several in summer 2026), so
check the broker's price list before opening an account.

## Roadmap

Next up: an MSCI World benchmark line on the chart and an EUR view for US stocks. Later: ETF facts
(TER, size), sectors, and a simple portfolio tracker.

## Build it yourself

- Open in Android Studio, or run `./gradlew :app:assembleRelease` with an Android SDK.
- `./gradlew :core:test :ranker:test` runs the scoring and list tests without an Android SDK.
- `./gradlew :ranker:run --args="--curated $PWD/app/src/main/assets/assets.json --out $PWD/ranking.json.gz"`
  builds the big list locally (takes about an hour, mostly waiting politely on Yahoo).
- Every push to `main` builds in GitHub Actions, publishes a release with the APK, then takes fresh
  screenshots and the demo GIF in an emulator ([`scripts/screenshots.sh`](scripts/screenshots.sh)).
- **Signing**: CI signs with the release key from the `RELEASE_KEYSTORE_B64` and `RELEASE_KEY_PASSWORD`
  repository secrets. Without them it falls back to a throwaway debug key and warns.

Project layout: [`core/`](core/src/main/kotlin/com/vibestocks/core) is the pure-Kotlin engine (score,
crash test, dividends, savings plan, fees, Yahoo parser), unit tested. [`app/`](app/src/main/java/com/vibestocks/app)
is the Android app. The asset list and broker data live in [`assets.json`](app/src/main/assets/assets.json).

Stack: Kotlin, Jetpack Compose (Material 3), OkHttp, kotlinx.serialization. minSdk 26 (Android 8).
Titles and big numbers use [Space Grotesk](https://github.com/floriankarsten/space-grotesk)
([SIL Open Font License](docs/licenses/SpaceGrotesk-OFL.txt)). The banner's source is
[`docs/readme/banner.html`](docs/readme/banner.html).
