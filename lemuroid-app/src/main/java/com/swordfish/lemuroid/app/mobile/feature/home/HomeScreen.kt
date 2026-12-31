package com.swordfish.lemuroid.app.mobile.feature.home

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import com.swordfish.lemuroid.R
import com.swordfish.lemuroid.app.mobile.feature.games.rememberHomeTileSize
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.LemuroidGameCard
import com.swordfish.lemuroid.app.utils.android.ComposableLifecycle
import com.swordfish.lemuroid.common.displayDetailsSettingsScreen
import com.swordfish.lemuroid.lib.library.db.entity.Game

@Composable
fun HomeScreen(
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel,
    onGameClick: (Game) -> Unit,
    onGameLongClick: (Game) -> Unit,
    onOpenCoreSelection: () -> Unit,
    onGameFavoriteToggle: (Game, Boolean) -> Unit = { _, _ -> },
) {
    val context = LocalContext.current
    val applicationContext = context.applicationContext

    ComposableLifecycle { _, event ->
        when (event) {
            Lifecycle.Event.ON_RESUME -> {
                viewModel.updatePermissions(applicationContext)
            }
            else -> { }
        }
    }

    val permissionsLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission(),
        ) { isGranted: Boolean ->
            if (!isGranted) {
                context.displayDetailsSettingsScreen()
            }
        }

    val state = viewModel.getViewStates().collectAsState(HomeViewModel.UIState())
    HomeScreen(
        modifier,
        state.value,
        onGameClick,
        onGameLongClick,
        onOpenCoreSelection,
        {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                return@HomeScreen
            }

            permissionsLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        },
        { permissionsLauncher.launch(Manifest.permission.RECORD_AUDIO) },
        { viewModel.changeLocalStorageFolder(context) },
        onGameFavoriteToggle,
    ) // TODO COMPOSE We need to understand what's going to happen here.
}

