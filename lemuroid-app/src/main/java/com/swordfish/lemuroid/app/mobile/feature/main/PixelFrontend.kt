package com.swordfish.lemuroid.app.mobile.feature.main

import androidx.compose.animation.core.animateFloat
import androidx.compose.material.icons.outlined.Info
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
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.drawscope.clipPath
import kotlinx.coroutines.launch
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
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
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelTabMove
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.pixelTabMove
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelBattery
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelBlack
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelFont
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

/** A marking on the tab bar that slides from tab to tab; the choice itself changes at once. */
private class PixelTabPill(private val scope: kotlinx.coroutines.CoroutineScope) {
    var tab by mutableStateOf<MainRoute?>(null)
        private set
    private var progress by androidx.compose.runtime.mutableFloatStateOf(1f)
    private var from: androidx.compose.ui.geometry.Rect? = null
    private var job: kotlinx.coroutines.Job? = null

    fun moveTo(
        next: MainRoute?,
        bounds: Map<MainRoute, androidx.compose.ui.geometry.Rect>,
    ) {
        if (next == tab) return
        // From where it is right now, also halfway through another slide.
        from = place(bounds)
        tab = next
        job?.cancel()
        progress = if (from == null || next == null) 1f else 0f
        if (progress == 1f) return
        job =
            scope.launch {
                androidx.compose.animation.core.animate(0f, 1f, animationSpec = androidx.compose.animation.core.tween(150)) { value, _ ->
                    progress = value
                }
            }
    }

    fun place(bounds: Map<MainRoute, androidx.compose.ui.geometry.Rect>): androidx.compose.ui.geometry.Rect? {
        val to = bounds[tab ?: return null] ?: return null
        return androidx.compose.ui.geometry.lerp(from ?: return to, to, progress)
    }
}

