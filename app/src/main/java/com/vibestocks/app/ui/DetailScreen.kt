package com.vibestocks.app.ui

import com.vibestocks.core.txf
import com.vibestocks.core.tx
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import com.vibestocks.core.Hype
import com.vibestocks.core.Outlook
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.TextButton
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vibestocks.core.AssetType
import com.vibestocks.core.Kinds
import com.vibestocks.core.Broker
import com.vibestocks.core.BrokerRules
import com.vibestocks.core.Listing
import com.vibestocks.core.Metrics
import com.vibestocks.core.ScoreBreakdown
import com.vibestocks.core.Scoring
import com.vibestocks.core.YearReturn
import java.text.DateFormat
import java.time.LocalDate
import java.util.Date
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailScreen(
    row: Row,
    brokers: List<Broker>,
    rank: Int?,
    lastUpdated: Long?,
    watched: Boolean,
    onToggleWatch: () -> Unit,
    onBack: () -> Unit,
    onRemove: () -> Unit,
    /** The MSCI World ETF, shown next to each crash in the crash test (null while it is not loaded). */
    benchmark: Row? = null,
    /** Open straight on the crash test (used for the README screenshots). */
    startInCrash: Boolean = false,
    /** Open with one number's explanation showing, e.g. "MAX_DROP" (used for the README screenshots). */
    startExplain: String? = null,
    /** When the broker fees were checked, e.g. "2026-12-15". */
    feesChecked: String? = null,
    onOpenFees: () -> Unit = {},
    /** Analysts, earnings, headlines and fund holdings (loaded by the caller). */
    extras: DetailExtras = DetailExtras(),
    startInside: Boolean = false,
    /** Open scrolled to a section: hype, outlook, coming, analysts, earnings, news or trend (README screenshots). */
    startSection: String? = null,
) {
    val a = row.asset
    var showCrash by rememberSaveable { mutableStateOf(startInCrash) }
    var showInside by rememberSaveable { mutableStateOf(startInside) }
    val holdings = extras.insights?.data?.holdings
    if (showInside && holdings != null) {
        BackHandler { showInside = false }
        WhatsInsideScreen(name = a.name, isin = a.isin, h = holdings, onBack = { showInside = false })
        return
    }
    // Which number's explanation is open in the bottom sheet (the ⓘ buttons).
    var explain by rememberSaveable { mutableStateOf(Explain.entries.firstOrNull { it.name == startExplain }) }
    // Hype check and outlook: from prices, Yahoo's sales and analyst figures, and headlines.
    val insData = extras.insights?.data
    val monthly = row.history?.monthly
    val hype = remember(monthly, insData, extras.buzz) {
        if (a.type == AssetType.CURRENCY || monthly == null) null else Hype.compute(monthly, insData?.business, insData?.analysts, extras.buzz)
    }
    val newsItems = extras.news?.items
    val outlook = remember(insData, newsItems) { if (a.type == AssetType.STOCK) Outlook.compute(insData, newsItems) else null }
    val hypeLoading = a.type == AssetType.STOCK && (extras.insights?.loading != false || !extras.buzzDone)
    // Where some sections start, so a ring tap (or a CI launch extra) can scroll to them.
    val scroll = rememberScrollState()
    val sectionY = remember { mutableStateMapOf<String, Int>() }
    val scope = rememberCoroutineScope()
    fun jump(key: String) { sectionY[key]?.let { y -> scope.launch { scroll.animateScrollTo((y - 24).coerceAtLeast(0)) } } }
    fun Modifier.at(key: String) = onGloballyPositioned { sectionY[key] = it.positionInParent().y.toInt() }
    LaunchedEffect(startSection, startSection?.let { sectionY[it] }) {
        val y = startSection?.let { sectionY[it] } ?: return@LaunchedEffect
        kotlinx.coroutines.delay(500)
        scroll.scrollTo((y - 24).coerceAtLeast(0))
    }
    if (showCrash && row.history != null) {
        BackHandler { showCrash = false }
        CrashScreen(row = row, benchmark = benchmark, onBack = { showCrash = false })
        return
    }
    // The back bar scrolls away while reading and comes back as soon as the page is scrolled up a little.
    val barScroll = TopAppBarDefaults.enterAlwaysScrollBehavior()
    Scaffold(
        modifier = Modifier.nestedScroll(barScroll.nestedScrollConnection),
        topBar = {
            TopAppBar(
                scrollBehavior = barScroll,
                title = {
                    // The symbol and the type are underlined: a tap says what they mean.
                    val st = MaterialTheme.typography.titleSmall
                    val col = MaterialTheme.colorScheme.onSurfaceVariant
                    val symFacts = listOfNotNull(Listing.exchange(a.symbol)?.let { tx("Trades on") to it.replaceFirstChar { c -> c.uppercase() } }, a.isin?.let { tx("Search at your broker") to it })
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Term(a.symbol, WordAsk(Word.SYMBOL, symFacts), style = st, color = col)
                        Text(" · ", style = st, color = col)
                        Term(Kinds.label(a.type), WordAsk(Word.forType(a.type)), style = st, color = col)
                        if (a.custom) Text(tx(" · added"), style = st, color = col)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background, scrolledContainerColor = MaterialTheme.colorScheme.background),
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, tx("Back")) } },
                actions = {
                    IconButton(onClick = onToggleWatch) {
                        Icon(if (watched) Icons.Default.Star else Icons.Default.StarBorder, if (watched) tx("Remove from watchlist") else tx("Add to watchlist"))
                    }
                    if (a.custom) IconButton(onClick = onRemove) { Icon(Icons.Default.Delete, tx("Remove")) }
                },
            )
        },
    ) { pad ->
        Column(
            Modifier.padding(pad).fillMaxSize().verticalScroll(scroll).padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // The name gets the full width; the details sit beside the score rings below it.
            val (shortName, tag) = nameAndTag(a)
            Column {
            Text(shortName, style = MaterialTheme.typography.headlineMedium)
            if (tag != null) NameTag(tag, row, Modifier.padding(top = 2.dp, bottom = 4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    val rest = listOfNotNull(row.currency, a.region).joinToString(" · ")
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val col = MaterialTheme.colorScheme.onSurfaceVariant
                        if (a.isin != null) {
                            Term(a.isin!!, WordAsk(Word.ISIN, listOfNotNull(Listing.country(a.isin)?.let { tx("Registered in") to it.removePrefix("the ").replaceFirstChar { c -> c.uppercase() } })), color = col)
                            if (rest.isNotEmpty()) Text(" · ${rest}", color = col, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        } else if (rest.isNotEmpty()) Text(rest, color = col)
                    }
                    // Where it trades and in what money, in words.
                    Listing.plainLine(a, row.currency)?.let { Text(it, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 2.dp)) }
                    val at = BrokerRules.brokersFor(a, brokers)
                    Text(
                        if (at.isEmpty() && a.brokers == listOf("-")) tx("Usually not sold by German brokers")
                        else if (at.isEmpty()) tx("Broker availability unknown")
                        else txf("Likely at {0} brokers: ", at.size) + at.take(4).joinToString { it.name } + if (at.size > 4) tx(" and more (see below)") else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                row.score?.let {
                    Box(Modifier.padding(start = 12.dp)) {
                        ScoreHypeOutlook(
                            it.total, rank, hype?.percent, outlook?.score,
                            onHype = { jump("hype") },
                            onOutlook = { jump("outlook") },
                        )
                    }
                }
                if (row.issue != null) NotRanked(Modifier.padding(start = 12.dp))
            }
            }
            row.issue?.let { WrongDataCard(it) }

            // Coins and currencies pay nothing, so the chart has no "With dividends" switch.
            val paysOut = a.type == AssetType.STOCK || a.type == AssetType.ETF
            val m = row.metrics
            if (m == null) {
                val h = row.history
                when {
                    row.loading -> Text(tx("Loading…"), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    row.tooShort && h != null -> {
                        // Not an error: a young listing is shown, just not scored yet.
                        Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainer) {
                            Text(
                                tx("Not scored yet: needs 2 years of history."),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(14.dp),
                            )
                        }
                        if (h.monthly.size >= 2) Section(tx("Price")) { InteractivePriceChart(h, paysOut) }
                        if (h.monthly.isNotEmpty()) Section(tx("Every month")) { MonthlyTable(h.monthly, emptyMap()) }
                    }
                    else -> Text(row.error ?: tx("No data"), color = MaterialTheme.colorScheme.error)
                }
                return@Column
            }

            val full = row.history
            if (full != null) Section(tx("Price")) { InteractivePriceChart(full, paysOut) }
            else Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainer) {
                // A big-list asset: the ranking's numbers are here already, the chart needs the full history.
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (row.fullError == null) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    Text(
                        row.fullError ?: tx("Loading the full price history…"),
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (row.fullError != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = if (row.fullError == null) 12.dp else 0.dp),
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                // Numbers from prices that look wrong would mislead at a glance: "?" until Yahoo fixes them.
                val bad = row.issue != null
                val muted = MaterialTheme.colorScheme.onSurfaceVariant
                StatTile(tx("Growth / yr"), if (bad) "?" else pct(m.cagr, signed = true), Modifier.weight(1f), if (bad) muted else if (m.cagr >= 0) Positive else Negative) { explain = Explain.GROWTH }
                StatTile(tx("Years up"), if (bad) "?" else pct(m.positiveYears, 0), Modifier.weight(1f), if (bad) muted else MaterialTheme.colorScheme.onSurface) { explain = Explain.YEARS_UP }
                StatTile(tx("Deepest fall"), if (bad) "?" else pct(m.maxDrawdown, 0), Modifier.weight(1f), if (bad) muted else Negative) { explain = Explain.MAX_DROP }
            }
            Text(tx("Tap a number to see what it means"), Modifier.padding(start = 4.dp).offset(y = (-6).dp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            GoodToKnow(row)
            if (a.type == AssetType.CRYPTO) CryptoRiskCard()
            hype?.let { h ->
                Box(Modifier.at("hype")) { Section(tx("Hype check"), onInfo = { explain = Explain.HYPE }) { HypeCard(h, hypeLoading) } }
            }
            outlook?.let { o ->
                Box(Modifier.at("outlook")) { Section(tx("Outlook"), onInfo = { explain = Explain.OUTLOOK }) { OutlookCard(o) } }
            }
            // Coins, currencies and commodities never pay out, so the card would only say "no dividend".
            val canPay = a.type == AssetType.STOCK || a.type == AssetType.ETF
            if (full != null && canPay) row.dividends?.let { d -> Section(tx("Dividends"), onInfo = { explain = Explain.DIVIDENDS }) { DividendCard(row, d) } }
            // Coming up: dated events ahead, and deal or legal headlines of the last 30 days.
            val today = LocalDate.now().toEpochDay()
            val earn = extras.insights?.data?.earnings
            val upcoming = remember(earn, full?.dividends) {
                buildList {
                    earn?.next?.let { sec ->
                        val eps = earn.coming.firstOrNull()?.expected
                        add(Upcoming(sec / 86_400, tx("Results"), eps?.let { txf("Expected profit {0} {1} a share", String.format(com.vibestocks.core.Lang.locale, "%.2f", it), earn.currency ?: row.currency.orEmpty()).replace("  ", " ") } ?: if (earn.nextEstimated) tx("Date estimated from past ones") else null))
                    }
                    val lastDiv = full?.dividends?.lastOrNull()?.amount
                    earn?.exDividend?.let { sec ->
                        add(Upcoming(sec / 86_400, tx("Dividend cut-off day"), lastDiv?.let { txf("Own it the day before to get about {0} {1} a share", String.format(com.vibestocks.core.Lang.locale, "%.2f", it), row.currency.orEmpty()) }))
                    }
                    earn?.dividendDate?.let { sec -> add(Upcoming(sec / 86_400, tx("Dividend paid"), null)) }
                }.filter { it.epochDay >= today }.distinctBy { it.title }.sortedBy { it.epochDay }
            }
            val resultsComing = upcoming.any { it.title == tx("Results") }
            val deals = remember(newsItems) { newsItems?.let { bigNews(it) }.orEmpty() }
            // What's happening: Analysts, Earnings and News for a stock; Inside and News for a fund; News for the rest.
            val ins = extras.insights
            val data = ins?.data
            val stockLike = a.type == AssetType.STOCK
            if (stockLike || a.type == AssetType.ETF) {
                val failed = ins != null && !ins.loading && ins.error != null && data == null
                if (ins != null && ins.needsConsent && data == null) {
                    Section(if (stockLike) tx("Analysts and earnings") else tx("Inside")) { ConsentCard(extras.consentDeclined, extras.onConsent) }
                } else if (ins == null || (ins.loading && data == null) || failed) {
                    Section(if (stockLike) tx("Analysts and earnings") else tx("Inside")) {
                        LoadNote(ins == null || ins.loading, ins?.error, if (stockLike) tx("Analyst views and earnings") else tx("Holdings"), extras.onRetryInsights)
                    }
                }
                data?.analysts?.let { an -> Box(Modifier.at("analysts")) { Section(tx("Analysts")) { AnalystsCard(an) } } }
                data?.earnings?.let { e -> Box(Modifier.at("earnings")) { Section(tx("Earnings")) { EarningsCard(e, splitNameTag(a.name).first, showNext = !resultsComing) } } }
                data?.holdings?.let { h -> Section(tx("Inside")) { InsideCard(h) { showInside = true } } }
            }
            if (upcoming.isNotEmpty() || deals.isNotEmpty()) Box(Modifier.at("coming")) { Section(tx("Coming up")) { ComingUpCard(upcoming, deals) } }
            Box(Modifier.at("news")) { Section(tx("News")) { NewsCard(extras.news, extras.german, extras.onGerman, extras.onRetryNews, exclude = deals.map { it.link }.toSet()) } }
            if (full != null && full.daily.size >= 200) Box(Modifier.at("trend")) { Section(tx("Trend")) { TrendCard(full.daily, benchmark?.history?.daily?.takeIf { it.size > 250 } ?: benchmark?.history?.monthly) } }
            if (full != null) Section(tx("Crash test"), onInfo = { explain = Explain.CRASH }) { CrashCard(full.monthly, onOpen = { showCrash = true }) }
            Section(tx("Key numbers"), onInfo = { explain = Explain.KEY_NUMBERS }) { MetricsGrid(m) }
            row.score?.let { Section(tx("Score breakdown"), onInfo = { explain = Explain.SCORE }) { Breakdown(it) } }
            if (full != null) {
                Section(tx("Calendar years"), onInfo = { explain = Explain.YEARS }) { YearBars(m.yearReturns) }
                Section(tx("Every month"), onInfo = { explain = Explain.MONTHS }) {
                    MonthlyTable(full.monthly, m.yearReturns.associate { it.year to it.returnPct })
                }
            }
            val at = BrokerRules.brokersFor(a, brokers)
            if (at.isNotEmpty()) Section(tx("Where to buy (approximate)")) {
                val c = MaterialTheme.colorScheme
                Row(Modifier.fillMaxWidth().padding(bottom = 4.dp)) {
                    Text(tx("Cheapest first"), style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant, modifier = Modifier.weight(1f))
                    Text(tx("Fee for a 1,000 € order"), style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant)
                }
                BrokerRules.byCost(at, TYPICAL_ORDER).forEachIndexed { i, b ->
                    if (i > 0) HorizontalDivider(color = c.outlineVariant)
                    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(b.name, style = MaterialTheme.typography.bodyMedium, color = if (b.closed) c.onSurfaceVariant else c.onSurface)
                            val extra = listOfNotNull(
                                if (b.closed) tx("closed, no new accounts") else null,
                                if (b.partial) tx("selection only") else null,
                                b.note,
                            ).joinToString(" · ")
                            if (extra.isNotEmpty()) Text(extra, style = MaterialTheme.typography.labelSmall, color = if (b.closed) c.error else c.onSurfaceVariant)
                        }
                        val f = b.fees
                        if (f != null && !b.closed) {
                            val cost = f.orderCost(TYPICAL_ORDER)
                            Text(money(cost, f.currency), fontWeight = FontWeight.SemiBold, color = if (cost == 0.0) Positive else c.onSurface,
                                modifier = Modifier.padding(start = 8.dp))
                        }
                    }
                }
                Text(
                    tx("Which broker carries it is estimated from what each broker generally offers") +
                        (checkedDate(feesChecked)?.let { txf("; fees checked {0}", it) } ?: "") + tx(". Check the broker's app before buying."),
                    style = MaterialTheme.typography.labelSmall,
                    color = c.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp),
                )
                TextButton(onClick = onOpenFees, contentPadding = PaddingValues(0.dp)) {
                    Text(tx("All broker fees"), fontWeight = FontWeight.Bold)
                }
            }

            val updated = lastUpdated?.let { java.time.format.DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm", com.vibestocks.core.Lang.locale).format(java.time.Instant.ofEpochMilli(it).atZone(java.time.ZoneId.systemDefault())) }
            Text(
                txf("Source: Yahoo Finance{0}. Daily stats use the last 5 years. Display only, not financial advice.", updated?.let { txf(", fetched {0}", it) } ?: ""),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    val open = explain
    val met = row.metrics
    if (open != null && met != null) {
        ExplainSheet(open, row.asset.name, met, row.score, onCrash = { explain = null; showCrash = true }, onDismiss = { explain = null })
    }
}

@Composable
internal fun Section(title: String, onInfo: (() -> Unit)? = null, content: @Composable () -> Unit) {
    Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                if (onInfo != null) InfoButton(txf("What is {0}?", title), onInfo)
            }
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun StatTile(label: String, value: String, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.onSurface, onInfo: () -> Unit) {
    Surface(onClick = onInfo, modifier = modifier, shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.padding(12.dp)) {
            // No ⓘ here (the whole tile opens the explanation), so the label has the full width; the number
            // shrinks before it would lose its unit.
            FitText(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, minScale = 0.75f)
            FitText(value, fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 20.sp, color = color)
        }
    }
}

/** The numbers on the detail page that have an ⓘ. */
private enum class Explain { GROWTH, YEARS_UP, MAX_DROP, DIVIDENDS, CRASH, KEY_NUMBERS, SCORE, YEARS, MONTHS, HYPE, OUTLOOK }

private fun pts(v: Double, max: Double) = String.format(com.vibestocks.core.Lang.locale, tx("%.1f of %.0f"), v, max)

/** What a number means, with this asset's own figures and its points in the score. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExplainSheet(what: Explain, name: String, m: Metrics, s: ScoreBreakdown?, onCrash: () -> Unit, onDismiss: () -> Unit) {
    val c = MaterialTheme.colorScheme
    var value: String? = null
    var valueColor: Color = c.onSurface
    val facts = mutableListOf<Pair<String, String>>()
    val title: String
    val body: String
    when (what) {
        Explain.GROWTH -> {
            title = tx("Growth per year"); value = pct(m.cagr, signed = true); valueColor = if (m.cagr >= 0) Positive else Negative
            body = txf("How much {0} grew per year on average over {1}, with dividends reinvested (CAGR). ", name, years(m.years)) +
                txf("In total that is {0}.", pct(m.totalReturn, 0, signed = true))
            s?.let { facts += tx("Points in the score") to pts(it.growth, Scoring.W_GROWTH) }
            facts += tx("Full points at") to tx("15 %/yr or more")
            facts += tx("No points at") to tx("0 %/yr or less")
        }
        Explain.YEARS_UP -> {
            title = tx("Years up"); value = pct(m.positiveYears, 0)
            val up = Math.round(m.positiveYears * m.fullYears)
            body = txf("The share of full calendar years that ended higher: {0} of {1}. The year so far doesn't count yet.", up, m.fullYears)
            s?.let { facts += tx("Points in the score") to pts(it.positiveYears, Scoring.W_POS_YEARS) }
            facts += tx("Positive 5-year periods") to pct(m.positive5y, 0)
            s?.let { facts += tx("Their points") to pts(it.positive5y, Scoring.W_POS_5Y) }
            facts += tx("Positive months") to pct(m.positiveMonths, 0)
        }
        Explain.MAX_DROP -> {
            title = tx("Deepest fall"); value = pct(m.maxDrawdown, 0); valueColor = Negative
            body = txf("The deepest fall from a high, on month-end prices. The longest time {0} stayed below an old high was ", name) +
                months(m.longestRecoveryMonths) + (if (m.stillRecovering) tx(", and it is still below it.") else ".")
            s?.let { facts += tx("Points in the score") to pts(it.drawdown, Scoring.W_DRAWDOWN) }
            facts += tx("Full points at") to tx("no drop")
            facts += tx("No points from") to tx("a 60 % drop")
            facts += tx("Now below its high by") to pct(m.currentDrawdown, 0)
        }
        Explain.DIVIDENDS -> { title = tx("Dividends"); body = HelpTopic.DIVIDENDS.body.joinToString("\n\n") }
        Explain.CRASH -> { title = tx("Crash test"); body = HelpTopic.CRASH.body.dropLast(1).joinToString("\n\n") }
        Explain.HYPE -> { title = tx("Hype check"); body = HelpTopic.HYPE.body.joinToString("\n\n") }
        Explain.OUTLOOK -> { title = tx("Outlook"); body = HelpTopic.OUTLOOK.body.joinToString("\n\n") }
        Explain.KEY_NUMBERS -> {
            title = tx("Key numbers")
            body = tx("Tap an underlined word for what it means.\n\n") +
                tx("• How steady (R²): how closely the price follows a straight upward line on a log chart. 1 is perfectly steady.\n") +
                tx("• Typical yearly swing (volatility): how much the price moves in a typical year. Lower is calmer.\n") +
                tx("• Worst 5-year span: the weakest growth per year over any 5 years in a row.\n") +
                tx("• Longest way back to a high: the longest wait to get back to an old high.\n") +
                tx("• Days up: the share of trading days that ended higher, over the last 5 years.")
        }
        Explain.SCORE -> {
            title = tx("Score breakdown"); value = s?.let { String.format(com.vibestocks.core.Lang.locale, "%.0f", it.total) }
            body = txf("The score rewards growing fast AND steadily. Each bar shows how many of its points {0} earned.", name) +
                if (m.years < 10) tx(" Its history is under 10 years, so the total is scaled down a little (×0.85 at 2 years, up to ×1.0 at 10 years).") else ""
            facts += tx("Growth") to tx("up to 30")
            facts += tx("Steadiness") to tx("up to 20")
            facts += tx("Positive years") to tx("up to 15")
            facts += tx("Positive 5-year periods") to tx("up to 15")
            facts += tx("Positive months") to tx("up to 10")
            facts += tx("Deepest fall") to tx("up to 10")
        }
        Explain.YEARS -> {
            title = tx("Calendar years")
            body = tx("One bar per calendar year: how much it gained (green, right) or lost (red, left), with dividends reinvested. A year marked * is the year so far.")
        }
        Explain.MONTHS -> {
            title = tx("Every month")
            body = tx("Every month of every year, green when it ended higher and red when it ended lower. Handy to spot bad stretches and how often they came.")
        }
    }
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = c.surfaceContainerHigh) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 22.dp, end = 22.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 22.sp)
                value?.let { Text("  ${it}", fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 22.sp, color = valueColor) }
            }
            Text(body, style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
            if (facts.isNotEmpty()) Column(Modifier.padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                facts.forEach { (k, v) ->
                    Row {
                        Text(k, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
                        Text(v, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            if (what == Explain.MAX_DROP || what == Explain.CRASH) {
                OutlinedButton(onClick = onCrash, modifier = Modifier.padding(top = 4.dp)) { Text(tx("Open crash test")) }
            }
        }
    }
}

@Composable
private fun MetricsGrid(m: Metrics) {
    // Plain labels; the underlined ones open the word's sheet, which also names the expert term.
    val items = listOf(
        Triple(tx("Growth per year"), Word.GROWTH, pct(m.cagr, signed = true)),
        Triple(tx("Total gain"), Word.TOTAL_GAIN, pct(m.totalReturn, 0, signed = true)),
        Triple(tx("History"), null, years(m.years) + tx(" since ") + LocalDate.now().minusDays((m.years * 365.25).toLong()).year),
        Triple(tx("Years up"), Word.YEARS_UP, txf("{0} of {1}", pct(m.positiveYears, 0), m.fullYears)),
        Triple(tx("5-year spans up"), Word.FIVE_YEARS, pct(m.positive5y, 0)),
        Triple(tx("Worst 5-year span"), null, m.worst5yCagr?.let { pct(it, signed = true) + tx("/yr") } ?: "–"),
        Triple(tx("Months up"), null, pct(m.positiveMonths, 0)),
        Triple(tx("Days up (last 5 y)"), null, pct(m.positiveDays, 0)),
        Triple(tx("How steady (0 to 1)"), Word.STEADY, String.format(com.vibestocks.core.Lang.locale, "%.2f", m.trendR2)),
        Triple(tx("Typical yearly swing"), Word.SWING, pct(m.volatility, 0)),
        Triple(tx("Deepest fall"), Word.DEEPEST_FALL, pct(m.maxDrawdown, 0)),
        Triple(tx("Longest way back to a high"), Word.WAY_BACK, months(m.longestRecoveryMonths) + if (m.stillRecovering) tx(" (ongoing)") else ""),
        Triple(tx("Now below its high by"), null, pct(m.currentDrawdown, 0)),
    )
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEach { (k, w, v) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (w != null) Box(Modifier.weight(1f)) { Term(k, WordAsk(w)) }
                else Text(k, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(v, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

/** The red card on a coin's page: big swings and nothing behind the price. */
@Composable
private fun CryptoRiskCard() {
    val c = MaterialTheme.colorScheme
    Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, color = c.errorContainer, contentColor = c.onErrorContainer) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.AutoMirrored.Filled.TrendingDown, null, Modifier.size(20.dp))
                Text(tx("Big swings, no company behind it"), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 8.dp))
            }
            Text(
                tx("Bitcoin has fallen by 75 % or more several times, and smaller coins worse. There are no profits or dividends: ") +
                    tx("the price is only what the next buyer pays. The high growth comes from tiny early prices and is unlikely to repeat. ") +
                    tx("Only put in money you could lose completely."),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

/** Tips that fit this stock or fund (share classes, Acc or Dist, currency), in a tinted card. */
@Composable
private fun GoodToKnow(row: Row) {
    val tips = Listing.tips(row.asset, row.currency)
    if (tips.isEmpty()) return
    val c = MaterialTheme.colorScheme
    Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, color = c.primaryContainer, contentColor = c.onPrimaryContainer) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Lightbulb, null, Modifier.size(20.dp))
                Text(tx("Good to know"), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 8.dp))
            }
            tips.take(3).forEach { t ->
                Column {
                    Text(t.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                    Text(t.body, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

@Composable
private fun Breakdown(s: ScoreBreakdown) {
    val parts = listOf(
        Triple(tx("Growth"), s.growth, Scoring.W_GROWTH),
        Triple(tx("Steadiness"), s.steadiness, Scoring.W_STEADY),
        Triple(tx("Years up"), s.positiveYears, Scoring.W_POS_YEARS),
        Triple(tx("5-year spans up"), s.positive5y, Scoring.W_POS_5Y),
        Triple(tx("Months up"), s.positiveMonths, Scoring.W_POS_MONTHS),
        Triple(tx("Deepest fall"), s.drawdown, Scoring.W_DRAWDOWN),
    )
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        parts.forEach { (label, v, max) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(label, Modifier.width(150.dp), style = MaterialTheme.typography.bodySmall)
                Box(Modifier.weight(1f).height(10.dp).background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(5.dp))) {
                    Box(Modifier.fillMaxWidth((v / max).toFloat().coerceIn(0f, 1f)).fillMaxHeight().background(MaterialTheme.colorScheme.primary, RoundedCornerShape(5.dp)))
                }
                Text(String.format(com.vibestocks.core.Lang.locale, "%4.1f / %.0f", v, max), Modifier.width(72.dp).padding(start = 8.dp), fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun YearBars(years: List<YearReturn>) {
    if (years.isEmpty()) { Text(tx("Not enough data")); return }
    val maxAbs = years.maxOf { abs(it.returnPct) }.coerceAtLeast(0.01)
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        years.reversed().forEach { y ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(y.year.toString() + if (y.partial) "*" else "", Modifier.width(52.dp), fontSize = 12.sp)
                // Left half = losses, right half = gains.
                Row(Modifier.weight(1f).height(12.dp)) {
                    Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.CenterEnd) {
                        if (y.returnPct < 0) Box(Modifier.fillMaxWidth((abs(y.returnPct) / maxAbs).toFloat()).fillMaxHeight().background(Negative, RoundedCornerShape(3.dp)))
                    }
                    Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.CenterStart) {
                        if (y.returnPct > 0) Box(Modifier.fillMaxWidth((y.returnPct / maxAbs).toFloat()).fillMaxHeight().background(Positive, RoundedCornerShape(3.dp)))
                    }
                }
                Text(pct(y.returnPct, 0, signed = true), Modifier.width(56.dp).padding(start = 6.dp), fontSize = 12.sp)
            }
        }
        if (years.any { it.partial }) Text(tx("* year to date"), style = MaterialTheme.typography.labelSmall)
    }
}

/** Grey ring with a dash in place of the score, for an asset whose prices look wrong. */
@Composable
private fun NotRanked(modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(76.dp).border(7.dp, c.surfaceContainerHighest, androidx.compose.foundation.shape.CircleShape), contentAlignment = Alignment.Center) {
            Text("–", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = c.onSurfaceVariant)
        }
        Text(tx("Not ranked"), style = MaterialTheme.typography.labelMedium, color = c.onSurfaceVariant)
    }
}

/** Red note on top of a detail page whose price history looks wrong (see [com.vibestocks.core.DataCheck]). */
@Composable
private fun WrongDataCard(issue: com.vibestocks.core.DataCheck.Issue) {
    val c = MaterialTheme.colorScheme
    Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, color = c.errorContainer) {
        Column(Modifier.padding(14.dp)) {
            Text(tx("Price history looks wrong"), style = MaterialTheme.typography.titleSmall, color = c.onErrorContainer)
            Text(
                issue.explain() + tx(" So it isn't scored or ranked, and the numbers below may be wrong."),
                style = MaterialTheme.typography.bodyMedium,
                color = c.onErrorContainer,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}
