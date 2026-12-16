package com.vibestocks.app.ui

import com.vibestocks.core.txf
import com.vibestocks.core.tx
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vibestocks.core.AssetType
import com.vibestocks.core.Kinds
import com.vibestocks.core.Listing

/** Groups of the word list, for the filter chips. */
enum class WordGroup(val label: String) { NAMES(tx("In names")), NUMBERS(tx("Numbers")), BUYING(tx("Buying")), FUNDS(tx("Funds")) }

/**
 * Every word the app explains: [title] is the plain word the app shows, [aka] the expert term
 * people meet elsewhere, [body] the explanation in plain language.
 */
enum class Word(val title: String, val aka: String?, val body: String, val group: WordGroup) {
    DIST(tx("Pays out"), tx("Dist, distributing"),
        tx("The fund passes the dividends of its companies on to you, as cash in your account, usually one to four times a year. Its twin that says “Reinvests” (Acc) keeps them and buys more shares, so its price grows faster instead."),
        WordGroup.NAMES),
    ACC(tx("Reinvests"), tx("Acc, accumulating, capitalising"),
        tx("The fund keeps the dividends of its companies and buys more shares with them. Nothing lands in your account; the fund's price grows instead. Handy for a long-term plan, because the money keeps working without you doing anything."),
        WordGroup.NAMES),
    US_LISTED(tx("US fund"), tx("US-listed"),
        tx("A fund listed on a US exchange. Most EU brokers can't sell these to private investors, because they have no EU key information document. They are in the app to compare with; to buy, look for a European fund on the same index."),
        WordGroup.NAMES),
    SHARE_CLASS(tx("Class A, B, C shares"), tx("share classes"),
        tx("One company, several kinds of share. They usually differ in votes at the shareholder meeting, not in what the business earns for you. Alphabet: A (GOOGL) has a vote, C (GOOG) has none, and both cost about the same. Berkshire Hathaway: B is worth 1/1,500 of the very pricey A share."),
        WordGroup.NAMES),
    CLASS_1C("1C, 1D", tx("Xtrackers share classes"),
        tx("How Xtrackers names its fund classes: 1 is the class number, C means it reinvests (capitalising), D means it pays out (distributing)."),
        WordGroup.NAMES),
    SYMBOL(tx("Symbol"), "ticker",
        tx("A short code for a stock or fund on one exchange, like VUSA.DE. The ending says where it trades: .DE Xetra Frankfurt, .F Frankfurt, .SW Swiss exchange, .PA Paris, .AS Amsterdam, .MI Milan, .L London, .CO Copenhagen; no ending means a US exchange. The same fund can have a different symbol elsewhere, so search the ISIN at your broker."),
        WordGroup.NAMES),
    ISIN("ISIN", tx("International Securities Identification Number"),
        tx("A 12-character ID like IE00B3XXRP09, the same on every exchange. Search it at your broker to get exactly this stock or fund. The first two letters say where it is registered: IE Ireland, LU Luxembourg, US United States, DE Germany."),
        WordGroup.NAMES),
    ETF("ETF", tx("exchange-traded fund"),
        tx("A fund you buy and sell like a share. One ETF holds many companies at once, for example about 1,400 in the MSCI World, so one company's troubles matter less. Most follow an index and cost little."),
        WordGroup.FUNDS),
    STOCK(tx("Stock"), "share",
        tx("A small piece of one company. Its price follows how that company does, so it can rise or fall much more than a fund that holds hundreds of companies."),
        WordGroup.NAMES),
    COMMODITY(tx("Commodity"), tx("ETC, exchange-traded commodity, Rohstoff"),
        tx("Gold, silver, oil and the like, bought like a share as an ETC. Physical ones (tagged Gold or Silver) are backed by metal in a vault, so they follow the metal price. A commodity pays no dividends and has no profits; its price is only what others pay for it."),
        WordGroup.FUNDS),
    FUTURES(tx("Rolls futures"), tx("futures-based ETC, roll costs, contango"),
        tx("Oil, gas or wheat can't sit in a vault, so these ETCs hold futures contracts and swap them for later ones every month. That swap often costs money, so over years the ETC can lag far behind the commodity itself. Oil ETCs lost money over long stretches when oil didn't."),
        WordGroup.FUNDS),
    CRYPTO(tx("Crypto"), tx("cryptocurrency, coins, Bitcoin"),
        tx("Digital coins like Bitcoin and Ether. There is no company, profit or dividend behind them: the price is only what the next buyer pays. Bitcoin has fallen by 75 % or more several times. Trade Republic, Scalable and others sell them directly."),
        WordGroup.BUYING),
    LEVERAGE(tx("Leverage"), tx("leveraged ETF, 2x, 3x, derivative"),
        Kinds.Risk.LEVERAGE.body, WordGroup.BUYING),
    SHORT(tx("Short"), tx("inverse, bear, derivative"),
        Kinds.Risk.SHORT.body, WordGroup.BUYING),
    KNOCKOUT(tx("Knock-out"), tx("turbo, mini future, warrant, derivative"),
        Kinds.Risk.KNOCKOUT.body, WordGroup.BUYING),
    INDEX(tx("Index"), null,
        tx("A list of companies picked by a fixed rule, like the 500 biggest in the US (S&P 500). An index fund simply holds all of them."),
        WordGroup.FUNDS),
    MSCI_WORLD(tx("MSCI World"), null,
        tx("An index of about 1,400 large and mid-sized companies from 23 developed countries, about 70 % of it US companies. The app uses iShares Core MSCI World (EUNL.DE) as the yardstick in Compare and the crash test."),
        WordGroup.FUNDS),
    ALL_WORLD(tx("FTSE All-World, ACWI"), null,
        tx("Like the MSCI World, plus emerging countries such as China, India and Taiwan: about 4,000 companies in one fund."),
        WordGroup.FUNDS),
    SP500("S&P 500", null, tx("An index of 500 of the biggest US companies."), WordGroup.FUNDS),
    NASDAQ100(tx("Nasdaq 100"), null,
        tx("An index of the 100 biggest companies on the US Nasdaq exchange, mostly technology, without banks."),
        WordGroup.FUNDS),
    UCITS("UCITS", null,
        tx("The EU's rules for funds sold to private investors. Funds listed in Europe, often based in Ireland or Luxembourg, follow them, so EU brokers can sell them."),
        WordGroup.FUNDS),
    TER("TER", tx("total expense ratio, yearly fund cost"),
        tx("What a fund costs per year, taken out of its price bit by bit, so you never see a bill. Big world and S&P 500 ETFs cost about 0.1 to 0.2 % a year. The app's growth numbers already include it, because they come from the real price."),
        WordGroup.FUNDS),
    SCORE(tx("Score"), null,
        tx("0 to 100 for how fast and how steadily something grew in the past: growth per year, how steady the climb was, how many years, 5-year spans and months ended up, and how deep the worst fall was. It doesn't predict the future."),
        WordGroup.NUMBERS),
    GROWTH(tx("Growth per year"), tx("CAGR, compound annual growth rate"),
        tx("The average gain per year, with dividends counted as if they were reinvested. +10 % per year turns 1,000 € into about 2,594 € after 10 years, because gains grow on top of gains."),
        WordGroup.NUMBERS),
    TOTAL_GAIN(tx("Total gain"), tx("total return"),
        tx("How much the whole history gained, dividends included. +200 % means 1,000 € became 3,000 €."),
        WordGroup.NUMBERS),
    STEADY(tx("How steady"), tx("R², steadiness"),
        tx("A number from 0 to 1 for how closely the price followed a straight upward line on a chart where every doubling is the same height. 1 is a perfectly even climb; around 0.9 is very steady; under 0.7 is bumpy."),
        WordGroup.NUMBERS),
    SWING(tx("Typical yearly swing"), "volatility",
        tx("How far the price usually moves up and down in a year. A broad world fund is around 15 %; a single tech stock often 30 % or more. Lower is calmer."),
        WordGroup.NUMBERS),
    DEEPEST_FALL(tx("Deepest fall"), tx("max drop, maximum drawdown"),
        tx("The biggest fall from a high to the lowest point after it, on month-end prices. −50 % means 1,000 € was worth 500 € at the worst moment."),
        WordGroup.NUMBERS),
    WAY_BACK(tx("Way back to a high"), tx("recovery time"),
        tx("How long it took to get back to an old high after a fall. Important for patience: some stocks needed over 10 years."),
        WordGroup.NUMBERS),
    YEARS_UP(tx("Years up"), tx("positive years"),
        tx("The share of full calendar years that ended higher than they started."),
        WordGroup.NUMBERS),
    FIVE_YEARS(tx("5-year spans up"), tx("positive 5-year periods"),
        tx("If you had bought in any month and held for 5 years: how often you would have ended up with a gain."),
        WordGroup.NUMBERS),
    DIVIDEND(tx("Dividend"), "payout",
        tx("Part of a company's profit paid to its owners, in cash per share. Funds that hold such companies either pass it on (Pays out) or reinvest it."),
        WordGroup.NUMBERS),
    YIELD(tx("Dividend yield"), tx("div, yield"),
        tx("The cash paid in the last 12 months, divided by today's price. 3 % means 30 € a year for every 1,000 € invested."),
        WordGroup.NUMBERS),
    PAYOUT_GROWTH(tx("Payout growth"), tx("dividend growth"),
        tx("How fast the yearly dividend per share grew on average. Steady raisers tend to be solid businesses."),
        WordGroup.NUMBERS),
    LOG_SCALE(tx("Log scale"), tx("logarithmic chart"),
        tx("A chart where each doubling is the same height, so 10 → 20 looks as big as 100 → 200. Fair for long histories, where a normal chart makes the early years look flat."),
        WordGroup.NUMBERS),
    BROKER(tx("Broker"), null,
        tx("The bank or app where you buy and hold stocks and funds, like Trade Republic or Scalable Capital. Your shares belong to you, even if the broker goes bust."),
        WordGroup.BUYING),
    ORDER_FEE(tx("Order fee"), null,
        tx("What the broker charges each time you buy or sell. Some charge 1 €, some nothing, some a share of the amount."),
        WordGroup.BUYING),
    SPREAD(tx("Spread"), null,
        tx("The small gap between the price you pay when buying and the price you get when selling at the same moment. Usually tiny for big ETFs, larger for small stocks and outside trading hours."),
        WordGroup.BUYING),
    CUSTODY(tx("Custody fee"), tx("Depotgebühr"),
        tx("A yearly fee just for holding your shares. Most online brokers in Germany charge none."),
        WordGroup.BUYING),
    SAVINGS_PLAN(tx("Savings plan"), tx("Sparplan"),
        tx("A fixed amount that buys into a fund or stock every month automatically, often without an order fee. The Plan tab shows what one would have become."),
        WordGroup.BUYING),
    FRACTIONS(tx("Fractional shares"), null,
        tx("Pieces of a share. Many brokers let you buy for 10 € even if one share costs 400 €, mostly through savings plans."),
        WordGroup.BUYING),
    EXCHANGE(tx("Exchange"), tx("Xetra, stock market"),
        tx("The marketplace where shares change hands, like Xetra in Frankfurt or the New York Stock Exchange. Your broker sends your order there."),
        WordGroup.BUYING),
    CURRENCY(tx("Currency"), tx("exchange rate"),
        tx("A stock priced in dollars also moves with the dollar. If the euro rises 10 % against the dollar, a US stock that stayed flat is worth about 9 % less to you in euros."),
        WordGroup.BUYING),
    TAX_FREE(tx("Tax-free allowance"), tx("Sparerpauschbetrag, Freistellungsauftrag"),
        tx("In Germany, the first 1,000 € of investment income a year (2,000 € for couples) is tax-free. Give your broker an exemption order (Freistellungsauftrag) so it doesn't hold back tax."),
        WordGroup.BUYING),
    ;

