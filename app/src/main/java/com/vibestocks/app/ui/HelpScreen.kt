package com.vibestocks.app.ui

import com.vibestocks.core.txf
import com.vibestocks.core.tx
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.CollectionsBookmark
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StackedLineChart
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import com.vibestocks.app.R
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

/** The topics on the Help screen. Each opens a page of short paragraphs. */
enum class HelpTopic(val title: String, val blurb: String, val icon: ImageVector, val body: List<String>) {
    SCORE(
        tx("The score"), tx("What the 0–100 means, point by point"), Icons.Default.Leaderboard,
        listOf(
            tx("The score rewards stocks and ETFs that grew fast AND steadily. It is made of six parts:"),
            tx("• Growth, 30 points: growth per year with dividends reinvested (CAGR). 0 %/yr gets nothing, 15 %/yr or more gets all 30.\n") +
                tx("• Steadiness, 20 points: how closely the price follows a straight upward line on a log chart (R²). 1.0 is perfectly steady.\n") +
                tx("• Positive years, 15 points: the share of full calendar years that ended higher.\n") +
                tx("• Positive 5-year periods, 15 points: the share of all 5-year windows that ended higher.\n") +
                tx("• Positive months, 10 points: 50 % of months up gets nothing, 75 % or more gets all 10.\n") +
                tx("• Deepest fall (max drop), 10 points: no fall gets all 10, a fall of 60 % or worse gets nothing."),
            tx("A short track record proves less, so histories under 10 years are scaled down a little (×0.85 at 2 years, up to ×1.0 at 10 years). Under 2 years of history an asset is shown but not scored."),
            tx("On any detail page, the Score breakdown card shows each part. Tap a number (or ⓘ next to a section) to see what it means for that asset."),
        ),
    ),
    CRASH(
        tx("Crash test"), tx("How deep it fell and how long it took to recover"), Icons.AutoMirrored.Filled.TrendingDown,
        listOf(
            tx("The crash test lists every fall of 15 % or more from a high, on month-end prices. Each one is named by the crisis it bottomed in: the dot-com bubble, the financial crisis, the Covid crash and so on."),
            tx("For each fall you see how deep it went, how the MSCI World did over the same months, and how long it took to get back to the old high (or that it hasn't yet)."),
            tx("Open it from the Crash test card on a detail page. The card's line shows how far below its last high the price was over time."),
        ),
    ),
    CHART(
        tx("The chart"), tx("Drag it, compare two dates, every month"), Icons.AutoMirrored.Filled.ShowChart,
        listOf(
            tx("Drag along the price chart to read the price on any day: a bright line and a ringed dot follow your finger, and the part after it turns grey."),
            tx("Tap a point to pin a start (From), then tap a second point (To). The stretch between them is shaded and the card shows how much it went up or down. Tap again to start over."),
            tx("Pick a range from 1M to Max. “With dividends” counts payouts as reinvested, so it matches the Growth per year tile; “Price” shows the price alone."),
            tx("Below the chart, Every year and Every month show each calendar year and month, green when it ended higher and red when it ended lower, fitted to the screen."),
        ),
    ),
    COLLECTIONS(
        tx("Collections"), tx("Never lost a quarter, winning streaks and more"), Icons.Default.CollectionsBookmark,
        listOf(
            tx("Home has ready-made lists. Tap one to open it in the ranking:"),
            tx("• Never lost a quarter: up in each of the last 12 calendar quarters. Money-market and short-bond funds that hardly move are left out unless you show them.\n") +
                tx("• Longest winning streaks: most quarters up in a row, longest first, with 12 small quarter bars on each row.\n") +
                tx("• Smoothest ride: the 100 closest to a straight line upward.\n") +
                tx("• Never lost over 5 years, Quick to bounce back, Shallow dips, Steady dividend payers and High dividends."),
            tx("Opening a collection resets the filters and the sort, so the list matches the count on Home. Change them again afterwards if you like."),
            tx("Quarter lists use month-end prices since 2022; listings whose price didn't move for months are left out, since a frozen price would read as “never lost”."),
        ),
    ),
    COMPARE(
        tx("Compare and plan"), tx("Side by side, and a monthly savings plan"), Icons.Default.StackedLineChart,
        listOf(
            tx("Compare shows up to four assets from the same start: what 1,000 invested would have become, and a table of their numbers with the best one in bold. Add them with + on the Compare tab."),
            tx("Plan → Savings plan works out what a fixed amount every month would have become over 5, 10, 15 or 20 years on real past prices, against what you paid in."),
        ),
    ),
    PROFILE(
        tx("Help me invest"), tx("My profile on the Plan tab: ways to invest and their risks"), Icons.Default.Explore,
        listOf(
            tx("Plan → My profile asks four things: how much (once or every month), for how long, how much up and down you can take (Safe, Balanced, Growth, Risky) and what for. It then shows a ready mix of funds for that style and four other ways from calm to risky."),
            tx("Each way shows what the money could become: Bad (1 in 10 results end lower), Typical and Good (1 in 10 end higher), the chance of ending below what you put in, its deepest past fall and its typical yearly swing."),
            tx("The ranges are sober on purpose. Every share holding is assumed to earn a normal stock-market return of about 8 % a year (cash-like funds 2 %, inflation-linked bonds 2.5 %) with its own past ups and downs. Big swings pull the typical result down, so a single hot share doesn't look better than it is. Past growth is not simply repeated."),
            tx("Short-term bets (options, short selling and the like) only show when you pick Risky, split into what can lose at most your stake and what can lose more."),
            tx("This is not financial advice: it doesn't know your situation and recommends nothing. Fees and taxes are left out of the numbers."),
        ),
    ),
    WIDGETS(
        tx("Home screen widgets"), tx("Watchlist, one asset, pick of the day"), Icons.Default.Widgets,
        listOf(
            tx("Long-press your home screen, tap Widgets, then VibeStocks. There are three: your Watchlist, One asset you pick, and the Pick of the day from the top 100."),
            tx("Each widget switches to a layout made for its size when you resize it: a slim strip, a list or cards for the watchlist; a score ring, a row or a square with a chart for one asset."),
            tx("Widgets refresh once a day around 06:30, after the nightly list, and right away when you open the app or star an asset. Prices are the last close. Nothing runs while no widget is placed."),
            tx("Settings → Home screen widgets switches between a solid and a see-through background."),
        ),
    ),
    DIVIDENDS(
        tx("Dividends"), tx("Yield, payout growth, years raised"), Icons.Default.Payments,
        listOf(
            tx("Yield is what was paid per share over the last 12 months, divided by today's price."),
            tx("“Raised in a row” counts the calendar years in which the usual payment went up compared with the year before. A payment that slips into January doesn't count as a cut."),
            tx("One-off special dividends (over 3× the usual payment) are left out. Withholding tax is not taken off."),
            tx("Funds that keep their income (Acc) say “Reinvests”: the payouts are already inside their price. Sort the ranking by dividend yield or dividend growth to find payers."),
        ),
    ),
    HYPE(
        tx("Hype check"), tx("Is a price running ahead of the business?"), Icons.Default.Whatshot,
        listOf(
            tx("The hype check flags a price that shot up much faster than usual and faster than the business behind it. It lights up to six signs, each fully, half or not at all, and shows how much of them is lit, weighted:"),
            tx("• Run-up, 25: the last 6 months against the usual 6-month move. Lights from twice the usual and +25 %, fully at three times and +80 %.\n") +
                tx("• Above its 10-month average (about the 200-day line), 20: lights from 15 % above, fully at 60 %.\n") +
                tx("• Trading volume, 15: the last full month against the 12 before. Lights from 1.5×, fully at 3.5×.\n") +
                tx("• Price vs sales, 20: the price change over 12 months against sales growth. Losing money adds to it.\n") +
                tx("• Vs analysts' target, 10: the price above their average target, fully at 30 % above.\n") +
                tx("• Headlines this week, 10: English headlines this week (Google News) against a usual week of the 3 before, fully at 5×. Companies that are always in the news are left out of it."),
            tx("Signs without data are left out. The ranking list only has prices, so its red “Hype” tags (60 % or more) use the first three; the detail page adds the rest. Filters → Hide hyped stocks leaves them out of the list."),
            tx("It is a warning light, not a sell signal and not a forecast: hyped prices can keep rising for months, or fall fast. It can't know why people are buying."),
        ),
    ),
    OUTLOOK(
        tx("Outlook"), tx("What forecasts and news say, out of 100"), Icons.Default.Visibility,
        listOf(
            tx("Nobody can work out a real chance that a company grows, so the app doesn't pretend to. The outlook sums up what is known about the future, out of 100:"),
            tx("• Profit forecast for the next year, 25 (losses expected count as weak)\n") +
                tx("• Sales forecast for the next year, 15\n") +
                tx("• How often the company beat the profit forecast in the last quarters, 15\n") +
                tx("• Analysts' mood (share of Buy ratings), 15\n") +
                tx("• Analysts' average target against the price, 15\n") +
                tx("• News mood over the last 2 weeks, 15: good and bad words in the headlines"),
            tx("Parts without data are left out; with fewer than 3 there is no outlook (funds and coins have none). 60 or more reads Good, 40 to 59 Mixed, under 40 Weak."),
            tx("The Coming up card lists dated events (results with the profit forecast, dividend days) and deal or legal headlines of the last 30 days. Yahoo has no list of upcoming deals, so they are found by words such as deal, acquires, contract or lawsuit, which sometimes gets it wrong."),
        ),
    ),
    BROKERS(
        tx("Brokers and fees"), tx("Where to buy it and what an order costs"), Icons.Default.AccountBalance,
        listOf(
            tx("Pick a broker above the ranking to see only what it likely sells. Brokers don't publish full lists, so this is estimated from what each one generally offers (US stocks, European stocks, UCITS ETFs, US ETFs). Check in the broker's app before buying."),
            tx("Fees were looked up by hand for 27 brokers. Settings → Compare broker fees ranks them by what one order of 500 €, 1,000 € or 5,000 € costs, with the savings plan fee, custody and the main catch. A detail page lists the brokers for that asset, cheapest first."),
        ),
    ),
    DATA(
        tx("Prices and data"), tx("Yahoo Finance, offline use, currencies"), Icons.Default.CloudDownload,
        listOf(
            tx("Prices come from Yahoo Finance: end of day, adjusted for splits and dividends, in each listing's own currency (a US stock in USD, a Xetra ETF in EUR). Currency moves are not included."),
            tx("Prices are saved for 24 hours, so the app also works offline. A card on Home and Ranking says when assets couldn't load, and Retry tries again."),
            tx("The big list (every ETF and nearly every share on Xetra, plus the US market and the larger Hong Kong and China shares) is ranked every night on GitHub and downloaded as one small file. Open an asset and its full history loads on the spot."),
            tx("Search with + to add any stock or ETF Yahoo knows, by name, symbol or ISIN. Adding and removing can be undone."),
            tx("Some of Yahoo's histories can't be real, like a fund jumping tenfold in one month. Those aren't scored or ranked; search still finds them, with a red note saying why. Dividend yields over 25 % are treated as unknown for the same reason."),
            tx("In the EU, Yahoo asks to accept cookies before it shares analyst views, earnings and fund holdings. The app asks you once, the first time a page needs them, and only accepts if you tap Accept."),
        ),
    ),
    KINDS(
        tx("Gold, crypto, currencies"), tx("What else is ranked, and what never is"), Icons.Default.Category,
        listOf(
            tx("Besides stocks and ETFs, the ranking holds commodities (ETCs on Xetra such as Xetra-Gold), Bitcoin and Ether in euros, and a few currencies in euros. They mix into “All” by score; the Commodities, Crypto and Currencies chips show each on its own."),
            tx("Commodities tagged Gold or Silver are backed by metal in a vault. Those tagged “Rolls futures” hold futures contracts that are swapped every month, which often costs money, so they can lag the commodity itself by a lot."),
            tx("Coins swing hard: Bitcoin has fallen 75 % or more several times, so its score stays low despite the huge growth. Currencies swing but don't grow, so their scores are near zero; they show how holding dollars or francs would have done in euros."),
            tx("Derivatives are never ranked: leveraged (2x, 3x), short and knock-out products are bets on short moves. Leverage loses value when markets go up and down, knock-outs can drop to zero in a day, and many expire. Search still finds them, with a red tag that explains why."),
        ),
    ),
    BETS(
        tx("Bets"), tx("Short-term chances, odds and what you can lose"), Icons.Default.Bolt,
        listOf(
            tx("The Bets tab is the risky side of the app, kept apart from the long-term ranking. Every weeknight after the US market closes, GitHub looks through about 4,000 US stocks for short-term signals: results coming up, analyst upgrades, insiders buying, volume spikes, new 52-week highs, oversold big names, heavily shorted stocks, unusual call buying, FDA dates and index additions from headlines, Reddit buzz, big run-ups, deep dips and IPO lock-ups ending."),
            tx("Bets are split by what you can lose. “Lose at most your stake”: shares, bought call options and warrants. A stock can still go to zero, and bought options and warrants very often expire worthless. “Can lose more”: shorting, selling options and buying on margin, where a loss has no floor. EU brokers must stop CFD losses at your account balance, so that side depends on broker and country. Every red card names a capped way to make the same bet."),
            tx("Odds are counts, not promises: how many similar setups in the last two years were up or down 10 % or more a month later. Signals without enough history (short interest, options, headlines, Reddit) say “no track record”. Strength (1–5 dots) says how many signs fire and how strongly."),
            tx("A bet's page shows the key date, why it was flagged with the source of each fact, what 100 € in shares or a warrant would turn into at −20 %, 0 and +20 % (also after fees and German tax), past results moves and what could go wrong."),
            tx("Star a bet to keep it on top and get a reminder the day before its date. A morning note names new strong bets. Both can be switched off, and every signal type can be hidden, with the sliders button. Data: Yahoo (prices, short interest, insider filings, ratings, options), Nasdaq (results dates), ApeWisdom (Reddit), Google News (headlines). Not advice."),
        ),
    ),
    UPDATES(
        tx("Updates"), tx("New versions from inside the app"), Icons.Default.SystemUpdate,
        listOf(
            tx("The app checks for a new version when it opens. A card on Home (and Settings) says when one is ready, with its size and what's new: one tap downloads and installs it, and the app says “Updated to …” after the restart."),
            tx("To check by hand, tap the gear on Home or Ranking: “App version” at the top of Settings shows when it last checked, and “Check for updates” asks GitHub again."),
            tx("If the install fails, the app says why in plain words and offers “Download in browser”: Android's own installer then takes the file from your Downloads."),
            tx("Your watchlist, added assets and settings stay. Every version is also on the project's GitHub Releases page."),
        ),
    ),
}