@Composable
private fun HomeScreen(
    modifier: Modifier = Modifier,
    state: HomeViewModel.UIState,
    onGameClicked: (Game) -> Unit,
    onGameLongClick: (Game) -> Unit,
    onOpenCoreSelection: () -> Unit,
    onEnableNotificationsClicked: () -> Unit,
    onEnableMicrophoneClicked: () -> Unit,
    onSetDirectoryClicked: () -> Unit,
    onGameFavoriteToggle: (Game, Boolean) -> Unit,
) {
    // Pixel frontend (owner, 2026-12-21): Recent and Discover as one Pixel list with grey titles,
    // the chosen game's cartridge beside it. The notices (no games, permissions) stay above.
    if (com.swordfish.lemuroid.app.mobile.shared.compose.ui.rememberPixelStyle()) {
        androidx.compose.foundation.layout.Column(modifier = modifier.fillMaxSize()) {
            if (state.showNoNotificationPermissionCard) {
                HomeNotification(
                    titleId = R.string.home_notification_title,
                    messageId = R.string.home_notification_message,
                    actionId = R.string.home_notification_action,
                    onAction = onEnableNotificationsClicked,
                )
            }
            if (state.showNoGamesCard) {
                HomeNotification(
                    titleId = R.string.home_empty_title,
                    messageId = R.string.home_empty_message,
                    actionId = R.string.home_empty_action,
                    onAction = onSetDirectoryClicked,
                    enabled = !state.indexInProgress,
                )
            }
            if (state.showNoMicrophonePermissionCard) {
                HomeNotification(
                    titleId = R.string.home_microphone_title,
                    messageId = R.string.home_microphone_message,
                    actionId = R.string.home_microphone_action,
                    onAction = onEnableMicrophoneClicked,
                )
            }
            val recent = stringResource(R.string.recent)
            val newGames = stringResource(R.string.new_games)
            val discover = stringResource(R.string.discover)
            com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelSections(
                modifier = Modifier.weight(1f),
                sections = listOf(recent to state.recentGames, newGames to state.newGames, discover to state.discoveryGames),
                counts = { height, title, row ->
                    val fit =
                        HomeFit.fit(height, title, row, state.recentGames.size, state.newGames.size, state.discoveryGames.size)
                    listOf(fit.recent, fit.new, fit.discover)
                },
                onGameClick = onGameClicked,
                onGameLongClick = onGameLongClick,
                onGameFavoriteToggle = onGameFavoriteToggle,
            )
        }
        return
    }
    // Home has the same four layouts as a system's games, remembered on its own (owner, 2026-12-14).
    // The Text style is always a list of text rows with system tags (owner, 2026-12-18).
    val textStyle = com.swordfish.lemuroid.app.mobile.shared.compose.ui.rememberTextStyle()
    val chosenMode =
        com.swordfish.lemuroid.app.mobile.feature.games.rememberGamesViewMode(
            com.swordfish.lemuroid.app.mobile.feature.games.GamesViewModeStore.HOME,
        )
    val mode = if (textStyle) com.swordfish.lemuroid.app.mobile.feature.games.GamesViewMode.LIST else chosenMode
    val tileSize =
        if (mode == com.swordfish.lemuroid.app.mobile.feature.games.GamesViewMode.GRID_SMALL) {
            com.swordfish.lemuroid.app.mobile.feature.games.HomeTileSize.SMALL.size
        } else {
            com.swordfish.lemuroid.app.mobile.feature.games.HomeTileSize.LARGE.size
        }
    val gridCells = com.swordfish.lemuroid.app.mobile.feature.games.rememberLibraryGridCells(tileSize)
    val oneColumn =
        mode == com.swordfish.lemuroid.app.mobile.feature.games.GamesViewMode.LIST ||
            mode == com.swordfish.lemuroid.app.mobile.feature.games.GamesViewMode.CAROUSEL
    val gridState = rememberLazyGridState()

    // Sections load separately; when one appears above what's on screen the grid would keep its
    // position and hide the "Recents" title. Stay at the top while the user hasn't scrolled.
    LaunchedEffect(state.recentGames.map { it.id }, state.newGames.map { it.id }, state.discoveryGames.map { it.id }) {
        if (gridState.firstVisibleItemIndex <= 3) gridState.scrollToItem(0)
    }

    // The same order and numbers as in Pixel with room for all; the tiles still scroll.
    val counts = HomeFit.all(state.recentGames.size, state.newGames.size, state.discoveryGames.size)

    // Home scrolls only up and down: each section is a title followed by a grid of tiles.
    LazyVerticalGrid(
        modifier = modifier.fillMaxSize(),
        state = gridState,
        columns = if (oneColumn) GridCells.Fixed(1) else gridCells,
        contentPadding = if (textStyle) PaddingValues(vertical = 8.dp) else PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalArrangement =
            Arrangement.spacedBy(
                if (textStyle) 0.dp else if (mode == com.swordfish.lemuroid.app.mobile.feature.games.GamesViewMode.LIST) 4.dp else 16.dp,
            ),
    ) {
        if (state.showNoNotificationPermissionCard) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                HomeNotification(
                    titleId = R.string.home_notification_title,
                    messageId = R.string.home_notification_message,
                    actionId = R.string.home_notification_action,
                    onAction = onEnableNotificationsClicked,
                )
            }
        }
        if (state.showNoGamesCard) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                HomeNotification(
                    titleId = R.string.home_empty_title,
                    messageId = R.string.home_empty_message,
                    actionId = R.string.home_empty_action,
                    onAction = onSetDirectoryClicked,
                    enabled = !state.indexInProgress,
                )
            }
        }
        if (state.showNoMicrophonePermissionCard) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                HomeNotification(
                    titleId = R.string.home_microphone_title,
                    messageId = R.string.home_microphone_message,
                    actionId = R.string.home_microphone_action,
                    onAction = onEnableMicrophoneClicked,
                )
            }
        }
        homeSection(R.string.recent, "recent", state.recentGames.take(counts.recent), mode, onGameClicked, onGameLongClick, onGameFavoriteToggle)
        homeSection(R.string.new_games, "new", state.newGames.take(counts.new), mode, onGameClicked, onGameLongClick, onGameFavoriteToggle)
        homeSection(R.string.discover, "discover", state.discoveryGames.take(counts.discover), mode, onGameClicked, onGameLongClick, onGameFavoriteToggle)
    }
}

