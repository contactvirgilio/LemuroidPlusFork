@file:Suppress("UNUSED", "INVISIBLE_MEMBER", "INVISIBLE_REFERENCE")

package com.swordfish.lemuroid.app.mobile.feature.gamemenu

import com.swordfish.lemuroid.app.shared.input.ButtonMapping
import kotlinx.coroutines.flow.first
import com.swordfish.lemuroid.app.shared.input.InputKey
import com.swordfish.lemuroid.app.mobile.feature.buttonmapping.ControllerSpecs
import com.swordfish.lemuroid.app.mobile.feature.buttonmapping.PixelMappingLegend
import com.swordfish.lemuroid.app.mobile.feature.buttonmapping.ButtonMappingEditor
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import com.swordfish.lemuroid.app.shared.game.BaseGameActivity
import com.swordfish.lemuroid.app.shared.game.preferSixtyHertz
import android.view.KeyEvent
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.runtime.setValue
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Divider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import kotlinx.coroutines.flow.map
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.swordfish.lemuroid.R
import com.swordfish.lemuroid.app.mobile.feature.gamemenu.coreoptions.GameMenuCoreOptionsScreen
import com.swordfish.lemuroid.app.mobile.feature.gamemenu.coreoptions.GameMenuCoreOptionsViewModel
import com.swordfish.lemuroid.app.mobile.feature.gamemenu.states.GameMenuStatesScreen
import com.swordfish.lemuroid.app.mobile.feature.gamemenu.states.GameMenuStatesViewModel
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.AppTheme
import com.swordfish.lemuroid.app.shared.GameMenuContract
import com.swordfish.lemuroid.app.shared.coreoptions.LemuroidCoreOption
import com.swordfish.lemuroid.app.shared.input.InputDeviceManager
import com.swordfish.lemuroid.app.shared.sounds.NavigationSounds
import com.swordfish.lemuroid.common.kotlin.serializable
import com.swordfish.lemuroid.lib.android.RetrogradeComponentActivity
import com.swordfish.lemuroid.lib.library.SystemCoreConfig
import com.swordfish.lemuroid.lib.library.db.entity.Game
import com.swordfish.lemuroid.lib.saves.StatesManager
import com.swordfish.lemuroid.lib.saves.StatesPreviewManager
import com.swordfish.touchinput.radial.sensors.TiltConfiguration
import java.security.InvalidParameterException
import javax.inject.Inject

