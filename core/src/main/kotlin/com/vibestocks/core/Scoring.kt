package com.vibestocks.core

/**
 * Combines [Metrics] into one 0–100 "steady growth" score.
 *
 * Each component is mapped to 0..1, then weighted:
 *  - Growth (30): CAGR, 0 % -> 0, 15 %/yr or more -> 1
 *  - Steadiness (20): R² of the log-price trend line
 *  - Positive years (15): share of calendar years that ended positive
 *  - Positive 5-year windows (15): share of rolling 5-year periods that ended positive
 *  - Positive months (10): 50 % -> 0, 75 % or more -> 1
 *  - Drawdown (10): 0 % fall -> 1, 60 % fall or worse -> 0
 *
 * Histories shorter than 10 years are scaled down a little (x0.85 at 2 years, linear to x1 at 10)
 * because a short track record proves less.
 */
object Scoring {
    const val W_GROWTH = 30.0
    const val W_STEADY = 20.0
    const val W_POS_YEARS = 15.0
    const val W_POS_5Y = 15.0
    const val W_POS_MONTHS = 10.0
    const val W_DRAWDOWN = 10.0

    fun score(m: Metrics): ScoreBreakdown {
        val growth = (m.cagr / 0.15).coerceIn(0.0, 1.0)
        val steady = m.trendR2.coerceIn(0.0, 1.0)
        val posYears = m.positiveYears
        // Without 5 years of data fall back to the share of positive years.
        val pos5 = m.positive5y ?: posYears
        val posMonths = ((m.positiveMonths - 0.5) / 0.25).coerceIn(0.0, 1.0)
        val dd = (1 + m.maxDrawdown / 0.6).coerceIn(0.0, 1.0)

        val raw = W_GROWTH * growth + W_STEADY * steady + W_POS_YEARS * posYears +
            W_POS_5Y * pos5 + W_POS_MONTHS * posMonths + W_DRAWDOWN * dd
        val historyFactor = (0.85 + 0.15 * ((m.years - 2) / 8)).coerceIn(0.85, 1.0)
        return ScoreBreakdown(
            total = raw * historyFactor,
            growth = W_GROWTH * growth,
            steadiness = W_STEADY * steady,
            positiveYears = W_POS_YEARS * posYears,
            positive5y = W_POS_5Y * pos5,
            positiveMonths = W_POS_MONTHS * posMonths,
            drawdown = W_DRAWDOWN * dd,
        )
    }
}
