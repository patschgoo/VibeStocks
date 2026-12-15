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
        assertEquals(Kinds.Risk.LEVERAGE, Kinds.risk("Xtrackers S&P 500 2x Leveraged Daily Swap UCITS ETF"))
        assertEquals(Kinds.Risk.SHORT, Kinds.risk("Lyxor ShortDAX x2 Daily (-2x) Inverse UCITS ETF"))
        assertEquals(Kinds.Risk.SHORT, Kinds.risk("ComStage ShortDAX TR UCITS ETF"))
        assertEquals(Kinds.Risk.LEVERAGE, Kinds.risk("ComStage LevDAX x2 UCITS ETF"))
        assertEquals(Kinds.Risk.SHORT, Kinds.risk("Some Bear Certificate on Gold"))
    }

    @Test fun leavesOrdinaryFundsAlone() {
        assertNull(Kinds.risk("iShares Core MSCI World"))
        assertNull(Kinds.risk("iShares \$ Short Duration Corp Bond"))
        assertNull(Kinds.risk("Xtrackers II EUR Overnight Rate Swap 1C"))
        assertNull(Kinds.risk("Vanguard FTSE All-World (Acc)"))
        assertNull(Kinds.risk("iShares Ultrashort Bond"))
        assertNull(Kinds.risk("PIMCO Euro Short-Term High Yield"))
        assertNull(Kinds.risk("iShares \$ Ultra-Short Bond"))
        assertNull(Kinds.risk("JPMorgan Ultra-Short Income UCITS ETF"))
        assertNull(Kinds.risk("Xtrackers EUR Short Bond"))
    }

    @Test fun leavesCompaniesWithLookalikeNamesAlone() {
        assertNull(Kinds.risk("Ultra Clean Holdings, Inc."))
        assertNull(Kinds.risk("Build-A-Bear Workshop, Inc."))
        assertNull(Kinds.risk("Turbo Energy, S.A."))
        assertNull(Kinds.risk("Bull Horn Holdings"))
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
