package com.vibestocks.app.ui

import com.vibestocks.core.txf
import com.vibestocks.core.tx
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vibestocks.core.AssetType
import com.vibestocks.core.InvestPlan
import com.vibestocks.core.InvestPlan.Goal
import com.vibestocks.core.InvestPlan.Outcome
import com.vibestocks.core.InvestPlan.Profile
import com.vibestocks.core.InvestPlan.Style
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.roundToInt

private val Amber = Color(0xFFF5C26B)
private val PartColors = listOf(Color(0xFF7FD8E8), Color(0xFFB79BFF), Color(0xFF3DDC97), Color(0xFFF5C26B))
private val WayColors = listOf(Color(0xFF3DDC97), Color(0xFF7FD8E8), Color(0xFFF5C26B), Color(0xFFFF8A7A))
private val YEARS = listOf(1, 3, 5, 10, 20)

const val NOT_ADVICE = "Not financial advice. VibeStocks shows past prices and rough estimates, not a recommendation to buy anything. You decide, and you carry the risk."

private fun euro(v: Double) = String.format(com.vibestocks.core.Lang.locale, "%,.0f €", v)

/** What the profile needs from one fund or share: name and swing from the app's own numbers. */
private data class Fund(val symbol: String, val name: String, val vol: Double, val drop: Double)

private data class PlanResult(
    val profile: Profile,
    val parts: List<InvestPlan.Part>,
    val mix: Outcome?,
    val mixSwing: Double,
    val ways: List<Pair<InvestPlan.Way, Outcome?>>,
)