private fun LazyGridScope.homeSection(
    titleId: Int,
    keyPrefix: String,
    games: List<Game>,
    mode: com.swordfish.lemuroid.app.mobile.feature.games.GamesViewMode,
    onGameClicked: (Game) -> Unit,
    onGameLongClick: (Game) -> Unit,
    onGameFavoriteToggle: (Game, Boolean) -> Unit,
) {
    if (games.isEmpty()) return

    item(key = "$keyPrefix-title", span = { GridItemSpan(maxLineSpan) }) {
        // Text style (owner, 2026-12-18): the section name in a light pill, like the system pills.
        if (com.swordfish.lemuroid.app.mobile.shared.compose.ui.TextStyleSetting.enabled) {
            androidx.compose.foundation.layout.Box(
                modifier = androidx.compose.ui.Modifier.padding(start = 16.dp, top = 14.dp, bottom = 6.dp),
            ) {
                Text(
                    text = stringResource(id = titleId),
                    color = androidx.compose.ui.graphics.Color(0xFF131410),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier =
                        androidx.compose.ui.Modifier
                            .background(androidx.compose.ui.graphics.Color(0xFFEEEEEA), androidx.compose.foundation.shape.RoundedCornerShape(50))
                            .padding(horizontal = 14.dp, vertical = 5.dp),
                )
            }
            return@item
        }
        Text(
            text = stringResource(id = titleId),
            style = MaterialTheme.typography.titleLarge,
            fontSize = 20.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
    when (mode) {
        // Carousel: one strip per section, swiped sideways.
        com.swordfish.lemuroid.app.mobile.feature.games.GamesViewMode.CAROUSEL ->
            item(key = "$keyPrefix-carousel", span = { GridItemSpan(maxLineSpan) }) {
                com.swordfish.lemuroid.app.mobile.shared.compose.ui.GameCarousel(
                    count = games.size,
                    gameAt = { games.getOrNull(it) },
                    key = { games.getOrNull(it)?.id ?: it },
                    onClick = onGameClicked,
                    onLongClick = onGameLongClick,
                )
            }
        com.swordfish.lemuroid.app.mobile.feature.games.GamesViewMode.LIST ->
            items(games, key = { "$keyPrefix-${it.id}" }) { game ->
                if (com.swordfish.lemuroid.app.mobile.shared.compose.ui.TextStyleSetting.enabled) {
                    com.swordfish.lemuroid.app.mobile.shared.compose.ui.TextGameRow(
                        game = game,
                        showTag = true,
                        onClick = { onGameClicked(game) },
                        onLongClick = { onGameLongClick(game) },
                    )
                    return@items
                }
                com.swordfish.lemuroid.app.mobile.shared.compose.ui.LemuroidGameListRow(
                    game = game,
                    onClick = { onGameClicked(game) },
                    onLongClick = { onGameLongClick(game) },
                    onFavoriteToggle = { onGameFavoriteToggle(game, it) },
                )
            }
        else ->
            items(games, key = { "$keyPrefix-${it.id}" }) { game ->
                LemuroidGameCard(
                    game = game,
                    onClick = { onGameClicked(game) },
                    onLongClick = { onGameLongClick(game) },
                )
            }
    }
}

@Composable
private fun HomeNotification(
    titleId: Int,
    messageId: Int,
    actionId: Int,
    enabled: Boolean = true,
    onAction: () -> Unit = { },
) {
    ElevatedCard(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp),
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = stringResource(titleId),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = stringResource(messageId),
                style = MaterialTheme.typography.bodyMedium,
            )
            OutlinedButton(
                modifier = Modifier.align(Alignment.End),
                onClick = onAction,
                enabled = enabled,
            ) {
                Text(stringResource(id = actionId))
            }
        }
    }
}
