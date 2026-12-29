package com.swordfish.lemuroid.app.mobile.feature.game

import androidx.compose.animation.Animatable
import androidx.compose.ui.unit.IntSize
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.height
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.rememberInfiniteTransition
import android.graphics.RectF
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Height
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.RotateLeft
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.BlurOn
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.constraintlayout.compose.ConstraintLayout
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.CenterCard
import com.swordfish.lemuroid.app.shared.game.BaseGameScreenViewModel
import com.swordfish.lemuroid.app.shared.game.GameDisplayOptions
import com.swordfish.lemuroid.app.shared.game.GameShellSkin
import com.swordfish.lemuroid.app.shared.game.GameShortcutsSetting
import com.swordfish.lemuroid.app.shared.game.PadSkinSetting
import com.swordfish.lemuroid.app.shared.game.viewmodel.GameViewModelTouchControls.Companion.MENU_LOADING_ANIMATION_MILLIS
import com.swordfish.lemuroid.app.shared.settings.HapticFeedbackMode
import com.swordfish.lemuroid.lib.controller.ControllerConfig
import com.swordfish.touchinput.controller.R
import com.swordfish.touchinput.radial.LemuroidPadTheme
import com.swordfish.touchinput.radial.LocalLemuroidPadTheme
import com.swordfish.touchinput.radial.sensors.TiltConfiguration
import com.swordfish.touchinput.radial.settings.TouchControllerSettingsManager
import com.swordfish.touchinput.radial.ui.GlassSurface
import com.swordfish.touchinput.radial.ui.LemuroidButtonPressFeedback
import gg.padkit.PadKit
import gg.padkit.config.HapticFeedbackType
import gg.padkit.inputstate.InputState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch

