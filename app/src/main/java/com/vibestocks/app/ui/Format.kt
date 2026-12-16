package com.vibestocks.app.ui

import com.vibestocks.core.txf
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import java.util.Locale
import kotlin.math.abs

fun pct(v: Double?, digits: Int = 1, signed: Boolean = false): String {
    if (v == null) return "–"
    // Huge totals (e.g. +460606.3 %) read better without decimals and with separators.
    val s = if (abs(v) >= 10) String.format(com.vibestocks.core.Lang.locale, "%,.0f %%", v * 100) else String.format(com.vibestocks.core.Lang.locale, "%.${digits}f %%", v * 100)
    return if (signed && v > 0) "+${s}" else s
}

private val yUnit get() = if (com.vibestocks.core.Lang.german) "J." else "y"

fun years(v: Double) = String.format(com.vibestocks.core.Lang.locale, "%.0f ", v) + yUnit

fun months(m: Int): String = when {
    m == 0 -> if (com.vibestocks.core.Lang.german) "keine" else "none"
    m < 12 -> txf("{0} mo", m)
    else -> String.format(com.vibestocks.core.Lang.locale, "%.1f ", m / 12.0) + yUnit
}

/** Gains and losses as text or lines: readable on both the light and the dark background. */
val Positive: Color
    @Composable get() = if (LocalDark.current) Color(0xFF3DDC97) else Color(0xFF0A7F5F)
val Negative: Color
    @Composable get() = if (LocalDark.current) Color(0xFFFF8A7A) else Color(0xFFC0362C)

/** Solid fills that carry white text (bars, table cells), the same in both themes. */
val PositiveFill = Color(0xFF0A7F5F)
val NegativeFill = Color(0xFFC0362C)

@Composable
fun scoreColor(score: Double): Color {
    val dark = LocalDark.current
    return when {
        score >= 75 -> if (dark) Color(0xFF3DDC97) else Color(0xFF0A7F5F)
        score >= 60 -> if (dark) Color(0xFF9BD84A) else Color(0xFF4F8A10)
        score >= 45 -> if (dark) Color(0xFFF2B84B) else Color(0xFFB26A00)
        else -> if (dark) Color(0xFFFF8A7A) else Color(0xFFC0362C)
    }
}

private val NAME_TAG = Regex("""^(.*\S)\s*\((Acc|Dist|US-listed)\)$""")

/** Splits "Vanguard S&P 500 (Dist)" into the name and the short tag that tells share classes apart. */
fun splitNameTag(name: String): Pair<String, String?> =
    NAME_TAG.matchEntire(name)?.let { it.groupValues[1] to it.groupValues[2] } ?: (name to null)

/** Name and tag for a row: the share-class tag from the name, or for a commodity what backs it (Gold, Rolls futures). */
fun nameAndTag(a: com.vibestocks.core.Asset): Pair<String, String?> {
    val (name, tag) = splitNameTag(a.name)
    if (tag != null || a.type != com.vibestocks.core.AssetType.COMMODITY) return name to tag
    return name to com.vibestocks.core.Kinds.commodityTag(a.name)
}

/** Tags that warn rather than describe. */
fun isWarningTag(tag: String) = tag == com.vibestocks.core.Kinds.FUTURES_TAG || com.vibestocks.core.Kinds.Risk.entries.any { it.tag == tag }
