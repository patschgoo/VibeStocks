// A03 probes: drive the REAL :core code (compiled from core/src/main at baseline 8d483cb) with
// synthetic Yahoo-shaped inputs. The input shapes (bar timestamps, extra "live" row) are ASSUMPTIONS
// about Yahoo that could not be checked from this sandbox; each probe says which assumption it uses.
package audit

import com.vibestocks.core.*
import java.time.*
import kotlin.math.abs
import kotlin.random.Random

fun d(e: Long) = LocalDate.ofEpochDay(e).toString()

/** Yahoo v8 chart JSON with the given (epochSecond, adjclose, close) rows. */
fun chartJson(sym: String, cur: String, tz: String, rows: List<Triple<Long, Double, Double>>): String {
    val off = ZoneId.of(tz).rules.getOffset(Instant.now()).totalSeconds
    return """{"chart":{"result":[{"meta":{"currency":"$cur","symbol":"$sym","exchangeTimezoneName":"$tz","gmtoffset":$off},
      "timestamp":[${rows.joinToString(",") { it.first.toString() }}],
      "indicators":{"quote":[{"close":[${rows.joinToString(",") { it.third.toString() }}]}],
      "adjclose":[{"adjclose":[${rows.joinToString(",") { it.second.toString() }}]}]}}],"error":null}}"""
}

/** Monthly bar timestamp = midnight on the 1st in the exchange's time zone (assumption A1). */
fun monthTs(ym: YearMonth, tz: String) = ym.atDay(1).atStartOfDay(ZoneId.of(tz)).toEpochSecond()

fun probeTimezone() {
    println("== P1 time zone of monthly bars (assumption A1: bar stamped at local midnight on the 1st)")
    // Price flat except +10 % in every January.
    for (tz in listOf("America/New_York", "Europe/Berlin", "Europe/London", "Asia/Tokyo")) {
        var p = 100.0
        val rows = mutableListOf<Triple<Long, Double, Double>>()
        var ym = YearMonth.of(2015, 1)
        while (ym <= YearMonth.of(2024, 12)) {
            if (ym.monthValue == 1) p *= 1.10
            rows += Triple(monthTs(ym, tz), p, p); ym = ym.plusMonths(1)
        }
        val c = YahooParser.parseChart(chartJson("X", "EUR", tz, rows))
        val h = PriceHistory("X", "EUR", "X", c.points, emptyList())
        val ends = MetricsCalculator.toMonthEnds(h.monthly)
        val tbl = MetricsCalculator.monthlyTable(h.monthly)
        val m = MetricsCalculator.compute(h, LocalDate.of(2026, 12, 14))!!
        val y2020 = tbl[2020]!!.mapIndexed { i, r -> "${i + 1}:${r?.let { "%+.0f".format(it * 100) } ?: "-"}" }
        println("$tz: first bar epochDay=${d(c.points.first().epochDay)} (true month 2015-01); bars=${rows.size} monthEnds=${ends.size}")
        println("   monthlyTable 2020 = $y2020")
        println("   yearReturns 2019..2021 = ${m.yearReturns.filter { it.year in 2019..2021 }.map { "${it.year}:${"%+.1f".format(it.returnPct * 100)}%" }}  fullYears=${m.fullYears}")
    }
}

fun probeLiveRowSavings() {
    println("== P2 extra 'live' row in the monthly series (assumption A2, documented in MetricsCalculator.toMonthEnds KDoc)")
    val tz = "America/New_York"
    val rows = mutableListOf<Triple<Long, Double, Double>>()
    var ym = YearMonth.of(2010, 1); var p = 50.0
    while (ym <= YearMonth.of(2026, 12)) { p *= 1.01; rows += Triple(monthTs(ym, tz), p, p); ym = ym.plusMonths(1) }
    rows += Triple(LocalDate.of(2026, 12, 14).atTime(16, 0).atZone(ZoneId.of(tz)).toEpochSecond(), p, p) // live row
    val h = PriceHistory("V", "USD", "V", YahooParser.parseChart(chartJson("V", "USD", tz, rows)).points, emptyList())
    val raw = SavingsPlan.simulate(h.monthly, 180, 150.0)!!
    val ends = SavingsPlan.simulate(MetricsCalculator.toMonthEnds(h.monthly), 180, 150.0)!!
    fun months(r: SavingsPlan.Result) = r.steps.map { YearMonth.from(LocalDate.ofEpochDay(it.epochDay)) }.distinct().size
    println("   as the app calls it (raw history.monthly): steps=${raw.months} distinctMonths=${months(raw)} first=${d(raw.steps.first().epochDay)} paid=${raw.paid} value=${"%.0f".format(raw.value)}")
    println("   on month ends:                           steps=${ends.months} distinctMonths=${months(ends)} first=${d(ends.steps.first().epochDay)} paid=${ends.paid} value=${"%.0f".format(ends.value)}")
    val ep = CrashTest.episodes(h.monthly).size
    println("   Metrics points=${MetricsCalculator.toMonthEnds(h.monthly).size} vs raw points used by CrashTest/SavingsPlan/Compare=${h.monthly.size} (episodes=$ep)")
}

