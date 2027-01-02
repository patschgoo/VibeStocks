package com.vibestocks.core

import java.text.Normalizer

/** Helps when a search finds nothing: recognises an ISIN and finds the closest spelling in a list. */
object SearchHelp {
    private val ISIN = Regex("""[A-Z]{2}[A-Z0-9]{9}[0-9]""")
    private val MARKS = Regex("""\p{M}+""")
    private val OTHER = Regex("""[^\p{L}\p{N}]+""")

    /** Searches shorter than this get no "Did you mean": almost anything is one letter away. */
    const val MIN_LETTERS = 4

    /** [q] as an ISIN in capitals, or null if it isn't shaped like one. */
    fun isin(q: String): String? = q.trim().uppercase().takeIf { ISIN.matches(it) }

    /** Where an added listing trades, for the broker estimate: plain symbols are US listings. */
    fun region(symbol: String): String = when (Listing.suffix(symbol)?.uppercase()) {
        null -> "US"
        "HK" -> "HK"
        "SS", "SZ" -> "CN"
        else -> "EU"
    }

    /**
     * The [items] whose name is spelled almost like [query] ("Reinmetall" → Rheinmetall AG), at most [max] and
     * only the equally close ones. One slip is allowed in words of 4 or 5 letters, two in longer ones.
     * Ties keep the order of [items], so pass the best ones first.
     */
    fun <T> closest(query: String, items: List<T>, max: Int = 3, name: (T) -> String): List<T> {
        if (isin(query) != null) return emptyList()
        val want = words(query).filter { it.length >= MIN_LETTERS }
        if (want.isEmpty()) return emptyList()
        class Match(val item: T, val slips: Int, val place: Int, val extra: Int)
        val found = items.mapNotNull { item ->
            val have = words(name(item))
            var slips = 0
            var place = 0
            for (w in want) {
                val allowed = if (w.length < 6) 1 else 2
                var best = allowed + 1
                var at = 0
                have.forEachIndexed { i, h ->
                    val d = distance(w, h, best - 1)
                    if (d < best) { best = d; at = i }
                }
                if (best > allowed) return@mapNotNull null
                slips += best
                place += at
            }
            Match(item, slips, place, have.size - want.size)
        }.sortedWith(compareBy({ it.slips }, { it.place }, { it.extra }))
        val top = found.firstOrNull() ?: return emptyList()
        return found.takeWhile { it.slips == top.slips && it.place == top.place }.take(max).map { it.item }
    }

    /** Lower-case words without accents: "Münchener Rück" → munchener, ruck. */
    private fun words(s: String): List<String> =
        MARKS.replace(Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD), "").split(OTHER).filter { it.isNotEmpty() }

    /** Letters to add, drop, change or swap to get from [a] to [b]; anything over [limit] counts as limit + 1. */
    internal fun distance(a: String, b: String, limit: Int): Int {
        if (limit < 0 || kotlin.math.abs(a.length - b.length) > limit) return limit + 1
        var older = IntArray(b.length + 1)
        var prev = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            val cur = IntArray(b.length + 1)
            cur[0] = i
            for (j in 1..b.length) {
                val same = a[i - 1] == b[j - 1]
                cur[j] = minOf(prev[j] + 1, cur[j - 1] + 1, prev[j - 1] + if (same) 0 else 1)
                if (i > 1 && j > 1 && a[i - 1] == b[j - 2] && a[i - 2] == b[j - 1]) cur[j] = minOf(cur[j], older[j - 2] + 1)
            }
            older = prev
            prev = cur
        }
        return minOf(prev[b.length], limit + 1)
    }
}