/**
 * "My profile" on the Plan tab: amount, time span, style and goal in one card; below it a ready mix with its
 * possible outcome and chance of a loss, then the calm-to-risky alternatives, each with its own warning.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileContent(state: UiState, startWithAdvice: Boolean = false, skipAdvice: Boolean = false, startStyle: String? = null, onBets: () -> Unit = {}) {
    val c = MaterialTheme.colorScheme
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("ui", Context.MODE_PRIVATE) }
    var amountText by rememberSaveable { mutableStateOf("100") }
    var monthly by rememberSaveable { mutableStateOf(true) }
    var years by rememberSaveable { mutableStateOf(10) }
    var style by rememberSaveable { mutableStateOf(Style.entries.firstOrNull { it.name == startStyle } ?: Style.BALANCED) }
    var goal by rememberSaveable { mutableStateOf(Goal.GROW) }
    var tips by rememberSaveable { mutableStateOf(false) }
    var advice by rememberSaveable { mutableStateOf(startWithAdvice || (!skipAdvice && !prefs.getBoolean("profile_ok", false))) }
    val amount = amountText.filter { it.isDigit() }.take(7).toDoubleOrNull()?.coerceAtLeast(1.0) ?: 0.0

    val funds = remember(state.rows) {
        state.rows.mapNotNull { r ->
            val m = r.metrics ?: return@mapNotNull null
            if (r.issue != null) null else r.asset.symbol to Fund(r.asset.symbol, splitNameTag(r.asset.name).first, m.volatility, m.maxDrawdown)
        }.toMap()
    }
    // The risky step uses the best-scored single company with at least 10 years of history.
    val share = remember(state.rows) {
        state.rows.filter { it.asset.type == AssetType.STOCK && it.score != null && it.issue == null && (it.metrics?.years ?: 0.0) >= 10 }
            .maxByOrNull { it.score!!.total }?.asset?.symbol
    }
    val profile = Profile(amount, monthly, years, style, goal)
    val result by produceState<PlanResult?>(null, profile, funds, share) {
        value = withContext(Dispatchers.Default) {
            val vols = funds.mapValues { it.value.vol }
            val parts = InvestPlan.available(InvestPlan.mix(style, goal, share), vols)
            PlanResult(
                profile, parts,
                InvestPlan.outcome(parts, vols, profile, paths = 2000),
                InvestPlan.mixSwing(parts, vols),
                InvestPlan.ways(goal, share).map { w -> w to funds[w.symbol]?.let { InvestPlan.single(w.symbol, w.kind, it.vol, profile, paths = 2000) } },
            )
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // 1. The whole profile in one card, every choice on one line.
        Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, color = c.surfaceContainer) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(tx("How much"), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
                    OutlinedTextField(
                        amountText, { amountText = it.filter(Char::isDigit).take(7) },
                        singleLine = true,
                        suffix = { Text("€") },
                        textStyle = TextStyle(fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 20.sp, textAlign = TextAlign.End),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.width(150.dp),
                    )
                }
                Segmented(listOf(false, true), monthly, label = { if (it) tx("Every month") else tx("Once") }, onPick = { monthly = it }, height = 36.dp)
                Label(tx("For how long"))
                Segmented(YEARS, years, label = { if (it == 1) tx("1 year") else if (it == 20) tx("20+ y") else txf("{0} years", it) }, onPick = { years = it }, height = 36.dp)
                Label(tx("How much up and down can you take?"))
                Segmented(Style.entries, style, label = { it.short }, onPick = { style = it }, height = 36.dp)
                Text(style.about, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
                Label(tx("What for"))
                Segmented(Goal.entries, goal, label = { it.short }, onPick = { goal = it }, height = 36.dp)
                Text(goal.about, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
            }
        }

        // 2. Things to know first, as one tappable line.
        Surface(onClick = { tips = true }, shape = MaterialTheme.shapes.medium, color = c.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
            Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Warning, null, tint = Amber, modifier = Modifier.size(20.dp))
                Text(
                    tx("Before you start: emergency money first, nothing is truly safe, spread it out, fees and taxes"),
                    Modifier.weight(1f).padding(horizontal = 10.dp), style = MaterialTheme.typography.bodyMedium,
                )
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, tx("Open"), tint = c.onSurfaceVariant)
            }
        }
        if (years < 5 && style != Style.SAFE) {
            Warn(tx("Under 5 years, shares can easily be down just when you need the money. For a short time, calmer is usually wiser."))
        }

        val r = result
        if (amount <= 0) {
            Text(tx("Enter an amount to see your options."), color = c.onSurfaceVariant)
        } else if (r == null || funds.isEmpty()) {
            Text(if (state.refreshing) tx("Loading prices…") else tx("No price data yet."), color = c.onSurfaceVariant)
        } else {
            MixCard(r, funds)
            Text(tx("Other ways"), fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 19.sp, modifier = Modifier.padding(top = 6.dp))
            Text(tx("Calm to risky, one fund or share each. Tap one for its range and risks."), style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
            r.ways.forEach { (w, o) -> funds[w.symbol]?.let { WayCard(w, it, o, r.profile) } }
            if (style == Style.RISKY) BetsCard(onBets)
        }
        Text(NOT_ADVICE, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
    }

    if (tips) {
        ModalBottomSheet(onDismissRequest = { tips = false }, containerColor = c.surfaceContainerHigh) {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 22.dp, end = 22.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(tx("Before you start"), fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 22.sp)
                Tip(tx("Emergency money first"), tx("Keep 3 to 6 months of living costs on a savings account before you invest. Then a broken car or a lost job never forces you to sell at a bad moment."))
                Tip(tx("Nothing is truly safe"), tx("Even broad world ETFs fell 30 to 50 % in bad years (2008–09, early 2020). They are only safer if you can wait it out, often for several years. Only invest money you can leave alone."))
                Tip(tx("Spread it out"), tx("Many companies beat one. A single company can go to zero; a world ETF holds over 1,000 of them. Short-term bets like bought options often expire worthless."))
                Tip(tx("Fees and taxes"), tx("Savings plans are free at Trade Republic and Scalable; a single order costs about 1 € (see Broker fees in Settings). In Germany gains above 1,000 € a year (2,000 € for couples) are taxed at about 26.4 %. Fill in an exemption order (Freistellungsauftrag) at your broker."))
            }
        }
    }
    if (advice) {
        val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { advice = false; prefs.edit().putBoolean("profile_ok", true).apply() },
            sheetState = sheet, containerColor = c.surfaceContainerHigh,
        ) {
            Column(Modifier.fillMaxWidth().padding(start = 22.dp, end = 22.dp, bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(tx("Before you look: this isn't advice"), fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 22.sp)
                Text(tx("The helper shows ways people invest and how bumpy each has been. It doesn't know your whole situation and doesn't recommend anything."), style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
                Text(tx("Outcome ranges are estimates from past prices. Real results can be better or much worse, and you can lose money."), style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
                Button(onClick = { advice = false; prefs.edit().putBoolean("profile_ok", true).apply() }, modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) {
                    Text(tx("I understand"))
                }
                Text(tx("The same note stays at the bottom of the results."), style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant, modifier = Modifier.align(Alignment.CenterHorizontally))
            }
        }
    }
}

@Composable
private fun Label(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
}

@Composable
private fun Tip(title: String, body: String) {
    Column {
        Text(title, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
        Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** A warning line that uses the full width, so short phrases don't break into many lines. */
@Composable
private fun Warn(text: String, color: Color = Amber) {
    Row(Modifier.fillMaxWidth()) {
        Icon(Icons.Default.Warning, null, tint = color, modifier = Modifier.padding(top = 2.dp).size(16.dp))
        Text(text, Modifier.padding(start = 8.dp), style = MaterialTheme.typography.bodyMedium, color = color)
    }
}