fun probeShortHistory() {
    println("== P3 minimum history (README/D-05: '<2y not scored')")
    for (n in listOf(23, 24, 25)) {
        val pts = (0 until n).map { PricePoint(LocalDate.of(2024, 1, 1).plusMonths(it.toLong()).toEpochDay(), 100.0 * Math.pow(1.01, it.toDouble())) }
        val m = MetricsCalculator.compute(PriceHistory("S", "USD", "S", pts, emptyList()), LocalDate.of(2026, 12, 14))
        println("   $n monthly points -> ${if (m == null) "not scored" else "scored: years=${"%.2f".format(m.years)} fullYears=${m.fullYears} score=${"%.1f".format(Scoring.score(m).total)}"}")
    }
}

fun probeGaps() {
    println("== P4 gap of 8 months in the monthly series")
    val pts = (0 until 120).filter { it !in 40..47 }.map { PricePoint(LocalDate.of(2010, 1, 1).plusMonths(it.toLong()).toEpochDay(), 100.0 + it) }
    val m = MetricsCalculator.compute(PriceHistory("G", "USD", "G", pts, emptyList()), LocalDate.of(2026, 12, 14))!!
    println("   points=${pts.size} positiveMonths=${"%.3f".format(m.positiveMonths)} longestRecovery=${m.longestRecoveryMonths} pos5y=${m.positive5y} (rolling 60 points span ${(pts[60].epochDay - pts[0].epochDay) / 365.25} y)")
}

fun probeFormatStrings() {
    println("== P5 format strings copied verbatim from app/ui/Format.kt pct() and MonthlyTable.Cell (cross-check of the same java format calls)")
    for (v in listOf(-0.0004, 0.0004, -0.004, 9.9996, 10.0, -0.9999)) {
        val s = if (abs(v) >= 10) String.format(java.util.Locale.US, "%,.0f %%", v * 100) else String.format(java.util.Locale.US, "%.1f %%", v * 100)
        val s0 = if (abs(v) >= 10) String.format(java.util.Locale.US, "%,.0f %%", v * 100) else String.format(java.util.Locale.US, "%.0f %%", v * 100)
        println("   v=$v pct(digits=1)='${if (v > 0) "+" else ""}$s' pct(digits=0)='$s0' cell='${String.format(java.util.Locale.US, "%+d", Math.round(v * 100).toInt())}' cellColor=${if (v >= 0) "green" else "red"}")
    }
}

fun probeCrashNames() {
    println("== P6 crash naming by trough month (D-11)")
    fun ep(peak: String, trough: String) = CrashTest.Episode(LocalDate.parse(peak).toEpochDay(), LocalDate.parse(trough).toEpochDay(), null, -0.3)
    for ((p, t) in listOf("1999-12-01" to "2009-02-01", "2007-10-01" to "2008-01-01", "2021-11-01" to "2023-10-01", "2020-02-01" to "2020-03-01", "2000-03-01" to "2000-04-01"))
        println("   peak $p trough $t -> ${CrashTest.name(ep(p, t))}")
}

