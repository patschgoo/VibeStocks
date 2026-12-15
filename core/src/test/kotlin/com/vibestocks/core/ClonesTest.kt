package com.vibestocks.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class ClonesTest {
    private fun etf(n: String) = Asset(symbol = n.take(4), name = n, type = AssetType.ETF)

    @Test
    fun sameIndexFromDifferentCompaniesIsOneGroup() {
        val sp = listOf("iShares Core S&P 500", "Vanguard S&P 500 (Dist)", "HSBC S&P 500 UCITS ETF", "Amundi Core S&P 500 Swap UCITS ETF Acc", "Xtrackers S&P 500 Swap UCITS ETF 1C")
        assertEquals(setOf("s&p 500"), sp.map(Clones::indexName).toSet())
        assertEquals("nasdaq 100", Clones.indexName("Invesco EQQQ Nasdaq-100"))
        assertEquals("msci japan", Clones.indexName("iShares VII PLC - iShares MSCI Japan ETF USD Acc"))
    }

    @Test
    fun differentIndexesStayApart() {
        assertNotEquals(Clones.indexName("iShares Core S&P 500"), Clones.indexName("Invesco S&P 500 Equal Weight UCITS ETF"))
        assertNotEquals(Clones.indexName("iShares Core S&P 500"), Clones.indexName("iShares Core S&P 500 UCITS ETF EUR Hedged Acc"))
        assertNotEquals(Clones.indexName("Xtrackers USD Corporate Bond UCITS ETF 1C"), Clones.indexName("Vanguard EUR Corporate Bond UCITS ETF"))
        assertNotEquals(Clones.indexName("iShares Core MSCI World"), Clones.indexName("Xtrackers MSCI World ex USA UCITS ETF 1C"))
    }

    @Test
    fun keepsTheFirstOfEachGroup() {
        val l = listOf(etf("HSBC S&P 500 UCITS ETF"), etf("iShares Nasdaq 100"), etf("iShares Core S&P 500"), etf("iShares Core MSCI World"),
            Asset("SAP.DE", "SAP", "DE0007164600", AssetType.STOCK), Asset("SAP", "SAP SE", "DE0007164600", AssetType.STOCK))
        assertEquals(listOf("HSBC S&P 500 UCITS ETF", "iShares Nasdaq 100", "iShares Core MSCI World", "SAP"), Clones.onePer(l) { it }.map { it.name })
    }
}
