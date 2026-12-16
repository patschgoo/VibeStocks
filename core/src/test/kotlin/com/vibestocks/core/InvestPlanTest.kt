package com.vibestocks.core

import com.vibestocks.core.InvestPlan.Goal
import com.vibestocks.core.InvestPlan.Kind
import com.vibestocks.core.InvestPlan.Profile
import com.vibestocks.core.InvestPlan.Style
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class InvestPlanTest {
    private val vols = mapOf(
        InvestPlan.CASH to 0.004, InvestPlan.INFLATION_BONDS to 0.056, InvestPlan.WORLD to 0.122,
        InvestPlan.TECH to 0.183, InvestPlan.DIVIDEND to 0.118, "NVDA" to 0.594,
    )
    private val tenYears = Profile(100.0, monthly = true, years = 10, style = Style.BALANCED, goal = Goal.GROW)

    @Test
    fun mixesAddUpToOneHundredPercent() {
        for (s in Style.entries) for (g in Goal.entries) {
            assertEquals(1.0, InvestPlan.mix(s, g, "NVDA").sumOf { it.weight }, 1e-9, "$s $g")
        }
        assertEquals(1.0, InvestPlan.mix(Style.RISKY, Goal.GROW, null).sumOf { it.weight }, 1e-9)
    }

    @Test
    fun incomeUsesTheDividendFund() {
        val m = InvestPlan.mix(Style.BALANCED, Goal.INCOME)
        assertTrue(m.any { it.symbol == InvestPlan.DIVIDEND })
        assertTrue(m.none { it.symbol == InvestPlan.WORLD })
    }

    @Test
    fun missingFundsAreDroppedAndTheRestScaledUp() {
        val parts = InvestPlan.available(InvestPlan.mix(Style.BALANCED, Goal.GROW), mapOf(InvestPlan.WORLD to 0.12, InvestPlan.CASH to 0.004))
        assertEquals(2, parts.size)
        assertEquals(1.0, parts.sumOf { it.weight }, 1e-9)
        assertNull(InvestPlan.outcome(InvestPlan.mix(Style.SAFE, Goal.GROW), emptyMap(), tenYears))
    }

    @Test
    fun cashHardlyEverLoses() {
        val o = assertNotNull(InvestPlan.single(InvestPlan.CASH, Kind.CASH, 0.004, tenYears))
        assertEquals(12000.0, o.paid, 1e-9)
        assertEquals(0.0, o.lossChance)
        assertTrue(o.bad > 12000 && o.good < 14000, "$o")
    }

    @Test
    fun bigSwingsDragTheTypicalResultDown() {
        val world = assertNotNull(InvestPlan.single(InvestPlan.WORLD, Kind.SHARES, 0.122, tenYears))
        val nvda = assertNotNull(InvestPlan.single("NVDA", Kind.SHARES, 0.594, tenYears))
        assertTrue(world.lossChance < 0.1, "$world")
        assertTrue(nvda.lossChance > 0.4, "$nvda")
        assertTrue(nvda.typical < world.typical)
        assertTrue(nvda.good > world.good, "wider range both ways")
    }

    @Test
    fun calmerStylesLoseLessOften() {
        val chance = Style.entries.map { s ->
            val p = tenYears.copy(style = s)
            assertNotNull(InvestPlan.outcome(InvestPlan.mix(s, Goal.GROW, "NVDA"), vols, p)).lossChance
        }
        assertTrue(chance[0] <= chance[1] && chance[1] <= chance[2] && chance[2] <= chance[3], "$chance")
    }

    @Test
    fun oneOffAmountsArePaidOnce() {
        val o = assertNotNull(InvestPlan.outcome(InvestPlan.mix(Style.GROWTH, Goal.GROW), vols, tenYears.copy(amount = 1000.0, monthly = false)))
        assertEquals(1000.0, o.paid, 1e-9)
        assertTrue(o.typical > 1000)
    }

    @Test
    fun sameInputSameAnswer() {
        val a = InvestPlan.outcome(InvestPlan.mix(Style.RISKY, Goal.GROW, "NVDA"), vols, tenYears)
        val b = InvestPlan.outcome(InvestPlan.mix(Style.RISKY, Goal.GROW, "NVDA"), vols, tenYears)
        assertEquals(a, b)
    }

    @Test
    fun mixSwingIsBelowItsWildestPart() {
        val m = InvestPlan.mix(Style.BALANCED, Goal.GROW)
        val s = InvestPlan.mixSwing(m, vols)
        assertTrue(s > 0.05 && s < 0.122, "$s")
    }

    @Test
    fun riskyWayOnlyWithAShare() {
        assertEquals(3, InvestPlan.ways(Goal.GROW, null).size)
        assertEquals(4, InvestPlan.ways(Goal.GROW, "NVDA").size)
    }
}
