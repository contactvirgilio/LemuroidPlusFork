package com.swordfish.lemuroid.app.mobile.feature.home

import android.content.Context
import com.swordfish.lemuroid.lib.library.db.dao.DiscoveryCandidate
import java.util.TimeZone
import kotlin.random.Random

/**
 * Picks the games shown in Discover: a fresh set every day that stays the same all day.
 *
 * Only unplayed games, one from as many different systems as possible, then more unplayed games.
 * The day's picks are remembered for the day; a pick you play is swapped for another unplayed game
 * (it shows in Recent instead). Once every game has been played Discover is empty and Home hides
 * it (owner, 2026-12-24).
 */
class DiscoverPicker(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun pick(
        candidates: List<DiscoveryCandidate>,
        count: Int,
        today: Long = currentLocalDay(),
    ): List<Int> {
        val existingIds = candidates.mapTo(HashSet()) { it.id }

        val day = today.toString()
        if (preferences.getString(KEY_DAY, null) == day) {
            val saved =
                preferences.getString(KEY_IDS, null)
                    ?.split(',')
                    ?.mapNotNull { it.toIntOrNull() }
                    .orEmpty()
            // Reuse today's picks unless games were removed or the library grew from empty.
            val unplayedCount = candidates.count { !it.played }
            if (saved.isNotEmpty() && saved.all { it in existingIds } && saved.size >= minOf(count, unplayedCount)) {
                val kept = replacePlayed(saved.take(count), candidates, Random(today + saved.size))
                if (kept != saved) preferences.edit().putString(KEY_IDS, kept.joinToString(",")).apply()
                return kept
            }
        }

        val picked = pickFresh(candidates, count, Random(today))
        preferences.edit()
            .putString(KEY_DAY, day)
            .putString(KEY_IDS, picked.joinToString(","))
            .apply()
        return picked
    }

    /**
     * A Discover game you've played moves to Recent, so it leaves Discover (owner, 2026-12-24) and
     * an unplayed game takes its place; with none left, it just goes.
     */
    private fun replacePlayed(
        picks: List<Int>,
        candidates: List<DiscoveryCandidate>,
        random: Random,
    ): List<Int> {
        val byId = candidates.associateBy { it.id }
        val spare =
            candidates.filter { !it.played && it.id !in picks }.shuffled(random).map { it.id }.iterator()
        // With nothing unplayed left to swap in, the played pick just goes: once every game has
        // been played, Discover is empty and Home hides it (owner, 2026-12-24).
        return picks.mapNotNull { id ->
            when {
                byId[id]?.played != true -> id
                spare.hasNext() -> spare.next()
                else -> null
            }
        }
    }

    private fun pickFresh(
        candidates: List<DiscoveryCandidate>,
        count: Int,
        random: Random,
    ): List<Int> {
        val unplayed = candidates.filter { !it.played }
        val result = LinkedHashSet<Int>()

        // One unplayed game per system, systems in a random order.
        unplayed.groupBy { it.systemId }
            .values
            .shuffled(random)
            .forEach { games ->
                if (result.size < count) result.add(games.random(random).id)
            }

        // Then any other unplayed games. Never played ones: Discover is only for games not tried yet.
        unplayed.shuffled(random).forEach { if (result.size < count) result.add(it.id) }

        return result.toList()
    }

    companion object {
        /** Days since 1970 in the device's time zone, so the set changes at local midnight. */
        fun currentLocalDay(): Long {
            val now = System.currentTimeMillis()
            return (now + TimeZone.getDefault().getOffset(now)) / (24L * 60 * 60 * 1000)
        }

        private const val PREFS_NAME = "home_discover"
        private const val KEY_DAY = "day"
        private const val KEY_IDS = "ids"
    }
}
