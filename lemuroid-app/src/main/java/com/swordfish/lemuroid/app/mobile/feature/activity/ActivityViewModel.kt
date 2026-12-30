package com.swordfish.lemuroid.app.mobile.feature.activity

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.swordfish.lemuroid.R
import com.swordfish.lemuroid.app.shared.activity.PlayActivityLog
import com.swordfish.lemuroid.lib.library.DiscNames
import com.swordfish.lemuroid.lib.library.db.RetrogradeDatabase
import com.swordfish.lemuroid.lib.library.db.entity.Game
import java.text.DateFormatSymbols
import java.util.Calendar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ActivityViewModel(
    private val appContext: Context,
    private val retrogradeDb: RetrogradeDatabase,
) : ViewModel() {
    class Factory(
        private val appContext: Context,
        private val retrogradeDb: RetrogradeDatabase,
    ) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            @Suppress("UNCHECKED_CAST")
            return ActivityViewModel(appContext, retrogradeDb) as T
        }
    }

    data class GameStat(val game: Game, val duration: Long, val sessions: Int)

    data class SystemStat(val systemId: String, val duration: Long)

    /** Medal for a game's all-time play time (only games in the all-time top 50 get one). */
    enum class TrophyTier(val hours: Int, val color: Long) {
        BRONZE(5, 0xFFC27C45),
        SILVER(10, 0xFFB8C2CC),
        GOLD(25, 0xFFE8B923),
        DIAMOND(50, 0xFF4CC9F0),
    }

    data class Trophy(val tier: TrophyTier, val rank: Int)

    /** Everything one period shows: totals, the chart and the top lists. */
    data class PeriodData(
        val total: Long = 0,
        val games: Int = 0,
        // One bar per day (week, month) or per month (year, all time).
        val bars: List<Long> = emptyList(),
        val labels: List<String> = emptyList(),
        val currentBar: Int = -1,
        val topGames: List<GameStat> = emptyList(),
        val systems: List<SystemStat> = emptyList(),
    )

    data class State(
        val loaded: Boolean = false,
        val allTimeTotal: Long = 0,
        val periods: Map<ActivityPeriod, PeriodData> = emptyMap(),
        val trophies: Map<Int, Trophy> = emptyMap(),
    )

    // The last one shown, at once, while the new one is worked out.
    private val state = MutableStateFlow(last ?: State())

    fun getState(): StateFlow<State> = state

    fun refresh() {
        viewModelScope.launch {
            state.value = withContext(Dispatchers.IO) { computeState() }
        }
    }

    private suspend fun computeState(): State {
        // The library is read once and serves every period (each one asked the database again).
        val games = retrogradeDb.gameDao().selectAll()
        val entries = resolveGames(PlayActivityLog.readAll(appContext), games)
        val byId = games.associateBy { it.id }
        val periods = ActivityPeriod.values().associateWith { period(entries, it, byId) }
        return State(
            loaded = true,
            allTimeTotal = entries.sumOf { it.duration },
            periods = periods,
            trophies = trophies(entries),
        ).also { last = it }
    }

    /**
     * Each line given the id its game has in the library now (by file name and system), or a
     * negative one when it can't be told: it still counts in the totals, the systems and the number
     * of games, but isn't listed.
     */
    private fun resolveGames(
        entries: List<PlayActivityLog.Entry>,
        games: List<Game>,
    ): List<PlayActivityLog.Entry> {
        val byFile = games.associateBy { it.systemId to it.fileName }
        val byId = games.associateBy { it.id }
        return entries.map { entry ->
            val id =
                if (entry.fileName != null) {
                    val game =
                        byFile[entry.systemId to entry.fileName]
                            // Played disc by disc before the discs became one game.
                            ?: DiscNames.playlistFor(entry.fileName)?.let { byFile[entry.systemId to it] }
                    game?.id
                } else {
                    byId[entry.gameId]?.takeIf { entry.matches(it) }?.id
                }
            entry.copy(gameId = id ?: (-1 - entry.gameId))
        }
    }

    /** One per game, also for lines whose game can't be told: by file name, or by the old id. */
    private fun gameKey(entry: PlayActivityLog.Entry): String =
        if (entry.gameId >= 0) entry.gameId.toString() else "${entry.systemId}:${entry.fileName ?: entry.gameId}"

    private fun period(
        entries: List<PlayActivityLog.Entry>,
        period: ActivityPeriod,
        games: Map<Int, Game>,
    ): PeriodData {
        val now = System.currentTimeMillis()
        val start = midnight(Calendar.getInstance())
        val byMonth = period == ActivityPeriod.YEAR || period == ActivityPeriod.ALL
        val count =
            when (period) {
                ActivityPeriod.WEEK -> 7
                ActivityPeriod.MONTH -> start.getActualMaximum(Calendar.DAY_OF_MONTH)
                ActivityPeriod.YEAR, ActivityPeriod.ALL -> 12
            }
        when (period) {
            ActivityPeriod.WEEK -> start.add(Calendar.DAY_OF_YEAR, -((start.get(Calendar.DAY_OF_WEEK) + 5) % 7))
            ActivityPeriod.MONTH -> start.set(Calendar.DAY_OF_MONTH, 1)
            ActivityPeriod.YEAR -> start.set(Calendar.DAY_OF_YEAR, 1)
            ActivityPeriod.ALL -> {
                // The chart shows the last 12 months; the totals and lists cover everything.
                start.set(Calendar.DAY_OF_MONTH, 1)
                start.add(Calendar.MONTH, -11)
            }
        }
        // Start of every bar, worked out on the calendar so clock changes don't shift a bar.
        val starts =
            LongArray(count) { i ->
                val c = start.clone() as Calendar
                if (byMonth) c.add(Calendar.MONTH, i) else c.add(Calendar.DAY_OF_YEAR, i)
                c.timeInMillis
            }
        val bars = LongArray(count)
        entries.forEach { entry ->
            // Playing past midnight is split over both days.
            var end = entry.endTime
            val from = end - entry.duration
            var index = starts.indexOfLast { it < end }
            while (index >= 0 && end > from) {
                val since = maxOf(from, starts[index])
                bars[index] += end - since
                end = since
                index--
            }
        }
        val inPeriod =
            if (period == ActivityPeriod.ALL) {
                entries
            } else {
                // Only the part since the period began.
                entries.mapNotNull { entry ->
                    val inside = minOf(entry.duration, entry.endTime - starts[0])
                    if (inside > 0) entry.copy(duration = inside) else null
                }
            }
        val dayNames = appContext.getString(R.string.activity_week_days).split(',')
        val monthNames = DateFormatSymbols.getInstance().shortMonths
        val labels =
            List(count) { i ->
                val c = Calendar.getInstance().apply { timeInMillis = starts[i] }
                when (period) {
                    ActivityPeriod.WEEK -> dayNames.getOrElse(i) { "" }
                    ActivityPeriod.MONTH -> if (i % 7 == 0) "${i + 1}" else ""
                    else -> monthNames[c.get(Calendar.MONTH)].take(1)
                }
            }
        return PeriodData(
            total = inPeriod.sumOf { it.duration },
            games = inPeriod.distinctBy { gameKey(it) }.size,
            bars = bars.toList(),
            labels = labels,
            currentBar = starts.indexOfLast { it <= now },
            topGames = topGames(inPeriod, MAX_TOP_GAMES, games),
            systems = systems(inPeriod),
        )
    }

    private fun trophies(entries: List<PlayActivityLog.Entry>): Map<Int, Trophy> =
        entries.filter { it.gameId >= 0 }.groupBy { it.gameId }
            .map { (id, list) -> id to list.sumOf { it.duration } }
            .sortedByDescending { it.second }
            .take(TROPHY_TOP)
            .mapIndexedNotNull { i, (id, duration) ->
                val hours = duration / 3_600_000
                val tier = TrophyTier.values().lastOrNull { hours >= it.hours } ?: return@mapIndexedNotNull null
                id to Trophy(tier, i + 1)
            }
            .toMap()

    /** Most played games; games without a full session (5 minutes) aren't listed. */
    private fun topGames(
        entries: List<PlayActivityLog.Entry>,
        count: Int,
        games: Map<Int, Game>,
    ): List<GameStat> {
        // Each game added up once, before sorting.
        return entries.filter { it.gameId >= 0 }.groupBy { it.gameId }
            .mapNotNull { (id, list) ->
                val game = games[id] ?: return@mapNotNull null
                val sessions = countSessions(list)
                if (sessions > 0) GameStat(game, list.sumOf { it.duration }, sessions) else null
            }.sortedByDescending { it.duration }
            .take(count)
    }

    /** A session (one time the game was opened) only counts once it reached 5 minutes of play. */
    private fun countSessions(entries: List<PlayActivityLog.Entry>): Int {
        return entries.groupBy { it.sessionId }
            .count { (_, list) -> list.sumOf { it.duration } >= MIN_SESSION_MS }
    }

    private fun systems(entries: List<PlayActivityLog.Entry>): List<SystemStat> {
        // Both arcade systems (FBNeo and MAME) count as one "Arcade" row.
        return entries.groupBy { if (it.systemId == MAME_ID) FBNEO_ID else it.systemId }
            .map { (systemId, list) -> SystemStat(systemId, list.sumOf { it.duration }) }
            .sortedByDescending { it.duration }
    }

    private fun midnight(calendar: Calendar): Calendar {
        calendar.set(Calendar.HOUR_OF_DAY, 0)
        calendar.set(Calendar.MINUTE, 0)
        calendar.set(Calendar.SECOND, 0)
        calendar.set(Calendar.MILLISECOND, 0)
        return calendar
    }

    companion object {
        @Volatile
        private var last: State? = null

        /**
         * Works it out ahead, a moment after the app opens: the page stayed empty for over a second
         * the first time (owner's recording, 2026-12-29). Off the main thread.
         */
        suspend fun prepare(
            context: Context,
            retrogradeDb: RetrogradeDatabase,
        ) {
            if (last == null) runCatching { ActivityViewModel(context.applicationContext, retrogradeDb).computeState() }
        }

        private const val FBNEO_ID = "fbneo"
        private const val MAME_ID = "mame2003plus"
        private const val MAX_TOP_GAMES = 10
        private const val TROPHY_TOP = 50
        private const val MIN_SESSION_MS = 5 * 60 * 1000L
    }
}