    companion object {
        /** The word for a name tag like "Dist". */
        fun forTag(tag: String): Word? = when (tag) {
            "Dist" -> DIST
            "Acc" -> ACC
            "US-listed" -> US_LISTED
            Kinds.FUTURES_TAG -> FUTURES
            tx("Gold"), tx("Silver"), tx("Platinum"), tx("Palladium"), tx("Metals") -> COMMODITY
            Kinds.Risk.LEVERAGE.tag -> LEVERAGE
            Kinds.Risk.SHORT.tag -> SHORT
            Kinds.Risk.KNOCKOUT.tag -> KNOCKOUT
            else -> null
        }

        /** The word for an asset's type, shown next to its symbol. */
        fun forType(t: AssetType): Word = when (t) {
            AssetType.STOCK -> STOCK
            AssetType.ETF -> ETF
            AssetType.COMMODITY -> COMMODITY
            AssetType.CRYPTO -> CRYPTO
            AssetType.CURRENCY -> CURRENCY
        }

        fun forRisk(r: Kinds.Risk): Word = when (r) {
            Kinds.Risk.LEVERAGE -> LEVERAGE
            Kinds.Risk.SHORT -> SHORT
            Kinds.Risk.KNOCKOUT -> KNOCKOUT
        }
    }
}