@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
fun PixelTabBar(
    currentRoute: MainRoute,
    navController: NavHostController,
    operationInProgress: Boolean = false,
    onHelpPressed: () -> Unit = {},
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
    // Settings is the last tab (owner, 2026-12-23). On its inner pages L1 / R1 stay with the page:
    // Button mapping must be able to take them as buttons.
    val onSettingsPage = currentRoute.root == MainRoute.SETTINGS && currentRoute.parent != null
    DisposableEffect(navController, onSettingsPage) {
        PixelShoulders.onShoulder =
            if (onSettingsPage) {
                null
            } else {
                { step ->
                    val list = currentTabs.map { it.route } + MainRoute.SETTINGS
                    val index = list.indexOfFirst { it == route.root }.coerceAtLeast(0)
                    val next = list[(index + step + list.size) % list.size]
                    navController.openTab(next)
                }
            }
        onDispose { PixelShoulders.onShoulder = null }
    }

    val narrow = LocalConfiguration.current.screenWidthDp < 600
    // Tab icons: pixel drawings or Lemuroid's normal ones (owner, 2026-12-22).
    val regularIcons = com.swordfish.lemuroid.app.mobile.shared.compose.ui.rememberPixelRegularTabIcons()
    val tabScroll = rememberScrollState()
    val selectedTab = remember { FocusRequester() }
    // Only the spot the cursor is on is solid white (owner, 2026-12-24); the chosen tab without the
    // cursor is a grey outline.
    // With a controller the solid white one is the tab the cursor is on; touch: the chosen tab.
    val gamepadMode = !com.swordfish.lemuroid.app.mobile.shared.compose.ui.rememberPixelCursorHere(false)
    val settingsChosen = currentRoute.root == MainRoute.SETTINGS
    val selectedIndex = if (settingsChosen) tabs.size else tabs.indexOfFirst { currentRoute.root == it.route }
    // Keep the chosen tab in view when the row doesn't fit (Apps on a phone).
    LaunchedEffect(selectedIndex, tabScroll.maxValue) {
        if (tabScroll.maxValue > 0 && selectedIndex >= 0) {
            tabScroll.animateScrollTo(tabScroll.maxValue * selectedIndex / (tabs.size - 1).coerceAtLeast(1))
        }
    }
    // One white pill, sliding from tab to tab while the names open and close (owner's mock,
    // 2026-12-28): on the tab the cursor is on with a controller, else on the chosen one. To or from
    // the gear, which sits apart, it's simply there. With the cursor elsewhere, the chosen tab has a
    // grey outline, which slides too.
    val tabBounds = remember { androidx.compose.runtime.mutableStateMapOf<MainRoute, androidx.compose.ui.geometry.Rect>() }
    val chosenTab = currentRoute.root.takeIf { root -> tabs.any { it.route == root } }
    var focusedTab by remember { mutableStateOf<MainRoute?>(null) }
    val solidTab = if (gamepadMode) focusedTab else chosenTab
    val pillScope = androidx.compose.runtime.rememberCoroutineScope()
    val pill = remember { PixelTabPill(pillScope) }
    val outline = remember { PixelTabPill(pillScope) }
    // Before this frame is drawn, so the pill never shows a moment in the wrong place.
    androidx.compose.runtime.SideEffect {
        pill.moveTo(solidTab, tabBounds)
        outline.moveTo(chosenTab, tabBounds)
    }
    val tabRow: @Composable (Modifier) -> Unit = { modifier ->
        Row(
            modifier =
                modifier.horizontalScroll(tabScroll).drawWithContent {
                    val line = 2.dp.toPx()
                    val radius = androidx.compose.ui.geometry.CornerRadius(6.dp.toPx())
                    if (outline.tab != pill.tab) {
                        outline.place(tabBounds)?.deflate(line / 2)?.let {
                            drawRoundRect(PixelGrey, it.topLeft, it.size, radius, androidx.compose.ui.graphics.drawscope.Stroke(line))
                        }
                    }
                    drawContent()
                    val box = pill.place(tabBounds) ?: return@drawWithContent
                    // Icons and names are dark exactly where the pill is over them. Fading each one's
                    // colour on its own left the old icon black on black for a moment: it blinked on
                    // every change (owner, 2026-12-28).
                    val shape = androidx.compose.ui.graphics.Path().apply { addRoundRect(androidx.compose.ui.geometry.RoundRect(box, radius)) }
                    drawPath(shape, PixelWhite)
                    clipPath(shape) {
                        val canvas = drawContext.canvas
                        canvas.saveLayer(
                            box,
                            androidx.compose.ui.graphics.Paint().apply {
                                colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(PixelBlack)
                            },
                        )
                        this@drawWithContent.drawContent()
                        canvas.restore()
                    }
                },
            horizontalArrangement = Arrangement.spacedBy(if (narrow) 2.dp else 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Pixel icons; the chosen tab also shows its name (owner, 2026-12-21, option B).
            tabs.forEach { tab ->
                val selected = currentRoute.root == tab.route
                val interaction = remember { MutableInteractionSource() }
                val focused by interaction.collectIsFocusedAsState()
                val color by
                    androidx.compose.animation.animateColorAsState(
                        // Under the pill it's drawn dark, whatever it is here.
                        if (selected && solidTab != tab.route) PixelWhite else PixelGrey,
                        androidx.compose.animation.core.tween(120),
                        label = "tabColour",
                    )
                Row(
                    modifier =
                        Modifier
                            .onPlaced { place ->
                                tabBounds[tab.route] =
                                    androidx.compose.ui.geometry.Rect(
                                        place.positionInParent(),
                                        androidx.compose.ui.geometry.Size(place.size.width.toFloat(), place.size.height.toFloat()),
                                    )
                            }
                            .then(if (selected) Modifier.focusRequester(selectedTab) else Modifier)
                            .clip(RoundedCornerShape(6.dp))
                            .border(2.dp, if (focused && !gamepadMode && !selected) PixelGrey else Color.Transparent, RoundedCornerShape(6.dp))
                            .onFocusChanged {
                                if (it.isFocused) focusedTab = tab.route else if (focusedTab == tab.route) focusedTab = null
                            }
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
                            modifier = Modifier.pixelTabMove(tabMoveFor(tab), selected).size(if (narrow) 24.dp else 28.dp),
                        )
                    } else {
                        Box(modifier = Modifier.pixelTabMove(tabMoveFor(tab), selected)) {
                            PixelIcon(pixelIconFor(tab), color, if (narrow) 22.dp else 26.dp)
                        }
                    }
                    androidx.compose.animation.AnimatedVisibility(
                        visible = selected,
                        enter =
                            androidx.compose.animation.expandHorizontally(androidx.compose.animation.core.tween(150)) +
                                androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(150)),
                        exit =
                            androidx.compose.animation.shrinkHorizontally(androidx.compose.animation.core.tween(150)) +
                                androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(80)),
                    ) {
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
        // Like the Lemuroid bar (owner, 2026-12-23): a busy marker while games are scanned, and
        // help on Home and Settings.
        if (operationInProgress) PixelBusy(Modifier.padding(start = 10.dp))
        if (currentRoute == MainRoute.HOME || currentRoute == MainRoute.SETTINGS) {
            val helpInteraction = remember { MutableInteractionSource() }
            val helpFocused by helpInteraction.collectIsFocusedAsState()
            Box(
                modifier =
                    Modifier
                        .padding(start = 6.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .border(2.dp, if (helpFocused) PixelGrey else Color.Transparent, RoundedCornerShape(6.dp))
                        .clickable(interactionSource = helpInteraction, indication = null) { onHelpPressed() }
                        .padding(6.dp),
            ) {
                if (regularIcons) {
                    androidx.compose.material3.Icon(
                        imageVector = androidx.compose.material.icons.Icons.Outlined.Info,
                        contentDescription = stringResource(R.string.mobile_settings_help),
                        tint = PixelGrey,
                        modifier = Modifier.size(if (narrow) 24.dp else 28.dp),
                    )
                } else {
                    com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelIcon(
                        com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelIcons.INFO,
                        PixelGrey,
                        if (narrow) 22.dp else 26.dp,
                    )
                }
            }
        }
        val gearInteraction = remember { MutableInteractionSource() }
        val gearFocused by gearInteraction.collectIsFocusedAsState()
        // Settings is a tab like the others (owner, 2026-12-23): chosen, the gear grows into a pill
        // with the name; from an inner settings page it goes back to the settings list.
        val gearSolid = if (gamepadMode) gearFocused else settingsChosen
        val gearColor = if (gearSolid) PixelBlack else PixelWhite
        Row(
            modifier =
                Modifier
                    .padding(start = 10.dp)
                    .then(if (settingsChosen) Modifier.focusRequester(selectedTab) else Modifier)
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (gearSolid) PixelWhite else Color.Transparent)
                    .border(2.dp, if ((gearFocused || settingsChosen) && !gearSolid) PixelGrey else Color.Transparent, RoundedCornerShape(6.dp))
                    .clickable(interactionSource = gearInteraction, indication = null) {
                        if (currentRoute != MainRoute.SETTINGS) navController.openTab(MainRoute.SETTINGS)
                    }.padding(horizontal = 6.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (regularIcons) {
                androidx.compose.material3.Icon(
                    imageVector = androidx.compose.material.icons.Icons.Filled.Settings,
                    contentDescription = null,
                    tint = gearColor,
                    modifier = Modifier.pixelTabMove(PixelTabMove.TURN, settingsChosen).size(if (narrow) 24.dp else 28.dp),
                )
            } else {
                Box(modifier = Modifier.pixelTabMove(PixelTabMove.TURN, settingsChosen)) {
                    com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelIcon(
                        com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelIcons.GEAR,
                        gearColor,
                        if (narrow) 22.dp else 26.dp,
                    )
                }
            }
            if (settingsChosen) {
                Text(
                    modifier = Modifier.padding(start = 8.dp, end = 2.dp),
                    text = stringResource(MainRoute.SETTINGS.titleId),
                    color = gearColor,
                    fontFamily = PixelFont,
                    fontSize = if (narrow) 15.sp else 18.sp,
                    maxLines = 1,
                )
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
        // Inner settings pages keep L1 / R1 for themselves (Button mapping), so no tabs hint there.
        if (!(currentRoute.root == MainRoute.SETTINGS && currentRoute.parent != null)) {
            HintButton("L")
            Spacer(modifier = Modifier.width(4.dp))
            Hint("R", stringResource(R.string.pixel_hint_tabs))
        }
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

private fun tabMoveFor(tab: MainNavigationRoutes): PixelTabMove =
    when (tab) {
        MainNavigationRoutes.HOME -> PixelTabMove.HOP
        MainNavigationRoutes.FAVORITES -> PixelTabMove.BEAT
        MainNavigationRoutes.SYSTEMS -> PixelTabMove.WIGGLE
        MainNavigationRoutes.SEARCH -> PixelTabMove.CIRCLE
        MainNavigationRoutes.ACTIVITY -> PixelTabMove.GROW
        MainNavigationRoutes.APPS -> PixelTabMove.HOP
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

/**
 * Inner settings pages in Pixel (owner, 2026-12-23): under the tabs, a small "< Settings" line and
 * the page's name. The line goes back like the Back key, so pages that ask before leaving
 * (Button mapping) still ask.
 */
@Composable
fun PixelPageHeader(currentRoute: MainRoute) {
    val parent = currentRoute.parent ?: return
    val dispatcher = androidx.activity.compose.LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(PixelBlack)
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                .padding(horizontal = 16.dp, vertical = 6.dp),
    ) {
        Row(
            modifier =
                Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .border(2.dp, if (focused) PixelGrey else Color.Transparent, RoundedCornerShape(6.dp))
                    .clickable(interactionSource = interaction, indication = null) { dispatcher?.onBackPressed() }
                    .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelIcon(
                com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelIcons.BACK,
                PixelGrey,
                14.dp,
            )
            Text(
                modifier = Modifier.padding(start = 8.dp),
                text = stringResource(parent.titleId),
                color = PixelGrey,
                fontFamily = PixelFont,
                fontSize = 13.sp,
                maxLines = 1,
            )
        }
        Text(
            modifier = Modifier.padding(start = 6.dp, top = 2.dp, bottom = 4.dp),
            text = stringResource(currentRoute.titleId),
            color = PixelWhite,
            fontFamily = PixelFont,
            fontSize = 20.sp,
            maxLines = 1,
        )
    }
}

/** Three small squares lighting up in turn: games are being scanned. */
@Composable
private fun PixelBusy(modifier: Modifier = Modifier) {
    val step by
        androidx.compose.animation.core.rememberInfiniteTransition(label = "busy").animateFloat(
            initialValue = 0f,
            targetValue = 3f,
            animationSpec =
                androidx.compose.animation.core.infiniteRepeatable(
                    androidx.compose.animation.core.tween(900, easing = androidx.compose.animation.core.LinearEasing),
                ),
            label = "busyStep",
        )
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        for (i in 0 until 3) {
            Box(
                modifier =
                    Modifier
                        .size(6.dp)
                        .background(if (step.toInt() == i) PixelWhite else PixelGrey),
            )
        }
    }
}
