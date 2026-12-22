package com.swordfish.lemuroid.app.mobile.feature.main

import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.border
import android.content.res.Configuration
import android.os.BatteryManager
import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.filled.Settings
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import androidx.navigation.NavGraph.Companion.findStartDestination
import com.swordfish.lemuroid.R
import com.swordfish.lemuroid.app.mobile.feature.apps.rememberAppsTabVisible
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelBattery
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelBlack
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelFont
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelGear
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelGrey
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelIcon
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelIcons
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelWhite
import kotlinx.coroutines.delay
import java.util.Date

/*
 * Pixel frontend (owner, 2026-12-21): with the Pixel style on, the library's bars are replaced by a
 * row of pixel tabs along the top (with the clock, battery and a settings gear) and a line of button
 * hints along the bottom. Same on every screen shape; the vertical bar is not used. L1 / R1 move
 * between the tabs.
 */
object PixelShoulders {
    /** Set by the tab bar while it's shown; -1 = L1, +1 = R1. */
    var onShoulder: ((Int) -> Unit)? = null
}

private fun NavHostController.openTab(route: MainRoute) {
    navigate(route.route) {
        popUpTo(graph.findStartDestination().id) { saveState = false }
        launchSingleTop = true
        restoreState = false
    }
}

@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
fun PixelTabBar(
    currentRoute: MainRoute,
    navController: NavHostController,
) {
    val appsTabVisible = rememberAppsTabVisible()
    val tabs =
        MainNavigationRoutes.values().filter { it != MainNavigationRoutes.APPS || appsTabVisible }

    // Leave the Apps tab if it gets hidden while open.
    LaunchedEffect(appsTabVisible, currentRoute) {
        if (!appsTabVisible && currentRoute == MainRoute.APPS) navController.openTab(MainRoute.HOME)
    }

    val currentTabs by rememberUpdatedState(tabs)
    val route by rememberUpdatedState(currentRoute)
    DisposableEffect(navController) {
        PixelShoulders.onShoulder = { step ->
            val list = currentTabs
            val index = list.indexOfFirst { it.route == route.root }.coerceAtLeast(0)
            val next = list[(index + step + list.size) % list.size]
            navController.openTab(next.route)
        }
        onDispose { PixelShoulders.onShoulder = null }
    }

    val narrow = LocalConfiguration.current.screenWidthDp < 600
    // Tab icons: pixel drawings or Lemuroid's normal ones (owner, 2026-12-22).
    val regularIcons = com.swordfish.lemuroid.app.mobile.shared.compose.ui.rememberPixelRegularTabIcons()
    val tabScroll = rememberScrollState()
    val selectedTab = remember { FocusRequester() }
    val selectedIndex = tabs.indexOfFirst { currentRoute.root == it.route }
    // Keep the chosen tab in view when the row doesn't fit (Apps on a phone).
    LaunchedEffect(selectedIndex, tabScroll.maxValue) {
        if (tabScroll.maxValue > 0 && selectedIndex >= 0) {
            tabScroll.animateScrollTo(tabScroll.maxValue * selectedIndex / (tabs.size - 1).coerceAtLeast(1))
        }
    }
    val tabRow: @Composable (Modifier) -> Unit = { modifier ->
        Row(
            modifier = modifier.horizontalScroll(tabScroll),
            horizontalArrangement = Arrangement.spacedBy(if (narrow) 2.dp else 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Pixel icons; the chosen tab also shows its name (owner, 2026-12-21, option B).
            tabs.forEach { tab ->
                val selected = currentRoute.root == tab.route
                val color = if (selected) PixelBlack else PixelGrey
                // With a controller, the focused tab gets an outline so you can see where you are.
                val interaction = remember { MutableInteractionSource() }
                val focused by interaction.collectIsFocusedAsState()
                Row(
                    modifier =
                        Modifier
                            .then(if (selected) Modifier.focusRequester(selectedTab) else Modifier)
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (selected) PixelWhite else Color.Transparent)
                            .border(2.dp, if (focused && !selected) PixelGrey else Color.Transparent, RoundedCornerShape(6.dp))
                            .clickable(interactionSource = interaction, indication = null) {
                                if (currentRoute != tab.route) navController.openTab(tab.route)
                            }
                            .padding(horizontal = 8.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (regularIcons) {
                        androidx.compose.material3.Icon(
                            imageVector = tab.selectedIcon,
                            contentDescription = null,
                            tint = color,
                            modifier = Modifier.size(if (narrow) 24.dp else 28.dp),
                        )
                    } else {
                        PixelIcon(pixelIconFor(tab), color, if (narrow) 22.dp else 26.dp)
                    }
                    if (selected) {
                        Text(
                            modifier = Modifier.padding(start = 8.dp, end = 2.dp),
                            text = stringResource(tab.titleId),
                            color = color,
                            fontFamily = PixelFont,
                            fontSize = if (narrow) 15.sp else 18.sp,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
    val status: @Composable () -> Unit = {
        // Phones: no clock and battery, so the tabs fit with any font (owner, 2026-12-22, option C;
        // the other option kept on file: battery alone on a thin line above the tabs).
        if (!narrow) PixelStatus()
        val gearInteraction = remember { MutableInteractionSource() }
        val gearFocused by gearInteraction.collectIsFocusedAsState()
        Box(
            modifier =
                Modifier
                    .padding(start = 10.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .border(2.dp, if (gearFocused) PixelGrey else Color.Transparent, RoundedCornerShape(6.dp))
                    .clickable(interactionSource = gearInteraction, indication = null) { navController.navigate(MainRoute.SETTINGS.route) }
                    .padding(8.dp),
        ) {
            if (regularIcons) {
                androidx.compose.material3.Icon(
                    imageVector = androidx.compose.material.icons.Icons.Filled.Settings,
                    contentDescription = null,
                    tint = com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelWhite,
                    modifier = Modifier.size(26.dp),
                )
            } else {
                PixelGear()
            }
        }
    }

    // With icons the tabs and the status fit one line everywhere, phones included.
    // Kept clear of the camera cut-out and the status bar (owner, 2026-12-21).
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(PixelBlack)
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                .padding(top = if (narrow) 6.dp else 10.dp, bottom = 4.dp),
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    // Up from a list lands on the chosen tab, not the nearest one (owner, 2026-12-22).
                    .focusProperties { enter = { if (selectedIndex >= 0) selectedTab else FocusRequester.Default } }
                    .focusGroup()
                    .padding(horizontal = if (narrow) 6.dp else 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            tabRow(Modifier.weight(1f))
            status()
        }
    }
}

/** Clock and battery, refreshed every 20 s. */
@Composable
private fun PixelStatus() {
    val context = LocalContext.current
    var time by remember { mutableStateOf("") }
    var level by remember { mutableIntStateOf(100) }
    var charging by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        while (true) {
            time = DateFormat.getTimeFormat(context).format(Date())
            val battery = context.getSystemService(BatteryManager::class.java)
            if (battery != null) {
                level = battery.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY).coerceIn(0, 100)
                charging = battery.isCharging
            }
            delay(20_000)
        }
    }
    Text(text = time, color = PixelWhite, fontFamily = PixelFont, fontSize = 18.sp)
    Spacer(modifier = Modifier.width(12.dp))
    PixelBattery(level, charging)
}

/** Button hints along the bottom; not on phones held upright (touch only). */
@Composable
fun PixelHints(currentRoute: MainRoute) {
    if (LocalConfiguration.current.orientation == Configuration.ORIENTATION_PORTRAIT) return
    val games =
        currentRoute == MainRoute.HOME || currentRoute == MainRoute.FAVORITES ||
            currentRoute == MainRoute.SEARCH || currentRoute == MainRoute.SYSTEM_GAMES
    Row(
        modifier = Modifier.fillMaxWidth().background(PixelBlack).padding(horizontal = 20.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (games) {
            Hint("A", stringResource(R.string.pixel_hint_play))
            Hint("Y", stringResource(R.string.pixel_hint_favourite))
            Hint("X", stringResource(R.string.pixel_hint_options))
        } else {
            Hint("A", stringResource(R.string.pixel_hint_open))
        }
        if (currentRoute.parent != null) Hint("B", stringResource(R.string.pixel_hint_back))
        HintButton("L")
        Spacer(modifier = Modifier.width(4.dp))
        Hint("R", stringResource(R.string.pixel_hint_tabs))
    }
}

@Composable
private fun HintButton(key: String) {
    Box(
        modifier = Modifier.size(20.dp).clip(CircleShape).background(PixelWhite),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = key, color = PixelBlack, fontFamily = PixelFont, fontSize = 12.sp)
    }
}

@Composable
private fun Hint(
    key: String,
    label: String,
) {
    HintButton(key)
    Text(
        modifier = Modifier.padding(start = 6.dp, end = 20.dp),
        text = label,
        color = PixelGrey,
        fontFamily = PixelFont,
        fontSize = 15.sp,
    )
}

private fun pixelIconFor(tab: MainNavigationRoutes): List<String> =
    when (tab) {
        MainNavigationRoutes.HOME -> PixelIcons.HOME
        MainNavigationRoutes.FAVORITES -> PixelIcons.FAVORITES
        MainNavigationRoutes.SYSTEMS -> PixelIcons.SYSTEMS
        MainNavigationRoutes.SEARCH -> PixelIcons.SEARCH
        MainNavigationRoutes.ACTIVITY -> PixelIcons.ACTIVITY
        MainNavigationRoutes.APPS -> PixelIcons.APPS
    }
