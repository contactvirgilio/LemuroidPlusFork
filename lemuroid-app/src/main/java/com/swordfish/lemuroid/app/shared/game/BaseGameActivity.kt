package com.swordfish.lemuroid.app.shared.game

import android.app.Activity
import android.content.Intent
import android.content.SharedPreferences
import android.os.Bundle
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.runtime.Composable
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import com.swordfish.lemuroid.R
import com.swordfish.lemuroid.app.mobile.feature.game.GameActivity
import com.swordfish.lemuroid.app.mobile.feature.game.GameService
import com.swordfish.lemuroid.app.mobile.feature.settings.SettingsManager
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.AppTheme
import com.swordfish.lemuroid.app.shared.GameMenuContract
import com.swordfish.lemuroid.app.shared.ImmersiveActivity
import com.swordfish.lemuroid.app.shared.activity.PlayTimeTracker
import com.swordfish.lemuroid.app.shared.coreoptions.CoreOption
import com.swordfish.lemuroid.app.shared.coreoptions.LemuroidCoreOption
import com.swordfish.lemuroid.app.shared.gamemenu.ColorCorrection
import com.swordfish.lemuroid.app.shared.game.viewmodel.GameViewModelSideEffects
import com.swordfish.lemuroid.app.shared.gamecrash.GameCrashActivity
import com.swordfish.lemuroid.app.shared.input.InputDeviceManager
import com.swordfish.lemuroid.app.shared.rumble.RumbleManager
import com.swordfish.lemuroid.app.shared.settings.ControllerConfigsManager
import com.swordfish.lemuroid.app.tv.game.TVGameActivity
import com.swordfish.lemuroid.common.animationDuration
import com.swordfish.lemuroid.common.coroutines.launchOnState
import com.swordfish.lemuroid.common.dump
import com.swordfish.lemuroid.common.kotlin.serializable
import com.swordfish.lemuroid.lib.core.CoreVariablesManager
import com.swordfish.lemuroid.lib.core.CoreVariable
import com.swordfish.lemuroid.lib.game.GameLoader
import com.swordfish.lemuroid.lib.library.ExposedSetting
import com.swordfish.lemuroid.lib.library.GameSystem
import com.swordfish.lemuroid.lib.library.SystemCoreConfig
import com.swordfish.lemuroid.lib.library.db.entity.Game
import com.swordfish.lemuroid.lib.saves.SavesManager
import com.swordfish.lemuroid.lib.saves.StatesManager
import com.swordfish.lemuroid.lib.saves.StatesPreviewManager
import com.swordfish.touchinput.radial.sensors.TiltConfiguration
import dagger.Lazy
import kotlinx.coroutines.DelicateCoroutinesApi
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject

@OptIn(DelicateCoroutinesApi::class)
abstract class BaseGameActivity : ImmersiveActivity() {
    protected lateinit var game: Game
    private lateinit var system: GameSystem
    protected lateinit var systemCoreConfig: SystemCoreConfig

    @Inject
    lateinit var settingsManager: SettingsManager

    @Inject
    lateinit var statesManager: StatesManager

    @Inject
    lateinit var savesManager: SavesManager

    @Inject
    lateinit var statesPreviewManager: StatesPreviewManager

    @Inject
    lateinit var coreVariablesManager: CoreVariablesManager

    @Inject
    lateinit var inputDeviceManager: InputDeviceManager

    @Inject
    lateinit var gameLoader: GameLoader

    @Inject
    lateinit var controllerConfigsManager: ControllerConfigsManager

    @Inject
    lateinit var rumbleManager: RumbleManager

    @Inject
    lateinit var sharedPreferences: Lazy<SharedPreferences>

    private lateinit var baseGameScreenViewModel: BaseGameScreenViewModel

