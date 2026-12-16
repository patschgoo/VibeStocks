package com.vibestocks.app.ui

import com.vibestocks.core.tx
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vibestocks.core.MetricsCalculator
import com.vibestocks.core.PricePoint
import kotlin.math.abs
import kotlin.math.roundToInt

private val MONTHS = listOf("J", "F", "M", "A", "M", "J", "J", "A", "S", "O", "N", "D")

/** Year x month grid of returns (dividends included), green up / red down, plus the year total. */
@Composable
fun MonthlyTable(points: List<PricePoint>, yearTotals: Map<Int, Double>) {
    val table = remember(points) { MetricsCalculator.monthlyTable(points) }
    if (table.isEmpty()) { Text(tx("Not enough data")); return }
    // Cells share the available width so the grid always fits the screen (no sideways scroll).
    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(1.dp)) {
            Text("", Modifier.width(YEAR_LABEL))
            MONTHS.forEach { FitText(it, Modifier.weight(1f), fontSize = 11.sp, textAlign = TextAlign.Center) }
            FitText(tx("Year"), Modifier.width(YEAR_TOTAL), fontSize = 11.sp, textAlign = TextAlign.Center)
        }
        table.keys.reversed().forEach { year ->
            Row(horizontalArrangement = Arrangement.spacedBy(1.dp), verticalAlignment = Alignment.CenterVertically) {
                FitText("\u2019" + (year % 100).toString().padStart(2, '0'), Modifier.width(YEAR_LABEL), fontSize = 11.sp)
                table.getValue(year).forEach { r -> Cell(r, Modifier.weight(1f), fontSize = 10.sp) }
                Cell(yearTotals[year], Modifier.width(YEAR_TOTAL), bold = true, plus = true, fontSize = 10.sp)
            }
        }
        Text(
            "Monthly % change (\u2212 = down) incl. dividends. Deeper color = bigger move.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

private val YEAR_LABEL = 24.dp
private val YEAR_TOTAL = 34.dp

/** "+12" style for the year total, plain "12" for months (color shows up), and a real minus sign for drops. */
private fun pct(r: Double, plus: Boolean): String {
    val n = (r * 100).roundToInt()
    return when {
        n < 0 -> "\u2212" + (-n)
        plus && n > 0 -> "+${n}"
        else -> n.toString()
    }
}

@Composable
private fun Cell(r: Double?, modifier: Modifier, bold: Boolean = false, plus: Boolean = false, fontSize: TextUnit = 10.sp) {
    val bg = when {
        r == null -> Color.Transparent
        else -> (if (r >= 0) PositiveFill else NegativeFill).copy(alpha = (0.15f + (abs(r) / 0.10).toFloat() * 0.85f).coerceAtMost(1f))
    }
    Box(modifier.height(22.dp).background(bg, RoundedCornerShape(3.dp)), contentAlignment = Alignment.Center) {
        if (r != null) {
            Text(
                pct(r, plus),
                fontSize = fontSize,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip,
                fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
                color = if (abs(r) > 0.05) Color.White else MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}
