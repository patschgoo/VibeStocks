package com.vibestocks.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class KindsTest {
    @Test fun spotsLeverageShortAndKnockOuts() {
        assertEquals(Kinds.Risk.LEVERAGE, Kinds.risk("Amundi Nasdaq-100 Daily (2x) Leveraged"))
        assertEquals(Kinds.Risk.LEVERAGE, Kinds.risk("WisdomTree NASDAQ 100 3x Daily Leveraged"))
        assertEquals(Kinds.Risk.SHORT, Kinds.risk("Xtrackers Short DAX x2 Daily Swap"))
        assertEquals(Kinds.Risk.SHORT, Kinds.risk("WisdomTree S&P 500 3x Daily Short"))
        assertEquals(Kinds.Risk.SHORT, Kinds.risk("Lyxor Euro Stoxx 50 Daily (-1x) Inverse"))
        assertEquals(Kinds.Risk.KNOCKOUT, Kinds.risk("Nvidia Turbo Long 120"))
    }

    @Test fun leavesOrdinaryFundsAlone() {
        assertNull(Kinds.risk("iShares Core MSCI World"))
        assertNull(Kinds.risk("iShares \$ Short Duration Corp Bond"))
        assertNull(Kinds.risk("Xtrackers II EUR Overnight Rate Swap 1C"))
        assertNull(Kinds.risk("Vanguard FTSE All-World (Acc)"))
        assertNull(Kinds.risk("iShares Ultrashort Bond"))
        assertNull(Kinds.risk("PIMCO Euro Short-Term High Yield"))
    }

    @Test fun tellsPhysicalMetalFromFutures() {
        assertEquals("Gold", Kinds.commodityTag("Xetra-Gold"))
        assertEquals("Gold", Kinds.commodityTag("EUWAX Gold II"))
        assertEquals("Silver", Kinds.commodityTag("WisdomTree Physical Silver"))
        assertEquals(Kinds.FUTURES_TAG, Kinds.commodityTag("WisdomTree Brent Crude Oil"))
        assertEquals(Kinds.FUTURES_TAG, Kinds.commodityTag("WisdomTree Gold"))
    }

    @Test fun spotsCryptoNotes() {
        assertEquals(true, Kinds.isCrypto("ETC Group Physical Bitcoin"))
        assertEquals(false, Kinds.isCrypto("Xetra-Gold"))
    }

    @Test fun rankedFileKeepsOldAppsReading() {
        assertEquals(AssetType.ETF, RankedAsset.legacy(AssetType.COMMODITY))
        assertEquals(AssetType.STOCK, RankedAsset.legacy(AssetType.CRYPTO))
        val a = RankedAsset(symbol = "BTC-EUR", name = "Bitcoin", type = AssetType.STOCK, kind = AssetType.CRYPTO)
        assertEquals(AssetType.CRYPTO, a.toAsset().type)
    }
}
