package com.vibestocks.app.ui

import com.vibestocks.core.txf
import com.vibestocks.core.tx
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.layout.IntrinsicSize
import com.vibestocks.core.Bet
import com.vibestocks.core.BetKind
import com.vibestocks.core.BetSide
import com.vibestocks.core.Bets
import com.vibestocks.core.Odds
import com.vibestocks.core.Payoff
import com.vibestocks.core.Quality
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/** The Bets tab's own colours: amber for "lose at most your stake", red for "can lose more". */
private class BetColors(val amber: Color, val amberBg: Color, val red: Color, val redBg: Color, val blueBg: Color, val blue: Color, val capBg: Color)

@Composable
private fun betColors(): BetColors {
    val c = MaterialTheme.colorScheme
    val dark = c.background.luminance() < 0.5f
    return if (dark) BetColors(Color(0xFFFFB547), Color(0xFF2A1F08), c.error, Color(0xFF3A1512), Color(0xFF14324A), Color(0xFF9FD3FF), Color(0xFF0D2A20))
    else BetColors(Color(0xFF9A5B00), Color(0xFFFFF1D6), c.error, Color(0xFFFDE3DF), Color(0xFFDDEEFF), Color(0xFF1C5D99), Color(0xFFD9F2E9))
}

private val DAY = DateTimeFormatter.ofPattern("EEE d MMM", com.vibestocks.core.Lang.locale)
private val DM = DateTimeFormatter.ofPattern("d MMM", com.vibestocks.core.Lang.locale)

private fun dayText(day: Long, today: Long): String {
    val d = LocalDate.ofEpochDay(day).format(DAY)
    return when (day - today) {
        0L -> txf("{0} · today", d)
        1L -> "${d} · tomorrow"
        in 2..13 -> txf("{0} · in {1} days", d, day - today)
        -1L -> txf("{0} · yesterday", d)
        else -> d
    }
}

private fun pct(f: Double) = "${(abs(f) * 100).roundToInt()} %"
private fun signedPct(f: Double) = (if (f >= 0) "+" else "−") + pct(f)
private fun price(b: Bet) = String.format(com.vibestocks.core.Lang.locale, if (b.price >= 1000) "%,.2f" else "%.2f", b.price) + " " + b.currency

private fun changeText(b: Bet): String =
    b.change?.let { c -> b.changeFrom?.let { txf(" · {0} since {1}", signedPct(c), LocalDate.ofEpochDay(it).format(DM)) } }.orEmpty()

private fun subLine(b: Bet): String = "${b.symbol} · ${price(b)}${changeText(b)}"