private val FAQ = listOf(
    tx("Why is my stock not in the ranking?") to
        tx("The ranking starts with History ≥ 5 y, so younger listings are hidden while you browse. Search for it by name, symbol or ISIN: if a filter hides it, the app names the filter and you can switch it off right there. If it isn't in the list, the app asks Yahoo Finance and lists what it finds with an Add button."),
    tx("Can I see only shares I can afford?") to
        tx("Tap Filters above the ranking and set a price per share, for example up to 50 €. Savings plans at Trade Republic and Scalable buy parts of a share, so for a monthly plan the price hardly matters."),
    tx("Where do the prices come from?") to
        tx("Yahoo Finance, end of day, in each listing's own currency. Saved for 24 hours, so the app also works offline."),
    tx("Can I buy it at my broker?") to
        tx("Pick your broker above the ranking. Availability is estimated from what each broker usually offers, so check in its app."),
    tx("Why do two growth numbers differ?") to
        tx("Growth per year includes reinvested dividends. Switch the chart to “Price” to see the price alone."),
    tx("How do I keep an eye on a few?") to
        tx("Tap the star on a detail page. Starred assets show on Home and under the Watchlist chip."),
    tx("Why no derivatives?") to
        tx("Options, knock-outs and leveraged or short products are built for short trades. Leverage loses value when markets go up and down, knock-outs can drop to zero in a day, and many expire, so a long-term ranking can't judge them. Search marks them with a red tag."),
    tx("Why did my filters change?") to
        tx("Opening a collection from Home resets the filters and the sort, so the list matches the count on Home. Set them again in Filters if you like."),
    tx("How do I get back to the top?") to
        tx("The whole ranking page scrolls. Scroll up a little and the search and filters come back; tap ↑ or the Ranking tab again to jump to the top."),
    tx("How do I add a widget?") to
        tx("Long-press your home screen, tap Widgets, then VibeStocks. Resize it to switch its layout."),
    tx("How do I update the app?") to
        tx("Tap the gear on Home, then “Check for updates” at the top of Settings. When a new version is ready, “Update now” installs it in a few seconds."),
    tx("Can I use it in German?") to
        tx("Yes. The app follows your phone's language: English or German. On Android 13 and newer you can also pick it just for this app under Settings → Apps → VibeStocks → Language. Bet descriptions, news headlines and update notes stay in English."),
    tx("Is this investment advice?") to
        tx("No. The app shows how things did in the past, which doesn't predict the future."),
)

