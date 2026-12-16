package com.vibestocks.app.ui

import com.vibestocks.core.txf
import com.vibestocks.core.tx
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vibestocks.core.SavingsPlan
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

private val Mint = Color(0xFF3DDC97)
private val monthYear = DateTimeFormatter.ofPattern("MMM yyyy", com.vibestocks.core.Lang.locale)

/** What a monthly savings plan in one asset would have become, on its real price history. */
@Composable
fun SavingsScreen(state: UiState, header: @Composable () -> Unit = { ScrollingTitle(tx("Savings plan"), tx("What a monthly plan would have become"), sidePadding = 16.dp) }) {
    val c = MaterialTheme.colorScheme
    val candidates = state.rows.filter { it.metrics != null && it.history != null }
    var symbol by rememberSaveable { mutableStateOf<String?>(null) }
    var amount by rememberSaveable { mutableStateOf(150f) }
    var years by rememberSaveable { mutableStateOf(15) }
    var picking by remember { mutableStateOf(false) }
    // Default: something from the watchlist, else the MSCI World ETF, else the top of the ranking.
    val row = candidates.firstOrNull { it.asset.symbol == symbol }
        ?: candidates.firstOrNull { it.asset.symbol in state.watchlist }
        ?: candidates.firstOrNull { it.asset.symbol == "EUNL.DE" }
        ?: candidates.maxByOrNull { it.score?.total ?: 0.0 }

    Scaffold { pad ->
        Column(
            Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // The title scrolls away with the page, like on every tab.
            header()
            if (row == null) {
                Text(if (state.refreshing) tx("Loading prices…") else tx("No price data yet."), color = c.onSurfaceVariant)
                return@Column
            }
            val cur = row.history?.currency ?: ""
            fun money(v: Double) = String.format(com.vibestocks.core.Lang.locale, "%,.0f %s", v, cur).trim()

            Surface(onClick = { picking = true }, shape = MaterialTheme.shapes.medium, color = c.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(row.asset.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(row.asset.symbol, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
                    }
                    Icon(Icons.Default.ArrowDropDown, tx("Choose another stock or ETF"))
                }
            }

            Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, color = c.surfaceContainer) {
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(tx("Every month"), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
                        Text(money(amount.toDouble()), fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 22.sp)
                    }
                    Slider(
                        value = amount,
                        onValueChange = { amount = (it / 25f).roundToInt() * 25f },
                        valueRange = 25f..500f,
                        steps = 18,
                    )
                    Segmented(listOf(5, 10, 15, 20), years, label = { txf("{0} years", it) }, onPick = { years = it })
                }
            }

            val plan = remember(row.history, years, amount) { SavingsPlan.simulate(row.history!!.monthly, years * 12, amount.toDouble()) }
            if (plan == null) {
                Text(tx("Not enough price history for a plan."), color = c.onSurfaceVariant)
                return@Column
            }
            // The result card is dark in both themes so the outcome stands out.
            val dark = LocalDark.current
            val cardBg = if (dark) c.surfaceContainerHigh else c.secondary
            val cardInk = if (dark) c.onSurface else c.onSecondary
            val cardMute = cardInk.copy(alpha = 0.72f)
            Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, color = cardBg) {
                Column(Modifier.padding(16.dp)) {
                    Text(tx("Worth today"), style = MaterialTheme.typography.bodySmall, color = cardMute)
                    Text(money(plan.value), fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 36.sp, color = cardInk)
                    Spacer(Modifier.height(8.dp))
                    Canvas(Modifier.fillMaxWidth().height(130.dp)) {
                        val top = maxOf(plan.value, plan.paid, plan.steps.maxOf { it.value }).coerceAtLeast(1.0)
                        val n = plan.steps.lastIndex.coerceAtLeast(1)
                        fun x(i: Int) = i.toFloat() / n * size.width
                        fun y(v: Double) = (size.height - v / top * size.height * 0.96).toFloat()
                        val line = Path()
                        val area = Path()
                        area.moveTo(0f, size.height)
                        plan.steps.forEachIndexed { i, s ->
                            if (i == 0) line.moveTo(x(i), y(s.value)) else line.lineTo(x(i), y(s.value))
                            area.lineTo(x(i), y(s.value))
                        }
                        area.lineTo(size.width, size.height)
                        area.close()
                        drawPath(area, Mint.copy(alpha = 0.18f))
                        drawPath(line, Mint, style = Stroke(2.2.dp.toPx(), join = StrokeJoin.Round))
                        drawLine(
                            cardMute, Offset(0f, y(plan.steps.first().paid)), Offset(size.width, y(plan.paid)),
                            strokeWidth = 1.6.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 12f)),
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Row {
                        Column(Modifier.weight(1f)) {
                            Text(tx("Paid in (dashed)"), style = MaterialTheme.typography.bodySmall, color = cardMute)
                            Text(money(plan.paid), fontWeight = FontWeight.SemiBold, fontSize = 17.sp, color = cardInk)
                        }
                        Column(Modifier.weight(1f)) {
                            Text(if (plan.gain >= 0) tx("Gain") else tx("Loss"), style = MaterialTheme.typography.bodySmall, color = cardMute)
                            Text(
                                (if (plan.gain >= 0) "+" else "") + money(plan.gain),
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 17.sp,
                                color = if (plan.gain >= 0) Mint else Color(0xFFFF8A7A),
                            )
                        }
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PlanTile(
                    tx("Hardest moment"),
                    plan.worstEpochDay?.let { pct(plan.worstVsPaid, 0) + tx(" in ") + LocalDate.ofEpochDay(it).format(monthYear) } ?: tx("Never below paid-in"),
                    Modifier.weight(1f),
                )
                PlanTile(tx("Months below paid-in"), txf("{0} of {1}", plan.monthsBelowPaid, plan.months), Modifier.weight(1f))
            }
            val covered = if (plan.months < years * 12) txf("This history only goes back {0} years, so the plan covers that. ", plan.months / 12) else ""
            Text(
                covered + tx("Uses real past monthly prices with dividends reinvested, without fees or taxes. The past does not predict the future."),
                style = MaterialTheme.typography.bodySmall,
                color = c.onSurfaceVariant,
            )
        }
    }
    if (picking) {
        AssetPicker(
            title = tx("Savings plan for"),
            rows = candidates,
            onPick = { symbol = it; picking = false },
            onDismiss = { picking = false },
        )
    }
}

@Composable
private fun PlanTile(label: String, value: String, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    Surface(modifier, shape = MaterialTheme.shapes.medium, color = c.surfaceContainer) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            FitText(label, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant, minScale = 0.75f)
            FitText(value, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, minScale = 0.7f)
        }
    }
}