    private val startGameTime = System.currentTimeMillis()
    private var finishTriggered = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        preferSixtyHertz()
        setUpExceptionsHandler()
        GameService.startService(applicationContext, intent)
        game = intent.getSerializableExtra(EXTRA_GAME) as Game
        com.swordfish.lemuroid.app.shared.CrashLog.currentGame = "${game.title} (${game.systemId}, ${game.fileName})"
        // The library can name this game, and ask it to close when another one is started.
        RunningGame.remember(applicationContext, game.displayName())
        // Driver names for the menu, read now in the background instead of when the menu opens.
        lifecycleScope.launch(kotlinx.coroutines.Dispatchers.IO) { runCatching { GpuDriver.warmLabels(applicationContext) } }
        closeReceiver =
            RunningGame.closeReceiver(this) {
                if (!finishTriggered) baseGameScreenViewModel.requestFinishFromBackground()
            }
        systemCoreConfig = intent.getSerializableExtra(EXTRA_SYSTEM_CORE_CONFIG) as SystemCoreConfig
        system = GameSystem.findById(game.systemId)

        val viewModel by viewModels<BaseGameScreenViewModel> {
            BaseGameScreenViewModel.Factory(
                applicationContext,
                game,
                settingsManager,
                inputDeviceManager,
                controllerConfigsManager,
                system,
                systemCoreConfig,
                sharedPreferences.get(),
                savesManager,
                statesManager,
                statesPreviewManager,
                coreVariablesManager,
                rumbleManager,
            )
        }

        baseGameScreenViewModel = viewModel

        lifecycle.addObserver(baseGameScreenViewModel)

        setContent {
            AppTheme {
                BaseGameScreen(viewModel = baseGameScreenViewModel) {
                    GameScreen(viewModel)
                }
            }
        }

