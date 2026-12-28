package com.vibestocks.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ListingTest {
    @Test
    fun exchangeFromSymbolEnding() {
        assertEquals("Xetra (Frankfurt)", Listing.exchange("EUNL.DE"))
        assertEquals("SIX Swiss Exchange (Zurich)", Listing.exchange("RO.SW"))
        assertEquals("a US exchange", Listing.exchange("BRK-B"))
        assertNull(Listing.exchange("ABC.XX"))
    }

    @Test
    fun plainLineForAFund() {
        val a = Asset("VUSA.DE", "Vanguard S&P 500 (Dist)", "IE00B3XXRP09", AssetType.ETF)
        assertEquals("Traded on Xetra (Frankfurt) in euros, fund based in Ireland", Listing.plainLine(a, "EUR"))
        val s = Asset("MSFT", "Microsoft", "US5949181045")
        assertEquals("Traded on a US exchange in US dollars, company based in the US", Listing.plainLine(s, "USD"))
        val u = Asset("9880.HK", "UBTECH Robotics", "CNE100006CQ4")
        assertEquals("Traded on the Hong Kong exchange in Hong Kong dollars, company based in China", Listing.plainLine(u, "HKD"))
    }

    @Test
    fun plainLineForCoinsAndCurrencies() {
        assertEquals("Trades around the clock, priced in euros", Listing.plainLine(Asset("BTC-EUR", "Bitcoin", null, AssetType.CRYPTO), "EUR"))
        assertEquals("What one unit is worth in euros", Listing.plainLine(Asset("USDEUR=X", "US dollar", null, AssetType.CURRENCY), "EUR"))
    }

    @Test
    fun tipsFitTheAsset() {
        val goog = Listing.tips(Asset("GOOGL", "Alphabet (A)", "US02079K3059"), "USD")
        assertEquals("Class A or C?", goog.first().title)
        assertTrue(goog.any { it.title.startsWith("Priced in") })
        val dist = Listing.tips(Asset("VUSA.DE", "Vanguard S&P 500 (Dist)", type = AssetType.ETF), "EUR")
        assertEquals(listOf("It pays out"), dist.map { it.title })
        assertTrue(dist.first().body.contains("VUAA.DE"))
        val us = Listing.tips(Asset("SPY", "SPDR S&P 500 (US-listed)", type = AssetType.ETF), "USD")
        assertTrue(us.first().body.contains("SXR8.DE"))
        val xd = Listing.tips(Asset("XDWD.DE", "Xtrackers MSCI World 1C", type = AssetType.ETF), "EUR")
        assertEquals("What “1C” means", xd.first().title)
    }
}
