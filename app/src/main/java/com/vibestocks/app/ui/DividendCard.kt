package com.vibestocks.app.ui

import com.vibestocks.core.txf
import com.vibestocks.core.tx
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vibestocks.core.AssetType
import com.vibestocks.core.DividendStats
import java.util.Locale

/** Yield, payout history and how much of the growth came from dividends. */
@Composable
fun DividendCard(row: Row, d: DividendStats) {
    val c = MaterialTheme.colorScheme
    val currency = row.history?.currency.orEmpty()
    Column {
        if (d.pays) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(pct(d.yield), fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 26.sp, color = Positive)
                Text(
                    txf("  yield · {0} {1} per share in the last 12 months", money(d.last12m), currency),
                    style = MaterialTheme.typography.bodySmall,
                    color = c.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 4.dp),
                )
            }
            Spacer(Modifier.height(6.dp))
            Kv(tx("Payments"), if (d.paymentsPerYear == 1) tx("once a year") else txf("{0} × a year", d.paymentsPerYear))
            if (d.raisedYears > 0) Kv(tx("Raised every year"), if (d.raisedYears == 1) tx("1 year in a row") else txf("{0} years in a row", d.raisedYears))
        } else {
            Text(
                if (row.asset.type == AssetType.ETF) tx("This fund reinvests its income instead of paying it out. The growth numbers already include it.")
                else tx("Paid no dividend in the last 12 months."),
                style = MaterialTheme.typography.bodyMedium,
                color = c.onSurfaceVariant,
            )
        }

        if (d.yearly.any { it.second > 0 }) {
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(tx("Per share, each year"), Modifier.weight(1f), style = MaterialTheme.typography.labelMedium, color = c.onSurfaceVariant)
                d.growth?.let { Text(pct(it, signed = true) + tx("/yr"), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = if (it >= 0) Positive else Negative) }
            }
            Spacer(Modifier.height(6.dp))
            val max = d.yearly.maxOf { it.second }
            Row(Modifier.fillMaxWidth().height(72.dp), horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.Bottom) {
                d.yearly.forEachIndexed { i, (_, v) ->
                    Box(
                        Modifier.weight(1f).fillMaxHeight((v / max).toFloat().coerceAtLeast(0.02f))
                            .background(Positive.copy(alpha = if (i == d.yearly.lastIndex) 1f else 0.55f), RoundedCornerShape(3.dp)),
                    )
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 3.dp)) {
                Text(d.yearly.first().first.toString(), Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant)
                Text("${d.yearly.last().first}: ${money(d.yearly.last().second)} ${currency}", style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant)
            }
        }

        // Total growth (with dividends reinvested) = price growth + what the dividends added.
        val total = row.metrics?.cagr
        val price = d.priceGrowth
        if (d.pays && total != null && price != null) {
            val fromDiv = total - price
            Spacer(Modifier.height(14.dp))
            Text(txf("Where the {0}/yr came from", pct(total, signed = true)), style = MaterialTheme.typography.labelMedium, color = c.onSurfaceVariant)
            Spacer(Modifier.height(6.dp))
            val priceColor = c.tertiary
            if (price > 0 && fromDiv > 0) {
                Row(Modifier.fillMaxWidth().height(12.dp).background(c.surfaceVariant, RoundedCornerShape(6.dp))) {
                    Box(Modifier.weight(price.toFloat()).fillMaxHeight().background(priceColor, RoundedCornerShape(topStart = 6.dp, bottomStart = 6.dp)))
                    Box(Modifier.weight(fromDiv.toFloat()).fillMaxHeight().background(Positive, RoundedCornerShape(topEnd = 6.dp, bottomEnd = 6.dp)))
                }
                Spacer(Modifier.height(6.dp))
            }
            Row(Modifier.fillMaxWidth()) {
                Legend(priceColor, txf("Price {0}", pct(price, signed = true)), Modifier.weight(1f))
                Legend(Positive, txf("Dividends {0}", pct(fromDiv, signed = true)))
            }
        }
    }
}

@Composable
private fun Kv(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun Legend(color: Color, text: String, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).background(color, CircleShape))
        Spacer(Modifier.width(5.dp))
        Text(text, style = MaterialTheme.typography.labelMedium)
    }
}

private fun money(v: Double) = String.format(com.vibestocks.core.Lang.locale, "%.2f", v)
