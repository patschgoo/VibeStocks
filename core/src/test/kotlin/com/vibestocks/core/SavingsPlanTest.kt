package com.vibestocks.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class SavingsPlanTest {
    private fun points(vararg closes: Double) = closes.mapIndexed { i, c -> PricePoint(i * 30L, c) }

    @Test
    fun flatPriceReturnsWhatWasPaidIn() {
        val r = assertNotNull(SavingsPlan.simulate(points(10.0, 10.0, 10.0, 10.0), 12, 100.0))
        assertEquals(4, r.months)
        assertEquals(400.0, r.paid, 1e-9)
        assertEquals(400.0, r.value, 1e-9)
        assertEquals(0, r.monthsBelowPaid)
        assertEquals(0.0, r.worstVsPaid, 1e-9)
        assertNull(r.worstEpochDay)
    }

    @Test
    fun dipThenRecoveryIsCounted() {
        // Buy 10 units at 10, then 20 units at 5 (30 units worth 150 for 200 paid), then 5 units at 20.
        val r = assertNotNull(SavingsPlan.simulate(points(10.0, 5.0, 20.0), 3, 100.0))
        assertEquals(300.0, r.paid, 1e-9)
        assertEquals(35 * 20.0, r.value, 1e-9)
        assertEquals(1, r.monthsBelowPaid)
        assertEquals(-0.25, r.worstVsPaid, 1e-9)
        assertEquals(30L, r.worstEpochDay)
    }

    @Test
    fun usesOnlyTheLastMonths() {
        val r = assertNotNull(SavingsPlan.simulate(points(1.0, 2.0, 4.0, 4.0), 2, 50.0))
        assertEquals(100.0, r.paid, 1e-9)
        assertEquals(100.0, r.value, 1e-9)
    }

    @Test
    fun tooLittleDataGivesNull() {
        assertNull(SavingsPlan.simulate(points(10.0), 12, 100.0))
    }
}
