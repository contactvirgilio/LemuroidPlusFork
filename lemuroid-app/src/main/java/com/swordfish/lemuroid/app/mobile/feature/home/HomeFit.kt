package com.swordfish.lemuroid.app.mobile.feature.home

/**
 * How many games each of Home's sections shows, so that Home never scrolls (owner, 2026-12-31): as
 * many as the screen has room for, more of Recent than of New games, and more of those than of
 * Discover. A section only gives up that order when it has no more games to show.
 */
object HomeFit {
    const val RECENT = 5
    const val NEW = 4
    const val DISCOVER = 5

    data class Counts(val recent: Int, val new: Int, val discover: Int)

    /** Sizes in pixels; the last three are how many games there are. */
    fun fit(
        height: Int,
        titleHeight: Int,
        rowHeight: Int,
        recent: Int,
        new: Int,
        discover: Int,
    ): Counts {
        val games = listOf(recent, new, discover)
        val shown = (0..2).filter { games[it] > 0 }.toMutableList()
        // No room for a title and a game of each: the last section goes. One always stays.
        while (shown.size > 1 && shown.size * (titleHeight + rowHeight) > height) shown.removeAt(shown.lastIndex)
        val rows = (height - shown.size * titleHeight) / rowHeight.coerceAtLeast(1)
        return share(rows, games.mapIndexed { i, count -> if (i in shown) count else 0 })
    }

    /** As many as there may be: for lists that scroll. */
    fun all(
        recent: Int,
        new: Int,
        discover: Int,
    ): Counts = share(Int.MAX_VALUE, listOf(recent, new, discover))

    private fun share(
        rows: Int,
        games: List<Int>,
    ): Counts {
        val most = listOf(RECENT, NEW, DISCOVER)
        val counts = games.map { minOf(it, 1) }.toIntArray()

        // Fewer than every section before it, unless that one has no more games to show.
        fun mayGrow(i: Int): Boolean =
            counts[i] < minOf(games[i], most[i]) && (0 until i).all { counts[i] + 1 < counts[it] || (counts[it] == games[it] && games[it] < most[it]) }

        while (counts.sum() < rows) {
            val next = (2 downTo 0).firstOrNull { mayGrow(it) } ?: break
            counts[next]++
        }
        return Counts(counts[0], counts[1], counts[2])
    }
}
