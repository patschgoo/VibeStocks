package com.vibestocks.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vibestocks.core.MetricsCalculator
import com.vibestocks.core.PricePoint
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private val MONTHS = listOf("J", "F", "M", "A", "M", "J", "J", "A", "S", "O", "N", "D")

/** Year x month grid of returns (dividends included), green up / red down, plus the year total. */
@Composable
fun MonthlyTable(points: List<PricePoint>, yearTotals: Map<Int, Double>) {
    val table = remember(points) { MetricsCalculator.monthlyTable(points) }
    if (table.isEmpty()) { Text("Not enough data"); return }
    val cell = 22.dp
    Column(Modifier.horizontalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(1.dp)) {
            Text("", Modifier.width(34.dp))
            MONTHS.forEach { Text(it, Modifier.width(cell), fontSize = 11.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center) }
            Text("Year", Modifier.width(36.dp), fontSize = 11.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        }
        table.keys.reversed().forEach { year ->
            Row(horizontalArrangement = Arrangement.spacedBy(1.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(year.toString(), Modifier.width(34.dp), fontSize = 11.sp)
                table.getValue(year).forEach { r -> Cell(r, Modifier.width(cell)) }
                Cell(yearTotals[year], Modifier.width(36.dp), bold = true)
            }
        }
        Text(
            "Monthly % change incl. dividends. Deeper color = bigger move.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

@Composable
private fun Cell(r: Double?, modifier: Modifier, bold: Boolean = false) {
    val bg = when {
        r == null -> Color.Transparent
        else -> (if (r >= 0) PositiveFill else NegativeFill).copy(alpha = (0.15f + (abs(r) / 0.10).toFloat() * 0.85f).coerceAtMost(1f))
    }
    Box(modifier.height(22.dp).background(bg, RoundedCornerShape(3.dp)), contentAlignment = Alignment.Center) {
        if (r != null) {
            Text(
                String.format(Locale.US, "%+d", (r * 100).roundToInt()),
                fontSize = 9.sp,
                fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
                color = if (abs(r) > 0.05) Color.White else MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}
