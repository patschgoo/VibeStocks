package com.vibestocks.core

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class BrokerFeesTest {
    private fun fees(
        fixed: Double = 0.0, pct: Double = 0.0, min: Double? = null, max: Double? = null,
        smallFee: Double? = null, smallBelow: Double? = null, steps: List<FeeStep> = emptyList(),
    ) = BrokerFees(order = "", plan = "", fixed = fixed, pct = pct, min = min, max = max, smallFee = smallFee, smallBelow = smallBelow, steps = steps)

    @Test
    fun percentWithMinimumAndMaximum() {
        val f = fees(fixed = 4.9, pct = 0.25, min = 9.9, max = 59.9)
        assertEquals(9.9, f.orderCost(1000.0), 1e-9)   // 4.90 + 2.50 = 7.40, raised to the minimum
        assertEquals(17.4, f.orderCost(5000.0), 1e-9)
        assertEquals(59.9, f.orderCost(100_000.0), 1e-9)
    }

    @Test
    fun smallOrdersPayTheirOwnFee() {
        val f = fees(smallFee = 1.0, smallBelow = 500.0)
        assertEquals(1.0, f.orderCost(499.0), 1e-9)
        assertEquals(0.0, f.orderCost(500.0), 1e-9)
    }

    @Test
    fun steppedPriceList() {
        val f = fees(steps = listOf(FeeStep(5000.0, 10.0), FeeStep(20000.0, 15.0), FeeStep(null, 30.0)))
        assertEquals(10.0, f.orderCost(5000.0), 1e-9)
        assertEquals(15.0, f.orderCost(5000.01), 1e-9)
        assertEquals(30.0, f.orderCost(50_000.0), 1e-9)
    }

    @Test
    fun cheapestFirstClosedLast() {
        val a = Broker("A", "Alpha", fees = fees(fixed = 1.0))
        val b = Broker("B", "Beta", fees = fees())
        val c = Broker("C", "Gamma", fees = fees(), closed = true)
        val d = Broker("D", "Delta")
        assertEquals(listOf("B", "A", "D", "C"), BrokerRules.byCost(listOf(c, d, a, b), 1000.0).map { it.id })
    }

    /** The hand-kept list in the app: every broker has fees, and the date they were checked is set. */
    @Test
    fun shippedBrokerListHasFees() {
        val file = listOf("../app/src/main/assets/assets.json", "app/src/main/assets/assets.json").map(::File).first { it.exists() }
        val u = UniverseParser.parse(file.readText())
        assertNotNull(u.feesChecked)
        u.brokers.forEach { assertNotNull(it.fees, "fees missing for ${it.id}") }
        val byId = u.brokers.associateBy { it.id }
        assertEquals(1.0, byId.getValue("TR").fees!!.orderCost(1000.0), 1e-9)
        assertTrue(byId.getValue("ONVISTA").closed)
    }
}
