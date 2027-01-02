package com.vibestocks.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SearchHelpTest {
    private val names = listOf("Siemens Energy AG", "Siemens", "Rheinmetall AG", "Münchener Rück", "SAP", "Arm Holdings plc", "iShares MSCI World")
    private fun closest(q: String) = SearchHelp.closest(q, names) { it }

    @Test fun typos() {
        assertEquals(listOf("Rheinmetall AG"), closest("Reinmetall"))
        assertEquals(listOf("Rheinmetall AG"), closest("rheinmetal ag"))
        assertEquals(listOf("Münchener Rück"), closest("Muenchener"))
        assertEquals(listOf("SAP"), closest("SAPP"))
        // Swapped letters are one slip; the shorter name comes first.
        assertEquals(listOf("Siemens", "Siemens Energy AG"), closest("Seimens"))
    }

    @Test fun everyWordMustFit() {
        assertEquals(listOf("Siemens Energy AG"), closest("Simens Enrgy"))
        assertEquals(emptyList(), closest("Siemens Toaster"))
    }

    @Test fun noWildGuesses() {
        assertEquals(emptyList(), closest("arn"))
        assertEquals(emptyList(), closest("Samsung"))
        assertEquals(emptyList(), closest("CNE100006CQ4"))
        assertEquals(emptyList(), closest(""))
    }

    @Test fun isin() {
        assertEquals("CNE100006CQ4", SearchHelp.isin(" cne100006cq4 "))
        assertNull(SearchHelp.isin("UBTECH"))
        assertNull(SearchHelp.isin("RHEINMETALLX"))
    }

    @Test fun region() {
        assertEquals(listOf("US", "HK", "CN", "EU"), listOf("AAPL", "9880.HK", "600519.SS", "SAP.DE").map(SearchHelp::region))
    }
}
