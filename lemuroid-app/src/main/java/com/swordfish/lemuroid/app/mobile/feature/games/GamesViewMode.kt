package com.swordfish.lemuroid.app.mobile.feature.games

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** How games are shown inside a system: as a list, or as a grid of small or large tiles. */
enum class GamesViewMode {
    LIST,
    GRID_SMALL,
    GRID_LARGE,
    // Big cartridges and discs, one at a time (test).
    CAROUSEL,
}

/**
 * Remembers the chosen view mode across screens and app restarts, one per page: a system's games,
 * Home and Favorites each keep their own (owner, 2026-12-14).
 */
object GamesViewModeStore {
    const val GAMES = "games"
    const val HOME = "home"
    const val FAVORITES = "fav"

    private const val PREFS_NAME = "games_view_mode"

    private val states = mutableMapOf<String, MutableStateFlow<GamesViewMode>>()

    private fun key(page: String) = if (page == GAMES) "mode" else "mode_$page"

    fun get(
        context: Context,
        page: String = GAMES,
    ): StateFlow<GamesViewMode> {
        states[page]?.let { return it }
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val saved =
            prefs.getString(key(page), null)
                ?.let { name -> GamesViewMode.entries.firstOrNull { it.name == name } }
                ?: defaultFor(context, page)
        return MutableStateFlow(saved).also { states[page] = it }
    }

    /** Home and Favorites start from the small/large tile size they had before. */
    private fun defaultFor(
        context: Context,
        page: String,
    ): GamesViewMode {
        if (page == GAMES) return GamesViewMode.LIST
        return if (HomeTileSizeStore.get(context).value == HomeTileSize.SMALL) GamesViewMode.GRID_SMALL else GamesViewMode.GRID_LARGE
    }

    fun set(
        context: Context,
        mode: GamesViewMode,
        page: String = GAMES,
    ) {
        (get(context, page) as MutableStateFlow).value = mode
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(key(page), mode.name)
            .apply()
    }
}

@Composable
fun rememberGamesViewMode(page: String = GamesViewModeStore.GAMES): GamesViewMode {
    val context = LocalContext.current
    val mode by GamesViewModeStore.get(context, page).collectAsState()
    // Chosen in Settings > Library look (and on phones also in the top bar). The Screenshots style
    // has one big grid and no layout choice (owner, 2026-11-25).
    if (com.swordfish.lemuroid.app.shared.screenshots.rememberScreenshotStyle()) {
        return GamesViewMode.GRID_LARGE
    }
    // The vertical layout (RPC) has no top bar on Home and Favorites, so they keep the small tiles.
    if (page != GamesViewModeStore.GAMES && com.swordfish.lemuroid.app.mobile.feature.main.rememberVerticalBar()) {
        return GamesViewMode.GRID_SMALL
    }
    return mode
}
