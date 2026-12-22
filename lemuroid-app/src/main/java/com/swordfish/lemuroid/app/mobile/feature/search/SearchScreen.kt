package com.swordfish.lemuroid.app.mobile.feature.search

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.itemKey
import androidx.paging.compose.collectAsLazyPagingItems
import com.swordfish.lemuroid.R
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.LemuroidEmptyView
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.LemuroidGameListRow
import com.swordfish.lemuroid.lib.library.db.entity.Game

@Composable
fun SearchScreen(
    modifier: Modifier = Modifier,
    viewModel: SearchViewModel,
    searchQuery: String,
    onGameClick: (Game) -> Unit,
    onGameLongClick: (Game) -> Unit,
    onGameFavoriteToggle: (Game, Boolean) -> Unit,
    onResetSearchQuery: () -> Unit,
    onQueryChange: (String) -> Unit = {},
) {
    val searchState = viewModel.searchState.collectAsState(SearchViewModel.UIState.Idle)
    val searchGames = viewModel.searchResults.collectAsLazyPagingItems()

    LaunchedEffect(Unit) {
        onResetSearchQuery()
    }

    LaunchedEffect(key1 = searchQuery) {
        viewModel.queryString.value = searchQuery
    }

    // Pixel frontend (owner, 2026-12-21): its own search box (there's no top bar), results as a
    // Pixel list with the chosen game's cartridge.
    if (com.swordfish.lemuroid.app.mobile.shared.compose.ui.rememberPixelStyle()) {
        androidx.compose.foundation.layout.Column(modifier = modifier.fillMaxSize()) {
            com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelSearchField(
                query = searchQuery,
                onQueryChange = onQueryChange,
            )
            val rest = Modifier.weight(1f)
            when {
                searchState.value == SearchViewModel.UIState.Idle ->
                    com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelMessage(rest, stringResource(R.string.game_page_search_suggestion))
                searchState.value == SearchViewModel.UIState.Loading ->
                    com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelMessage(rest, "…")
                searchGames.itemCount == 0 ->
                    com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelMessage(rest, stringResource(R.string.empty_view_default))
                else ->
                    com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelGamesList(
                        modifier = rest,
                        count = searchGames.itemCount,
                        gameAt = { if (it < searchGames.itemCount) searchGames[it] else null },
                        onGameClick = onGameClick,
                        onGameLongClick = onGameLongClick,
                        onGameFavoriteToggle = onGameFavoriteToggle,
                        autoFocus = false,
                    )
            }
        }
        return
    }

    AnimatedContent(
        targetState = searchState.value,
        label = "SearchContent",
        transitionSpec = { fadeIn() togetherWith fadeOut() },
    ) { state ->
        when {
            state == SearchViewModel.UIState.Idle -> {
                SearchEmptyView(modifier, stringResource(R.string.game_page_search_suggestion))
            }

            state == SearchViewModel.UIState.Loading -> {
                SearchLoadingView(modifier)
            }

            state == SearchViewModel.UIState.Ready && searchGames.itemCount == 0 -> {
                SearchEmptyView(modifier, stringResource(id = R.string.empty_view_default))
            }

            else -> {
                SearchResultsView(
                    modifier,
                    searchGames,
                    onGameClick,
                    onGameLongClick,
                    onGameFavoriteToggle,
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SearchResultsView(
    modifier: Modifier,
    games: LazyPagingItems<Game>,
    onGameClick: (Game) -> Unit,
    onGameLongClick: (Game) -> Unit,
    onGameFavoriteToggle: (Game, Boolean) -> Unit,
) {
    LazyColumn(modifier = modifier) {
        items(games.itemCount, key = games.itemKey { it.id }) { index ->
            val game = games[index] ?: return@items

            LemuroidGameListRow(
                                game = game,
                onClick = { onGameClick(game) },
                onLongClick = { onGameLongClick(game) },
                onFavoriteToggle = { isFavorite ->
                    onGameFavoriteToggle(game, isFavorite)
                },
            )
        }
    }
}

@Composable
private fun SearchEmptyView(
    modifier: Modifier,
    text: String,
) {
    LemuroidEmptyView(
        modifier = modifier,
        text = text,
    )
}

@Composable
private fun SearchLoadingView(modifier: Modifier) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        CircularProgressIndicator()
    }
}