class GameMenuActivity : RetrogradeComponentActivity() {
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (leaving != null) return true
        val handled = super.dispatchKeyEvent(event)
        NavigationSounds.onKeyEvent(this, event, handled)
        return handled
    }

    @Inject
    lateinit var inputDeviceManager: InputDeviceManager

    @Inject
    lateinit var statesManager: StatesManager

    @Inject
    lateinit var statesPreviewManager: StatesPreviewManager

    data class GameMenuRequest(
        val coreOptions: List<LemuroidCoreOption>,
        val advancedCoreOptions: List<LemuroidCoreOption>,
        val game: Game,
        val coreConfig: SystemCoreConfig,
        val audioEnabled: Boolean,
        val numDisks: Int,
        val currentDisk: Int,
        val currentTiltConfiguration: TiltConfiguration,
        val allTiltConfigurations: List<TiltConfiguration>,
        val touchControlsVisible: Boolean,
        val colorCorrection: Int,
        val motionBlur: Int,
        val immersiveMode: Boolean,
    )

    private var leftByUser = false

    /*
     * Pixel (owner, 2026-12-28): the menu unfolds up and down from a line in the middle and folds
     * away again; whole-screen blocks came out choppy. [leaving] is what to do once it's gone;
     * buttons do nothing while it goes.
     */
    private var unfold by androidx.compose.runtime.mutableFloatStateOf(0f)
    private var leaving by androidx.compose.runtime.mutableStateOf<(() -> Unit)?>(null)

    private fun leave(finishNow: () -> Unit) {
        if (!MenuColors.pixel) {
            finishNow()
            return
        }
        if (leaving != null) return
        leaving = {
            finishNow()
            overridePendingTransition(0, 0)
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        leftByUser = true
        BaseGameActivity.menuLeftByUser = true
    }

    override fun onStop() {
        super.onStop()
        // The game closes in the background; do not leave the menu behind it.
        if (leftByUser && !isFinishing) finish()
        // Gone from the screen while leaving: nothing animates any more, so finish it now.
        if (!isFinishing) leaving?.invoke()
    }

    // Full screen like the game behind it, so opening the menu doesn't bring up the status bar.
    // A swipe from the edge still shows the bars for a moment.
    private fun hideSystemBars() {
        val controller = androidx.core.view.WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior =
            androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(androidx.core.view.WindowInsetsCompat.Type.systemBars())
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemBars()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge(
            SystemBarStyle.dark(Color.TRANSPARENT),
            SystemBarStyle.dark(Color.TRANSPARENT),
        )
        hideSystemBars()
        // The same 60 Hz as the game behind it.
        preferSixtyHertz()
        // Pixel: no dimming from Android, which goes off in one jump when the menu closes: the whole
        // screen flickered (owner, 2026-12-29). The menu dims the game itself, in step with unfolding.
        com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelStyleSetting.ensureWatching(this)
        if (MenuColors.pixel) window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_DIM_BEHIND)

        val extras = intent.extras

        val gameMenuRequest =
            GameMenuRequest(
                coreOptions =
                    intent.serializable<Array<LemuroidCoreOption>>(GameMenuContract.EXTRA_CORE_OPTIONS)
                        ?.toList()
                        ?: throw InvalidParameterException("Missing EXTRA_CORE_OPTIONS"),
                advancedCoreOptions =
                    intent.serializable<Array<LemuroidCoreOption>>(GameMenuContract.EXTRA_ADVANCED_CORE_OPTIONS)
                        ?.toList()
                        ?: throw InvalidParameterException("Missing EXTRA_ADVANCED_CORE_OPTIONS"),
                game =
                    intent.serializable<Game>(GameMenuContract.EXTRA_GAME)
                        ?: throw InvalidParameterException("Missing EXTRA_GAME"),
                coreConfig =
                    intent.serializable<SystemCoreConfig>(GameMenuContract.EXTRA_SYSTEM_CORE_CONFIG)
                        ?: throw InvalidParameterException("Missing EXTRA_SYSTEM_CORE_CONFIG"),
                audioEnabled =
                    extras?.getBoolean(GameMenuContract.EXTRA_AUDIO_ENABLED, false) ?: false,
                numDisks =
                    extras?.getInt(GameMenuContract.EXTRA_DISKS, 0) ?: 0,
                currentDisk =
                    extras?.getInt(GameMenuContract.EXTRA_CURRENT_DISK, 0) ?: 0,
                currentTiltConfiguration =
                    intent.serializable<TiltConfiguration>(GameMenuContract.EXTRA_CURRENT_TILT_CONFIG)
                        ?: TiltConfiguration.Disabled,
                allTiltConfigurations =
                    intent.serializable<Array<TiltConfiguration>>(GameMenuContract.EXTRA_TILT_ALL_CONFIGS)
                        ?.toList()
                        ?: emptyList(),
                touchControlsVisible =
                    extras?.getBoolean(GameMenuContract.EXTRA_TOUCH_CONTROLS_VISIBLE, true) ?: true,
                colorCorrection =
                    extras?.getInt(GameMenuContract.EXTRA_COLOR_CORRECTION, -1) ?: -1,
                motionBlur =
                    extras?.getInt(GameMenuContract.EXTRA_MOTION_BLUR, -1) ?: -1,
                immersiveMode =
                    extras?.getBoolean(GameMenuContract.EXTRA_IMMERSIVE_MODE, false) ?: false,
            )

        setContent {
            if (MenuColors.pixel) {
                androidx.compose.runtime.LaunchedEffect(leaving) {
                    val end = leaving
                    if (end == null) {
                        playMenuUnfold(unfold, 1f, MENU_UNFOLD_MILLIS) { unfold = it }
                    } else {
                        playMenuUnfold(unfold, 0f, MENU_FOLD_MILLIS) { unfold = it }
                        // The undimmed game has to be on the screen before the window goes.
                        repeat(2) { androidx.compose.runtime.withFrameNanos { } }
                        end()
                    }
                }
                androidx.compose.runtime.CompositionLocalProvider(LocalMenuUnfold provides { unfold }) {
                    GameMenuScreen(gameMenuRequest)
                }
            } else {
                GameMenuScreen(gameMenuRequest)
            }
        }
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    private fun GameMenuScreen(gameMenuRequest: GameMenuRequest) {
        // Pixel style: the menu takes the pixel font too (owner, 2026-12-21).
        com.swordfish.lemuroid.app.mobile.shared.compose.ui.LibraryTheme {
            val navController = rememberNavController()
            val navBackStackEntry = navController.currentBackStackEntryAsState()
            val currentDestination = navBackStackEntry.value?.destination

            val currentRoute =
                currentDestination?.route
                    ?.let { GameMenuRoute.findByRoute(it) }
                    ?: GameMenuRoute.HOME

            // Back on the first page closes the menu: in blocks too.
            androidx.activity.compose.BackHandler(enabled = MenuColors.pixel && currentRoute == GameMenuRoute.HOME) {
                leave { finish() }
            }

            val hasGamepad by
                remember { inputDeviceManager.getGamePadsObservable().map { it.isNotEmpty() } }
                    .collectAsState(false)

            CompositionLocalProvider(LocalMenuHasGamepad provides hasGamepad) {
              MenuTheme {
                // Pixel button mapping: the system in the title, its own legend and key hints (2026-12-28).
                val mappingSpec =
                    remember { ControllerSpecs.forSystem(ButtonMapping.mappingId(gameMenuRequest.game.systemId, gameMenuRequest.game.fileName)) }
                val pixelMapping = MenuColors.pixel && currentRoute == GameMenuRoute.BUTTONS && mappingSpec != null
                val legend: (@Composable () -> Unit)? = if (pixelMapping) { { PixelMappingLegend() } } else null
                MenuCard(
                    title =
                        if (pixelMapping) {
                            stringResource(R.string.bm_title, mappingSpec?.name.orEmpty())
                        } else {
                            stringResource(currentRoute.titleId)
                        },
                    canGoBack = currentRoute.canGoBack(),
                    // Like the Back button: button mapping asks about unsaved changes first.
                    onBack = {
                        if (currentRoute == GameMenuRoute.BUTTONS) onBackPressedDispatcher.onBackPressed() else navController.popBackStack()
                    },
                    onClose = { onResult { } },
                    trailing = legend,
                    showHint = !pixelMapping,
                ) {
                if (intent.getBooleanExtra(GameMenuContract.EXTRA_OPEN_LOAD, false)) {
                    androidx.compose.runtime.LaunchedEffect(Unit) {
                        intent.removeExtra(GameMenuContract.EXTRA_OPEN_LOAD)
                        // Waits until the menu's screens are set up, then goes to Load.
                        navController.currentBackStackEntryFlow.first()
                        navController.navigate(GameMenuRoute.LOAD.route)
                    }
                }
                NavHost(
                    modifier = Modifier.fillMaxSize(),
                    navController = navController,
                    startDestination = GameMenuRoute.HOME.route,
                    // The page being left stays fully drawn while the new one fades in on top, then
                    // goes at once: both fading together let the game show through (a flicker, most
                    // visible going back with the edge swipe, owner 2026-12-22).
                    // Pixel: the pages switch block by block instead (GameMenuNavigationRoutes).
                    enterTransition = { if (MenuColors.pixel) EnterTransition.None else fadeIn(androidx.compose.animation.core.tween(MENU_FADE_MILLIS)) },
                    exitTransition = { if (MenuColors.pixel) ExitTransition.None else fadeOut(androidx.compose.animation.core.tween(0, delayMillis = MENU_FADE_MILLIS)) },
                    popEnterTransition = { if (MenuColors.pixel) EnterTransition.None else fadeIn(androidx.compose.animation.core.tween(MENU_FADE_MILLIS)) },
                    popExitTransition = { if (MenuColors.pixel) ExitTransition.None else fadeOut(androidx.compose.animation.core.tween(0, delayMillis = MENU_FADE_MILLIS)) },
                ) {
                    composable(GameMenuRoute.HOME) {
                        GameMenuHomeScreen(navController, gameMenuRequest, ::onResult)
                    }
                    composable(GameMenuRoute.SAVE) {
                        GameMenuStatesScreen(
                            viewModel(
                                factory =
                                    GameMenuStatesViewModel.Factory(
                                        application,
                                        gameMenuRequest,
                                        statesManager,
                                        false,
                                        statesPreviewManager,
                                    ),
                            ),
                            onStateClicked = {
                                onResult { putExtra(GameMenuContract.RESULT_SAVE, it) }
                            },
                        )
                    }
                    composable(GameMenuRoute.LOAD) {
                        GameMenuStatesScreen(
                            viewModel(
                                factory =
                                    GameMenuStatesViewModel.Factory(
                                        application,
                                        gameMenuRequest,
                                        statesManager,
                                        true,
                                        statesPreviewManager,
                                    ),
                            ),
                            onStateClicked = {
                                onResult { putExtra(GameMenuContract.RESULT_LOAD, it) }
                            },
                        )
                    }
                    composable(GameMenuRoute.BUTTONS) {
                        val mappingId = ButtonMapping.mappingId(gameMenuRequest.game.systemId, gameMenuRequest.game.fileName)
                        val spec = ControllerSpecs.forSystem(mappingId)
                        if (spec != null) {
                            ButtonMappingEditor(
                                spec = spec,
                                systemIds = listOf(mappingId),
                                fileName = gameMenuRequest.game.fileName,
                                translate = { event ->
                                    inputDeviceManager.getInputBindingsObservable().first()(event.device)[InputKey(event.keyCode)]?.keyCode
                                        ?: event.keyCode
                                },
                                onDone = { navController.popBackStack() },
                            )
                        }
                    }
                    composable(GameMenuRoute.OPTIONS) {
                        GameMenuCoreOptionsScreen(
                            viewModel(
                                factory = GameMenuCoreOptionsViewModel.Factory(inputDeviceManager),
                            ),
                            gameMenuRequest,
                        )
                    }
                }
                }
              }
            }
        }
    }

    private fun onResult(block: Intent.() -> Unit) {
        val resultIntent = Intent()
        resultIntent.block()
        leave {
            setResult(RESULT_OK, resultIntent)
            finish()
        }
    }

    @dagger.Module
    abstract class Module
}

