package com.vibestocks.app.ui

import com.vibestocks.core.txf
import com.vibestocks.core.tx
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vibestocks.core.Broker
import com.vibestocks.core.BrokerFees
import com.vibestocks.core.BrokerRules
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** The order size used wherever one fee number has to stand for a broker. */
const val TYPICAL_ORDER = 1000.0

/** "0 €", "1.00 €", "9.95 €", or "$0" for US brokers. */
fun money(v: Double, currency: String = "€"): String {
    val n = if (v == 0.0) "0" else String.format(com.vibestocks.core.Lang.locale, "%,.2f", v)
    return if (currency == "$") "$${n}" else "${n} ${currency}"
}

/** "2026-12-15" → "15 Dec 2026". */
fun checkedDate(iso: String?): String? =
    iso?.let { runCatching { LocalDate.parse(it).format(DateTimeFormatter.ofPattern("d MMM yyyy", com.vibestocks.core.Lang.locale)) }.getOrNull() }

/** The savings plan fee as a short phrase: "plans free", "ETF plans free", "plans 1.5 %", "no plans". */
fun planPhrase(f: BrokerFees): String = when (f.plan) {
    "Free" -> tx("plans free")
    "No plans", "–", "Varies" -> tx("no plans")
    else -> if (f.plan.endsWith("free")) f.plan.replace("ETFs", tx("ETF plans")) else tx("plans ") + f.plan
}

/** One line for the broker menu: what a typical order costs and the plan fee. */
fun brokerMenuLine(b: Broker): String? {
    if (b.closed) return tx("Closed, no new accounts")
    val f = b.fees ?: return null
    return txf("1,000 € order: {0} · {1}", money(f.orderCost(TYPICAL_ORDER), f.currency), planPhrase(f))
}

/** The slim bar above the bottom tabs while a broker filter is on: its fees at a glance, tap for all brokers. */
@Composable
fun FeeBar(broker: Broker, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val f = broker.fees
    Surface(
        modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = MaterialTheme.shapes.small,
        color = c.surfaceContainerHigh,
        shadowElevation = 6.dp,
    ) {
        Row(Modifier.padding(start = 14.dp, end = 8.dp, top = 10.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(broker.name, Modifier.widthIn(max = 150.dp), fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.width(8.dp))
            Text(
                when {
                    broker.closed -> tx("Closed, no new accounts")
                    f == null -> tx("Fees not known")
                    else -> txf("{0} per order · {1}", f.order, planPhrase(f))
                },
                fontSize = 13.sp,
                color = if (broker.closed) c.error else c.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, tx("All broker fees"), tint = c.primary)
        }
    }
}

/** Every broker ranked by what one order costs; switch the order size. */
@Composable
fun BrokerFeesScreen(brokers: List<Broker>, checked: String?, highlight: String?, onBack: () -> Unit) {
    val c = MaterialTheme.colorScheme
    var amount by rememberSaveable { mutableStateOf(TYPICAL_ORDER) }
    val ranked = BrokerRules.byCost(brokers, amount)
    Scaffold(
        topBar = {
            ScreenTitle(
                tx("Broker fees"),
                tx("One order") + (checkedDate(checked)?.let { txf(" · checked {0}", it) } ?: ""),
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, tx("Back")) } },
            )
        },
    ) { pad ->
        LazyColumn(
            Modifier.padding(pad).fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            item {
                Surface(shape = MaterialTheme.shapes.small, color = c.surfaceContainer, modifier = Modifier.padding(bottom = 6.dp)) {
                    Segmented(listOf(500.0, 1000.0, 5000.0), amount, label = { money(it).replace(".00", "") }, onPick = { amount = it })
                }
            }
            items(ranked, key = { it.id }) { b -> FeeRow(b, amount, highlight = b.id == highlight) }
            item {
                Text(
                    tx("A buy order of a German or EU stock or ETF on the broker's usual exchange. ") +
                        tx("Spreads, currency exchange on US stocks and some exchange fees come on top. ") +
                        tx("Fees change: check the broker's price list before you open an account."),
                    style = MaterialTheme.typography.bodySmall,
                    color = c.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun FeeRow(b: Broker, amount: Double, highlight: Boolean) {
    val c = MaterialTheme.colorScheme
    val f = b.fees
    val cost = f?.takeIf { !b.closed }?.orderCost(amount)
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = if (highlight) c.primaryContainer else c.surfaceContainer,
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(b.name, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    color = if (b.closed) c.onSurfaceVariant else c.onSurface)
                val lines = when {
                    b.closed -> listOfNotNull(tx("Closed, no new accounts"), f?.note)
                    f == null -> listOf(tx("Fees not known"))
                    else -> listOfNotNull(
                        f.order + " · " + planPhrase(f) + if (f.custody != "Free") txf(" · custody {0}", f.custody) else "",
                        f.note,
                    )
                }
                lines.forEachIndexed { i, t ->
                    Text(t, style = MaterialTheme.typography.bodySmall,
                        color = if (b.closed && i == 0) c.error else c.onSurfaceVariant)
                }
            }
            if (cost != null) {
                Text(
                    money(cost, f?.currency ?: "€"),
                    fontFamily = Display,
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp,
                    color = if (cost == 0.0) Positive else c.onSurface,
                    modifier = Modifier.padding(start = 10.dp),
                )
            }
        }
    }
}