/** C4: seeded long-run simulation, one step per trading day, driving the real core each day. */
fun longRun(seed: Long, tz: String, liveRow: Boolean) {
    println("== C4 long-run sim seed=$seed tz=$tz liveRow=$liveRow (2019-01-02 .. 2026-12-31, checks from 2022-01-03)")
    val rnd = Random(seed)
    val zone = ZoneId.of(tz)
    // Ground truth: one close per weekday.
    val days = generateSequence(LocalDate.of(2015, 1, 2)) { it.plusDays(1) }.takeWhile { it <= LocalDate.of(2026, 12, 31) }
        .filter { it.dayOfWeek.value <= 5 }.toList()
    var p = 100.0
    val truth = days.associateWith { p *= Math.exp(0.0003 + 0.012 * (rnd.nextDouble() * 2 - 1) * 1.7); p }
    val firstBreak = mutableMapOf<String, String>()
    var prevFull = -1; var steps = 0; var maxMs = 0L
    for (today in days.filter { it >= LocalDate.of(2022, 1, 3) }) {
        steps++
        // Monthly bars as Yahoo is assumed to serve them (A1), plus optional live row (A2).
        val known = days.filter { it <= today }
        val byMonth = known.groupBy { YearMonth.from(it) }
        val rows = byMonth.map { (ym, ds) -> Triple(monthTs(ym, tz), truth[ds.last()]!!, truth[ds.last()]!!) }.toMutableList()
        if (liveRow) rows += Triple(today.atTime(15, 0).atZone(zone).toEpochSecond(), truth[today]!!, truth[today]!!)
        val dailyRows = known.takeLast(1260).map { Triple(it.atTime(9, 0).atZone(zone).toEpochSecond(), truth[it]!!, truth[it]!!) }
        val t0 = System.nanoTime()
        val h = PriceHistory("SIM", "EUR", "SIM",
            YahooParser.parseChart(chartJson("SIM", "EUR", tz, rows)).points,
            YahooParser.parseChart(chartJson("SIM", "EUR", tz, dailyRows)).points)
        val m = MetricsCalculator.compute(h, today)!!
        val s = Scoring.score(m)
        val eps = CrashTest.episodes(h.monthly)
        val plan = SavingsPlan.simulate(h.monthly, 60, 100.0)!!
        MetricsCalculator.monthlyTable(h.monthly)
        maxMs = maxOf(maxMs, (System.nanoTime() - t0) / 1_000_000)
        fun check(name: String, ok: Boolean, detail: () -> String) { if (!ok && name !in firstBreak) firstBreak[name] = "step $steps ($today): ${detail()}" }
        val parts = s.growth + s.steadiness + s.positiveYears + s.positive5y + s.positiveMonths + s.drawdown
        check("I1 score in 0..100 and = parts x history factor", s.total in 0.0..100.0 && parts >= s.total - 1e-9) { "total=${s.total} parts=$parts" }
        val partial = m.yearReturns.filter { it.partial }.map { it.year }
        check("I2 only the current year is partial", partial == listOf(today.year) || (partial.isEmpty() && m.yearReturns.last().year == today.year - 1)) { "partial=$partial" }
        check("I3 fullYears never decreases", m.fullYears >= prevFull) { "fullYears ${m.fullYears} < $prevFull" }
        prevFull = m.fullYears
        // Ground truth calendar-year return of the previous year.
        val py = today.year - 1
        val lastOf = { y: Int -> truth[days.last { it.year == y }]!! }
        val trueRet = lastOf(py) / lastOf(py - 1) - 1
        val shown = m.yearReturns.firstOrNull { it.year == py }?.returnPct
        check("I4 last full year's return = Dec-to-Dec truth", shown != null && abs(shown - trueRet) < 1e-9) { "shown=$shown truth=$trueRet" }
        val distinct = plan.steps.map { YearMonth.from(LocalDate.ofEpochDay(it.epochDay)) }.distinct().size
        check("I5 savings plan: 60 buys = 60 distinct months, paid = buys x amount", distinct == plan.months && plan.months == 60 && abs(plan.paid - 6000.0) < 1e-6) { "buys=${plan.months} distinct=$distinct paid=${plan.paid}" }
        val deepest = eps.minOfOrNull { it.depth } ?: 0.0
        check("I6 deepest crash episode = Max drop (when >= 15 %)", m.maxDrawdown > -0.15 || abs(deepest - m.maxDrawdown) < 1e-9) { "crash=$deepest maxDrop=${m.maxDrawdown}" }
        val lastPt = MetricsCalculator.toMonthEnds(h.monthly).last()
        check("I7 newest month-end point is in the current month", YearMonth.from(LocalDate.ofEpochDay(lastPt.epochDay)) == YearMonth.from(today)) { "last=${d(lastPt.epochDay)}" }
        check("I8 positive5y and positiveYears in 0..1", (m.positive5y ?: 0.0) in 0.0..1.0 && m.positiveYears in 0.0..1.0) { "" }
    }
    println("   steps=$steps max compute ms/step (parse+metrics+score+crash+plan+table, 1 asset)=$maxMs")
    if (firstBreak.isEmpty()) println("   all invariants held")
    firstBreak.toSortedMap().forEach { (k, v) -> println("   BREAK $k -> first at $v") }
}

