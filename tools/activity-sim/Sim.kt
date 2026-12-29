package sim
import android.content.Context
import com.swordfish.lemuroid.app.mobile.feature.activity.*
import com.swordfish.lemuroid.app.shared.activity.*
import com.swordfish.lemuroid.lib.library.db.RetrogradeDatabase
import com.swordfish.lemuroid.lib.library.db.entity.Game
import java.io.File
import java.time.*
import java.time.temporal.TemporalAdjusters
import kotlin.random.Random

val zone: ZoneId get() = ZoneId.systemDefault()
fun ms(d: LocalDate) = d.atStartOfDay(zone).toInstant().toEpochMilli()
fun ms(d: LocalDateTime) = d.atZone(zone).toInstant().toEpochMilli()
/** What was really played: kept here, apart from the app's code. */
class Truth(val session: Int, val key: String, val system: String, val from: Long, val to: Long, val listed: Boolean)

fun state(vm: ActivityViewModel): ActivityViewModel.State {
    val before = vm.getState().value
    vm.refresh()
    var n = 0
    while (vm.getState().value === before && n++ < 400) Thread.sleep(1)
    return vm.getState().value
}
fun flush() { Thread.getAllStackTraces().keys.filter { it.name == "play-time" }.forEach { it.join() } }

val problems = java.util.TreeMap<String, Int>()
var checks = 0
fun same(what: String, got: Any?, want: Any?) { checks++; if (got != want) { if (problems.merge(what, 1, Int::plus) == 1) println("  first '$what': got $got, want $want at ${Instant.ofEpochMilli(FakeClock.wall)}") } }

fun check(s: ActivityViewModel.State, truth: List<Truth>) {
    val today = Instant.ofEpochMilli(FakeClock.wall).atZone(zone).toLocalDate()
    fun sum(l: List<Truth>, a: Long, b: Long) = l.sumOf { maxOf(0L, minOf(it.to, b) - maxOf(it.from, a)) }
    for (p in ActivityPeriod.values()) {
        val d = s.periods[p]!!
        val first = when (p) {
            ActivityPeriod.WEEK -> today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            ActivityPeriod.MONTH -> today.withDayOfMonth(1)
            ActivityPeriod.YEAR -> today.withDayOfYear(1)
            ActivityPeriod.ALL -> today.withDayOfMonth(1).minusMonths(11) }
        val edges = when (p) {
            ActivityPeriod.WEEK -> (0..7).map { first.plusDays(it.toLong()) }
            ActivityPeriod.MONTH -> (0..today.lengthOfMonth()).map { first.plusDays(it.toLong()) }
            else -> (0..12).map { first.plusMonths(it.toLong()) } }.map { ms(it) }
        val a = if (p == ActivityPeriod.ALL) 0L else edges[0]
        val inside = truth.filter { it.to > a }
        same("$p total", d.total, sum(inside, a, Long.MAX_VALUE))
        same("$p bars", d.bars, (0 until edges.size - 1).map { sum(truth, edges[it], edges[it + 1]) })
        if (p != ActivityPeriod.ALL) same("$p bars add up to total", d.bars.sum(), d.total)
        same("$p games played", d.games, inside.map { it.key }.distinct().size)
        same("$p systems add up to total", d.systems.sumOf { it.duration }, d.total)
        same("$p systems", d.systems.associate { it.systemId to it.duration }, inside.groupBy { if (it.system == "mame2003plus") "fbneo" else it.system }.mapValues { sum(it.value, a, Long.MAX_VALUE) })
        val top = inside.filter { it.listed }.groupBy { it.key }
            .filter { (_, l) -> l.groupBy { it.session }.any { sum(it.value, a, Long.MAX_VALUE) >= 300_000 } }
            .mapValues { sum(it.value, a, Long.MAX_VALUE) }.entries.sortedByDescending { it.value }.take(10)
        same("$p most played times", d.topGames.map { it.duration }, top.map { it.value })
        same("$p most played games", d.topGames.map { "${it.game.systemId}/${it.game.fileName}" }.toSet(), top.map { it.key }.toSet())
        same("$p today's bar", d.currentBar, edges.indexOfLast { it <= FakeClock.wall })
        same("$p number of bars", d.bars.size, edges.size - 1)
    }
    same("all-time total", s.allTimeTotal, truth.sumOf { it.to - it.from })
    val ranked = truth.filter { it.listed }.groupBy { it.key }.mapValues { e -> e.value.sumOf { it.to - it.from } }.entries.sortedByDescending { it.value }.take(50)
    val medals = ranked.map { it.value / 3_600_000 }.mapNotNull { h -> listOf(50 to "DIAMOND", 25 to "GOLD", 10 to "SILVER", 5 to "BRONZE").firstOrNull { h >= it.first }?.second }
    same("trophies", s.trophies.values.sortedBy { it.rank }.map { it.tier.name }, medals)
}