/** The plain word for a name tag: "Dist" → "Pays out". */
fun plainTag(tag: String): String = Word.forTag(tag)?.title ?: tag

/** A word to explain, with what it means for one asset (shown under "For this one"). */
data class WordAsk(val word: Word, val facts: List<Pair<String, String>> = emptyList())

/** Opens a word's sheet from anywhere; set in MainActivity. */
val LocalOpenWord = staticCompositionLocalOf<(WordAsk) -> Unit> { {} }

/** What a name tag means for this row's fund. */
fun tagFacts(word: Word, row: Row): List<Pair<String, String>> {
    val out = mutableListOf<Pair<String, String>>()
    val d = row.dividends
    if (word == Word.DIST && d != null && d.pays) {
        d.yield?.let { out += tx("Paid in the last 12 months") to pct(it) }
        if (d.paymentsPerYear > 0) out += tx("Payouts per year") to d.paymentsPerYear.toString()
    }
    Listing.TWINS[row.asset.symbol]?.let { out += (if (word == Word.DIST) tx("Twin that reinvests") else tx("Twin that pays out")) to it }
    return out
}

/** A dotted line under a word that can be tapped for its meaning. */
fun Modifier.dottedUnderline(color: Color): Modifier = drawBehind {
    val y = size.height - 1.dp.toPx()
    drawLine(color, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 2.dp.toPx())))
}