fun perf() {
    println("== P7 cost of one full recompute for 62 assets (as RankingViewModel.fetch does, per asset, on the main dispatcher)")
    val pts = (0 until 560).map { PricePoint(LocalDate.of(1980, 1, 1).plusMonths(it.toLong()).toEpochDay(), 10.0 * Math.pow(1.008, it.toDouble()) * (1 + 0.05 * Math.sin(it / 7.0))) }
    val daily = (0 until 1260).map { PricePoint(LocalDate.of(2021, 12, 1).plusDays(it.toLong()).toEpochDay(), 100.0 + Math.sin(it / 9.0)) }
    val h = PriceHistory("P", "USD", "P", pts, daily)
    repeat(200) { MetricsCalculator.compute(h) } // warm-up
    val t0 = System.nanoTime(); repeat(62) { Scoring.score(MetricsCalculator.compute(h)!!) }
    println("   62 x compute+score on JVM: ${(System.nanoTime() - t0) / 1_000_000} ms (desktop JVM; a phone is ~3-10x slower)")
    val json = UniverseParser.encodeHistory(h)
    val t1 = System.nanoTime(); repeat(62) { UniverseParser.decodeHistory(json) }
    println("   62 x cache decode: ${(System.nanoTime() - t1) / 1_000_000} ms, file size ${json.length / 1024} KiB each")
}

fun cacheCompat() {
    println("== C2 cache file written by v0.1.1-0.1.7 (PricePoint had no 'price') decoded by current code")
    val old = """{"symbol":"MSFT","currency":"USD","name":"Microsoft","monthly":[{"epochDay":19723,"close":370.1}],"daily":[{"epochDay":19724,"close":371.0}]}"""
    val h = UniverseParser.decodeHistory(old)
    println("   decoded ok: price=${h.monthly[0].price} shownPrice=${h.monthly[0].shownPrice} (adjusted close shown as 'Price' until the file is refetched)")
    val newer = """{"symbol":"MSFT","currency":"USD","name":"M","monthly":[],"daily":[],"futureField":1}"""
    println("   unknown field: ${runCatching { UniverseParser.decodeHistory(newer); "ok" }.getOrElse { "FAILS: ${it.message}" }}")
    println("   truncated file: ${runCatching { UniverseParser.decodeHistory(old.dropLast(20)); "ok" }.getOrElse { "throws ${it.javaClass.simpleName} (Repository falls back to refetch)" }}")
    val oldAssets = """[{"symbol":"NVO","name":"NVO","type":"STOCK","brokers":["TR","IBKR_US"],"custom":true}]"""
    val a = UniverseParser.decodeAssets(oldAssets)[0]
    val brokers = UniverseParser.parse(java.io.File("/home/claude/audit-run/app/src/main/assets/assets.json").readText()).brokers
    println("   v0.1.1 custom asset $oldAssets -> brokers shown now: ${BrokerRules.brokersFor(a, brokers).map { it.id }} (current rules would give ${BrokerRules.brokersFor(a.copy(brokers = emptyList(), region = "US"), brokers).size} brokers)")
}

fun main() {
    probeTimezone(); probeLiveRowSavings(); probeShortHistory(); probeGaps(); probeFormatStrings(); probeCrashNames(); cacheCompat(); perf()
    longRun(42, "America/New_York", liveRow = false)
    longRun(42, "America/New_York", liveRow = true)
    longRun(42, "Europe/Berlin", liveRow = false)
}