@Composable
fun MobileGameScreen(viewModel: BaseGameScreenViewModel) {
    // Pixel theme: in-game highlights (shortcuts, cards) are white from the start, like its menu.
    com.swordfish.lemuroid.app.mobile.shared.compose.ui.rememberPixelStyle()
    com.swordfish.lemuroid.app.mobile.shared.compose.ui.rememberPixelLight()
    // Counts touches on the game screen (only watched, never taken), so the shortcut buttons can
    // wake up. Touches on the touch controls (D-pad, buttons) don't count: they're pressed all the
    // time while playing. A touch counts if the controls report nothing shortly after it lands.
    var screenTouches by remember { mutableIntStateOf(0) }
    val touchScope = rememberCoroutineScope()
    // Where the picture is, as fractions of the screen (shell skins, tap to pause).
    val pictureRect = remember { mutableStateOf<RectF?>(null) }
    BoxWithConstraints(
        modifier =
            Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    // Tap to pause: a quick tap that lands on the picture and that the touch
                    // controls and shortcuts didn't take (only watched, never taken).
                    var tapDownAt = 0L
                    var tapDown: androidx.compose.ui.geometry.Offset? = null
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            if (viewModel.tapToPauseEnabled) {
                                if (event.changes.size == 1) {
                                    val change = event.changes.first()
                                    val edge = BACK_SWIPE_EDGE_DP * density
                                    if (change.pressed && !change.previousPressed &&
                                        (change.position.x < edge || change.position.x > size.width - edge)
                                    ) {
                                        // A back swipe from the side, not a tap.
                                        tapDown = null
                                    } else if (change.pressed && !change.previousPressed) {
                                        tapDownAt = android.os.SystemClock.uptimeMillis()
                                        tapDown = change.position
                                    } else if (!change.pressed && change.previousPressed && tapDown != null) {
                                        val start = tapDown!!
                                        tapDown = null
                                        val quick = android.os.SystemClock.uptimeMillis() - tapDownAt < TAP_PAUSE_MAX_MILLIS
                                        val still = (change.position - start).getDistance() < TAP_PAUSE_SLOP_DP * density
                                        val picture = pictureRect.value
                                        val inPicture =
                                            picture != null && size.width > 0 && size.height > 0 && run {
                                                val fx = start.x / size.width
                                                val fy = start.y / size.height
                                                val bottom =
                                                    if (viewModel.tapToPauseTopHalfOnly) {
                                                        (picture.top + picture.bottom) / 2f
                                                    } else {
                                                        picture.bottom
                                                    }
                                                fx in picture.left..picture.right && fy in picture.top..bottom
                                            }
                                        val paused = viewModel.isTapPaused().value
                                        if (quick && still && (inPicture || paused)) {
                                            val downAt = tapDownAt
                                            touchScope.launch {
                                                delay(TOUCH_CONTROL_CHECK_MILLIS)
                                                if (viewModel.lastTouchControlInputAt < downAt && ShortcutPress.lastAt < downAt) {
                                                    viewModel.setTapPaused(!viewModel.isTapPaused().value)
                                                }
                                            }
                                        }
                                    }
                                } else {
                                    tapDown = null
                                }
                            }
                            // Only touches in the top band of the screen (near the shortcuts) count. Not
                            // the side edges: that's Android's back swipe (owner, 2026-12-22).
                            val wakeLimit = size.height * TOUCH_WAKE_TOP_FRACTION
                            val edge = BACK_SWIPE_EDGE_DP * density
                            if (event.changes.any {
                                    it.pressed && !it.previousPressed && it.position.y < wakeLimit &&
                                        it.position.x > edge && it.position.x < size.width - edge
                                }
                            ) {
                                val downAt = android.os.SystemClock.uptimeMillis()
                                touchScope.launch {
                                    delay(TOUCH_CONTROL_CHECK_MILLIS)
                                    // A tap on a shortcut lights only that shortcut (OverlayButton), not the row.
                                    if (viewModel.lastTouchControlInputAt < downAt && ShortcutPress.lastAt < downAt) screenTouches++
                                }
                            }
                        }
                    }
                },
    ) {
        val isLandscape = constraints.maxWidth > constraints.maxHeight
        val pictureCovered = viewModel.isPictureCovered().collectAsState().value

        LaunchedEffect(isLandscape) {
            val orientation =
                if (isLandscape) {
                    TouchControllerSettingsManager.Orientation.LANDSCAPE
                } else {
                    TouchControllerSettingsManager.Orientation.PORTRAIT
                }
            viewModel.onScreenOrientationChanged(orientation)
        }

        val controllerConfigState = viewModel.getTouchControllerConfig().collectAsState(null)
        val touchControlsVisibleState = viewModel.isTouchControllerVisible().collectAsState(false)
        val touchControllerSettingsState =
            viewModel
                .getTouchControlsSettings(LocalDensity.current, WindowInsets.displayCutout)
                .collectAsState(null)

        val touchControllerSettings = touchControllerSettingsState.value
        val currentControllerConfig = controllerConfigState.value

        val tiltConfiguration = viewModel.getTiltConfiguration().collectAsState(TiltConfiguration.Disabled)
        val tiltSimulatedStates = viewModel.getSimulatedTiltEvents().collectAsState(InputState())
        val tiltSimulatedControls = remember { derivedStateOf { tiltConfiguration.value.controlIds() } }

        val touchGamePads = currentControllerConfig?.getTouchControllerConfig()
        val leftGamePad = touchGamePads?.leftComposable
        val rightGamePad = touchGamePads?.rightComposable

        val hapticFeedbackMode =
            viewModel
                .getTouchHapticFeedbackMode()
                .collectAsState(HapticFeedbackMode.NONE)

        val padHapticFeedback =
            when (hapticFeedbackMode.value) {
                HapticFeedbackMode.NONE -> HapticFeedbackType.NONE
                HapticFeedbackMode.PRESS -> HapticFeedbackType.PRESS
                HapticFeedbackMode.PRESS_RELEASE -> HapticFeedbackType.PRESS_RELEASE
            }

        PadKit(
            modifier = Modifier.fillMaxSize(),
            onInputEvents = { viewModel.handleVirtualInputEvent(it) },
            hapticFeedbackType = padHapticFeedback,
            simulatedState = tiltSimulatedStates,
            simulatedControlIds = tiltSimulatedControls,
        ) {
            val localContext = LocalContext.current
            val lifecycle = LocalLifecycleOwner.current

            val fullScreenPosition = remember { mutableStateOf<Rect?>(null) }
            val viewportPosition = remember { mutableStateOf<Rect?>(null) }

            AndroidView(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .onGloballyPositioned { fullScreenPosition.value = it.boundsInRoot() },
                factory = {
                    viewModel.createRetroView(localContext, lifecycle)
                },
            )

            val fullPos = fullScreenPosition.value
            val viewPos = viewportPosition.value
            val scaling = viewModel.getScaling().collectAsState().value
            ShellSkinOverlay(look = viewModel.getLook().collectAsState().value, picture = pictureRect.value)

            // Over the picture, under the touch controls.
            if (pictureCovered) Box(modifier = Modifier.fillMaxSize().background(Color.Black))

            val runtimeProfile = viewModel.getRuntimeProfile().collectAsState().value
            LaunchedEffect(fullPos, viewPos, scaling, runtimeProfile) {
                val gameView = viewModel.retroGameView.retroGameViewFlow()
                if (fullPos == null || viewPos == null) return@LaunchedEffect
                val area =
                    RectF(
                        viewPos.left - fullPos.left,
                        viewPos.top - fullPos.top,
                        viewPos.right - fullPos.left,
                        viewPos.bottom - fullPos.top,
                    )
                gameView.stretch = viewModel.fillsViewport(scaling)
                gameView.viewport =
                    viewModel.computeScaledViewport(
                        scaling,
                        gameView.viewportAlignment,
                        fullPos.width,
                        fullPos.height,
                        area,
                    )
                // The viewport is the area the picture may use; with Fit the picture keeps its shape
                // inside it (black bars). The skin hugs the picture itself, not the area.
                val area01 = RectF(gameView.viewport)
                val ratio = if (gameView.stretch) null else viewModel.pictureAspectRatio()
                pictureRect.value =
                    if (ratio == null) {
                        area01
                    } else {
                        fitPicture(area01, ratio, fullPos.width, fullPos.height, gameView.viewportAlignment)
                    }
            }

            ConstraintLayout(
                modifier = Modifier.fillMaxSize(),
                constraintSet =
                    GameScreenLayout.buildConstraintSet(
                        isLandscape,
                        currentControllerConfig?.allowTouchOverlay ?: true,
                    ),
            ) {
                Box(
                    modifier =
                        Modifier
                            .layoutId(GameScreenLayout.CONSTRAINTS_GAME_VIEW)
                            .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Top))
                            .onGloballyPositioned { viewportPosition.value = it.boundsInRoot() },
                )

                val isVisible =
                    touchControllerSettings != null &&
                        currentControllerConfig != null &&
                        touchControlsVisibleState.value

                if (isVisible) {
                    CompositionLocalProvider(
                        LocalLemuroidPadTheme provides LemuroidPadTheme(outline = PadSkinSetting.isOutline(LocalContext.current)),
                        // Pixel theme: button labels in the chosen pixel font (owner, 2026-12-22).
                        com.swordfish.touchinput.radial.LocalLemuroidPadLabelFont provides
                            if (com.swordfish.lemuroid.app.mobile.shared.compose.ui.rememberPixelStyle()) {
                                val font = com.swordfish.lemuroid.app.mobile.shared.compose.ui.rememberPixelFont()
                                com.swordfish.touchinput.radial.LemuroidPadLabelFont(
                                    family = com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelFontSetting.families[font],
                                    scale = com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelFontSetting.scales[font],
                                )
                            } else {
                                null
                            },
                        // Pixel theme: Select, Start and the D-pad arrows as pixel drawings (owner, 2026-12-22).
                        com.swordfish.touchinput.radial.LocalLemuroidPadPixelIcons provides
                            if (com.swordfish.lemuroid.app.mobile.shared.compose.ui.rememberPixelGameIcons()) {
                                { res: Int -> padPixelIcon(res) }
                            } else {
                                null
                            },
                    ) {
                        if (!isLandscape) {
                            PadContainer(
                                modifier = Modifier.layoutId(GameScreenLayout.CONSTRAINTS_BOTTOM_CONTAINER),
                            )
                        } else if (!currentControllerConfig.allowTouchOverlay) {
                            PadContainer(
                                modifier = Modifier.layoutId(GameScreenLayout.CONSTRAINTS_LEFT_CONTAINER),
                            )
                            PadContainer(
                                modifier = Modifier.layoutId(GameScreenLayout.CONSTRAINTS_RIGHT_CONTAINER),
                            )
                        }

                        leftGamePad?.invoke(
                            this,
                            Modifier.layoutId(GameScreenLayout.CONSTRAINTS_LEFT_PAD),
                            touchControllerSettings,
                        )
                        rightGamePad?.invoke(
                            this,
                            Modifier.layoutId(GameScreenLayout.CONSTRAINTS_RIGHT_PAD),
                            touchControllerSettings,
                        )

                        GameScreenRunningCentralMenu(
                            modifier = Modifier.layoutId(GameScreenLayout.CONSTRAINTS_GAME_CONTAINER),
                            controllerConfig = currentControllerConfig,
                            touchControllerSettings = touchControllerSettings,
                            viewModel = viewModel,
                        )
                    }
                }
            }
        }

        val isLoading =
            viewModel.loadingState
                .collectAsState(true)
                .value

        if (!isLoading) {
            TapPausedOverlay(viewModel)
            // Pill dock (test, owner, 2026-12-17): top middle instead of top right.
            val pillContext = LocalContext.current
            val pillDock = remember { GameShortcutsSetting.isPill(pillContext) }
            GameOverlayButtons(
                modifier =
                    Modifier
                        .align(if (pillDock) Alignment.TopCenter else Alignment.TopEnd)
                        // Only the camera cut-out, not the status bar: the hidden status bar comes back for
                        // a moment when returning from the menu or on a back swipe, and the bar jumped
                        // down and up with it (owner, 2026-12-22).
                        .windowInsetsPadding(WindowInsets.displayCutout)
                        .padding(8.dp),
                viewModel = viewModel,
                screenTouches = screenTouches,
            )
            GameOverlayCard(
                modifier = Modifier.align(Alignment.Center),
                viewModel = viewModel,
            )
            ScreenshotFlash(viewModel)
        }

        if (isLoading || pictureCovered) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                if (com.swordfish.lemuroid.app.mobile.shared.compose.ui.rememberPixelStyle()) {
                    com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelLoading()
                } else {
                    CircularProgressIndicator()
                }
            }
        }
    }
}

/**
 * In-game shortcut buttons, top right. Any touch on the screen makes them solid; after a few
 * seconds without one they fade back. "Nested" (Settings) keeps them folded behind one button that
 * slides them out when tapped and folds them back when the time runs out.
 */