/** Help: topic cards, then common questions. A topic opens its own page. */
@Composable
fun HelpScreen(onBack: () -> Unit, onWords: () -> Unit = {}) {
    var topic by rememberSaveable { mutableStateOf<HelpTopic?>(null) }
    val open = topic
    if (open != null) {
        BackHandler { topic = null }
        TopicPage(open, onBack = { topic = null })
        return
    }
    val c = MaterialTheme.colorScheme
    Scaffold(
        topBar = {
            ScreenTitle(
                tx("Help"),
                tx("How VibeStocks works"),
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, tx("Back")) } },
            )
        },
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 24.dp)) {
            // The word list, highlighted on top: the first stop for "what does Dist mean?".
            Surface(onClick = onWords, shape = MaterialTheme.shapes.large, color = c.primaryContainer, contentColor = c.onPrimaryContainer, modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(36.dp).background(c.primary, RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
                        Icon(Icons.AutoMirrored.Filled.MenuBook, null, tint = c.onPrimary, modifier = Modifier.size(20.dp))
                    }
                    Column(Modifier.weight(1f).padding(start = 12.dp)) {
                        Text(tx("Words explained"), fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Text(txf("Pays out, Reinvests, ETF, ISIN, .DE and {0} more", Word.entries.size - 5), style = MaterialTheme.typography.bodySmall)
                    }
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null)
                }
            }
            HelpTopic.entries.chunked(2).forEach { pair ->
                Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    pair.forEach { t -> TopicCard(t, Modifier.weight(1f)) { topic = t } }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
            Text(tx("Common questions"), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 10.dp, bottom = 8.dp))
            Surface(shape = MaterialTheme.shapes.large, color = c.surfaceContainer) {
                Column(Modifier.padding(horizontal = 16.dp)) {
                    FAQ.forEachIndexed { i, (q, a) ->
                        if (i > 0) HorizontalDivider(color = c.outlineVariant)
                        Question(q, a)
                    }
                }
            }
            Text(
                tx("Display only, not financial advice. Past performance does not predict future returns."),
                style = MaterialTheme.typography.bodySmall,
                color = c.onSurfaceVariant,
                modifier = Modifier.padding(top = 14.dp),
            )
        }
    }
}

