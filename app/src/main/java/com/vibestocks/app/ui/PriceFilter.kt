package com.vibestocks.app.ui

import com.vibestocks.core.txf
import com.vibestocks.core.tx
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale
import kotlin.math.roundToInt

/** Slider stops for the price per share, in euros; past the last one means any price. */
private val STOPS = listOf(1.0, 2.0, 3.0, 5.0, 7.5, 10.0, 15.0, 20.0, 25.0, 30.0, 40.0, 50.0, 60.0, 75.0, 100.0, 125.0, 150.0, 200.0, 250.0, 300.0, 400.0, 500.0)
private val PRESETS = listOf(10.0, 25.0, 50.0, 100.0, 250.0)

/** "50 €", "7.50 €". */
fun euros(v: Double): String =
    if (v == Math.floor(v)) String.format(com.vibestocks.core.Lang.locale, "%,.0f €", v) else String.format(com.vibestocks.core.Lang.locale, "%,.2f €", v)

/** The share price as shown on a row: in euros when the rate is known ("≈" when converted), else in its own currency. */
fun sharePrice(state: UiState, row: Row): String? {
    val p = row.price ?: return null
    val eur = state.priceEur(row)
    fun fmt(v: Double) = if (v >= 1000) String.format(com.vibestocks.core.Lang.locale, "%,.0f", v) else String.format(com.vibestocks.core.Lang.locale, "%,.2f", v)
    return when {
        eur == null -> "${fmt(p)} ${row.currency.orEmpty()}".trim()
        row.currency == "EUR" -> "${fmt(eur)} €"
        else -> "≈ ${fmt(eur)} €"
    }
}

