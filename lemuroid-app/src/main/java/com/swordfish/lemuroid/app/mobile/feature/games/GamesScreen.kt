package com.swordfish.lemuroid.app.mobile.feature.games

import androidx.compose.foundation.layout.wrapContentHeight
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.GameCarousel
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.itemKey
import androidx.paging.compose.collectAsLazyPagingItems
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.LemuroidEmptyView
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.LemuroidGameCard
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.LemuroidGameListRow
import com.swordfish.lemuroid.lib.library.db.entity.Game
import com.swordfish.lemuroid.app.shared.screenshots.rememberScreenshotStyle

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun GamesScreen(
    modifier: Modifier = Modifier,
    viewModel: GamesViewModel,
    onGameClick: (Game) -> Unit,
    onGameLongClick: (Game) -> Unit,
    onGameFavoriteToggle: (Game, Boolean) -> Unit,
) {
    val games = viewModel.games.collectAsLazyPagingItems()

    if (games.itemCount == 0) {
        LemuroidEmptyView()
        return
    }

    GamesLayout(
        modifier,
        games,
        rememberGamesViewMode(),
        onGameClick,
        onGameLongClick,
        onGameFavoriteToggle,
        showSystemTags = viewModel.showsAllSystems(),
    )
}

/** A paged list of games in the chosen layout; used by a system's games and by Favorites. */
@Composable
fun GamesLayout(
    modifier: Modifier,
    games: LazyPagingItems<Game>,
    mode: GamesViewMode,
    onGameClick: (Game) -> Unit,
    onGameLongClick: (Game) -> Unit,
    onGameFavoriteToggle: (Game, Boolean) -> Unit,
    // Favorites mixes systems: the Text style shows each game's system tag there (owner, 2026-12-18).
    showSystemTags: Boolean = false,
) {
    // Pixel style (owner, 2026-12-21): list plus the chosen game's pixel cartridge.
    if (com.swordfish.lemuroid.app.mobile.shared.compose.ui.rememberPixelStyle()) {
        com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelGamesList(
            modifier = modifier,
            count = games.itemCount,
            gameAt = { if (it < games.itemCount) games[it] else null },
            onGameClick = onGameClick,
            onGameLongClick = onGameLongClick,
            onGameFavoriteToggle = onGameFavoriteToggle,
        )
        return
    }
    if (com.swordfish.lemuroid.app.mobile.shared.compose.ui.rememberTextStyle()) {
        LazyColumn(modifier = modifier.fillMaxSize()) {
            items(games.itemCount, key = games.itemKey { it.id }) { index ->
                val game = games[index] ?: return@items
                com.swordfish.lemuroid.app.mobile.shared.compose.ui.TextGameRow(
                    game = game,
                    showTag = showSystemTags,
                    onClick = { onGameClick(game) },
                    onLongClick = { onGameLongClick(game) },
                )
            }
        }
        return
    }
    when (mode) {
        GamesViewMode.LIST ->
            GamesList(modifier, games, onGameClick, onGameLongClick, onGameFavoriteToggle)
        GamesViewMode.GRID_SMALL ->
            GamesGrid(modifier, games, SMALL_TILE_SIZE, onGameClick, onGameLongClick)
        GamesViewMode.GRID_LARGE ->
            if (rememberScreenshotStyle()) {
                ScreenshotGamesGrid(modifier, games, onGameClick, onGameLongClick)
            } else {
                GamesGrid(modifier, games, LARGE_TILE_SIZE, onGameClick, onGameLongClick)
            }
        GamesViewMode.CAROUSEL ->
            GameCarousel(
                modifier = modifier.fillMaxSize().wrapContentHeight(),
                count = games.itemCount,
                // Safe for a list that just got shorter (a game removed from Favorites): the pager can
                // still ask for an old position once, which used to close the app (owner, 2026-12-15).
                gameAt = { if (it < games.itemCount) games[it] else null },
                key = { if (it < games.itemCount) games.peek(it)?.let { g -> "g${g.id}" } ?: "p$it" else "p$it" },
                onClick = onGameClick,
                onLongClick = onGameLongClick,
            )
    }
}

private val SMALL_TILE_SIZE = 88.dp
private val LARGE_TILE_SIZE = 116.dp

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun GamesList(
    modifier: Modifier,
    games: LazyPagingItems<Game>,
    onGameClick: (Game) -> Unit,
    onGameLongClick: (Game) -> Unit,
    onGameFavoriteToggle: (Game, Boolean) -> Unit,
) {
    LazyColumn(modifier = modifier.fillMaxSize()) {
        items(games.itemCount, key = games.itemKey { it.id }) { index ->
            val game = games[index] ?: return@items

            LemuroidGameListRow(
                                game = game,
                onClick = { onGameClick(game) },
                onLongClick = { onGameLongClick(game) },
                onFavoriteToggle = { isFavorite -> onGameFavoriteToggle(game, isFavorite) },
            )
        }
    }
}

@Composable
private fun GamesGrid(
    modifier: Modifier,
    games: LazyPagingItems<Game>,
    tileSize: androidx.compose.ui.unit.Dp,
    onGameClick: (Game) -> Unit,
    onGameLongClick: (Game) -> Unit,
) {
    LazyVerticalGrid(
        modifier = modifier.fillMaxSize(),
        columns = GridCells.Adaptive(tileSize),
        contentPadding = PaddingValues(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(games.itemCount, key = games.itemKey { it.id }) { index ->
            val game = games[index] ?: return@items

            LemuroidGameCard(
                                game = game,
                onClick = { onGameClick(game) },
                onLongClick = { onGameLongClick(game) },
            )
        }
    }
}

/** Screenshots style grid: bigger than the large grid, at most 3 per row (owner, 2026-11-25). */
@Composable
private fun ScreenshotGamesGrid(
    modifier: Modifier,
    games: LazyPagingItems<Game>,
    onGameClick: (Game) -> Unit,
    onGameLongClick: (Game) -> Unit,
) {
    run {
        LazyVerticalGrid(
            modifier = modifier.fillMaxSize(),
            columns = ScreenshotGridCells,
            contentPadding = PaddingValues(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(games.itemCount, key = games.itemKey { it.id }) { index ->
                val game = games[index] ?: return@items
                LemuroidGameCard(
                                        game = game,
                    onClick = { onGameClick(game) },
                    onLongClick = { onGameLongClick(game) },
                )
            }
        }
    }
}

