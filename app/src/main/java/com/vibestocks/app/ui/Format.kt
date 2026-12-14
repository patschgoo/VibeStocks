package com.vibestocks.app.ui

import androidx.compose.ui.graphics.Color
import java.util.Locale
import kotlin.math.abs

fun pct(v: Double?, digits: Int = 1, signed: Boolean = false): String {
    if (v == null) return "–"
    // Huge totals (e.g. +460606.3 %) read better without decimals and with separators.
    val s = if (abs(v) >= 10) String.format(Locale.US, "%,.0f %%", v * 100) else String.format(Locale.US, "%.${digits}f %%", v * 100)
    return if (signed && v > 0) "+$s" else s
}

fun years(v: Double) = String.format(Locale.US, "%.0f y", v)

fun months(m: Int): String = when {
    m == 0 -> "none"
    m < 12 -> "$m mo"
    else -> String.format(Locale.US, "%.1f y", m / 12.0)
}

val Positive = Color(0xFF2E7D32)
val Negative = Color(0xFFC62828)

fun scoreColor(score: Double): Color = when {
    score >= 75 -> Color(0xFF1B5E20)
    score >= 60 -> Color(0xFF388E3C)
    score >= 45 -> Color(0xFFF9A825)
    else -> Color(0xFFC62828)
}
