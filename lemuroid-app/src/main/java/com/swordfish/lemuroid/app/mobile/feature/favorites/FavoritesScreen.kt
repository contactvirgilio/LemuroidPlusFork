package com.swordfish.lemuroid.app.mobile.feature.favorites

import androidx.paging.compose.itemKey
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.paging.compose.collectAsLazyPagingItems
import com.swordfish.lemuroid.app.mobile.feature.games.rememberHomeTileSize
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.LemuroidEmptyView
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.LemuroidGameCard
import com.swordfish.lemuroid.lib.library.db.entity.Game

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FavoritesScreen(
    modifier: Modifier = Modifier,
    viewModel: FavoritesViewModel,
    onGameClick: (Game) -> Unit,
    onGameLongClick: (Game) -> Unit,
    onGameFavoriteToggle: (Game, Boolean) -> Unit = { _, _ -> },
) {
    val games = viewModel.favorites.collectAsLazyPagingItems()

    if (games.itemCount == 0) {
        LemuroidEmptyView()
        return
    }

    // Same four layouts as a system's games, remembered for Favorites (owner, 2026-12-14).
    com.swordfish.lemuroid.app.mobile.feature.games.GamesLayout(
        modifier = modifier,
        games = games,
        mode =
            com.swordfish.lemuroid.app.mobile.feature.games.rememberGamesViewMode(
                com.swordfish.lemuroid.app.mobile.feature.games.GamesViewModeStore.FAVORITES,
            ),
        onGameClick = onGameClick,
        onGameLongClick = onGameLongClick,
        onGameFavoriteToggle = onGameFavoriteToggle,
        showSystemTags = true,
    )
}