@Composable
private fun TopicCard(t: HelpTopic, modifier: Modifier, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Surface(onClick = onClick, shape = MaterialTheme.shapes.large, color = c.surfaceContainer, modifier = modifier.heightIn(min = 124.dp)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(Modifier.size(36.dp).background(c.primaryContainer, RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
                Icon(t.icon, null, tint = c.onPrimaryContainer, modifier = Modifier.size(20.dp))
            }
            Text(t.title, fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Text(t.blurb, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
        }
    }
}

@Composable
private fun Question(q: String, a: String) {
    var open by rememberSaveable(q) { mutableStateOf(false) }
    Column(
        Modifier.fillMaxWidth().animateContentSize().clickable(role = Role.Button) { open = !open }.padding(vertical = 14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(q, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
            Icon(if (open) Icons.Default.ExpandLess else Icons.Default.ExpandMore, if (open) tx("Hide answer") else tx("Show answer"))
        }
        if (open) Text(a, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
    }
}

@Composable
private fun TopicPage(t: HelpTopic, onBack: () -> Unit) {
    Scaffold(
        topBar = {
            ScreenTitle(
                t.title,
                t.blurb,
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, tx("Back")) } },
            )
        },
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 24.dp)) {
            Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    t.body.forEach { Text(it, style = MaterialTheme.typography.bodyMedium) }
                }
            }
        }
    }
}

