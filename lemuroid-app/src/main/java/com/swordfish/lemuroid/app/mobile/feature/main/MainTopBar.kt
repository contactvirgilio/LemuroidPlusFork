package com.swordfish.lemuroid.app.mobile.feature.main

import androidx.compose.material.icons.outlined.ViewCarousel
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ViewList
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.ViewModule
import androidx.compose.material3.BottomAppBarDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import androidx.navigation.NavHostController
import com.swordfish.lemuroid.R
import com.swordfish.lemuroid.app.mobile.feature.games.GamesViewMode
import com.swordfish.lemuroid.app.mobile.feature.games.GamesViewModeStore
import com.swordfish.lemuroid.app.mobile.feature.games.HomeTileSize
import com.swordfish.lemuroid.app.mobile.feature.games.HomeTileSizeStore
import com.swordfish.lemuroid.app.mobile.feature.games.rememberGamesViewMode
import com.swordfish.lemuroid.app.mobile.feature.games.rememberHomeTileSize

@Composable
fun MainTopBar(
    currentRoute: MainRoute,
    navController: NavHostController,
    onHelpPressed: () -> Unit,
    onUpdateQueryString: (String) -> Unit,
    mainUIState: MainViewModel.UiState,
) {
    Column {
        LemuroidTopAppBar(
            route = currentRoute,
            navController = navController,
            mainUIState = mainUIState,
            onHelpPressed = onHelpPressed,
            onUpdateQueryString = onUpdateQueryString,
        )

        AnimatedVisibility(mainUIState.operationInProgress) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LemuroidTopAppBar(
    route: MainRoute,
    navController: NavController,
    mainUIState: MainViewModel.UiState,
    onHelpPressed: () -> Unit,
    onUpdateQueryString: (String) -> Unit,
) {
    val context = LocalContext.current
    val topBarColor = BottomAppBarDefaults.containerColor

    TopAppBar(
        windowInsets = topSafeInsets(),
        title = {
            if (route == MainRoute.SEARCH) {
                LemuroidSearchView(
                    mainUIState = mainUIState,
                    onUpdateQueryString = onUpdateQueryString,
                )
            } else {
                Text(text = stringResource(route.titleId))
            }
        },
        colors =
            TopAppBarDefaults.topAppBarColors(
                scrolledContainerColor = topBarColor,
                containerColor = topBarColor,
            ),
        navigationIcon = {
            AnimatedVisibility(
                visible = route.parent != null,
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                IconButton(onClick = { navController.popBackStack() }) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        stringResource(id = R.string.back),
                    )
                }
            }
        },
        actions = {
            LemuroidTopBarActions(
                route = route,
                navController = navController,
                context = context,
                onHelpPressed = onHelpPressed,
                operationsInProgress = mainUIState.operationInProgress,
            )
        },
    )
}

@Composable
fun LemuroidTopBarActions(
    route: MainRoute,
    navController: NavController,
    context: Context,
    operationsInProgress: Boolean,
    onHelpPressed: () -> Unit,
) {
    Row {
        // List / small / large / carousel on a system's games, Home and Favorites; each page keeps
        // its own (owner, 2026-12-14).
        // The Text style has one layout, so no layout buttons (owner, 2026-12-18).
        val textStyle = com.swordfish.lemuroid.app.mobile.shared.compose.ui.rememberTextStyle()
        if (route == MainRoute.SYSTEM_GAMES && !rememberVerticalBar() && !textStyle) {
            GamesViewModeButtons(GamesViewModeStore.GAMES)
        }
        if (route == MainRoute.HOME && !textStyle) GamesViewModeButtons(GamesViewModeStore.HOME)
        if (route == MainRoute.FAVORITES && !textStyle) GamesViewModeButtons(GamesViewModeStore.FAVORITES)
        // Info only on Home and Settings (owner, 2026-12-14).
        if (route == MainRoute.HOME || route == MainRoute.SETTINGS) {
            IconButton(
                onClick = { onHelpPressed() },
            ) {
                Icon(
                    Icons.Outlined.Info,
                    stringResource(R.string.mobile_settings_help),
                )
            }
        }
        if (route.showBottomNavigation) {
            IconButton(
                onClick = { navController.navigate(MainRoute.SETTINGS.route) },
            ) {
                Icon(
                    Icons.Outlined.Settings,
                    stringResource(R.string.settings),
                )
            }
        }
    }
}

/** Small / large tiles switch on Home and Favorites. */
@Composable
internal fun HomeTileSizeButtons() {
    val context = LocalContext.current
    val currentSize = rememberHomeTileSize()
    // Screenshots style: one grid only, so no size buttons.
    if (com.swordfish.lemuroid.app.shared.screenshots.rememberScreenshotStyle()) return

    val options =
        listOf(
            Triple(HomeTileSize.SMALL, Icons.Outlined.ViewModule, R.string.games_view_grid_small),
            Triple(HomeTileSize.LARGE, Icons.Outlined.GridView, R.string.games_view_grid_large),
        )

    options.forEach { (size, icon, labelId) ->
        val selected = size == currentSize
        IconButton(onClick = { HomeTileSizeStore.set(context, size) }) {
            Icon(
                imageVector = icon,
                contentDescription = stringResource(labelId),
                tint =
                    if (selected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        LocalContentColor.current.copy(
                            alpha = 0.6f,
                        )
                    },
            )
        }
    }
}

/** List / small grid / large grid switch shown while browsing a system's games. */
@Composable
private fun GamesViewModeButtons(page: String) {
    val context = LocalContext.current
    val currentMode = rememberGamesViewMode(page)

    val options =
        listOf(
            Triple(GamesViewMode.LIST, Icons.AutoMirrored.Outlined.ViewList, R.string.games_view_list),
            Triple(GamesViewMode.GRID_SMALL, Icons.Outlined.ViewModule, R.string.games_view_grid_small),
            Triple(GamesViewMode.GRID_LARGE, Icons.Outlined.GridView, R.string.games_view_grid_large),
            Triple(GamesViewMode.CAROUSEL, Icons.Outlined.ViewCarousel, R.string.games_view_carousel),
        )

    // Screenshots style: one grid, no layout buttons.
    if (com.swordfish.lemuroid.app.shared.screenshots.rememberScreenshotStyle()) return
    options.forEach { (mode, icon, labelId) ->
        val selected = mode == currentMode
        IconButton(onClick = { GamesViewModeStore.set(context, mode, page) }) {
            Icon(
                imageVector = icon,
                contentDescription = stringResource(labelId),
                tint =
                    if (selected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        LocalContentColor.current.copy(
                            alpha = 0.6f,
                        )
                    },
            )
        }
    }
}

@Composable
private fun LemuroidSearchView(
    mainUIState: MainViewModel.UiState,
    onUpdateQueryString: (String) -> Unit,
) {
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(56.dp),
    ) {
        Surface(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(top = 8.dp, bottom = 8.dp, end = 8.dp),
            shape = RoundedCornerShape(100),
            tonalElevation = 16.dp,
        ) { }

        TextField(
            value = mainUIState.searchQuery,
            modifier =
                Modifier
                    .fillMaxSize()
                    .focusRequester(focusRequester),
            textStyle = MaterialTheme.typography.bodyMedium,
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            onValueChange = { onUpdateQueryString(it) },
            singleLine = true,
            keyboardActions =
                KeyboardActions(
                    onDone = { focusManager.clearFocus(true) },
                ),
            colors =
                TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                ),
        )
    }
}
