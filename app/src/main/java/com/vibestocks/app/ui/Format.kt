package com.vibestocks.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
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

/** Gains and losses as text or lines: readable on both the light and the dark background. */
val Positive: Color
    @Composable get() = if (isSystemInDarkTheme()) Color(0xFF3DDC97) else Color(0xFF0A7F5F)
val Negative: Color
    @Composable get() = if (isSystemInDarkTheme()) Color(0xFFFF8A7A) else Color(0xFFC0362C)

/** Solid fills that carry white text (bars, table cells), the same in both themes. */
val PositiveFill = Color(0xFF0A7F5F)
val NegativeFill = Color(0xFFC0362C)

@Composable
fun scoreColor(score: Double): Color {
    val dark = isSystemInDarkTheme()
    return when {
        score >= 75 -> if (dark) Color(0xFF3DDC97) else Color(0xFF0A7F5F)
        score >= 60 -> if (dark) Color(0xFF9BD84A) else Color(0xFF4F8A10)
        score >= 45 -> if (dark) Color(0xFFF2B84B) else Color(0xFFB26A00)
        else -> if (dark) Color(0xFFFF8A7A) else Color(0xFFC0362C)
    }
}
