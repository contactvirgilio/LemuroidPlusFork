package com.swordfish.lemuroid.app.mobile.feature.gamemenu

import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.swordfish.lemuroid.R
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.pixelDissolve

/** A page of the menu. Pixel: pages switch block by block (owner, 2026-12-28), the old one leaving where the new one lands. */
@OptIn(ExperimentalAnimationApi::class)
fun NavGraphBuilder.composable(
    route: GameMenuRoute,
    content: @Composable AnimatedContentScope.(NavBackStackEntry) -> Unit,
) {
    this.composable(route = route.route) { entry ->
        val scope = this
        if (!MenuColors.pixel) {
            scope.content(entry)
        } else {
            // The page stays until this ends, so the one leaving is drawn to its last block.
            val shown =
                scope.transition.animateFloat(transitionSpec = { blocks(MENU_BLOCKS_MILLIS) }, label = "page") { state ->
                    if (state == EnterExitState.Visible) 1f else 0f
                }
            val appearing = scope.transition.targetState == EnterExitState.Visible
            Box(
                modifier =
                    Modifier.fillMaxSize().pixelDissolve(appearing, MENU_BLOCKS_ASPECT) {
                        if (appearing) shown.value else 1f - shown.value
                    },
            ) {
                scope.content(entry)
            }
        }
    }
}

fun NavController.navigateToRoute(route: GameMenuRoute) {
    this.navigate(route.route)
}

enum class GameMenuRoute(
    val route: String,
    val titleId: Int,
    val parent: GameMenuRoute?,
) {
    HOME(
        route = "home",
        titleId = R.string.game_menu_title,
        parent = null,
    ),
    SAVE(
        route = "save",
        titleId = R.string.game_menu_save,
        parent = HOME,
    ),
    LOAD(
        route = "load",
        titleId = R.string.game_menu_load,
        parent = HOME,
    ),
    BUTTONS(
        route = "buttons",
        titleId = R.string.settings_title_button_mapping,
        parent = HOME,
    ),
    OPTIONS(
        route = "options",
        titleId = R.string.game_menu_settings,
        parent = HOME,
    ),
    ;

    fun canGoBack(): Boolean {
        return parent != null
    }

    companion object {
        fun findByRoute(route: String): GameMenuRoute {
            return values().first { it.route == route }
        }
    }
}
