package com.swordfish.lemuroid.app.mobile.feature.kids

import android.content.Context
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.CartridgePalette
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.TetrisGames
import com.swordfish.lemuroid.lib.library.db.entity.Game

/**
 * Kids mode: every game gets a random colour the first time it shows and keeps it for good, so a
 * child who can't read yet finds a game by its colour (owner, 2026-12-29). All of the palette but
 * the genres is used, and none comes back before every other one of its kind has been used as often.
 */
internal object KidsColors {
    private const val PREFS = "kids_colors"

    // Same game after a rescan keeps its colour, like the hand-picked ones.
    fun key(game: Game) = "${game.systemId}/${game.fileName}"

    /** The colour of [from] for [to] too (its discs became one game). Not on the main thread. */
    fun copy(
        context: Context,
        from: Game,
        to: Game,
    ) {
        val preferences = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val color = preferences.getInt(key(from), -1)
        if (color >= 0) preferences.edit().putInt(key(to), color).apply()
    }

    private val blocks = CartridgePalette.group(CartridgePalette.Group.BLOCKS)
    private val specials = CartridgePalette.group(CartridgePalette.Group.SPECIALS) + CartridgePalette.group(CartridgePalette.Group.MOVING)

    // Left out: by hand only, or any game could be marked as horror.
    private val genres = CartridgePalette.group(CartridgePalette.Group.GENRES)
    private val others = CartridgePalette.paints.indices - blocks.toSet() - specials.toSet() - genres.toSet()

    /** One game in four: each special then comes up about half as often as any other colour. */
    private const val SPECIALS_SHARE = 0.25f

    /** The colour of each of [games], by [key]. Reads and writes a file: not on the main thread. */
    fun forGames(
        context: Context,
        games: List<Game>,
    ): Map<String, Int> {
        val preferences = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val count = CartridgePalette.paints.size
        val colors = HashMap<String, Int>()
        preferences.all.forEach { (key, value) -> (value as? Int)?.takeIf { it in 0 until count }?.let { colors[key] = it } }
        val uses = IntArray(count)
        games.forEach { game -> colors[key(game)]?.let { uses[it]++ } }
        val editor = preferences.edit()
        games.filter { key(it) !in colors }.forEach { game ->
            // Owner, 2026-12-31: the block ones only for Tetris games, and specials a little rarer.
            val choices =
                when {
                    TetrisGames.isOne(game) -> blocks
                    kotlin.random.Random.nextFloat() < SPECIALS_SHARE -> specials
                    else -> others
                }
            val least = choices.minOf { uses[it] }
            val pick = choices.filter { uses[it] == least }.random()
            uses[pick]++
            colors[key(game)] = pick
            editor.putInt(key(game), pick)
        }
        editor.apply()
        return colors
    }
}