@Composable
private fun GameOverlayButtons(
    modifier: Modifier = Modifier,
    viewModel: BaseGameScreenViewModel,
    screenTouches: Int,
) {
    val context = LocalContext.current
    val pill = remember { GameShortcutsSetting.isPill(context) }
    val nested = remember { !pill && GameShortcutsSetting.isNested(context) }
    var awake by remember { mutableStateOf(true) }
    var open by remember { mutableStateOf(false) }
    // A volume key while muted: only the muted speaker pops out (nested) or the row wakes up.
    val muteNudges = viewModel.getMuteNudges().collectAsState().value
    var peekMute by remember { mutableStateOf(false) }
    LaunchedEffect(muteNudges) {
        if (muteNudges > 0) peekMute = true
    }
    // Timed auto-save: the save shortcut's icon pulses in yellow (pops out alone when nested).
    val autoSaveFlashes = viewModel.getAutoSaveFlashes().collectAsState().value
    var saveFlash by remember { mutableStateOf<Color?>(null) }
    LaunchedEffect(autoSaveFlashes) {
        if (autoSaveFlashes == 0) return@LaunchedEffect
        // Yellow icon that fades between 30% and 100% for a few seconds (pulse in StatesButtonBody).
        saveFlash = FAST_FORWARD_ACTIVE_COLOR
        delay(AUTO_SAVE_FLASH_MILLIS)
        saveFlash = null
    }
    // Not nested, a volume key while muted lights only the speaker (MuteButton), not the whole row
    // (owner, 2026-12-08). Nested shortcuts stay a little longer before hiding (owner, 2026-12-08).
    LaunchedEffect(screenTouches, if (nested) muteNudges else 0) {
        awake = true
        com.swordfish.lemuroid.app.shared.game.HiccupLog.note("shortcuts shown", quiet = true)
        delay(if (nested) NESTED_IDLE_MILLIS else OVERLAY_BUTTONS_IDLE_MILLIS)
        awake = false
        com.swordfish.lemuroid.app.shared.game.HiccupLog.note("shortcuts hidden", quiet = true)
        open = false
        peekMute = false
    }
    // The open grid folds a while after it opens or after the last shortcut tap. Taps on shortcuts
    // don't count as screen touches (they light only themselves), so this keeps the grid from
    // staying open for good, e.g. after turning fast forward on and off (owner, 2026-11-27).
    LaunchedEffect(open, ShortcutPress.taps) {
        if (!open) return@LaunchedEffect
        delay(NESTED_IDLE_MILLIS)
        open = false
    }
    val alpha by animateFloatAsState(
        targetValue = if (awake) 1f else OVERLAY_BUTTONS_DIMMED_ALPHA,
        animationSpec = tween(durationMillis = OVERLAY_BUTTONS_FADE_MILLIS),
        label = "overlayButtonsAlpha",
    )

    // Every shortcut has to fit across the screen when shown: shrink them on narrow screens.
    val kidsContext = androidx.compose.ui.platform.LocalContext.current
    val kids = remember { com.swordfish.lemuroid.app.shared.KidsMode.isOn(kidsContext) }
    val count =
        (if (kids) 2 else 4) + (if (viewModel.areStatesSupported()) 1 else 0) + (if (viewModel.isFastForwardSupported()) 1 else 0) +
            (if (viewModel.isScalingSupported() && !kids) 1 else 0)
    val screenWidth = LocalConfiguration.current.screenWidthDp.dp - OVERLAY_SCREEN_MARGIN
    val gap = 8.dp
    val rowSize = minOf(OVERLAY_BUTTON_SIZE, (screenWidth - gap * (count - 1)) / count)
    val openWithHub =
        minOf(OVERLAY_BUTTON_SIZE_OPEN, (screenWidth - OVERLAY_BUTTON_SIZE_HUB - gap * count) / count)
    // When open, the main button steps aside and the shortcuts sit in a row with the 3-line menu
    // in its spot; it comes back when they fold. Narrow screens (phone portrait) use the row's
    // size, wider ones (RPC) a little bigger, as long as all fit.
    val narrow = openWithHub < rowSize
    val openSize =
        if (narrow) rowSize else minOf(OVERLAY_BUTTON_SIZE_OPEN, (screenWidth - gap * (count - 1)) / count)

    if (!nested) {
        CompositionLocalProvider(
            LocalOverlayButtonSize provides rowSize,
            LocalOverlayAlpha provides alpha,
            LocalSaveFlash provides saveFlash,
            LocalPillDock provides pill,
        ) {
            // Pill dock: one soft dark pill behind the icons, fading with them; the icons lose their
            // own black circles. A tapped icon can still light up on its own.
            val pillShape = androidx.compose.foundation.shape.RoundedCornerShape(50)
            Row(
                modifier =
                    if (pill) {
                        modifier
                            .clip(pillShape)
                            .drawBehind { drawRect(Color.Black.copy(alpha = PILL_DOCK_ALPHA * alpha)) }
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    } else {
                        modifier
                    },
                horizontalArrangement = Arrangement.spacedBy(if (pill) 2.dp else gap),
            ) {
                ShortcutButtons(viewModel)
            }
        }
        return
    }

    // Nested: the grid button never moves. Tapped, it turns yellow and the shortcuts appear to its
    // left one after another, the nearest first; tapping it again while open does nothing (no
    // double-tap surprises). They go back the same way after the idle time (owner's pick B,
    // 2026-12-29). The buttons are always built, only not placed while folded: building them on the
    // tap held up the first frames and the row then jumped (seen in his recording).
    val ripple = remember(count) { ShortcutRipple(count) }
    LaunchedEffect(ripple, open) { ripple.play(open) }
    val glideFade = tween<Float>(durationMillis = NEST_GLIDE_MILLIS, easing = FastOutSlowInEasing)
    // Single buttons that pop out by the grid (save, fast forward, speaker): they fade while the
    // space for them opens or closes smoothly, so the others glide aside instead of jumping.
    val room = tween<IntSize>(durationMillis = NEST_GLIDE_MILLIS, easing = FastOutSlowInEasing)
    val popIn = fadeIn(glideFade) + expandHorizontally(room, expandFrom = Alignment.End, clip = false)
    val popOut = fadeOut(glideFade) + shrinkHorizontally(room, shrinkTowards = Alignment.End, clip = false)
    // Room for every shortcut plus the grid button.
    val openRowSize = openWithHub.coerceAtLeast(24.dp)
    // Fixed height: the shortcuts can be taller than the grid button, and a row that grows when
    // they appear would re-centre the grid button and nudge it up and down.
    val barHeight = maxOf(OVERLAY_BUTTON_SIZE_HUB, openRowSize, openSize)
    Box(modifier = modifier.height(barHeight), contentAlignment = Alignment.CenterEnd) {
    CompositionLocalProvider(
        LocalOverlayButtonSize provides openRowSize,
        // No pulse for buttons that aren't on screen.
        LocalSaveFlash provides if (ripple.shown) saveFlash else null,
    ) {
        RipplingShortcuts(
            modifier = Modifier.padding(end = OVERLAY_BUTTON_SIZE_HUB + gap),
            ripple = ripple,
            gap = gap,
        ) { ShortcutButtons(viewModel) }
    }
    Row(
        modifier = Modifier.height(barHeight),
        horizontalArrangement = Arrangement.spacedBy(gap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AnimatedVisibility(
            visible = saveFlash != null && !open && viewModel.areStatesSupported(),
            enter = popIn,
            exit = popOut,
        ) {
            // Keeps the last colour while fading out.
            var lastFlash by remember { mutableStateOf(FAST_FORWARD_ACTIVE_COLOR) }
            saveFlash?.let { lastFlash = it }
            CompositionLocalProvider(LocalOverlayButtonSize provides openSize, LocalSaveFlash provides lastFlash) {
                StatesButton(viewModel)
            }
        }
        // Fast forward on: its button stays out next to the grid until turned off.
        val fastForwardOn = viewModel.isFastForwardEnabled().collectAsState(false).value
        AnimatedVisibility(
            visible = fastForwardOn && !open,
            enter = popIn,
            exit = popOut,
        ) {
            CompositionLocalProvider(LocalOverlayButtonSize provides openSize) {
                FastForwardButton(viewModel)
            }
        }
        AnimatedVisibility(
            visible = peekMute && !open,
            enter = popIn,
            exit = popOut,
        ) {
            CompositionLocalProvider(LocalOverlayButtonSize provides openSize) {
                MuteButton(viewModel)
            }
        }
        val label = stringResource(com.swordfish.lemuroid.R.string.game_button_shortcuts)
        CompositionLocalProvider(LocalOverlayButtonSize provides OVERLAY_BUTTON_SIZE_HUB) {
            val hubAlpha by animateFloatAsState(
                if (peekMute) 1f else alpha,
                tween(NEST_GLIDE_MILLIS, easing = FastOutSlowInEasing),
                label = "hubAlpha",
            )
            // Lights up together with the shortcuts.
            val gridTint = androidx.compose.ui.graphics.lerp(Color.White, GRID_OPEN_COLOR, ripple.grid)
            Box(modifier = Modifier.graphicsLayer { this.alpha = hubAlpha + (1f - hubAlpha) * ripple.grid }) {
                OverlayButton(active = open, label = label, onClick = { if (!open) open = true }) {
                    ShortcutIcon(com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelIcons.APPS, gridTint) {
                        Icon(
                            modifier = Modifier.size(OVERLAY_ICON_SIZE + 3.dp),
                            imageVector = Icons.Filled.Apps,
                            contentDescription = label,
                            tint = gridTint,
                        )
                    }
                }
            }
        }
    }
    }
}

/**
 * The nested shortcuts coming out one after another from the grid button and going back. It moves by
 * the time that really passed: Android's animation speed setting (0.5x on the owner's phone) made it
 * twice as fast as it was meant to be. Turned off there, it's off here too.
 */
private class ShortcutRipple(private val count: Int) {
    /** Folded, the buttons aren't placed: nothing drawn, nothing to tap. */
    var shown by mutableStateOf(false)
        private set

    /** How lit the grid button is, 0 to 1. */
    var grid by androidx.compose.runtime.mutableFloatStateOf(0f)
        private set

    // How far each button is out, 0 to 1; the first is the one next to the grid button.
    private val out = FloatArray(count)
    private var frame by mutableIntStateOf(0)

    /** Read only while drawing. */
    fun out(fromGrid: Int): Float = if (frame >= 0) out[fromGrid.coerceIn(0, count - 1)] else 0f

    suspend fun play(open: Boolean) {
        val end = if (open) 1f else 0f
        if (open) shown = true
        if (kotlin.coroutines.coroutineContext[androidx.compose.ui.MotionDurationScale]?.scaleFactor != 0f) {
            var last = androidx.compose.runtime.withFrameNanos { it }
            var time = 0f
            while (grid != end || out.any { it != end }) {
                val now = androidx.compose.runtime.withFrameNanos { it }
                // A late frame moves it a frame and a half at most, so it never jumps.
                val passed = ((now - last) / 1_000_000f).coerceIn(0f, 24f)
                last = now
                time += passed
                for (i in out.indices) {
                    // Out: nearest first. Back: farthest first.
                    if (open && time >= i * RIPPLE_OUT_STEP) {
                        out[i] = minOf(1f, out[i] + passed / RIPPLE_OUT_MILLIS)
                    } else if (!open && time >= (out.lastIndex - i) * RIPPLE_BACK_STEP) {
                        out[i] = maxOf(0f, out[i] - passed / RIPPLE_BACK_MILLIS)
                    }
                }
                grid = if (open) minOf(1f, grid + passed / RIPPLE_GRID_MILLIS) else maxOf(0f, grid - passed / RIPPLE_GRID_MILLIS)
                frame++
            }
        }
        out.fill(end)
        grid = end
        frame++
        if (!open) shown = false
    }

    private companion object {
        const val RIPPLE_OUT_STEP = 18f
        const val RIPPLE_OUT_MILLIS = 150f
        const val RIPPLE_BACK_STEP = 12f
        const val RIPPLE_BACK_MILLIS = 120f
        const val RIPPLE_GRID_MILLIS = 200f
    }
}

/** The shortcuts in a row; only their layers move, they aren't laid out or built again. */
@Composable
private fun RipplingShortcuts(
    modifier: Modifier,
    ripple: ShortcutRipple,
    gap: androidx.compose.ui.unit.Dp,
    buttons: @Composable () -> Unit,
) {
    androidx.compose.ui.layout.Layout(content = buttons, modifier = modifier) { measurables, _ ->
        val items = measurables.map { it.measure(androidx.compose.ui.unit.Constraints()) }
        val space = gap.roundToPx()
        val height = items.maxOfOrNull { it.height } ?: 0
        layout(items.sumOf { it.width } + space * (items.size - 1).coerceAtLeast(0), height) {
            if (!ripple.shown) return@layout
            var x = 0
            items.forEachIndexed { index, item ->
                item.placeWithLayer(x, (height - item.height) / 2) {
                    val t = ripple.out(items.lastIndex - index)
                    val left = (1f - t) * (1f - t) * (1f - t)
                    alpha = smooth(t)
                    translationX = RIPPLE_DRIFT.toPx() * left
                    scaleX = 1f - 0.2f * left
                    scaleY = scaleX
                }
                x += item.width + space
            }
        }
    }
}

private val RIPPLE_DRIFT = 13.dp

private fun smooth(t: Float): Float = t * t * (3f - 2f * t)

@Composable
private fun ShortcutButtons(viewModel: BaseGameScreenViewModel) {
    // Kids mode: only save/load, fast forward, sound and the menu (owner, 2026-12-20).
    val context = androidx.compose.ui.platform.LocalContext.current
    val kids = remember { com.swordfish.lemuroid.app.shared.KidsMode.isOn(context) }
    if (!kids) {
        // Picture
        FilterButton(viewModel)
        if (viewModel.isScalingSupported()) {
            ScalingButton(viewModel)
        }
        ImmersiveButton(viewModel)
    }
    // Play
    if (viewModel.areStatesSupported()) {
        StatesButton(viewModel)
    }
    if (viewModel.isFastForwardSupported()) {
        FastForwardButton(viewModel)
    }
    // Sound: next to the menu, where it also pops out alone on a volume key while muted.
    MuteButton(viewModel)
    MenuButton(viewModel)
}

/** Immersive mode (soft glow of the game's colors around the picture) on and off; yellow while on. */
@Composable
private fun ImmersiveButton(viewModel: BaseGameScreenViewModel) {
    val look = viewModel.getLook().collectAsState().value
    val shell = GameShellSkin.shellFor(look)
    val label = stringResource(com.swordfish.lemuroid.R.string.game_menu_immersive_mode)
    OverlayButton(active = look != GameShellSkin.OFF, label = label, onClick = { viewModel.toggleImmersive() }) {
        if (shell == null) {
            val tint = if (GameShellSkin.isGlow(look)) FAST_FORWARD_ACTIVE_COLOR else Color.White
            ShortcutIcon(com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelIcons.DOTS, tint) {
                Icon(
                    modifier = Modifier.size(LocalOverlayButtonSize.current * 0.5f),
                    imageVector = Icons.Outlined.BlurOn,
                    contentDescription = label,
                    tint = tint,
                )
            }
        } else {
            // A tiny shell in the skin's colour, with its dark screen.
            Canvas(modifier = Modifier.size(LocalOverlayButtonSize.current * 0.5f)) {
                val w = size.width * 0.62f
                val h = size.height * 0.9f
                val left = (size.width - w) / 2f
                val top = (size.height - h) / 2f
                val corner = CornerRadius(w * 0.18f)
                drawRoundRect(Color(shell.color), Offset(left, top), Size(w, h), corner)
                drawRoundRect(Color.White, Offset(left, top), Size(w, h), corner, style = Stroke(1.5.dp.toPx()))
                drawRoundRect(
                    Color(shell.bezel),
                    Offset(left + w * 0.18f, top + h * 0.14f),
                    Size(w * 0.64f, h * 0.36f),
                    CornerRadius(1.dp.toPx()),
                )
            }
        }
    }
}

/** A camera flash over the whole screen when a screenshot is saved (owner, 2026-11-25). */
@Composable
private fun ScreenshotFlash(viewModel: BaseGameScreenViewModel) {
    val flashes = viewModel.getScreenshotFlashes().collectAsState().value
    val alpha = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(flashes) {
        if (flashes == 0) return@LaunchedEffect
        alpha.snapTo(0.7f)
        alpha.animateTo(0f, tween(450, easing = FastOutSlowInEasing))
    }
    if (alpha.value > 0f) {
        Box(modifier = Modifier.fillMaxSize().background(Color.White.copy(alpha = alpha.value)))
    }
}

/** Opens the in-game menu (same as the L1+R1 / menu shortcut). */
@Composable
private fun MenuButton(viewModel: BaseGameScreenViewModel) {
    val label = stringResource(com.swordfish.lemuroid.R.string.game_button_menu)
    OverlayButton(active = false, label = label, onClick = { viewModel.openMenu() }) {
        ShortcutIcon(com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelIcons.GEAR, Color.White) {
            Icon(
                modifier = Modifier.size(LocalOverlayButtonSize.current * 0.5f),
                imageVector = Icons.Filled.Settings,
                contentDescription = label,
                tint = Color.White,
            )
        }
    }
}

/** Switches to the next filter; the tiny screen shows its number in this system's list. */
@Composable
private fun FilterButton(viewModel: BaseGameScreenViewModel) {
    val filter = viewModel.getFilter().collectAsState(null).value
    val label = stringResource(com.swordfish.lemuroid.R.string.game_button_filter)
    val blink = rememberChangeBlink()
    OverlayButton(active = false, label = label, onClick = { viewModel.cycleFilter(); blink.fire() }) {
        MiniScreenIcon(text = filter?.let { "${viewModel.filterNumber(it)}" } ?: "HD", stand = true, color = blink.color)
    }
}

/**
 * Filter and scaling: a tap makes the icon blink the highlight colour and ease back to white, so the
 * change is seen (owner, 2026-12-17).
 */
private class ChangeBlink(
    private val tint: androidx.compose.animation.core.Animatable<Color, androidx.compose.animation.core.AnimationVector4D>,
    private val scope: kotlinx.coroutines.CoroutineScope,
) {
    val color: Color get() = tint.value

    fun fire() {
        scope.launch {
            tint.snapTo(FAST_FORWARD_ACTIVE_COLOR)
            tint.animateTo(MINI_SCREEN_COLOR, tween(CHANGE_BLINK_MILLIS, easing = FastOutSlowInEasing))
        }
    }
}

@Composable
private fun rememberChangeBlink(): ChangeBlink {
    val tint = remember { Animatable(MINI_SCREEN_COLOR) }
    val scope = rememberCoroutineScope()
    return remember { ChangeBlink(tint, scope) }
}

private val MINI_SCREEN_COLOR = Color.White.copy(alpha = 0.85f)
private const val CHANGE_BLINK_MILLIS = 600

/** Switches to the next scaling mode; the tiny screen shows its number (1 Pixel-perfect, 2 Fine integer, 3 Stretch). */
@Composable
private fun ScalingButton(viewModel: BaseGameScreenViewModel) {
    val scaling = viewModel.getScaling().collectAsState().value
    val label = stringResource(com.swordfish.lemuroid.R.string.game_button_scaling)
    val blink = rememberChangeBlink()
    OverlayButton(active = false, label = label, onClick = { viewModel.cycleScaling(); blink.fire() }) {
        MiniScreenIcon(text = "${viewModel.scalingNumber(scaling)}", stand = false, color = blink.color)
    }
}

/**
 * A tiny screen with a number inside. With [stand] it has a small foot (filter); without it has
 * two corner marks (scaling).
 */
@Composable
private fun MiniScreenIcon(
    text: String,
    stand: Boolean,
    color: Color = MINI_SCREEN_COLOR,
) {
    // Pixel theme: a pixel screen (filter) or framed screen (scaling), the number in the pixel font.
    if (com.swordfish.lemuroid.app.mobile.shared.compose.ui.rememberPixelGameIcons()) {
        com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelIcon(
            if (stand) com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelIcons.SCREEN else com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelIcons.SCALE_FRAME,
            color,
            LocalOverlayButtonSize.current * 0.6f,
        )
        Text(
            text = text,
            color = Color.White,
            fontFamily = com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelFont,
            fontSize = if (text.length > 1) 8.sp else 10.sp,
            modifier = Modifier.offset(y = if (stand) (-2).dp else 0.dp),
        )
        return
    }
    Canvas(modifier = Modifier.size(LocalOverlayButtonSize.current * 0.6f)) {
        val stroke = 1.8.dp.toPx()
        val screenWidth = 20.dp.toPx()
        val screenHeight = 15.dp.toPx()
        val left = (size.width - screenWidth) / 2f
        val top = (size.height - screenHeight) / 2f - if (stand) 1.5.dp.toPx() else 0f
        drawRoundRect(
            color = color,
            topLeft = Offset(left, top),
            size = Size(screenWidth, screenHeight),
            cornerRadius = CornerRadius(2.5.dp.toPx()),
            style = Stroke(width = stroke),
        )
        if (stand) {
            val footWidth = 6.dp.toPx()
            val footY = top + screenHeight + 2.5.dp.toPx()
            drawLine(
                color = color,
                start = Offset((size.width - footWidth) / 2f, footY),
                end = Offset((size.width + footWidth) / 2f, footY),
                strokeWidth = stroke,
                cap = StrokeCap.Round,
            )
        } else {
            val arm = 3.5.dp.toPx()
            val gap = 2.dp.toPx()
            val x0 = left - gap
            val y0 = top - gap
            val x1 = left + screenWidth + gap
            val y1 = top + screenHeight + gap
            drawLine(color, Offset(x0, y0), Offset(x0 + arm, y0), stroke, StrokeCap.Round)
            drawLine(color, Offset(x0, y0), Offset(x0, y0 + arm), stroke, StrokeCap.Round)
            drawLine(color, Offset(x1, y1), Offset(x1 - arm, y1), stroke, StrokeCap.Round)
            drawLine(color, Offset(x1, y1), Offset(x1, y1 - arm), stroke, StrokeCap.Round)
        }
    }
    Text(
        text = text,
        color = Color.White,
        fontSize = if (text.length > 1) 8.sp else 10.sp,
        fontWeight = FontWeight.ExtraBold,
        modifier = Modifier.offset(y = if (stand) (-1.5).dp else 0.dp),
    )
}

/** Card in the middle of the game after changing filter or scaling: number, name and position. */
/** Tap to pause: the picture dims and a "Paused" card shows until the next tap. */
@Composable
private fun TapPausedOverlay(viewModel: BaseGameScreenViewModel) {
    val paused = viewModel.isTapPaused().collectAsState().value
    AnimatedVisibility(visible = paused, enter = fadeIn(), exit = fadeOut()) {
        Box(
            modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.5f)),
            contentAlignment = Alignment.Center,
        ) {
            CenterCard(
                title = stringResource(com.swordfish.lemuroid.R.string.tap_pause_title),
                value = stringResource(com.swordfish.lemuroid.R.string.tap_pause_hint),
            )
        }
    }
}