@Composable
fun BetsScreen(
    vm: BetsViewModel,
    onOpenStock: (String) -> Unit,
    onHelp: () -> Unit,
    onAskPermission: () -> Unit,
    startSide: BetSide? = null,
    startBet: String? = null,
    startSheet: Boolean = false,
    startGate: Boolean = false,
) {
    val state by vm.state.collectAsStateWithLifecycle()
    var openId by rememberSaveable { mutableStateOf(startBet) }
    var sheet by rememberSaveable { mutableStateOf(startSheet) }
    var gate by rememberSaveable { mutableStateOf(startGate) }
    LaunchedEffect(Unit) {
        startSide?.let { vm.setSide(it) }
        vm.startDaily()
        if (vm.shouldAskPermission()) { vm.permissionAsked(); onAskPermission() }
    }
    // CI: "first" opens the first bet on the list once it has loaded.
    LaunchedEffect(state.file, state.side) { if (openId == "first" && (startSide == null || state.side == startSide)) state.visible.firstOrNull()?.let { openId = it.id } }
    val today = LocalDate.now().toEpochDay()
    val open = openId?.let { id -> state.file?.bets?.firstOrNull { it.id == id } }
    if (open != null) {
        BackHandler { openId = null }
        BetDetail(open, starred = open.id in state.starred, onStar = { vm.toggleStar(open) }, onBack = { openId = null }, onOpenStock = { onOpenStock(open.symbol) }, today = today)
        return
    }
    val bc = betColors()
    val c = MaterialTheme.colorScheme
    LazyColumn(Modifier.fillMaxSize().statusBarsPadding(), contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            ScrollingTitle(tx("Bets"), tx("Short-term · high risk"), actions = {
                IconButton(onClick = { vm.refresh() }) { Icon(Icons.Default.Refresh, tx("Refresh")) }
                IconButton(onClick = { sheet = true }) { Icon(Icons.Default.Tune, tx("Signal types and notifications")) }
                IconButton(onClick = onHelp) { Icon(Icons.AutoMirrored.Filled.HelpOutline, tx("Help")) }
            })
        }
        item {
            // The two halves: what you can lose decides where a bet lives.
            Row(Modifier.padding(horizontal = 12.dp).fillMaxWidth().background(c.surfaceContainer, RoundedCornerShape(16.dp)).padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf(BetSide.STAKE, BetSide.MORE).forEach { side ->
                    val on = state.side == side
                    val fg = if (side == BetSide.STAKE) bc.amber else bc.red
                    Column(
                        Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(if (on) (if (side == BetSide.STAKE) bc.amberBg else bc.redBg) else Color.Transparent)
                            .clickable { vm.setSide(side); if (side == BetSide.MORE && !state.gateAccepted) gate = true }.padding(vertical = 8.dp, horizontal = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        val col = if (on) fg else c.onSurfaceVariant
                        // Short title with the count in a small bubble; the line under it may wrap, so nothing is cut.
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            FitText(if (side == BetSide.STAKE) tx("Stake only") else tx("Can lose more"), Modifier.weight(1f, fill = false), fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = col)
                            Text("${state.count(side)}", Modifier.padding(start = 5.dp).border(1.dp, col, RoundedCornerShape(50)).padding(horizontal = 5.dp),
                                fontSize = 10.sp, fontWeight = FontWeight.Bold, color = col, maxLines = 1)
                        }
                        Text(if (side == BetSide.STAKE) tx("Shares, calls, warrants") else tx("Short, sell options, margin"),
                            fontSize = 11.sp, lineHeight = 14.sp, color = col, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                    }
                }
            }
        }
        item {
            val more = state.side == BetSide.MORE
            Row(Modifier.padding(12.dp, 10.dp).fillMaxWidth().background(if (more) bc.redBg else bc.amberBg, RoundedCornerShape(14.dp)).padding(10.dp, 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.Warning, null, tint = if (more) bc.red else bc.amber, modifier = Modifier.size(16.dp).padding(top = 1.dp))
                Text(
                    if (more) tx("Here a loss can be bigger than what you put in. Exception: EU brokers must stop CFD losses at your account balance, so it depends on broker and country.")
                    else tx("Rough odds from past cases, not advice. A stock can go to zero, and bought options and warrants often expire worthless, but you never lose more than you put in."),
                    fontSize = 12.sp, lineHeight = 16.sp, color = if (more) bc.red else bc.amber,
                )
            }
        }
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                VibeChip(state.kind == null, { vm.setKind(null) }, tx("All"))
                state.kinds.forEach { k -> VibeChip(state.kind == k, { vm.setKind(if (state.kind == k) null else k) }, k.label) }
            }
        }
        val list = state.visible
        if (state.file == null) item {
            Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
                if (state.loading) CircularProgressIndicator()
                else Text(txf("Couldn't load the bets list{0}. Pull the refresh button to try again.", state.error?.let { ": ${it}" } ?: ""), textAlign = TextAlign.Center, color = c.onSurfaceVariant)
            }
        } else if (list.isEmpty()) item {
            Text(tx("Nothing here tonight. Signals come and go; the list is rebuilt every weeknight."), Modifier.padding(24.dp), color = c.onSurfaceVariant, textAlign = TextAlign.Center)
        }
        items(list, key = { it.id }) { b ->
            BetCard(b, starred = b.id in state.starred, today = today, onClick = { openId = b.id }, onStar = { vm.toggleStar(b) })
        }
        state.file?.let { f ->
            item {
                Text(txf("From the US close of {0}. Rebuilt every weeknight, so nothing here is live. Odds count what happened after similar setups in the past; they are not a forecast and not advice.", LocalDate.ofEpochDay(f.day).format(DAY)),
                    Modifier.padding(20.dp, 12.dp), fontSize = 11.sp, lineHeight = 15.sp, color = c.onSurfaceVariant)
            }
        }
    }
    if (gate && state.side == BetSide.MORE && !state.gateAccepted) MoreGate(onAccept = { vm.acceptGate(); gate = false }, onBack = { gate = false; vm.setSide(BetSide.STAKE) })
    if (sheet) SignalSheet(state, vm, onDismiss = { sheet = false })
}