fun run(seed: Int): Triple<Int, Long, Int> {
    val r = Random(seed)
    val dir = File.createTempFile("sim", "").let { it.delete(); it.mkdirs(); it }
    val context = Context(dir)
    val systems = listOf("gbc", "ps2", "snes", "psx", "fbneo", "mame2003plus", "3ds", "gba")
    val games = (1..40).map { Game(it, "Game $it, the (USA) [v1.${it % 7}].rom", systems[it % systems.size], 1L) }
    val gone = games.filter { r.nextInt(6) == 0 }.toSet()
    val db = RetrogradeDatabase(games - gone)
    val truth = ArrayList<Truth>()
    FakeClock.queue.clear()
    val year = 2026 + r.nextInt(3)
    FakeClock.wall = ms(LocalDateTime.of(year, 1 + r.nextInt(12), 1 + r.nextInt(28), r.nextInt(24), r.nextInt(60)))
    // Times that go wrong easily: around midnight of a week, month or year, and the clock changes.
    fun edge(): Long {
        val d = Instant.ofEpochMilli(FakeClock.wall).atZone(zone).toLocalDate()
        val days = listOf(d.plusDays(1), d.with(TemporalAdjusters.next(DayOfWeek.MONDAY)), d.with(TemporalAdjusters.firstDayOfNextMonth()),
            d.with(TemporalAdjusters.firstDayOfNextYear()), d.withDayOfMonth(1).plusMonths(1).with(TemporalAdjusters.lastInMonth(DayOfWeek.SUNDAY)))
        return ms(days.random(r)) - r.nextLong(5 * 60_000, 100 * 60_000) }
    val sessions = 120
    // Old lines, from before file names: the id is all there is.
    val oldFile = File(dir, "play_activity.csv")
    repeat(25) { n ->
        val g = games.random(r); val len = r.nextLong(1000, 2_000_000)
        val from = FakeClock.wall; FakeClock.pass(len + r.nextLong(1000, 3_600_000))
        oldFile.appendText("$from,${g.id},${g.systemId},${from + len},$len\n")
        val known = g !in gone
        truth.add(Truth(-1 - n, if (known) "${g.systemId}/${g.fileName}" else "old ${g.systemId} ${g.id}", g.systemId, from, from + len, known)) }
    val vm = ActivityViewModel(context, db)
    repeat(sessions) { n ->
        if (r.nextInt(7) == 0) FakeClock.pass(maxOf(1000L, edge() - FakeClock.wall)) else FakeClock.pass(r.nextLong(1000, 20 * 3_600_000))
        val g = games[minOf(r.nextInt(40), r.nextInt(40))]
        val tracker = PlayTimeTracker(context, g.id, g.systemId, g.fileName)
        val crash = r.nextInt(12) == 0
        val stretches = 1 + r.nextInt(5)
        repeat(stretches) { k ->
            tracker.onGameVisible()
            val from = FakeClock.wall
            val len = when (r.nextInt(10)) { 0 -> r.nextLong(1, 3000); in 1..5 -> r.nextLong(3000, 900_000); in 6..8 -> r.nextLong(900_000, 5_400_000); else -> r.nextLong(5_400_000, 14_400_000) }
            FakeClock.pass(len); flush()
            var kept = len
            if (crash && k == stretches - 1) { FakeClock.queue.clear(); kept = len / 300_000 * 300_000 } else { tracker.onGameHidden(); if (len % 300_000 < 1000) kept = len / 300_000 * 300_000 }
            if (kept > 0) truth.add(Truth(n, "${g.systemId}/${g.fileName}", g.systemId, from, from + kept, g !in gone))
            FakeClock.pass(r.nextLong(500, 600_000)) }
        if (n % 6 == 0 || n == sessions - 1) check(state(vm), truth) }
    dir.deleteRecursively()
    return Triple(sessions, truth.sumOf { it.to - it.from }, truth.size)
}

fun main(args: Array<String>) {
    java.util.Locale.setDefault(java.util.Locale.UK)
    if (args.getOrNull(0)?.endsWith(".csv") == true) {
        // A real history: totals only, as the screen shows them.
        val dir = File("/tmp/simreal").apply { deleteRecursively(); mkdirs() }
        File(args[0]).copyTo(File(dir, "play_activity.csv"))
        FakeClock.wall = args[1].toLong()
        val named = File(args[0]).readLines().map { it.split(",", limit = 6) }.filter { it.size == 6 }
        val games = named.sortedByDescending { it[3].toLong() }.distinctBy { it[2] to it[5] }.map { Game(it[1].toInt(), it[5], it[2], 1L) }
        val s = state(ActivityViewModel(Context(dir), RetrogradeDatabase(games)))
        fun t(x: Long) = "${x / 3_600_000}h ${x / 60_000 % 60}m"
        for ((p, d) in s.periods) { println("$p: ${t(d.total)}, ${d.games} games, bars add up to ${t(d.bars.sum())}, systems ${t(d.systems.sumOf { it.duration })}")
            d.topGames.forEach { println("    ${it.game.fileName} ${t(it.duration)}") } }
        println("total ${t(s.allTimeTotal)}, trophies ${s.trophies.mapKeys { e -> games.first { it.id == e.key }.fileName }.mapValues { it.value.tier }}")
        return }
    var n = 0; var time = 0L; val seeds = args.getOrNull(0)?.toInt() ?: 200
    for (seed in 1..seeds) { java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone(listOf("Europe/Lisbon", "America/New_York", "Asia/Tokyo")[seed % 3])); val x = run(seed); n += x.first; time += x.second }
    println("$seeds histories, $n sessions, ${time / 3_600_000} hours played, $checks checks, ${problems.values.sum()} wrong")
    problems.forEach { (k, v) -> println("  $k: $v") }
}