@Composable
private fun GameOverlayCard(
    modifier: Modifier = Modifier,
    viewModel: BaseGameScreenViewModel,
) {
    var visibleCard by remember { mutableStateOf<BaseGameScreenViewModel.OverlayCard?>(null) }

    LaunchedEffect(Unit) {
        viewModel.getOverlayCards().filterNotNull().collectLatest { card ->
            viewModel.onOverlayCardShown(card.id)
            visibleCard = card
            delay(OVERLAY_CARD_MILLIS)
            visibleCard = null
        }
    }

    var lastCard by remember { mutableStateOf<BaseGameScreenViewModel.OverlayCard?>(null) }
    if (visibleCard != null) lastCard = visibleCard
    val shown = lastCard

    AnimatedVisibility(modifier = modifier, visible = visibleCard != null, enter = fadeIn(), exit = fadeOut()) {
        if (shown == null) return@AnimatedVisibility
        CenterCard(
            title = shown.title,
            value = shown.value,
            index = shown.index,
            count = shown.count,
            hint = shown.hint,
            swatch = shown.swatch?.let { Color(it) },
        )
    }
}

@Composable
private fun OverlayButton(
    active: Boolean,
    label: String,
    onClick: () -> Unit,
    // Changes when something other than a tap should light only this shortcut (volume key while muted).
    wake: Int = 0,
    content: @Composable () -> Unit,
) {
    // Tapped directly: only this shortcut lights up for a while, the others stay faded (owner, 2026-11-26).
    val interaction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    var lit by remember { mutableIntStateOf(0) }
    LaunchedEffect(interaction) {
        interaction.interactions.collect {
            if (it is androidx.compose.foundation.interaction.PressInteraction.Press) {
                ShortcutPress.lastAt = android.os.SystemClock.uptimeMillis()
                ShortcutPress.taps++
                lit++
            }
        }
    }
    // Lit until a moment in time: another tap or nudge only pushes that moment later, so the button
    // never blinks off and on while it is being used (holding a volume key, owner 2026-12-17).
    var litNow by remember { mutableStateOf(false) }
    var litUntil by remember { mutableLongStateOf(0L) }
    LaunchedEffect(lit, wake) {
        if (lit == 0 && wake == 0) return@LaunchedEffect
        litUntil = android.os.SystemClock.uptimeMillis() + OVERLAY_BUTTONS_IDLE_MILLIS
        litNow = true
    }
    LaunchedEffect(litNow) {
        while (litNow) {
            val left = litUntil - android.os.SystemClock.uptimeMillis()
            if (left <= 0) {
                litNow = false
            } else {
                delay(left)
            }
        }
    }
    val own by animateFloatAsState(
        targetValue = if (litNow) 1f else 0f,
        animationSpec = tween(durationMillis = OVERLAY_BUTTONS_FADE_MILLIS),
        label = "shortcutOwnAlpha",
    )
    Box(
        modifier =
            Modifier
                .size(LocalOverlayButtonSize.current)
                .alpha(maxOf(LocalOverlayAlpha.current, own))
                .clip(CircleShape)
                .background(if (LocalPillDock.current) Color.Transparent else Color.Black)
                .clickable(
                    interactionSource = interaction,
                    indication = androidx.compose.foundation.LocalIndication.current,
                    onClickLabel = label,
                    onClick = onClick,
                ),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

/** Saves a state into an empty slot, or over the oldest one. */
@Composable
private fun StatesButton(viewModel: BaseGameScreenViewModel) {
    val label = stringResource(com.swordfish.lemuroid.R.string.game_button_states)
    val flash = LocalSaveFlash.current
    // After a timed auto-save the whole button (circle and icon together) pulses 85% to 30%.
    val pulse =
        if (flash != null) {
            rememberInfiniteTransition(label = "autoSavePulse").animateFloat(
                initialValue = 0.85f,
                targetValue = 0.3f,
                animationSpec = infiniteRepeatable(tween(AUTO_SAVE_PULSE_MILLIS), RepeatMode.Reverse),
                label = "autoSavePulseAlpha",
            ).value
        } else {
            null
        }
    // After the pulse, ease back to the row's fade instead of jumping.
    val base = LocalOverlayAlpha.current
    val solid by animateFloatAsState(if (flash != null) 1f else 0f, tween(NEST_GLIDE_MILLIS, easing = FastOutSlowInEasing), label = "saveSolid")
    CompositionLocalProvider(LocalOverlayAlpha provides (pulse ?: (base + (1f - base) * solid))) {
        StatesButtonBody(viewModel, label, flash)
    }
}

@Composable
private fun StatesButtonBody(
    viewModel: BaseGameScreenViewModel,
    label: String,
    flash: Color?,
) {
    // Tapped: the icon breathes four times between white and the highlight colour over 4 s, so the
    // save is confirmed (owner, 2026-12-03; even waves by the real time, 2026-12-29).
    val glow = remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    val tint = flash ?: androidx.compose.ui.graphics.lerp(Color.White, FAST_FORWARD_ACTIVE_COLOR, glow.floatValue)
    val scope = rememberCoroutineScope()
    var pulseJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    OverlayButton(
        active = false,
        label = label,
        onClick = {
            // During an auto-save the save is refused with a card, so no pulse (owner, 2026-12-07).
            val busy = viewModel.isAutoSaveBusy()
            viewModel.quickSaveToNextSlot()
            if (!busy) {
                pulseJob?.cancel()
                pulseJob = scope.launch { breathe(glow) }
            }
        },
    ) {
        ShortcutIcon(com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelIcons.SAVE, tint) {
            Icon(
                modifier = Modifier.size(LocalOverlayButtonSize.current * 0.5f),
                imageVector = Icons.Outlined.Save,
                contentDescription = label,
                tint = tint,
            )
        }
    }
}

/** [SAVE_BREATHS] even waves over [SAVE_BREATHS_MILLIS], easing in and ending at 0. */
private suspend fun breathe(glow: androidx.compose.runtime.MutableFloatState) {
    // Animations turned off in Android: just lit for a moment.
    if (kotlin.coroutines.coroutineContext[androidx.compose.ui.MotionDurationScale]?.scaleFactor == 0f) {
        glow.floatValue = 1f
        delay(700)
        glow.floatValue = 0f
        return
    }
    val from = glow.floatValue
    val start = androidx.compose.runtime.withFrameNanos { it }
    while (true) {
        val time = (androidx.compose.runtime.withFrameNanos { it } - start) / 1_000_000f
        if (time >= SAVE_BREATHS_MILLIS) break
        glow.floatValue =
            if (time < SAVE_BREATH_IN_MILLIS) {
                from + (1f - from) * smooth(time / SAVE_BREATH_IN_MILLIS)
            } else {
                val waves = (time - SAVE_BREATH_IN_MILLIS) / (SAVE_BREATHS_MILLIS - SAVE_BREATH_IN_MILLIS) * (SAVE_BREATHS - 0.5f)
                0.5f + 0.5f * kotlin.math.cos(2f * Math.PI.toFloat() * waves)
            }
    }
    glow.floatValue = 0f
}

private const val SAVE_BREATHS = 4
private const val SAVE_BREATHS_MILLIS = 4_000f
private const val SAVE_BREATH_IN_MILLIS = 180f

/** Mutes and unmutes the game; shown highlighted while muted. */
@Composable
private fun MuteButton(viewModel: BaseGameScreenViewModel) {
    val audioEnabled = viewModel.isAudioEnabled().collectAsState(true).value
    val muteNudges = viewModel.getMuteNudges().collectAsState().value
    val label = stringResource(com.swordfish.lemuroid.R.string.game_menu_mute_audio)
    OverlayButton(active = !audioEnabled, label = label, onClick = { viewModel.toggleMute() }, wake = muteNudges) {
        val tint = if (audioEnabled) Color.White.copy(alpha = 0.8f) else FAST_FORWARD_ACTIVE_COLOR
        ShortcutIcon(if (audioEnabled) com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelIcons.VOLUME else com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelIcons.MUTE, tint) {
            Icon(
                modifier = Modifier.size(LocalOverlayButtonSize.current * 0.5f),
                imageVector =
                    if (audioEnabled) Icons.AutoMirrored.Outlined.VolumeUp else Icons.AutoMirrored.Outlined.VolumeOff,
                contentDescription = label,
                tint = tint,
            )
        }
    }
}

/** Turns fast forward (2x) on and off; yellow while on. */
@Composable
private fun FastForwardButton(viewModel: BaseGameScreenViewModel) {
    val enabled = viewModel.isFastForwardEnabled().collectAsState(false).value
    val label = stringResource(com.swordfish.lemuroid.R.string.game_menu_fast_forward)

    // While on it doesn't fade with the others: it stays solid until turned off (eased both ways).
    val base = LocalOverlayAlpha.current
    val solid by animateFloatAsState(if (enabled) 1f else 0f, tween(NEST_GLIDE_MILLIS, easing = FastOutSlowInEasing), label = "ffSolid")
    CompositionLocalProvider(LocalOverlayAlpha provides base + (1f - base) * solid) {
        FastForwardButtonBody(viewModel, enabled, label)
    }
}

@Composable
private fun FastForwardButtonBody(
    viewModel: BaseGameScreenViewModel,
    enabled: Boolean,
    label: String,
) {
    OverlayButton(active = enabled, label = label, onClick = { viewModel.toggleFastForward() }) {
        ShortcutIcon(com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelIcons.FAST_FORWARD, if (enabled) FAST_FORWARD_ACTIVE_COLOR else Color.White) {
            Icon(
                modifier =
                    Modifier
                        .size(LocalOverlayButtonSize.current * 0.5f)
                        .semantics { stateDescription = if (enabled) "On" else "Off" },
                painter = painterResource(com.swordfish.lemuroid.R.drawable.ic_menu_fast_forward),
                contentDescription = label,
                tint = if (enabled) FAST_FORWARD_ACTIVE_COLOR else Color.White,
            )
        }
    }
}

private const val OVERLAY_BUTTONS_IDLE_MILLIS = 4_000L

/** Nested shortcuts (open grid, popped-out icons) stay a little longer before hiding (owner, 2026-12-08). */
private const val NESTED_IDLE_MILLIS = 6_000L
private const val TAP_PAUSE_MAX_MILLIS = 300L
private const val BACK_SWIPE_EDGE_DP = 28f
private const val TAP_PAUSE_SLOP_DP = 16f
private const val TOUCH_CONTROL_CHECK_MILLIS = 80L
private const val AUTO_SAVE_FLASH_MILLIS = 3_000L
private const val AUTO_SAVE_PULSE_MILLIS = 500

/** Fade of the shortcut row when idle; each button applies it, so one can stay solid. */
private val LocalOverlayAlpha = compositionLocalOf { 1f }

/** Pill dock (test): the row sits in one pill, so the icons drop their own black circles. */
private val LocalPillDock = compositionLocalOf { false }
private const val PILL_DOCK_ALPHA = 0.45f

/** Colour of the save shortcut while it flashes after a timed auto-save; null when not flashing. */
private val LocalSaveFlash = compositionLocalOf<Color?> { null }

/** When a shortcut was last pressed, so that tap doesn't also wake the whole row. */
private object ShortcutPress {
    @Volatile
    var lastAt = 0L

    /** Counts shortcut taps, so the open grid stays while they are used. */
    var taps by mutableIntStateOf(0)
}

/** Touches only wake the shortcuts in this top part of the screen (owner: about the top 30%). */
private const val TOUCH_WAKE_TOP_FRACTION = 0.30f
private const val NEST_GLIDE_MILLIS = 320
// 4 pulses = 7 half-steps that end exactly when the button starts to fade at 4 s (owner, 2026-12-03).
private const val NEST_FADE_MILLIS = 220

// Padding around the shortcut row (8 dp each side) plus a little room.
private val OVERLAY_SCREEN_MARGIN = 20.dp
private const val OVERLAY_BUTTONS_DIMMED_ALPHA = 0.35f
private const val OVERLAY_BUTTONS_FADE_MILLIS = 600
private val OVERLAY_BUTTON_SIZE = 46.dp
private val OVERLAY_BUTTON_SIZE_OPEN = 58.dp
private val OVERLAY_BUTTON_SIZE_HUB = 52.dp
private val LocalOverlayButtonSize = compositionLocalOf { OVERLAY_BUTTON_SIZE }
private val OVERLAY_ICON_SIZE = 23.dp

private const val OVERLAY_CARD_MILLIS = 1200L

private val FAST_FORWARD_ACTIVE_COLOR: Color get() = com.swordfish.lemuroid.app.mobile.shared.compose.ui.SelectionStyle.gameColor

/** The grid button while the shortcuts are out (follows the selection colour, same as the toggles). */
private val GRID_OPEN_COLOR: Color get() = com.swordfish.lemuroid.app.mobile.shared.compose.ui.SelectionStyle.gameColor

@Composable
private fun PadContainer(modifier: Modifier = Modifier) {
    val theme = LocalLemuroidPadTheme.current
    if (theme.outline) return // skin 2: no panel behind the touch controls
    GlassSurface(
        modifier = modifier,
        cornerRadius = theme.level0CornerRadius,
        fillColor = theme.level0Fill,
        shadowColor = theme.level0Shadow,
        shadowWidth = theme.level0ShadowWidth,
    )
}

@Composable
private fun GameScreenRunningCentralMenu(
    modifier: Modifier = Modifier,
    viewModel: BaseGameScreenViewModel,
    touchControllerSettings: TouchControllerSettingsManager.Settings,
    controllerConfig: ControllerConfig,
) {
    val menuPressed = viewModel.isMenuPressed().collectAsState(false)
    Box(
        modifier = modifier.wrapContentSize(),
        contentAlignment = Alignment.Center,
    ) {
        LemuroidButtonPressFeedback(
            pressed = menuPressed.value,
            animationDurationMillis = MENU_LOADING_ANIMATION_MILLIS,
            icon = R.drawable.button_menu,
        )
        MenuEditTouchControls(viewModel, controllerConfig, touchControllerSettings)
    }
}

@Composable
private fun MenuEditTouchControls(
    viewModel: BaseGameScreenViewModel,
    controllerConfig: ControllerConfig,
    touchControllerSettings: TouchControllerSettingsManager.Settings,
) {
    val showEditControls = viewModel.isEditControlShown().collectAsState(false)
    if (!showEditControls.value) return

    Dialog(onDismissRequest = { viewModel.showEditControls(false) }) {
        Card(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .wrapContentHeight(),
        ) {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .wrapContentHeight()
                        .padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MenuEditTouchControlRow(Icons.Default.OpenInFull, "Scale", 0f) {
                    Slider(
                        value = touchControllerSettings.scale,
                        onValueChange = {
                            viewModel.updateTouchControllerSettings(
                                touchControllerSettings.copy(scale = it),
                            )
                        },
                    )
                }
                MenuEditTouchControlRow(Icons.Default.Height, "Horizontal Margin", 90f) {
                    Slider(
                        value = touchControllerSettings.marginX,
                        onValueChange = {
                            viewModel.updateTouchControllerSettings(
                                touchControllerSettings.copy(marginX = it),
                            )
                        },
                    )
                }
                MenuEditTouchControlRow(Icons.Default.Height, "Vertical Margin", 0f) {
                    Slider(
                        value = touchControllerSettings.marginY,
                        onValueChange = {
                            viewModel.updateTouchControllerSettings(
                                touchControllerSettings.copy(marginY = it),
                            )
                        },
                    )
                }
                if (controllerConfig.allowTouchRotation) {
                    MenuEditTouchControlRow(Icons.Default.RotateLeft, "Rotate", 0f) {
                        Slider(
                            value = touchControllerSettings.rotation,
                            onValueChange = {
                                viewModel.updateTouchControllerSettings(
                                    touchControllerSettings.copy(rotation = it),
                                )
                            },
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                ) {
                    TextButton(
                        onClick = { viewModel.resetTouchControls() },
                        modifier = Modifier.padding(8.dp),
                    ) {
                        Text(text = stringResource(R.string.touch_customize_button_reset))
                    }
                    TextButton(
                        onClick = { viewModel.showEditControls(false) },
                        modifier = Modifier.padding(8.dp),
                    ) {
                        Text(text = stringResource(R.string.touch_customize_button_done))
                    }
                }
            }
        }
    }
}

@Composable
private fun MenuEditTouchControlRow(
    icon: ImageVector,
    label: String,
    rotation: Float,
    slider: @Composable () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            modifier = Modifier.rotate(rotation),
            imageVector = icon,
            contentDescription = label,
        )
        slider()
    }
}

/**
 * Shell skin: a flat colour over the whole screen except the picture, with a dark bezel round it.
 * Drawn over the game view and under the touch controls and shortcuts; it takes no touches.
 */
@Composable
private fun ShellSkinOverlay(
    look: Int,
    picture: RectF?,
) {
    // OLED (the first look): pure black around the picture, no bezel, whatever is behind.
    val shell =
        GameShellSkin.shellFor(look)
            ?: if (look == GameShellSkin.OFF) GameShellSkin.Shell(0, 0xFF000000, 0xFF000000) else return
    if (picture == null) return
    Canvas(modifier = Modifier.fillMaxSize()) {
        val l = picture.left * size.width
        val t = picture.top * size.height
        val r = picture.right * size.width
        val b = picture.bottom * size.height
        val bezel = SHELL_BEZEL.toPx()
        val outer = androidx.compose.ui.geometry.RoundRect(
            l - bezel, t - bezel, r + bezel, b + bezel, CornerRadius(SHELL_BEZEL_CORNER.toPx()),
        )
        val shellPath =
            Path().apply {
                fillType = PathFillType.EvenOdd
                addRect(androidx.compose.ui.geometry.Rect(0f, 0f, size.width, size.height))
                addRoundRect(outer)
            }
        drawPath(shellPath, Color(shell.color))
        val bezelPath =
            Path().apply {
                fillType = PathFillType.EvenOdd
                addRoundRect(outer)
                addRect(androidx.compose.ui.geometry.Rect(l, t, r, b))
            }
        drawPath(bezelPath, Color(shell.bezel))
    }
}

private val SHELL_BEZEL = 10.dp
private val SHELL_BEZEL_CORNER = 10.dp

/** The picture's rectangle (fractions of the screen) inside [area], keeping [ratio] (width / height). */
private fun fitPicture(
    area: RectF,
    ratio: Float,
    screenWidth: Float,
    screenHeight: Float,
    alignment: com.swordfish.libretrodroid.ViewportAlignment,
): RectF {
    val areaW = area.width() * screenWidth
    val areaH = area.height() * screenHeight
    if (areaW <= 0f || areaH <= 0f) return area
    val w = minOf(areaW, areaH * ratio)
    val h = w / ratio
    val left = area.left * screenWidth + (areaW - w) / 2f
    val top =
        when (alignment) {
            com.swordfish.libretrodroid.ViewportAlignment.TOP -> area.top * screenHeight
            com.swordfish.libretrodroid.ViewportAlignment.BOTTOM -> area.bottom * screenHeight - h
            else -> area.top * screenHeight + (areaH - h) / 2f
        }
    return RectF(left / screenWidth, top / screenHeight, (left + w) / screenWidth, (top + h) / screenHeight)
}

/** Pixel theme: the touch controls' pictures drawn as pixel grids. */
private fun padPixelIcon(res: Int): List<String>? {
    val icons = com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelIcons
    return when (res) {
        com.swordfish.touchinput.controller.R.drawable.button_select -> icons.PAD_STOP
        com.swordfish.touchinput.controller.R.drawable.button_start -> icons.PAD_PLAY
        com.swordfish.touchinput.controller.R.drawable.direction_alt_foreground_up -> icons.PAD_UP
        com.swordfish.touchinput.controller.R.drawable.direction_alt_foreground_down -> icons.PAD_DOWN
        com.swordfish.touchinput.controller.R.drawable.direction_alt_foreground_left -> icons.PAD_LEFT
        com.swordfish.touchinput.controller.R.drawable.direction_alt_foreground_right -> icons.PAD_RIGHT
        else -> null
    }
}

/** Pixel theme: a shortcut icon as a pixel drawing in place of [normal]. */
@Composable
private fun ShortcutIcon(
    pixelRows: List<String>,
    tint: Color,
    sizeFactor: Float = 0.5f,
    normal: @Composable () -> Unit,
) {
    if (com.swordfish.lemuroid.app.mobile.shared.compose.ui.rememberPixelGameIcons()) {
        com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelIcon(pixelRows, tint, LocalOverlayButtonSize.current * sizeFactor)
    } else {
        normal()
    }
}