        lifecycleScope.launch {
            baseGameScreenViewModel.loadGame(
                applicationContext,
                game,
                systemCoreConfig,
                gameLoader,
                intent.getBooleanExtra(EXTRA_LOAD_SAVE, false),
            )
        }

        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    baseGameScreenViewModel.requestFinish()
                }
            },
        )

        initialiseFlows()
    }

    @Composable
    abstract fun GameScreen(viewModel: BaseGameScreenViewModel)

    private fun initialiseFlows() {
        launchOnState(Lifecycle.State.CREATED) {
            initializeViewModelsEffectsFlow()
        }
    }

    private fun setUpExceptionsHandler() {
        Thread.setDefaultUncaughtExceptionHandler { thread, exception ->
            performUnexpectedErrorFinish(exception)
        }
    }

    private fun transformExposedSetting(
        exposedSetting: ExposedSetting,
        coreOptions: List<CoreOption>,
    ): LemuroidCoreOption? {
        return coreOptions
            .firstOrNull { it.variable.key == exposedSetting.key }
            ?.let { LemuroidCoreOption(exposedSetting, it) }
    }

    private fun displayOptionsDialog(
        currentTiltConfiguration: TiltConfiguration,
        tiltConfigurations: List<TiltConfiguration>,
    ) {
        if (baseGameScreenViewModel.loadingState.value) {
            return
        }

        val coreOptions = getCoreOptions()

        // Color correction has its own switch in the menu, so it isn't listed with the core options.
        // Motion blur too: both are switches in the menu itself.
        val colorCorrectionKey = ColorCorrection.specFor(system.id, systemCoreConfig)?.key
        val motionBlurKey = com.swordfish.lemuroid.app.shared.gamemenu.MotionBlur.specFor(systemCoreConfig)?.key
        val options =
            systemCoreConfig.exposedSettings
                .filter { it.key != colorCorrectionKey && it.key != motionBlurKey }
                .mapNotNull { transformExposedSetting(it, coreOptions) }

        val advancedOptions =
            systemCoreConfig.exposedAdvancedSettings
                .mapNotNull { transformExposedSetting(it, coreOptions) }

        val intent =
            Intent(this, getDialogClass()).apply {
                this.putExtra(GameMenuContract.EXTRA_CORE_OPTIONS, options.toTypedArray())
                this.putExtra(GameMenuContract.EXTRA_ADVANCED_CORE_OPTIONS, advancedOptions.toTypedArray())
                this.putExtra(
                    GameMenuContract.EXTRA_CURRENT_DISK,
                    baseGameScreenViewModel.retroGameView.retroGameView?.getCurrentDisk() ?: 0,
                )
                this.putExtra(
                    GameMenuContract.EXTRA_DISKS,
                    baseGameScreenViewModel.retroGameView.retroGameView?.getAvailableDisks() ?: 0,
                )
                this.putExtra(GameMenuContract.EXTRA_GAME, game)
                this.putExtra(GameMenuContract.EXTRA_OPEN_LOAD, openMenuOnLoad)
                this.putExtra(GameMenuContract.EXTRA_SYSTEM_CORE_CONFIG, systemCoreConfig)
                this.putExtra(
                    GameMenuContract.EXTRA_AUDIO_ENABLED,
                    baseGameScreenViewModel.retroGameView.retroGameView?.audioEnabled,
                )
                this.putExtra(GameMenuContract.EXTRA_FAST_FORWARD_SUPPORTED, system.fastForwardSupport)
                this.putExtra(
                    GameMenuContract.EXTRA_COLOR_CORRECTION,
                    when {
                        ColorCorrection.specFor(system.id, systemCoreConfig) == null -> -1
                        ColorCorrection.isEnabled(sharedPreferences.get(), system.id, systemCoreConfig) -> 1
                        else -> 0
                    },
                )
                this.putExtra(
                    GameMenuContract.EXTRA_MOTION_BLUR,
                    when {
                        com.swordfish.lemuroid.app.shared.gamemenu.MotionBlur.specFor(systemCoreConfig) == null -> -1
                        com.swordfish.lemuroid.app.shared.gamemenu.MotionBlur.isEnabled(sharedPreferences.get(), system.id, systemCoreConfig) -> 1
                        else -> 0
                    },
                )
                this.putExtra(
                    GameMenuContract.EXTRA_IMMERSIVE_MODE,
                    baseGameScreenViewModel.retroGameView.retroGameView?.immersiveModeEnabled ?: false,
                )
                this.putExtra(
                    GameMenuContract.EXTRA_TOUCH_CONTROLS_VISIBLE,
                    baseGameScreenViewModel.areTouchControlsVisible(),
                )
                this.putExtra(
                    GameMenuContract.EXTRA_FAST_FORWARD,
                    (baseGameScreenViewModel.retroGameView.retroGameView?.frameSpeed ?: 1) > 1,
                )
                this.putExtra(GameMenuContract.EXTRA_CURRENT_TILT_CONFIG, currentTiltConfiguration)
                // TODO PADS... Make sure to avoid passing this if a physical pad is connected.
                this.putExtra(GameMenuContract.EXTRA_TILT_ALL_CONFIGS, tiltConfigurations.toTypedArray())
            }
        HiccupLog.note("menu opened")
        startActivityForResult(intent, DIALOG_REQUEST)
        // Pixel: the menu brings its own way in, block by block (owner, 2026-12-28).
        com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelStyleSetting.ensureWatching(this)
        if (getDialogClass() == com.swordfish.lemuroid.app.mobile.feature.gamemenu.GameMenuActivity::class.java && com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelStyleSetting.enabled) {
            overridePendingTransition(0, 0)
        } else {
            overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
        }
    }

    protected abstract fun getDialogClass(): Class<out Activity>

    private fun getCoreOptions(): List<CoreOption> {
        val variables = baseGameScreenViewModel.retroGameView.retroGameView?.getVariables() ?: return listOf()
        val fromCore =
            variables.mapNotNull {
                if (it.key in LP_OPTIONS) return@mapNotNull null
                runCatching { CoreOption.fromLibretroDroidVariable(it) }.getOrNull()
            }
        // Lemuroid Plus's own options (graphics API, GPU driver): the core doesn't list them, and
        // they are only passed to it once set, so they're added here whenever this system has them.
        val own =
            systemCoreConfig.exposedSettings.mapNotNull { setting ->
                val (default, fixedValues) = LP_OPTIONS[setting.key] ?: return@mapNotNull null
                // GPU driver: Device, Turnip, then every pack in Lemuroid/drivers (owner, 2026-12-26).
                val values = if (setting.key == GameSystem.LP_DRIVER_KEY) GpuDriver.values(this) else fixedValues
                // Widescreen only on wide screens (RP5, phones sideways), not 4:3 or square ones.
                if (setting.key == GameSystem.LP_WIDESCREEN_KEY && !isWideScreen()) return@mapNotNull null
                val saved = variables.firstOrNull { it.key == setting.key }?.value
                val shown = if (setting.key == GameSystem.LP_DRIVER_KEY) GpuDriver.normalize(this, saved) else saved
                val current = shown?.takeIf { it in values } ?: default
                CoreOption(CoreVariable(setting.key, current), setting.key, values)
            }
        return fromCore + own
    }

    private fun isWideScreen(): Boolean {
        val metrics = resources.displayMetrics
        val long = maxOf(metrics.widthPixels, metrics.heightPixels).toFloat()
        val short = minOf(metrics.widthPixels, metrics.heightPixels).coerceAtLeast(1)
        return long / short >= 1.6f
    }

    private suspend fun initializeViewModelsEffectsFlow() {
        baseGameScreenViewModel.getSideEffects()
            .collect {
                when (it) {
                    is GameViewModelSideEffects.UiEffect.ShowMenu -> {
                        openMenuOnLoad = it.openLoad
                        displayOptionsDialog(
                            it.currentTiltConfiguration,
                            it.tiltConfigurations,
                        )
                    }
                    is GameViewModelSideEffects.UiEffect.SaveToNextSlot -> baseGameScreenViewModel.quickSaveToNextSlot()
                    is GameViewModelSideEffects.UiEffect.TakeScreenshot -> GlobalScope.launch { baseGameScreenViewModel.takeScreenshot() }
                    is GameViewModelSideEffects.UiEffect.ShowCard -> baseGameScreenViewModel.showCard(it.title, it.value)
                    is GameViewModelSideEffects.UiEffect.SuccessfulFinish -> performSuccessfulActivityFinish()
                    is GameViewModelSideEffects.UiEffect.FailureFinish -> performErrorFinish(it.message)
                    is GameViewModelSideEffects.UiEffect.SaveQuickSave -> performSaveQuickSave()
                    is GameViewModelSideEffects.UiEffect.LoadQuickSave -> performLoadQuickSave()
                    is GameViewModelSideEffects.UiEffect.ToggleFastForward -> performToggleFastForward()
                }
            }
    }

    private fun performSaveQuickSave() {
        baseGameScreenViewModel.saveQuickSave()
    }

    private fun performLoadQuickSave() {
        baseGameScreenViewModel.loadQuickSave()
    }

    private fun performToggleFastForward() {
        baseGameScreenViewModel.toggleFastForward()
    }

    override fun onGenericMotionEvent(event: MotionEvent): Boolean {
        val handled = baseGameScreenViewModel.sendMotionEvent(event)
        if (handled) {
            return true
        }
        return super.onGenericMotionEvent(event)
    }

    override fun onKeyDown(
        keyCode: Int,
        event: KeyEvent,
    ): Boolean {
        if (keyCode == KeyEvent.KEYCODE_VOLUME_UP || keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) {
            baseGameScreenViewModel.onVolumeKey(event.repeatCount)
        }
        val handled = baseGameScreenViewModel.sendKeyEvent(keyCode, event)
        if (handled) {
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(
        keyCode: Int,
        event: KeyEvent,
    ): Boolean {
        val handled = baseGameScreenViewModel.sendKeyEvent(keyCode, event)
        if (handled) {
            return true
        }
        return super.onKeyUp(keyCode, event)
    }

    private fun performSuccessfulActivityFinish() {
        val resultIntent =
            Intent().apply {
                putExtra(PLAY_GAME_RESULT_SESSION_DURATION, System.currentTimeMillis() - startGameTime)
                putExtra(PLAY_GAME_RESULT_GAME, intent.getSerializableExtra(EXTRA_GAME))
                putExtra(PLAY_GAME_RESULT_LEANBACK, intent.getBooleanExtra(EXTRA_LEANBACK, false))
            }

        setResult(RESULT_OK, resultIntent)
        finishAndExitProcess()
    }

    private val runsInOwnTask: Boolean
        get() = intent.getBooleanExtra(EXTRA_OWN_TASK, false)

    // Set when the user leaves the game with Home or Recents (not when the game opens its menu).
    private var leftByUser = false

    // Lemuroid Plus: the load-menu shortcut opens the game menu on its load screen.
    private var openMenuOnLoad = false

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (runsInOwnTask && !finishTriggered) leftByUser = true
    }

    // Play time for the Activity tab: counted only while the game is on screen.
    private val playTimeTracker by lazy { PlayTimeTracker(applicationContext, game.id, game.systemId, game.fileName) }

    override fun onResume() {
        super.onResume()
        preferSixtyHertz()
        HiccupLog.resumed("game resumed")
        leftByUser = false
        menuLeftByUser = false
        playTimeTracker.onGameVisible()
    }

    override fun onPause() {
        playTimeTracker.onGameHidden()
        HiccupLog.paused("game paused")
        super.onPause()
    }

    // The game's own screens (menu, pad binding...) must not count as leaving the game.
    override fun startActivityForResult(
        intent: Intent,
        requestCode: Int,
        options: Bundle?,
    ) {
        intent.addFlags(Intent.FLAG_ACTIVITY_NO_USER_ACTION)
        super.startActivityForResult(intent, requestCode, options)
    }

    private fun performUnexpectedErrorFinish(exception: Throwable) {
        Timber.e(exception, "Handling java exception in BaseGameActivity")
        com.swordfish.lemuroid.app.shared.CrashLog.write(applicationContext, exception, "Game screen")
        if (runsInOwnTask) {
            GameCrashActivity.launch(this, getString(R.string.lemuroid_crash_disclamer), exception.message)
        }
        val resultIntent =
            Intent().apply {
                putExtra(PLAY_GAME_RESULT_ERROR, exception.message)
            }

        setResult(RESULT_UNEXPECTED_ERROR, resultIntent)
        finishAndExitProcess()
    }

    private fun performErrorFinish(message: String) {
        if (runsInOwnTask) {
            GameCrashActivity.launch(this, message, null)
        }
        val resultIntent =
            Intent().apply {
                putExtra(PLAY_GAME_RESULT_ERROR, message)
            }

        setResult(RESULT_ERROR, resultIntent)
        finishAndExitProcess()
    }

    private fun finishAndExitProcess() {
        onFinishTriggered()
        GlobalScope.launch {
            delay(animationDuration().toLong())
            GameService.requestTermination()
        }
        finish()
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
    }

    open fun onFinishTriggered() {
        finishTriggered = true
    }

    override fun onStop() {
        if (!finishTriggered && !isFinishing && !isChangingConfigurations) {
            if (leftByUser || (runsInOwnTask && menuLeftByUser)) {
                // Home screen mode: Home leaves the game. Close it like Quit does (auto save included).
                baseGameScreenViewModel.requestFinishFromBackground()
            } else {
                baseGameScreenViewModel.requestBackgroundSave()
            }
        }
        super.onStop()
    }

    private var closeReceiver: android.content.BroadcastReceiver? = null

    override fun onDestroy() {
        closeReceiver?.let { runCatching { unregisterReceiver(it) } }
        closeReceiver = null
        if (!isChangingConfigurations) {
            HiccupLog.stop()
            GameService.requestTermination()
        } else {
            // Android rebuilds this screen (the game keeps running): keep the game's state for it.
            baseGameScreenViewModel.stashForRebuild()
        }
        super.onDestroy()
    }

    override fun onActivityResult(
        requestCode: Int,
        resultCode: Int,
        data: Intent?,
    ) {
        if (requestCode == DIALOG_REQUEST) HiccupLog.note("menu closed")
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == DIALOG_REQUEST) {
            Timber.i("Game menu dialog response: ${data?.extras.dump()}")
            if (data?.getBooleanExtra(GameMenuContract.RESULT_RESET, false) == true) {
                GlobalScope.launch {
                    baseGameScreenViewModel.reset()
                }
            }
            if (data?.getBooleanExtra(GameMenuContract.RESULT_SCREENSHOT, false) == true) {
                GlobalScope.launch {
                    // Let the game come back on screen first, so the picture is current.
                    kotlinx.coroutines.delay(400)
                    baseGameScreenViewModel.takeScreenshot()
                }
            }
            if (data?.hasExtra(GameMenuContract.RESULT_SAVE) == true) {
                GlobalScope.launch {
                    baseGameScreenViewModel.saveSlotFromMenu(data.getIntExtra(GameMenuContract.RESULT_SAVE, 0))
                }
            }
            if (data?.hasExtra(GameMenuContract.RESULT_LOAD) == true) {
                GlobalScope.launch {
                    baseGameScreenViewModel.loadSlot(data.getIntExtra(GameMenuContract.RESULT_LOAD, 0))
                }
            }
            if (data?.getBooleanExtra(GameMenuContract.RESULT_QUIT, false) == true) {
                baseGameScreenViewModel.requestFinish()
            }
            if (data?.hasExtra(GameMenuContract.RESULT_CHANGE_DISK) == true) {
                val index = data.getIntExtra(GameMenuContract.RESULT_CHANGE_DISK, 0)
                baseGameScreenViewModel.retroGameView.retroGameView?.changeDisk(index)
            }
            if (data?.hasExtra(GameMenuContract.RESULT_ENABLE_AUDIO) == true) {
                // Goes through the view model so the in-game mute button shows the same state.
                baseGameScreenViewModel.setAudioEnabled(
                    data.getBooleanExtra(GameMenuContract.RESULT_ENABLE_AUDIO, true),
                )
            }
            if (data?.hasExtra(GameMenuContract.RESULT_COLOR_CORRECTION) == true) {
                // The core variables are read again as soon as the game is back on screen.
                ColorCorrection.save(
                    sharedPreferences.get(),
                    system.id,
                    systemCoreConfig,
                    data.getBooleanExtra(GameMenuContract.RESULT_COLOR_CORRECTION, false),
                )
            }
            if (data?.hasExtra(GameMenuContract.RESULT_MOTION_BLUR) == true) {
                com.swordfish.lemuroid.app.shared.gamemenu.MotionBlur.save(
                    sharedPreferences.get(),
                    system.id,
                    systemCoreConfig,
                    data.getBooleanExtra(GameMenuContract.RESULT_MOTION_BLUR, false),
                )
            }
            if (data?.hasExtra(GameMenuContract.RESULT_IMMERSIVE_MODE) == true) {
                // Applies at once (patched LibretroDroid) and is remembered for this game.
                val enabled = data.getBooleanExtra(GameMenuContract.RESULT_IMMERSIVE_MODE, false)
                baseGameScreenViewModel.retroGameView.retroGameView?.immersiveModeEnabled = enabled
                GameImmersiveMode.set(this, game, enabled)
            }
            if (data?.hasExtra(GameMenuContract.RESULT_ENABLE_FAST_FORWARD) == true) {
                baseGameScreenViewModel.setFastForwardEnabled(
                    data.getBooleanExtra(GameMenuContract.RESULT_ENABLE_FAST_FORWARD, false),
                )
            }
            if (data?.getBooleanExtra(GameMenuContract.RESULT_EDIT_TOUCH_CONTROLS, false) == true) {
                baseGameScreenViewModel.showEditControls(true)
            }
            if (data?.hasExtra(GameMenuContract.RESULT_CHANGE_TILT_CONFIG) == true) {
                val tiltConfig = data.serializable<TiltConfiguration>(GameMenuContract.RESULT_CHANGE_TILT_CONFIG)
                baseGameScreenViewModel.changeTiltConfiguration(tiltConfig!!)
            }
        }
    }


    /**
     * Games run at 60 fps. On 90 Hz screens that can't show evenly (scrolling judders), so while a
     * game is open we ask for the screen's 60 Hz mode at the same resolution, when there is one.
     * 120 Hz-only screens are left alone (60 fps shows evenly there).
     */
    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        preferSixtyHertz()
    }

    @Suppress("DEPRECATION")
    private fun preferSixtyHertz() {
        runCatching {
            val display = windowManager.defaultDisplay ?: return
            val current = display.mode
            // Always asked, also when the screen is at 60 Hz right now: after turning the phone the
            // game's new window had no request, and the screen went back to 90/120 Hz, so the game
            // ran too fast, then too slow, with broken sound (hiccup log, owner 2026-12-24).
            val sixty =
                display.supportedModes
                    .filter { it.physicalWidth == current.physicalWidth && it.physicalHeight == current.physicalHeight }
                    .filter { kotlin.math.abs(it.refreshRate - 60f) < 1f }
                    .minByOrNull { kotlin.math.abs(it.refreshRate - 60f) } ?: return
            if (window.attributes.preferredDisplayModeId == sixty.modeId) return
            window.attributes = window.attributes.apply { preferredDisplayModeId = sixty.modeId }
        }
    }

    companion object {
        /** Lemuroid Plus's own options: default value and choices. */
        private val LP_OPTIONS =
            mapOf(
                GameSystem.LP_GRAPHICS_KEY to ("Vulkan" to listOf("Vulkan", "OpenGL")),
                GameSystem.LP_DRIVER_KEY to (GpuDriver.DEVICE to GpuDriver.VALUES),
                GameSystem.LP_VULKAN_KEY to ("disabled" to listOf("disabled", "enabled")),
                GameSystem.LP_WIDESCREEN_KEY to ("disabled" to listOf("disabled", "enabled")),
                com.swordfish.lemuroid.lib.core.CorePresets.KEY to
                    (com.swordfish.lemuroid.lib.core.CorePresets.DEFAULT to com.swordfish.lemuroid.lib.core.CorePresets.VALUES),
            )

        /** Home or Recents was pressed while the game's menu was on top of the game. */
        @Volatile
        var menuLeftByUser = false

        const val DIALOG_REQUEST = 100

        private const val EXTRA_GAME = "GAME"
        private const val EXTRA_LOAD_SAVE = "LOAD_SAVE"
        private const val EXTRA_LEANBACK = "LEANBACK"
        private const val EXTRA_SYSTEM_CORE_CONFIG = "EXTRA_SYSTEM_CORE_CONFIG"

        const val REQUEST_PLAY_GAME = 1001
        const val PLAY_GAME_RESULT_SESSION_DURATION = "PLAY_GAME_RESULT_SESSION_DURATION"
        const val PLAY_GAME_RESULT_GAME = "PLAY_GAME_RESULT_GAME"
        const val EXTRA_OWN_TASK = "EXTRA_OWN_TASK"
        const val PLAY_GAME_RESULT_LEANBACK = "PLAY_GAME_RESULT_LEANBACK"
        const val PLAY_GAME_RESULT_ERROR = "PLAY_GAME_RESULT_ERROR"

        const val RESULT_ERROR = Activity.RESULT_FIRST_USER + 2
        const val RESULT_UNEXPECTED_ERROR = Activity.RESULT_FIRST_USER + 3

        /**
         * With [ownTask] (Lemuroid Plus as home screen) the game runs in its own task, so the Home
         * button leaves it and shows the library; the game then closes after writing its auto save.
         * In that mode no result comes back to the library: errors open the crash screen directly.
         */
        fun launchGame(
            activity: Activity,
            systemCoreConfig: SystemCoreConfig,
            game: Game,
            loadSave: Boolean,
            useLeanback: Boolean,
            ownTask: Boolean = false,
        ) {
            val gameActivity =
                if (useLeanback) {
                    TVGameActivity::class.java
                } else {
                    GameActivity::class.java
                }
            val intent =
                Intent(activity, gameActivity).apply {
                    putExtra(EXTRA_GAME, game)
                    putExtra(EXTRA_LOAD_SAVE, loadSave)
                    putExtra(EXTRA_LEANBACK, useLeanback)
                    putExtra(EXTRA_SYSTEM_CORE_CONFIG, systemCoreConfig)
                    putExtra(EXTRA_OWN_TASK, ownTask)
                }
            if (ownTask) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                activity.startActivity(intent)
            } else {
                activity.startActivityForResult(intent, REQUEST_PLAY_GAME)
            }
            if (!useLeanback && com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelGameStart.justPlayed()) {
                // The game loads meanwhile, but shows only once the start animation has played
                // (owner, 2026-12-29).
                activity.overridePendingTransition(R.anim.pixel_game_in, R.anim.pixel_library_stay)
            } else {
                activity.overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
            }
        }
    }
}
