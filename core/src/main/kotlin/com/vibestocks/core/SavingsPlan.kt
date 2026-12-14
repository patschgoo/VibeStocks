package com.vibestocks.core

/** What a fixed monthly investment into one asset would have become, on its real monthly closes. */
object SavingsPlan {
    data class Step(val epochDay: Long, val paid: Double, val value: Double)

    data class Result(
        val steps: List<Step>,
        val paid: Double,
        val value: Double,
        /** Worst value compared with the money paid in so far (-0.21 = 21 % under water), 0 if never below. */
        val worstVsPaid: Double,
        val worstEpochDay: Long?,
        val monthsBelowPaid: Int,
    ) {
        val gain: Double get() = value - paid
        val months: Int get() = steps.size
    }

    /**
     * Invests [amount] at each of the last [months] monthly closes (dividends reinvested, no fees).
     * Uses fewer months if the history is shorter. Returns null without usable data.
     */
    fun simulate(monthly: List<PricePoint>, months: Int, amount: Double): Result? {
        val pts = monthly.sortedBy { it.epochDay }.filter { it.close > 0 }.takeLast(months)
        if (pts.size < 2 || amount <= 0) return null
        var units = 0.0
        var paid = 0.0
        var worst = 0.0
        var worstDay: Long? = null
        var below = 0
        val steps = pts.map { p ->
            units += amount / p.close
            paid += amount
            val value = units * p.close
            val vsPaid = value / paid - 1
            if (vsPaid < -1e-9) below++
            if (vsPaid < worst - 1e-9) { worst = vsPaid; worstDay = p.epochDay }
            Step(p.epochDay, paid, value)
        }
        return Result(steps, paid, steps.last().value, worst, worstDay, below)
    }
}