/** A word with a dotted underline that opens its sheet when tapped. */
@Composable
fun Term(
    text: String,
    ask: WordAsk,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.bodyMedium,
    color: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    val open = LocalOpenWord.current
    Text(
        text,
        style = style,
        color = color,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier.clickable { open(ask) }.dottedUnderline(color.copy(alpha = 0.7f)).padding(bottom = 2.dp),
    )
}

/** One word explained in a bottom sheet, with the expert term and this asset's own facts. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WordSheet(ask: WordAsk, onAll: () -> Unit, onDismiss: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val w = ask.word
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = c.surfaceContainerHigh) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 22.dp, end = 22.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column {
                Text(w.title, fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 22.sp)
                w.aka?.let { Text(txf("Also called {0}", it), style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant) }
            }
            Text(w.body, style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
            if (ask.facts.isNotEmpty()) Surface(shape = MaterialTheme.shapes.medium, color = c.surfaceContainer, modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(tx("For this one"), style = MaterialTheme.typography.labelLarge)
                    ask.facts.forEach { (k, v) ->
                        Row {
                            Text(k, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
                            Text(v, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
            TextButton(onClick = onAll, contentPadding = PaddingValues(0.dp)) {
                Text(tx("All words explained"), fontWeight = FontWeight.Bold)
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, Modifier.size(18.dp))
            }
        }
    }
}

/** The word list: search, filter by group, every word with its meaning. */
@Composable
fun WordsScreen(onBack: () -> Unit) {
    val c = MaterialTheme.colorScheme
    var query by rememberSaveable { mutableStateOf("") }
    var group by rememberSaveable { mutableStateOf<WordGroup?>(null) }
    val q = query.trim().lowercase()
    val shown = Word.entries
        .filter { group == null || it.group == group }
        .filter { q.isEmpty() || it.title.lowercase().contains(q) || it.aka?.lowercase()?.contains(q) == true || it.body.lowercase().contains(q) }
        .sortedBy { it.title.lowercase() }
    Scaffold(
        topBar = {
            ScreenTitle(
                tx("Words explained"),
                txf("{0} words in plain language", Word.entries.size),
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, tx("Back")) } },
            )
        },
    ) { pad ->
        LazyColumn(Modifier.padding(pad).fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp)) {
            item {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(tx("Search words, e.g. Dist or ISIN")) },
                    leadingIcon = { Icon(Icons.Default.Search, null) },
                    singleLine = true,
                    shape = CircleShape,
                    colors = OutlinedTextFieldDefaults.colors(unfocusedContainerColor = c.surfaceContainer, focusedContainerColor = c.surfaceContainer, unfocusedBorderColor = Color.Transparent),
                    modifier = Modifier.fillMaxWidth(),
                )
                LazyRow(Modifier.padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item { GroupChip(tx("All"), group == null) { group = null } }
                    items(WordGroup.entries) { g -> GroupChip(g.label, group == g) { group = if (group == g) null else g } }
                }
            }
            if (shown.isEmpty()) item {
                Text(txf("No word matches “{0}”.", query), color = c.onSurfaceVariant, modifier = Modifier.padding(vertical = 16.dp))
            }
            items(shown, key = { it.name }) { w ->
                Surface(shape = MaterialTheme.shapes.medium, color = c.surfaceContainer, modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                        Text(w.title, style = MaterialTheme.typography.titleSmall)
                        w.aka?.let { Text(txf("Also called {0}", it), style = MaterialTheme.typography.labelSmall, color = c.primary) }
                        Spacer(Modifier.height(4.dp))
                        Text(w.body, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
                    }
                }
            }
            item {
                HorizontalDivider(color = c.outlineVariant, modifier = Modifier.padding(vertical = 8.dp))
                Text(tx("Display only, not financial advice."), style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun GroupChip(label: String, on: Boolean, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    FilterChip(
        selected = on,
        onClick = onClick,
        label = { Text(label) },
        shape = CircleShape,
        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = c.secondary, selectedLabelColor = c.onSecondary),
    )
}