// ---------------------------------------------------------------------------------------------------

@Composable
private fun Dots(n: Int, color: Color) {
    Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
        (1..5).forEach { i -> Box(Modifier.size(7.dp).clip(CircleShape).background(if (i <= n) color else MaterialTheme.colorScheme.outlineVariant)) }
    }
}

@Composable
private fun OddsBar(o: Odds?, noOdds: String?) {
    val c = MaterialTheme.colorScheme
    if (o == null) {
        Text(noOdds ?: tx("No track record."), Modifier.padding(top = 8.dp), fontSize = 11.5.sp, color = c.onSurfaceVariant, fontStyle = androidx.compose.ui.text.font.FontStyle.Italic)
        return
    }
    val n = o.n.coerceAtLeast(1).toFloat()
    Row(Modifier.padding(top = 9.dp, bottom = 4.dp).fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        if (o.win > 0) Box(Modifier.weight(o.win / n).fillMaxHeight().background(c.primary))
        val mid = (n - o.win - o.lose).coerceAtLeast(0f)
        if (mid > 0) Box(Modifier.weight(mid / n).fillMaxHeight().background(c.outlineVariant))
        if (o.lose > 0) Box(Modifier.weight(o.lose / n).fillMaxHeight().background(c.error))
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(buildAnnotatedString { withStyle(SpanStyle(color = c.primary, fontWeight = FontWeight.Bold)) { append("${o.win}") }; append(" ${o.winLabel}") },
            fontSize = 11.sp, color = c.onSurfaceVariant, modifier = Modifier.weight(1f))
        Text(buildAnnotatedString { withStyle(SpanStyle(color = c.error, fontWeight = FontWeight.Bold)) { append("${o.lose}") }; append(" ${o.loseLabel}") },
            fontSize = 11.sp, color = c.onSurfaceVariant, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
    }
    Text(o.basis, fontSize = 11.sp, color = c.onSurfaceVariant)
}

@Composable
private fun DateChip(b: Bet, today: Long) {
    val d = b.date ?: return
    val bc = betColors()
    val soon = d - today in 0..2
    Row(Modifier.padding(top = 8.dp).clip(RoundedCornerShape(8.dp)).background(if (soon) bc.blueBg else MaterialTheme.colorScheme.surfaceContainerHigh).padding(8.dp, 4.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Icon(Icons.Default.CalendarToday, null, Modifier.size(12.dp), tint = if (soon) bc.blue else MaterialTheme.colorScheme.onSurface)
        Text("${b.dateLabel ?: tx("Date")} ${if (b.dateRough) tx("about ") else ""}${dayText(d, today)}", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold,
            color = if (soon) bc.blue else MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun BetCard(b: Bet, starred: Boolean, today: Long, onClick: () -> Unit, onStar: () -> Unit) {
    val bc = betColors()
    val c = MaterialTheme.colorScheme
    val red = b.side == BetSide.MORE
    val edge = if (red) bc.red else bc.amber
    Row(Modifier.padding(12.dp, 0.dp, 12.dp, 9.dp).fillMaxWidth().height(IntrinsicSize.Min).clip(RoundedCornerShape(20.dp)).background(c.surfaceContainer).clickable(onClick = onClick)) {
        Box(Modifier.width(4.dp).fillMaxHeight().background(edge))
        Column(Modifier.padding(12.dp, 12.dp, 14.dp, 12.dp)) {
            // Only the name shares its row with the star and the tag; the price line below gets the full width.
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(b.name, Modifier.weight(1f), fontWeight = FontWeight.Bold, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Icon(if (starred) Icons.Default.Star else Icons.Default.StarBorder, if (starred) tx("Unstar") else tx("Star"),
                    tint = if (starred) bc.amber else c.onSurfaceVariant, modifier = Modifier.size(30.dp).clip(CircleShape).clickable(onClick = onStar).padding(4.dp))
                Text(b.betKind?.label ?: b.kind, Modifier.padding(start = 4.dp).clip(RoundedCornerShape(8.dp)).background(if (red) bc.redBg else bc.amberBg).padding(8.dp, 3.dp),
                    fontSize = 11.sp, fontWeight = FontWeight.Bold, color = edge, maxLines = 1)
            }
            Text(subLine(b), fontSize = 11.5.sp, color = c.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            DateChip(b, today)
            OddsBar(b.odds, b.noOdds)
            Text(buildAnnotatedString { withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = c.onSurface)) { append(b.whyBold) }; if (b.why.isNotBlank()) append(" " + b.why) },
                Modifier.padding(top = 7.dp), fontSize = 12.sp, lineHeight = 16.5.sp, color = c.onSurfaceVariant)
            if (red) b.betKind?.let(Bets::cappedWay)?.let { cap ->
                Text(buildAnnotatedString { withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = c.primary)) { append(tx("Capped way: ")) }; append(cap) },
                    Modifier.padding(top = 8.dp).fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(bc.capBg).padding(9.dp, 6.dp), fontSize = 11.5.sp, lineHeight = 15.sp)
            }
            Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(tx("Strength "), fontSize = 11.sp, color = c.onSurfaceVariant); Dots(b.strength, bc.amber)
                Spacer(Modifier.weight(1f))
                Text(Bets.maxLoss(b.side), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = edge)
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------------

@Composable
private fun Section(title: String) =
    Text(title, Modifier.padding(top = 16.dp, bottom = 7.dp), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

@Composable
private fun BetDetail(b: Bet, starred: Boolean, onStar: () -> Unit, onBack: () -> Unit, onOpenStock: () -> Unit, today: Long) {
    val bc = betColors()
    val c = MaterialTheme.colorScheme
    val kind = b.betKind
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        ScreenTitle("${b.name}", txf("{0} bet · {1}", kind?.label ?: b.kind, if (b.side == BetSide.STAKE) tx("max loss = stake") else tx("can lose more")),
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, tx("Back")) } },
            actions = { IconButton(onClick = onStar) { Icon(if (starred) Icons.Default.Star else Icons.Default.StarBorder, tx("Star"), tint = if (starred) bc.amber else c.onSurfaceVariant) } })
        Column(Modifier.padding(horizontal = 16.dp)) {
            Text(price(b), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(b.symbol + changeText(b) + tx(" · Strength "), fontSize = 12.5.sp, color = c.onSurfaceVariant)
                Dots(b.strength, bc.amber)
            }
            if (b.date != null) { Section(tx("Key date")); DateChip(b, today) }

            Section(tx("Why it's flagged"))
            Text(buildAnnotatedString { withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(b.whyBold) }; if (b.why.isNotBlank()) append(" " + b.why) }, fontSize = 13.sp, lineHeight = 18.sp)
            b.facts.forEach { f ->
                Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    Box(Modifier.padding(top = 6.dp).size(6.dp).clip(CircleShape).background(bc.amber))
                    Text(f.text, Modifier.weight(1f), fontSize = 12.5.sp, lineHeight = 17.sp)
                    Text(f.source, Modifier.border(1.dp, c.outlineVariant, RoundedCornerShape(6.dp)).padding(5.dp, 1.dp), fontSize = 10.sp, color = c.onSurfaceVariant)
                }
            }
            kind?.let { Text(txf("Data: {0} ({1})", it.source, it.quality.label), Modifier.padding(top = 8.dp), fontSize = 11.sp, color = c.onSurfaceVariant) }

            Section(tx("Odds"))
            OddsBar(b.odds, b.noOdds)

            if (b.pastMoves.isNotEmpty()) {
                Section(txf("Last {0} results: move over the day", b.pastMoves.size))
                PastMoves(b.pastMoves, b.impliedMove)
            }

            kind?.let { k ->
                val vol = b.volatility ?: 0.5
                val t = Payoff.table(k, vol, b.impliedMove)
                Section(tx("What 100 € could do"))
                PayoffTable(t, b.side)
                Text(t.note, Modifier.padding(top = 4.dp), fontSize = 11.sp, color = c.onSurfaceVariant)
            }
            if (b.side == BetSide.MORE) kind?.let(Bets::cappedWay)?.let { cap ->
                Text(buildAnnotatedString { withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = c.primary)) { append(tx("Capped way: ")) }; append(cap) },
                    Modifier.padding(top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(bc.capBg).padding(12.dp, 9.dp), fontSize = 12.5.sp, lineHeight = 17.sp)
            }

            Section(tx("Costs and taxes"))
            listOf(
                tx("Order fee about 1 € each way (Trade Republic, Scalable); warrants also lose about 1–2 % in the gap between buy and sell price.") +
                    if (b.side == BetSide.MORE) tx(" A short also pays a borrowing fee every day, often high for hyped names.") else "",
                tx("In Germany gains are taxed about 26.4 % (25 % plus solidarity surcharge, more with church tax) once your 1,000 € allowance is used up. Losses on shares only offset gains on shares."),
            ).forEach { line ->
                Row(Modifier.padding(top = 5.dp), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    Box(Modifier.padding(top = 6.dp).size(6.dp).clip(CircleShape).background(c.onSurfaceVariant))
                    Text(line, fontSize = 12.5.sp, lineHeight = 17.sp)
                }
            }

            b.risk?.let {
                Section(tx("What could go wrong"))
                Text(it, Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(if (b.side == BetSide.MORE) bc.redBg else bc.amberBg).padding(12.dp, 9.dp),
                    fontSize = 12.5.sp, lineHeight = 17.sp, color = if (b.side == BetSide.MORE) bc.red else bc.amber)
            }
            OutlinedButton(onClick = onOpenStock, Modifier.padding(top = 16.dp)) { Text(tx("Open its long-term page")) }
            Text(tx("Not advice. Odds count past cases and say nothing certain about this one. Only bet money you can lose."),
                Modifier.padding(top = 12.dp, bottom = 32.dp), fontSize = 11.sp, color = c.onSurfaceVariant)
        }
    }
}