@Composable
private fun LossChance(o: Outcome?) {
    if (o == null) return
    val p = (o.lossChance * 100).roundToInt()
    val col = when {
        p >= 30 -> Negative
        p >= 10 -> Amber
        else -> Positive
    }
    Column(horizontalAlignment = Alignment.End) {
        Text("${p} %", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = col)
        Text(tx("chance of loss"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Bad / typical / good on one bar, with a dashed mark where the money paid in sits. */
@Composable
private fun OutcomeBar(o: Outcome, color: Color) {
    val c = MaterialTheme.colorScheme
    val max = maxOf(o.good, o.paid) * 1.08
    fun f(v: Double) = (v / max).toFloat().coerceIn(0f, 1f)
    BoxWithConstraints(Modifier.fillMaxWidth().height(28.dp).padding(vertical = 2.dp)) {
        val w = maxWidth
        Box(Modifier.align(Alignment.CenterStart).fillMaxWidth().height(6.dp).clip(CircleShape).background(c.outlineVariant))
        Box(
            Modifier.align(Alignment.CenterStart).offset(x = w * f(o.bad)).width((w * (f(o.good) - f(o.bad))).coerceAtLeast(4.dp))
                .height(12.dp).clip(CircleShape).background(color),
        )
        Box(Modifier.align(Alignment.CenterStart).offset(x = w * f(o.paid) - 1.dp).width(2.dp).fillMaxHeight().background(c.onSurfaceVariant.copy(alpha = 0.7f)))
        Box(Modifier.align(Alignment.CenterStart).offset(x = w * f(o.typical) - 1.5.dp).width(3.dp).height(20.dp).clip(RoundedCornerShape(2.dp)).background(c.onSurface))
    }
    Row(Modifier.fillMaxWidth()) {
        BarLabel(tx("Bad"), o.bad, Modifier.weight(1f), TextAlign.Start)
        BarLabel(tx("Typical"), o.typical, Modifier.weight(1f), TextAlign.Center)
        BarLabel(tx("Good"), o.good, Modifier.weight(1f), TextAlign.End)
    }
    Text(
        txf("Grey line: the {0} you put in. 1 in 10 results end below Bad, 1 in 10 above Good.", euro(o.paid)),
        style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant, modifier = Modifier.padding(top = 2.dp),
    )
}

@Composable
private fun BarLabel(k: String, v: Double, modifier: Modifier, align: TextAlign) {
    Column(modifier) {
        Text(k, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = align, modifier = Modifier.fillMaxWidth())
        Text(euro(v), fontWeight = FontWeight.SemiBold, fontSize = 14.sp, textAlign = align, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun MixCard(r: PlanResult, funds: Map<String, Fund>) {
    val c = MaterialTheme.colorScheme
    Surface(
        Modifier.fillMaxWidth().border(1.5.dp, c.primary, MaterialTheme.shapes.large),
        shape = MaterialTheme.shapes.large, color = c.surfaceContainer,
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Explore, null, tint = c.primary, modifier = Modifier.size(22.dp))
                Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                    Text(txf("A mix that fits {0}", r.profile.style.label), fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    Text(
                        txf("{0} funds, put back to these shares once a year", r.parts.size),
                        style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant,
                    )
                }
                LossChance(r.mix)
            }
            Row(Modifier.fillMaxWidth().height(14.dp).clip(CircleShape)) {
                r.parts.forEachIndexed { i, p -> Box(Modifier.weight(p.weight.toFloat()).fillMaxHeight().background(PartColors[i % PartColors.size])) }
            }
            r.parts.forEachIndexed { i, p ->
                val f = funds[p.symbol]
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(10.dp).clip(RoundedCornerShape(3.dp)).background(PartColors[i % PartColors.size]))
                    Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                        Text(f?.name ?: p.symbol, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            p.symbol + (f?.let { tx(" · deepest past fall ") + pct(it.drop, 0) } ?: ""),
                            style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant,
                        )
                    }
                    Text("${(p.weight * 100).roundToInt()} %", fontWeight = FontWeight.SemiBold)
                }
            }
            r.mix?.let {
                Spacer(Modifier.height(2.dp))
                Text(
                    txf("What {0} could become in {1} {2}", euro(it.paid), r.profile.years, if (r.profile.years == 1) tx("year") else tx("years")),
                    fontWeight = FontWeight.SemiBold,
                )
                OutcomeBar(it, Color(0xFF3DDC97))
            }
            Text(
                txf("Typical yearly swing about ±{0} %", (r.mixSwing * 100).roundToInt()),
                style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant,
            )
            if (r.parts.any { it.symbol == InvestPlan.WORLD }) {
                Warn(tx("Not truly safe: world ETFs fell about 50 % in 2008–09, before this fund's data starts. Safer only if you can wait it out."))
            }
            if (r.parts.any { it.symbol !in setOf(InvestPlan.WORLD, InvestPlan.TECH, InvestPlan.CASH, InvestPlan.INFLATION_BONDS, InvestPlan.DIVIDEND) }) {
                Warn(tx("Includes one single company. It can go to zero."))
            }
        }
    }
}

@Composable
private fun WayCard(w: InvestPlan.Way, f: Fund, o: Outcome?, profile: Profile) {
    val c = MaterialTheme.colorScheme
    var open by rememberSaveable(w.symbol) { mutableStateOf(false) }
    val col = WayColors[(w.level - 1).coerceIn(0, 3)]
    val fits = when (profile.style) {
        Style.SAFE -> 1
        Style.BALANCED -> 2
        Style.GROWTH -> 3
        Style.RISKY -> 4
    } == w.level
    Surface(onClick = { open = !open }, shape = MaterialTheme.shapes.large, color = c.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(28.dp).clip(RoundedCornerShape(8.dp)).background(col.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
                    Text("${w.level}", color = col, fontFamily = Display, fontWeight = FontWeight.Bold)
                }
                Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(w.title, fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                        if (fits) Text(
                            tx("Your style"), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = c.onPrimaryContainer,
                            modifier = Modifier.padding(start = 6.dp).clip(RoundedCornerShape(6.dp)).background(c.primaryContainer).padding(horizontal = 6.dp, vertical = 1.dp),
                        )
                    }
                    Text("${f.name} · ${w.symbol}", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                LossChance(o)
                Icon(if (open) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown, if (open) "Fold" else tx("Open"), tint = c.onSurfaceVariant)
            }
            if (open) {
                o?.let { OutcomeBar(it, col) }
                Row {
                    Text(tx("Deepest past fall "), style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
                    Text(pct(f.drop, 0), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.weight(1f))
                    Text(tx("Yearly swing "), style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
                    Text("±" + pct(f.vol, 0), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                }
                Warn(w.warning)
            }
        }
    }
}

/** Short-term bets, only for the Risky style: what can be lost, kept apart from long-term investing. */
@Composable
private fun BetsCard(onOpen: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Surface(
        onClick = onOpen,
        modifier = Modifier.fillMaxWidth().border(1.dp, Negative.copy(alpha = 0.4f), MaterialTheme.shapes.large),
        shape = MaterialTheme.shapes.large, color = c.surfaceContainer,
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Bolt, null, tint = Negative, modifier = Modifier.size(22.dp))
                Column(Modifier.padding(start = 10.dp)) {
                    Text(tx("Short-term bets"), fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text(tx("Shown because you picked Risky · days to weeks"), style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
                }
            }
            BetKind(tx("Lose at most what you put in"), Amber, tx("Shares bought on a short-term signal, bought call or put options, knock-outs and warrants. Bought options often expire worthless."))
            BetKind(tx("Can lose more than you put in"), Negative, tx("Short selling, selling (writing) options, buying on credit (margin) and futures. In the EU, retail CFD accounts can't go below zero, but most of them lose money."))
            Text(tx("No outcome range here: short moves can't be estimated from long-term history."), style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
            Text(tx("See tonight's bets on the Bets tab ›"), color = c.primary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
        }
    }
}

@Composable
private fun BetKind(title: String, color: Color, body: String) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surface).padding(12.dp)) {
        Text(title, color = color, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        Text(body, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 2.dp))
    }
}

/** The Plan tab: "My profile" (the investment helper) and the Savings plan, switched at the top. */
@Composable
fun PlanScreen(state: UiState, startInSavings: Boolean = false, startWithAdvice: Boolean = false, skipAdvice: Boolean = false, startStyle: String? = null, onBets: () -> Unit = {}) {
    var savings by rememberSaveable { mutableStateOf(startInSavings) }
    val header: @Composable () -> Unit = {
        ScrollingTitle(tx("Plan"), if (savings) tx("What a monthly plan would have become") else tx("Ways to invest, with their risks"), sidePadding = 16.dp)
        Segmented(listOf(false, true), savings, label = { if (it) tx("Savings plan") else tx("My profile") }, onPick = { savings = it })
    }
    if (savings) {
        SavingsScreen(state, header)
    } else {
        androidx.compose.material3.Scaffold { pad ->
            Column(
                Modifier.padding(pad).fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                header()
                ProfileContent(state, startWithAdvice, skipAdvice, startStyle, onBets)
            }
        }
    }
}