/** The "Filters" chip next to the dropdowns; drawn dark while a price limit is on. */
@Composable
fun FiltersChip(state: UiState, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val set = state.maxPrice != null || state.hideHyped
    AssistChip(
        onClick = onClick,
        label = {
            val text = listOfNotNull(state.maxPrice?.let { txf("Up to {0}", euros(it)) }, tx("No hype").takeIf { state.hideHyped }).joinToString(" · ").ifEmpty { tx("Filters") }
            Text(text, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        },
        leadingIcon = { Icon(Icons.Default.Tune, null, Modifier.size(18.dp)) },
        border = null,
        shape = CircleShape,
        colors = AssistChipDefaults.assistChipColors(
            containerColor = if (set) c.secondary else Color.Transparent,
            labelColor = if (set) c.onSecondary else c.onSurface,
            leadingIconContentColor = if (set) c.onSecondary else c.onSurface,
        ),
    )
}

/** Bottom sheet with the price per share: a chart of how many assets cost what, a slider and presets. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PriceSheet(state: UiState, onApply: (Double?, Boolean) -> Unit, onDismiss: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    // Slider position: index into STOPS, or STOPS.size for "any price".
    var pos by remember { mutableFloatStateOf(state.maxPrice?.let { m -> STOPS.indexOfFirst { it >= m }.takeIf { it >= 0 }?.toFloat() } ?: STOPS.size.toFloat()) }
    val idx = pos.roundToInt()
    val draft = STOPS.getOrNull(idx)
    var hideHyped by remember { mutableStateOf(state.hideHyped) }
    // How the assets on show (other filters applied) spread over the price stops.
    val base = remember(state.rows, state.fx, state.type, state.broker, state.minYears, state.collection, state.watchOnly, state.query, hideHyped) {
        state.copy(maxPrice = null, hideHyped = hideHyped).visible.mapNotNull { state.priceEur(it) }
    }
    val counts = remember(base) {
        IntArray(STOPS.size + 1).also { a -> base.forEach { p -> a[STOPS.indexOfFirst { p <= it }.let { if (it < 0) STOPS.size else it }]++ } }
    }
    val unknown = state.copy(maxPrice = null, hideHyped = hideHyped).visible.size - base.size
    val matching = if (draft == null) base.size + unknown else base.count { it <= draft } + unknown

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet, containerColor = c.surfaceContainerHigh) {
        Column(Modifier.padding(horizontal = 20.dp).navigationBarsPadding().padding(bottom = 16.dp)) {
            Text(tx("Price per share"), style = MaterialTheme.typography.titleMedium, fontFamily = Display, fontWeight = FontWeight.Bold)
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("1 €", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
                Text(
                    if (draft == null) tx("Any price") else txf("up to {0}", euros(draft)),
                    style = MaterialTheme.typography.titleSmall,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
                Text("500 €+", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
            }
            // How many cost what: bars up to the chosen price are bright.
            val most = (counts.maxOrNull() ?: 1).coerceAtLeast(1)
            Row(Modifier.fillMaxWidth().height(76.dp).padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.Bottom) {
                counts.forEachIndexed { i, n ->
                    Box(
                        Modifier.weight(1f).fillMaxHeight(fraction = (n.toFloat() / most).coerceAtLeast(0.03f))
                            .alpha(if (i <= idx) 1f else 0.3f)
                            .background(c.primary, RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp)),
                    )
                }
            }
            Slider(
                value = pos, onValueChange = { pos = it }, valueRange = 0f..STOPS.size.toFloat(), steps = STOPS.size - 1,
                // The stops snap; their dots would only clutter the track.
                colors = SliderDefaults.colors(activeTickColor = Color.Transparent, inactiveTickColor = Color.Transparent),
            )
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PRESETS.forEach { p ->
                    VibeChip(selected = draft == p, onClick = { pos = STOPS.indexOf(p).toFloat() }, label = euros(p))
                }
                VibeChip(selected = draft == null, onClick = { pos = STOPS.size.toFloat() }, label = tx("Any"))
            }
            Text(
                tx("Only for buying whole shares. Savings plans at Trade Republic and Scalable buy parts of a share, so any price works there."),
                style = MaterialTheme.typography.bodySmall,
                color = c.onSurfaceVariant,
                modifier = Modifier.padding(top = 12.dp),
            )
            HorizontalDivider(Modifier.padding(top = 16.dp))
            Row(Modifier.fillMaxWidth().clickable { hideHyped = !hideHyped }.padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Whatshot, null, Modifier.size(20.dp), tint = HypeHot)
                Column(Modifier.weight(1f).padding(start = 10.dp)) {
                    Text(tx("Hide hyped stocks"), style = MaterialTheme.typography.titleSmall)
                    Text(tx("Hype check 60 % or more, from the price signs"), style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
                }
                Switch(checked = hideHyped, onCheckedChange = { hideHyped = it })
            }
            Button(onClick = { onApply(draft, hideHyped) }, modifier = Modifier.fillMaxWidth().padding(top = 14.dp).height(48.dp)) {
                Text(txf("Show {0}", String.format(com.vibestocks.core.Lang.locale, "%,d", matching)), fontWeight = FontWeight.Bold, fontSize = 15.sp)
            }
        }
    }
}

/** Shown while a price limit is on: savings plans buy fractions, so the price hardly matters there. */
@Composable
fun FractionHint(maxPrice: Double, onShowAll: () -> Unit, onGotIt: () -> Unit, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    Surface(modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, color = c.surfaceContainer) {
        Row(Modifier.padding(start = 14.dp, end = 8.dp, top = 12.dp, bottom = 4.dp)) {
            Icon(Icons.Default.Info, null, tint = c.primary, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(tx("Saving monthly? Price doesn't matter there."), style = MaterialTheme.typography.titleSmall)
                Text(
                    txf("Savings plans at Trade Republic and Scalable buy parts of a share, so {0} a month also goes into a 1,000 € share.", euros(maxPrice)),
                    style = MaterialTheme.typography.bodySmall,
                    color = c.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp),
                )
                Row {
                    TextButton(onClick = onShowAll, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 0.dp)) {
                        Text(tx("Show all prices"), fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.width(16.dp))
                    TextButton(onClick = onGotIt) { Text(tx("Got it"), color = c.onSurfaceVariant, fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}