@Composable
private fun PastMoves(moves: List<Double>, implied: Double?) {
    val c = MaterialTheme.colorScheme
    val maxAbs = (moves.maxOf { abs(it) }).coerceAtLeast(implied ?: 0.0).coerceAtLeast(0.02)
    Row(Modifier.fillMaxWidth().height(90.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        moves.forEach { m ->
            Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                val h = (abs(m) / maxAbs * 34).toFloat()
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
                    if (m > 0) Box(Modifier.fillMaxWidth().height(h.dp).clip(RoundedCornerShape(3.dp)).background(c.primary))
                }
                Text(signedPct(m), fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, color = if (m >= 0) c.primary else c.error)
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                    if (m < 0) Box(Modifier.fillMaxWidth().height(h.dp).clip(RoundedCornerShape(3.dp)).background(c.error))
                }
            }
        }
    }
    val usual = moves.map { abs(it) }.average()
    Text(txf("Usual move ±{0}", pct(usual)) + (implied?.let { txf(" · options now expect ±{0}", pct(it)) } ?: ""), fontSize = 11.sp, color = c.onSurfaceVariant)
}

@Composable
private fun PayoffTable(t: Payoff.Table, side: BetSide) {
    val c = MaterialTheme.colorScheme
    fun money(v: Double) = (if (v < 0) "−" else "") + "${abs(v).roundToInt()} €"
    @Composable fun Cell(text: String, w: Float, bold: Boolean = false, color: Color = c.onSurface, start: Boolean = false, mod: Modifier = Modifier) =
        Text(text, mod.padding(vertical = 6.dp), fontSize = 12.sp, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal, color = color,
            textAlign = if (start) TextAlign.Start else TextAlign.End, maxLines = 2)
    Column {
        Row(Modifier.fillMaxWidth()) {
            Cell(tx("If it moves"), 1f, color = c.onSurfaceVariant, start = true, mod = Modifier.weight(1.6f))
            t.moves.forEach { m -> Cell(if (m == 0.0) "±0" else signedPct(m), 1f, color = c.onSurfaceVariant, mod = Modifier.weight(1f)) }
        }
        HorizontalDivider()
        val rows = t.rows + listOfNotNull(
            // After costs and tax for the way most people would actually trade.
            (if (side == BetSide.STAKE) t.rows.getOrNull(1) else t.rows.firstOrNull())?.let { r ->
                Payoff.Row(txf("{0} after costs + tax", r.label.substringBefore(",")), r.values.map { Payoff.afterCosts(it, spread = if (r.label == tx("Shares") || r.label == tx("Short the shares")) 0.002 else 0.015) })
            },
        )
        rows.forEach { r ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Cell(r.label + if (r.capped) tx(" (capped)") else "", 1f, start = true, mod = Modifier.weight(1.6f))
                r.values.forEach { v -> Cell(money(v), 1f, bold = true, color = if (v < 100) c.error else if (v > 100) c.primary else c.onSurface, mod = Modifier.weight(1f)) }
            }
            HorizontalDivider(color = c.outlineVariant)
        }
    }
}

