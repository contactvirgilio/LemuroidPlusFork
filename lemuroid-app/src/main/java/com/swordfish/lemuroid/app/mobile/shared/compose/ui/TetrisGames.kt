package com.swordfish.lemuroid.app.mobile.shared.compose.ui

import com.swordfish.lemuroid.lib.library.db.entity.Game

/**
 * Only these get the labels made of blocks, by hand and in Kids mode (owner, 2026-12-31): games with
 * Tetris in the name, and the ones that clearly are Tetris under another. Not Hatris or Wordtris, which
 * drop hats and letters.
 */
object TetrisGames {
    private val NAMES =
        listOf(
            "tetris", "テトリス", "bombliss", "bloxeed", "welltris", "apotris", "tetramino", "tetromino",
            "neotris", "t-tris", "lynx tris", "tetrogen",
        )

    fun isOne(game: Game): Boolean = isOne(listOfNotNull(game.title, game.fileName, game.customName))

    internal fun isOne(names: List<String>): Boolean = names.any { name -> NAMES.any { name.contains(it, ignoreCase = true) } }
}