/** A small ⓘ that opens an explanation. */
@Composable
fun InfoButton(contentDescription: String, onClick: () -> Unit) {
    Icon(
        Icons.Outlined.Info,
        contentDescription,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.clip(CircleShape).clickable(role = Role.Button, onClick = onClick).padding(4.dp).size(16.dp),
    )
}

/** Three welcome pages on the very first start. */
@Composable
fun WelcomeScreen(onDone: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val pages = listOf(
        Triple(
            tx("Find the steady growers"),
            tx("VibeStocks ranks stocks and ETFs by how fast and how steadily they grew. One score from 0 to 100, explained point by point."),
            listOf(
                Triple(Icons.Default.Leaderboard, tx("Ranking"), tx("The best steady growers first. Tap one for its page.")),
                Triple(Icons.AutoMirrored.Filled.TrendingDown, tx("Crash test"), tx("How deep it fell in crises, and how long it took to recover.")),
                Triple(Icons.Default.Star, tx("Watchlist"), tx("Star what you like, it shows on Home.")),
            ),
        ),
        Triple(
            tx("Every number explained"),
            tx("Each detail page shows the chart, every year and month, dividends and where to buy it."),
            listOf(
                Triple(Icons.AutoMirrored.Filled.ShowChart, tx("Drag the chart"), tx("Read the price on any date, or tap two dates to compare them.")),
                Triple(Icons.Outlined.Info, tx("Tap a number"), tx("On a detail page, it says what it means for that asset.")),
                Triple(Icons.Default.Payments, tx("Dividends and fees"), tx("Yield, payout growth, and what an order costs at 27 brokers.")),
            ),
        ),
        Triple(
            tx("Try things out"),
            tx("Prices are loading in the background. Meanwhile, here's what else is in the app."),
            listOf(
                Triple(Icons.Default.StackedLineChart, tx("Compare"), tx("Up to four side by side, from the same start.")),
                Triple(Icons.Default.Savings, tx("Plan"), tx("What a monthly amount would have become.")),
                Triple(Icons.Outlined.Info, tx("Help"), tx("The ? on Home answers the common questions.")),
            ),
        ),
    )
    val pager = rememberPagerState { pages.size }
    val scope = rememberCoroutineScope()
    Surface(Modifier.fillMaxSize(), color = c.background) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            HorizontalPager(pager, Modifier.weight(1f)) { i ->
                val (title, text, points) = pages[i]
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 28.dp, vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Spacer(Modifier.height(32.dp))
                    // The app icon: the wave on mint.
                    Box(Modifier.size(96.dp).background(Color(0xFF3DDC97), RoundedCornerShape(28.dp)), contentAlignment = Alignment.Center) {
                        Image(painterResource(R.drawable.ic_launcher_foreground), null, Modifier.requiredSize(132.dp))
                    }
                    Spacer(Modifier.height(26.dp))
                    Text(title, fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 30.sp, lineHeight = 34.sp, textAlign = TextAlign.Center)
                    Text(text, style = MaterialTheme.typography.bodyLarge, color = c.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 14.dp))
                    Spacer(Modifier.height(32.dp))
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        points.forEach { (icon, head, line) ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(40.dp).background(c.primaryContainer, RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
                                    Icon(icon, null, tint = c.onPrimaryContainer, modifier = Modifier.size(22.dp))
                                }
                                Column(Modifier.padding(start = 14.dp)) {
                                    Text(head, fontWeight = FontWeight.SemiBold)
                                    Text(line, style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onDone) { Text(tx("Skip"), color = c.onSurfaceVariant) }
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.Center) {
                    repeat(pages.size) { i ->
                        Box(
                            Modifier.padding(3.dp).height(8.dp).width(if (i == pager.currentPage) 22.dp else 8.dp)
                                .background(if (i == pager.currentPage) c.primary else c.outlineVariant, CircleShape),
                        )
                    }
                }
                val last = pager.currentPage == pages.size - 1
                Button(onClick = { if (last) onDone() else scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } }) {
                    Text(if (last) tx("Start") else tx("Next"))
                }
            }
        }
    }
}