// ---------------------------------------------------------------------------------------------------

@Composable
private fun MoreGate(onAccept: () -> Unit, onBack: () -> Unit) {
    val bc = betColors()
    var ok by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onBack,
        icon = { Icon(Icons.Default.Warning, null, tint = bc.red) },
        title = { Text(tx("These bets can cost more than you put in"), color = bc.red) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(tx("Shorting, selling options and buying on margin have no floor. Trade Republic and Scalable don't offer them; you'd need a broker like Interactive Brokers. CFDs at EU brokers can't take your account below zero, but they can empty it."), fontSize = 13.sp, lineHeight = 18.sp)
                Text(tx("Example: you short 1,000 € of a hyped stock. It doubles, like GameStop did in January 2021 several times over. You now owe 2,000 €: a 1,000 € loss on top of your stake."),
                    Modifier.clip(RoundedCornerShape(12.dp)).background(bc.redBg).padding(10.dp, 8.dp), fontSize = 12.5.sp, lineHeight = 17.sp)
                Row(Modifier.clickable { ok = !ok }, verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(ok, { ok = it }, colors = CheckboxDefaults.colors(checkedColor = bc.red))
                    Text(tx("I understand I can lose more than I put in"), fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                }
            }
        },
        confirmButton = { TextButton(onClick = onAccept, enabled = ok) { Text(tx("Show these bets"), color = if (ok) bc.red else MaterialTheme.colorScheme.onSurfaceVariant) } },
        dismissButton = { TextButton(onClick = onBack) { Text(tx("Back")) } },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SignalSheet(state: BetsUi, vm: BetsViewModel, onDismiss: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val bc = betColors()
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 28.dp).verticalScroll(rememberScrollState())) {
            Text(tx("Notifications"), style = MaterialTheme.typography.titleLarge)
            SwitchRow(tx("Reminder the day before"), tx("For bets you starred: results, FDA date, lock-up end…"), null, state.remindStarred) { vm.setRemindStarred(it) }
            SwitchRow(tx("Morning note on new strong bets"), tx("When a bet with strength 4 or 5 shows up, around 06:30"), null, state.morningNote) { vm.setMorningNote(it) }
            Text(tx("Signal types"), Modifier.padding(top = 18.dp), style = MaterialTheme.typography.titleLarge)
            Text(tx("What the nightly run looks for, and where the data comes from"), fontSize = 12.sp, color = c.onSurfaceVariant)
            listOf(BetSide.STAKE, BetSide.MORE).forEach { side ->
                Text(if (side == BetSide.STAKE) tx("Lose at most your stake") else tx("Can lose more"), Modifier.padding(top = 12.dp, bottom = 2.dp),
                    fontWeight = FontWeight.Bold, color = if (side == BetSide.STAKE) bc.amber else bc.red)
                BetKind.entries.filter { it.side == side }.forEach { k ->
                    SwitchRow(k.title, k.source, k.quality, k !in state.hidden) { vm.setKindShown(k, it) }
                }
            }
        }
    }
}

@Composable
private fun SwitchRow(title: String, sub: String, quality: Quality?, on: Boolean, onChange: (Boolean) -> Unit) {
    val c = MaterialTheme.colorScheme
    val bc = betColors()
    Row(Modifier.fillMaxWidth().clickable { onChange(!on) }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            Text(sub, fontSize = 11.5.sp, color = c.onSurfaceVariant, lineHeight = 15.sp)
        }
        quality?.let { q ->
            val (bg, fg) = when (q) {
                Quality.SOLID -> c.primaryContainer to c.onPrimaryContainer
                Quality.LIMITED, Quality.UNOFFICIAL -> bc.amberBg to bc.amber
                Quality.PATCHY -> bc.redBg to bc.red
            }
            Text(q.label, Modifier.clip(RoundedCornerShape(6.dp)).background(bg).padding(6.dp, 2.dp), fontSize = 10.sp, fontWeight = FontWeight.Bold, color = fg)
        }
        Switch(on, onChange)
    }
    HorizontalDivider(color = c.outlineVariant)
}

/** The tab's icon, so MainActivity needs no extra import. */
val BetsIcon get() = Icons.Default.Bolt