private const val MENU_FADE_MILLIS = 180

/** Pixel: a page of the menu appearing in blocks. */
internal const val MENU_BLOCKS_MILLIS = 200

private const val MENU_UNFOLD_MILLIS = 160

/** Leaving is quicker: the game waits for it. */
private const val MENU_FOLD_MILLIS = 130

/** A late frame moves the menu this much at most, so it's never skipped ahead. */
private const val MENU_FRAME_NANOS = 24_000_000L

/**
 * Moves from [from] to [to] frame by frame, not by the clock: building the menu holds up the first
 * frames, and by the clock most of the movement was over before it was seen.
 */
private suspend fun playMenuUnfold(
    from: Float,
    to: Float,
    millis: Int,
    onValue: (Float) -> Unit,
) {
    // Animations turned off in Android.
    if (kotlin.coroutines.coroutineContext[androidx.compose.ui.MotionDurationScale]?.scaleFactor == 0f) {
        onValue(to)
        return
    }
    var last = androidx.compose.runtime.withFrameNanos { it }
    if (to > from) {
        // Wait for the menu to be built: until a frame comes on time.
        for (i in 0 until 6) {
            val now = androidx.compose.runtime.withFrameNanos { it }
            val onTime = now - last < MENU_FRAME_NANOS
            last = now
            if (onTime) break
        }
    }
    var value = from
    while (value != to) {
        val now = androidx.compose.runtime.withFrameNanos { it }
        val step = (now - last).coerceIn(0L, MENU_FRAME_NANOS) / (millis * 1_000_000f)
        last = now
        value = if (to > from) minOf(to, value + step) else maxOf(to, value - step)
        onValue(value)
    }
}

internal fun blocks(millis: Int) =
    androidx.compose.animation.core.tween<Float>(millis, easing = androidx.compose.animation.core.LinearEasing)
