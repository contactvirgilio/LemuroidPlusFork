package com.swordfish.lemuroid.app.shared.game

import com.swordfish.lemuroid.lib.library.SystemID
import android.content.Context
import android.content.SharedPreferences
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.ui.unit.Density
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.swordfish.lemuroid.R
import com.swordfish.lemuroid.app.mobile.feature.game.GameService
import com.swordfish.lemuroid.app.mobile.feature.settings.SettingsManager
import com.swordfish.lemuroid.app.shared.game.viewmodel.GameViewModelInput
import com.swordfish.lemuroid.app.shared.game.viewmodel.GameViewModelRetroGameView
import com.swordfish.lemuroid.app.shared.game.viewmodel.GameViewModelSaves
import com.swordfish.lemuroid.app.shared.game.viewmodel.GameViewModelSideEffects
import com.swordfish.lemuroid.app.shared.game.viewmodel.GameViewModelTilt
import com.swordfish.lemuroid.app.shared.game.viewmodel.GameViewModelTouchControls
import com.swordfish.lemuroid.app.shared.input.InputDeviceManager
import com.swordfish.lemuroid.app.shared.rumble.RumbleManager
import com.swordfish.lemuroid.app.shared.settings.ControllerConfigsManager
import com.swordfish.lemuroid.app.shared.settings.HapticFeedbackMode
import com.swordfish.lemuroid.common.longAnimationDuration
import com.swordfish.lemuroid.lib.controller.ControllerConfig
import com.swordfish.lemuroid.lib.core.CoreVariablesManager
import com.swordfish.lemuroid.lib.game.GameLoader
import com.swordfish.lemuroid.lib.library.GameSystem
import com.swordfish.lemuroid.lib.library.SystemCoreConfig
import com.swordfish.lemuroid.lib.library.db.entity.Game
import com.swordfish.lemuroid.lib.saves.SavesManager
import com.swordfish.lemuroid.lib.saves.StatesManager
import com.swordfish.lemuroid.lib.saves.StatesPreviewManager
import com.swordfish.libretrodroid.GLRetroView
import com.swordfish.touchinput.radial.sensors.TiltConfiguration
import com.swordfish.touchinput.radial.settings.TouchControllerSettingsManager
import gg.padkit.inputevents.InputEvent
import gg.padkit.inputstate.InputState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import timber.log.Timber

class BaseGameScreenViewModel(
    private val appContext: Context,
    private val game: Game,
    settingsManager: SettingsManager,
    inputDeviceManager: InputDeviceManager,
    controllerConfigsManager: ControllerConfigsManager,
    private val system: GameSystem,
    private val systemCoreConfig: SystemCoreConfig,
    private val sharedPreferences: SharedPreferences,
    savesManager: SavesManager,
    private val statesManager: StatesManager,
    statesPreviewManager: StatesPreviewManager,
    coreVariablesManager: CoreVariablesManager,
    rumbleManager: RumbleManager,
) : ViewModel(), DefaultLifecycleObserver {
    class Factory(
        private val appContext: Context,
        private val game: Game,
        private val settingsManager: SettingsManager,
        private val inputDeviceManager: InputDeviceManager,
        private val controllerConfigsManager: ControllerConfigsManager,
        private val system: GameSystem,
        private val systemCoreConfig: SystemCoreConfig,
        private val sharedPreferences: SharedPreferences,
        private val savesManager: SavesManager,
        private val statesManager: StatesManager,
        private val statesPreviewManager: StatesPreviewManager,
        private val coreVariablesManager: CoreVariablesManager,
        private val rumbleManager: RumbleManager,
    ) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return BaseGameScreenViewModel(
                appContext,
                game,
                settingsManager,
                inputDeviceManager,
                controllerConfigsManager,
                system,
                systemCoreConfig,
                sharedPreferences,
                savesManager,
                statesManager,
                statesPreviewManager,
                coreVariablesManager,
                rumbleManager,
            ) as T
        }
    }

    private val sideEffects = GameViewModelSideEffects(viewModelScope)
    val retroGameView =
        GameViewModelRetroGameView(
            appContext,
            system,
            systemCoreConfig,
            settingsManager,
            coreVariablesManager,
            sideEffects,
            rumbleManager,
            viewModelScope,
        )
    private val tilt = GameViewModelTilt(appContext, settingsManager)
    private val inputs =
        GameViewModelInput(
            appContext,
            system,
            systemCoreConfig,
            inputDeviceManager,
            controllerConfigsManager,
            retroGameView,
            tilt,
            sideEffects,
            viewModelScope,
            game,
        )
    private val touchControls =
        GameViewModelTouchControls(
            settingsManager,
            TouchControllerSettingsManager(sharedPreferences),
            retroGameView,
            inputs,
            tilt,
            sideEffects,
            viewModelScope,
            hasTouchScreen = !com.swordfish.lemuroid.app.tv.shared.TVHelper.isTV(appContext),
        )
    private val saves =
        GameViewModelSaves(
            appContext,
            system,
            game,
            systemCoreConfig,
            retroGameView,
            settingsManager,
            savesManager,
            statesManager,
            statesPreviewManager,
            sideEffects,
        )

    val loadingState = MutableStateFlow(false)

    private inline fun withLoading(block: () -> Unit) {
        loadingState.value = true
        try {
            block()
        } finally {
            // Also when it fails, or every later quit, save and load would be ignored.
            autoSaveTimerRestart = true
            loadingState.value = false
        }
    }

    /** Set after a load, save or restart, so the timed auto-save starts its 5 minutes again. */
    @Volatile
    private var autoSaveTimerRestart = false

    fun getGameState(): Flow<GameViewModelRetroGameView.GameState> {
        return retroGameView.getGameState()
    }

    fun getSideEffects(): Flow<GameViewModelSideEffects.UiEffect> {
        return sideEffects.getUiEffects()
    }

    fun getTiltConfiguration(): Flow<TiltConfiguration> {
        return tilt.getTiltConfiguration()
    }

    fun getSimulatedTiltEvents(): Flow<InputState> {
        return tilt.getSimulatedTiltEvents()
    }

    fun getTouchControlsSettings(
        density: Density,
        insets: WindowInsets,
    ): Flow<TouchControllerSettingsManager.Settings?> {
        return touchControls.getTouchControlsSettings(density, insets)
    }

    fun getTouchHapticFeedbackMode(): Flow<HapticFeedbackMode> {
        return touchControls.getTouchHapticFeedbackMode()
    }

    private val pictureCoveredState = MutableStateFlow(false)

    /**
     * Black over the picture until the game is back where it was left: the first frames are the
     * console starting, a white flash in another size on GBA (owner's recording, 2026-12-29).
     */
    fun isPictureCovered(): StateFlow<Boolean> = pictureCoveredState

    fun createRetroView(
        context: Context,
        lifecycle: LifecycleOwner,
    ): GLRetroView {
        val rebuild = retroGameView.isViewBuilt()
        val stash = rebuildSnapshot
        rebuildSnapshot = null
        val (gameData, result) = retroGameView.createRetroView(context, lifecycle, if (rebuild) stash?.sram else null)
        viewModelScope.launch {
            // A rebuilt screen carries on from where the game was a moment ago, not from the start.
            val state = (if (rebuild) stash?.autoSave else gameData.quickSaveData) ?: return@launch
            restoringStash = if (rebuild) stash else null
            restorePending = true
            pictureCoveredState.value = true
            // Never for longer than this, whatever the core does.
            val limit = launch { delay(COVER_LIMIT_MILLIS).also { pictureCoveredState.value = false } }
            try {
                saves.restoreAutoSaveAsync(state)
                restorePending = false
                restoringStash = null
                // The next frames show the restored game.
                delay(COVER_AFTER_MILLIS)
            } finally {
                pictureCoveredState.value = false
                limit.cancel()
            }
        }
        viewModelScope.launch { saves.captureButtonNames { keys -> touchControls.useArcadeButtons(keys) } }
        return result
    }

    /** The last save isn't back in the game yet (see snapshotToKeep). */
    @Volatile
    private var restorePending = false

    /** While restoring after Android rebuilt the screen: the only copy of the game as it was. */
    @Volatile
    private var restoringStash: GameViewModelSaves.SaveSnapshot? = null

    // Lemuroid Plus: the game as it was when Android tore the screen down to rebuild it.
    private var rebuildSnapshot: GameViewModelSaves.SaveSnapshot? = null

    /** Called when the screen is about to be recreated (configuration change): remember the game. */
    fun stashForRebuild() {
        rebuildSnapshot = runCatching { kotlinx.coroutines.runBlocking { saves.captureSaveSnapshot(false) } }.getOrNull()
    }

    suspend fun loadGame(
        applicationContext: Context,
        game: Game,
        systemCoreConfig: SystemCoreConfig,
        gameLoader: GameLoader,
        requestLoadSave: Boolean,
    ) {
        Timber.i("Calling load game: $game")
        retroGameView.initialize(applicationContext, game, systemCoreConfig, gameLoader, requestLoadSave)
    }

    fun showEditControls(show: Boolean) {
        touchControls.showEditControls(show)
    }

    fun isEditControlShown(): Flow<Boolean> {
        return touchControls.isEditControlsShown()
    }

    fun updateTouchControllerSettings(touchControllerSettings: TouchControllerSettingsManager.Settings) {
        touchControls.updateTouchControllerSettings(touchControllerSettings)
    }

    fun resetTouchControls() {
        touchControls.resetTouchControls()
    }

    fun onScreenOrientationChanged(orientation: TouchControllerSettingsManager.Orientation) {
        touchControls.updateScreenOrientation(orientation)
    }

    fun isTouchControllerVisible(): Flow<Boolean> {
        return touchControls.isTouchControllerVisible()
    }

    // Current value, for the menu: "Edit touch controls" only makes sense when they're on screen
    // (they're hidden while a gamepad, like the Retroid's own buttons, is in use).
    private val touchControlsVisibleState =
        touchControls.isTouchControllerVisible()
            .stateIn(viewModelScope, SharingStarted.Eagerly, true)

    fun areTouchControlsVisible(): Boolean = touchControlsVisibleState.value

    fun getTouchControllerConfig(): Flow<ControllerConfig> {
        return touchControls.getTouchControllerConfig()
    }

    fun changeTiltConfiguration(tiltConfig: TiltConfiguration) {
        tilt.changeTiltConfiguration(tiltConfig)
    }

    fun isMenuPressed(): Flow<Boolean> {
        return touchControls.isMenuPressed()
    }

    suspend fun saveSlot(index: Int) {
        if (loadingState.value) return
        withLoading {
            saves.saveSlot(index)
        }
    }

    suspend fun loadSlot(index: Int) {
        if (loadingState.value) return
        withLoading {
            if (saves.loadSlot(index)) showLoadedCard(index)
        }
    }

    /** Saves the game's picture to Lemuroid/Screenshots and shows "Screenshot saved". */
    suspend fun takeScreenshot() {
        val ok = saves.saveScreenshot()
        if (ok) screenshotFlashes.value++
        overlayCardState.value =
            OverlayCard(
                appContext.getString(R.string.game_overlay_screenshot_title),
                appContext.getString(if (ok) R.string.game_overlay_screenshot_saved else R.string.game_overlay_screenshot_failed),
                0,
                0,
            )
    }

    /** The mirror of the "Saved to" card (owner, 2026-11-23): "Loaded from" / "Slot 3" or "Auto save". */
    private suspend fun showLoadedCard(index: Int) {
        val title = appContext.getString(R.string.game_overlay_loaded_title)
        overlayCardState.value =
            if (index == com.swordfish.lemuroid.app.shared.GameMenuContract.AUTO_SLOT) {
                OverlayCard(title, appContext.getString(R.string.game_card_auto_save_title), 0, 0)
            } else {
                val slots = runCatching { statesManager.getSavedSlotsInfo(game, systemCoreConfig.coreID).size }.getOrDefault(4)
                OverlayCard(title, appContext.getString(R.string.game_overlay_state_number, index + 1), index, slots)
            }
    }

    fun saveQuickSave() {
        Timber.d("Saving quick save")
        if (loadingState.value) return
        withLoading {
            saves.saveQuickSave()
        }
    }

    fun loadQuickSave() {
        Timber.d("Loading quick save")
        if (loadingState.value) return
        withLoading {
            saves.loadQuickSave()
        }
    }

    /**
     * Called once a card has been displayed, so it isn't shown again when the overlay comes back
     * (e.g. after the loading screen of a save made from the menu).
     */
    fun onOverlayCardShown(id: Long) {
        if (overlayCardState.value?.id == id) overlayCardState.value = null
    }

    // Fast forward is either off or 2x.
    private val fastForwardSpeedState = MutableStateFlow(1)

    fun isFastForwardSupported(): Boolean = system.fastForwardSupport

    fun isFastForwardEnabled(): Flow<Boolean> = fastForwardSpeedState.map { it > 1 }

    fun toggleFastForward() {
        val currentIndex = FAST_FORWARD_SPEEDS.indexOf(fastForwardSpeedState.value)
        val next = FAST_FORWARD_SPEEDS[(currentIndex + 1) % FAST_FORWARD_SPEEDS.size]
        setFastForwardSpeed(next)
    }

    fun setFastForwardEnabled(enabled: Boolean) {
        setFastForwardSpeed(if (enabled) FAST_FORWARD_SPEEDS[1] else 1)
    }

    private fun setFastForwardSpeed(speed: Int) {
        Timber.d("Setting fast forward speed: $speed")
        val gameView = retroGameView.retroGameView ?: return
        gameView.frameSpeed = speed
        if (fastForwardSpeedState.value != speed) HiccupLog.note(if (speed > 1) "fast forward x$speed" else "fast forward off")
        fastForwardSpeedState.value = speed
        applyAudio()
    }

    // Tap to pause (owner, 2026-12-21): see TapToPause.
    val tapToPauseEnabled: Boolean = sharedPreferences.getBoolean(TapToPause.KEY, false)

    /** DS and 3DS: only taps on the top half (the top screen) pause. */
    val tapToPauseTopHalfOnly: Boolean = system.id == SystemID.NDS || system.id == SystemID.NINTENDO_3DS

    private val tapPausedState = MutableStateFlow(false)

    fun isTapPaused(): StateFlow<Boolean> = tapPausedState

    fun setTapPaused(paused: Boolean) {
        val view = retroGameView.retroGameView ?: return
        view.setUserPaused(paused)
        tapPausedState.value = view.userPaused
    }

    // The mute choice is remembered per game, so a game muted once starts muted next time.
    private fun muteKey() = "pref_key_game_muted_${game.settingsKey()}"

    private val audioEnabledState = MutableStateFlow(!sharedPreferences.getBoolean(muteKey(), false))

    fun isAudioEnabled(): Flow<Boolean> = audioEnabledState

    private val muteNudgesState = MutableStateFlow(0)

    /** Goes up each time a volume key is pressed while this game is muted. */
    fun getMuteNudges(): StateFlow<Int> = muteNudgesState

    /**
     * Volume up or down while this game is muted: the muted speaker shortcut pops out so the user
     * sees why there's no sound. The game stays muted (other audio, e.g. music, is untouched).
     */
    fun onVolumeKey(repeatCount: Int = 0) {
        if (audioEnabledState.value) return
        // Holding the key repeats it many times a second: only a nudge now and then while held, so
        // the speaker stays solid instead of flickering (owner, 2026-12-17).
        val now = android.os.SystemClock.uptimeMillis()
        if (repeatCount > 0 && now - lastMuteNudgeAt < MUTE_NUDGE_REPEAT_MILLIS) return
        lastMuteNudgeAt = now
        muteNudgesState.value++
    }

    private var lastMuteNudgeAt = 0L

    fun setAudioEnabled(enabled: Boolean) {
        audioEnabledState.value = enabled
        sharedPreferences.edit().putBoolean(muteKey(), !enabled).apply()
        applyAudio()
    }

    /**
     * Sound plays only when it isn't muted and fast forward is off. Fast forward silences the game
     * without touching the mute choice, so stopping it brings the sound back only if it was on.
     */
    private fun applyAudio() {
        val gameView = retroGameView.retroGameView ?: return
        val playing = audioEnabledState.value && fastForwardSpeedState.value <= 1
        HiccupLog.soundPlaying(playing, if (!audioEnabledState.value) "muted" else "fast forward")
        gameView.audioEnabled = playing
    }

    fun toggleMute() {
        setAudioEnabled(!audioEnabledState.value)
    }

    fun areStatesSupported(): Boolean = systemCoreConfig.statesSupported

    // Picture size reported by the core while the game runs (arcade, DOS): their size isn't
    // known in advance. Null until the core reports it.
    private val runtimeProfile = MutableStateFlow<GameDisplayOptions.Companion.Profile?>(null)

    fun getRuntimeProfile(): StateFlow<GameDisplayOptions.Companion.Profile?> = runtimeProfile

    // Only OLED and Glow+ unless shell skins are on in Settings, or while the picture's shape is
    // still unknown (a colour has to hug the picture).
    private fun lookCount(): Int =
        if (!GameShellSkin.isEnabled(appContext) || pictureAspectRatio() == null) GameShellSkin.BASIC_COUNT else GameShellSkin.count

    private val lookState =
        MutableStateFlow(
            GameShellSkin.load(appContext, game).let {
                // A colour saved for a game whose shape comes later (arcade) is applied once known.
                if (it >= GameShellSkin.count || (it >= GameShellSkin.BASIC_COUNT && !GameShellSkin.isEnabled(appContext))) GameShellSkin.GLOW_PLUS else it
            },
        )

    private val immersiveState = MutableStateFlow(GameShellSkin.isGlow(lookState.value))

    /** Shape of the game picture (width / height), or null when it varies (arcade). */
    fun pictureAspectRatio(): Float? = scalingProfile?.aspectRatio

    /** The look around the picture: Off, Glow+, or a shell colour (see [GameShellSkin]). */
    fun getLook(): StateFlow<Int> = lookState

    /** Next look for this game: Off, Glow+, Teal, ...; applies at once and is remembered for the game. */
    fun toggleImmersive() {
        val count = lookCount()
        val next = (lookState.value + 1) % count
        lookState.value = next
        val glow = GameShellSkin.isGlow(next)
        immersiveState.value = glow
        retroGameView.retroGameView?.immersivePlus = next == GameShellSkin.GLOW_PLUS
        retroGameView.retroGameView?.immersiveModeEnabled = glow
        GameShellSkin.save(appContext, game, next)
        overlayCardState.value =
            OverlayCard(
                appContext.getString(R.string.game_overlay_skin_title, next + 1, count),
                appContext.getString(GameShellSkin.nameRes(next)),
                next,
                count,
                swatch = GameShellSkin.shellFor(next)?.color,
            )
    }

    /** Opens the in-game menu, the same one as the L1+R1 / menu shortcut. */
    fun openMenu() {
        if (loadingState.value) return
        sideEffects.showMenu(tilt, inputs)
    }

    /** A card in the middle of the game ("Filter 3 · CRT") with the position in the list. */
    data class OverlayCard(
        val title: String,
        val value: String,
        val index: Int,
        val count: Int,
        val id: Long = System.nanoTime(),
        val hint: String? = null,
        // A small colour sample next to the value (skins).
        val swatch: Long? = null,
    )

    private val overlayCardState = MutableStateFlow<OverlayCard?>(null)

    /** A message in the same card ("Auto save · State resumed"), with no position bars. */
    fun showCard(
        title: String,
        value: String,
    ) {
        overlayCardState.value = OverlayCard(title, value, 0, 0)
    }

    fun getOverlayCards(): Flow<OverlayCard?> = overlayCardState

    private val displayOptions = GameDisplayOptions(sharedPreferences, system.id, game.settingsKey())

    // Null until the game view exists, or when an HD mode shader (not in the list) is active.
    private val filterState = MutableStateFlow<GameDisplayOptions.Filter?>(null)

    fun getFilter(): Flow<GameDisplayOptions.Filter?> = filterState

    /** The filter's number on the button: its place in this system's list. */
    fun filterNumber(filter: GameDisplayOptions.Filter): Int = displayOptions.filters().indexOf(filter) + 1

    fun cycleFilter() {
        val gameView = retroGameView.retroGameView ?: return
        val filters = displayOptions.filters()
        val next = filters[(filters.indexOf(filterState.value) + 1) % filters.size]
        gameView.shader = next.shaderFor(system.id)
        filterState.value = next
        displayOptions.saveFilter(next)
        overlayCardState.value =
            OverlayCard(
                appContext.getString(R.string.game_overlay_filter_title, filters.indexOf(next) + 1),
                appContext.getString(next.labelRes),
                filters.indexOf(next),
                filters.size,
            )
    }

    init {
        // Before the scaling profile: a single-screen DS game has a different picture size.
        DsSingleScreen.start(appContext, system.id, systemCoreConfig)
    }

    private val staticProfile = GameDisplayOptions.profileFor(system.id, game.fileName)
    private val fillTrim = GameDisplayOptions.fillTrim(system.id, game.fileName)

    // Known in advance for consoles; reported by the core for arcade and DOS.
    // Sizes come from the core while the game runs (crop/overscan, screen layouts, rotation and
    // resolution changes all stay right); the fixed per-system size is only the first guess.
    // Settings > Advanced > "Picture size from the emulator" off: fixed sizes only (failsafe).
    // The DS keeps its fixed size: our single-screen mode crops what the core sends.
    // DS side by side is twice as wide, so it takes the core's size (and shape) too.
    private val isDs = system.id == com.swordfish.lemuroid.lib.library.SystemID.NDS
    private val coreSizeSetting =
        com.swordfish.lemuroid.lib.preferences.SharedPreferencesHelper.getSharedPreferences(appContext)
            .getBoolean(CORE_PICTURE_SIZE_KEY, true)

    // Read each time: the DS layout can change from the game menu while playing.
    private val useCoreSize: Boolean
        get() = coreSizeSetting && (!isDs || DsSingleScreen.isSideBySide(appContext, systemCoreConfig))

    private val scalingProfile: GameDisplayOptions.Companion.Profile?
        get() =
            when {
                staticProfile == null -> runtimeProfile.value
                useCoreSize -> runtimeProfile.value ?: staticProfile
                else -> staticProfile
            }

    // Every system now: arcade and DOS get their size from the core.
    // No shortcut when there's nothing to switch between (3D systems on a phone).
    fun isScalingSupported(): Boolean = scalingModes.size > 1

    /** Whether the picture fills its viewport exactly (Stretch, and Pixel-perfect once sized). */
    fun fillsViewport(scaling: GameDisplayOptions.Scaling): Boolean =
        scaling == GameDisplayOptions.Scaling.STRETCH ||
            (scaling == GameDisplayOptions.Scaling.PIXEL_PERFECT && scalingProfile?.baseWidth != null)

    // Stretch only looks right on 4:3-ish screens (e.g. Retroid Pocket Classic); on phones and
    // widescreen devices it would pull the picture far out of shape, so it isn't offered there.
    // 3D systems draw at their own (often raised) size, so Pixel perfect only meant a small 1x
    // picture: they get Fine integer, plus Fullscreen (Stretch) on 4:3-ish screens only, like
    // every other system (owner, 2026-12-23).
    private val threeD =
        system.id in
            setOf(SystemID.PS2, SystemID.GC, SystemID.N64, SystemID.PSP, SystemID.NINTENDO_3DS)

    private val scalingModes =
        if (threeD) {
            listOfNotNull(
                GameDisplayOptions.Scaling.FINE_INTEGER,
                GameDisplayOptions.Scaling.STRETCH.takeIf { GameShortcutsSetting.defaultNested(appContext) },
            )
        } else {
            scalingModes2D()
        }

    private fun scalingModes2D() =
        GameDisplayOptions.Scaling.values().filter {
            // Fit and Integer aren't offered (owner, 2026-11-18): Fine integer covers both. Fit is
            // still used inside for games without a fixed picture size (most arcade, DOS).
            it != GameDisplayOptions.Scaling.FIT &&
                it != GameDisplayOptions.Scaling.INTEGER &&
                (it != GameDisplayOptions.Scaling.STRETCH || GameShortcutsSetting.defaultNested(appContext)) &&
                // Fill (crop) on near-square screens, for systems with known overscan (owner, 2026-12-16).
                (
                    it != GameDisplayOptions.Scaling.FILL ||
                        (GameShortcutsSetting.defaultNested(appContext) && fillTrim != null)
                )
        }

    private val scalingState =
        MutableStateFlow(
            displayOptions.savedScaling().takeIf { it in scalingModes } ?: GameDisplayOptions.Scaling.FINE_INTEGER,
        )

    fun getScaling(): StateFlow<GameDisplayOptions.Scaling> = scalingState

    /**
     * True when Fine integer gives exactly the Pixel-perfect picture for this game on this screen
     * (often GBA on the Retroid Pocket Classic). Then only Pixel perfect is offered (owner, 2026-11-25).
     */
    @Volatile
    private var fineSameAsPixelPerfect = false

    private fun offeredScalings(): List<GameDisplayOptions.Scaling> =
        if (fineSameAsPixelPerfect && GameDisplayOptions.Scaling.PIXEL_PERFECT in scalingModes) {
            scalingModes - GameDisplayOptions.Scaling.FINE_INTEGER
        } else {
            scalingModes
        }

    /** Position of a scaling mode among the ones offered here, from 1 (shown on the shortcut). */
    fun scalingNumber(scaling: GameDisplayOptions.Scaling): Int = offeredScalings().indexOf(scaling).coerceAtLeast(0) + 1

    fun cycleScaling() {
        val modes = offeredScalings()
        val next = modes[(modes.indexOf(scalingState.value) + 1) % modes.size]
        scalingState.value = next
        displayOptions.saveScaling(next)
        overlayCardState.value =
            OverlayCard(
                appContext.getString(R.string.game_overlay_scaling_title, modes.indexOf(next) + 1),
                appContext.getString(next.labelRes),
                modes.indexOf(next),
                modes.size,
            )
    }

    /** Viewport for the current scaling, from the area the layout gives the game (in pixels). */
    fun computeScaledViewport(
        scaling: GameDisplayOptions.Scaling,
        alignment: com.swordfish.libretrodroid.ViewportAlignment,
        viewWidth: Float,
        viewHeight: Float,
        area: android.graphics.RectF,
    ): android.graphics.RectF {
        fun viewport(mode: GameDisplayOptions.Scaling) =
            GameDisplayOptions.computeViewport(
                mode,
                scalingProfile,
                fillTrim,
                alignment,
                viewWidth,
                viewHeight,
                area.left,
                area.top,
                area.right,
                area.bottom,
            )
        val fine = viewport(GameDisplayOptions.Scaling.FINE_INTEGER)
        val perfect = viewport(GameDisplayOptions.Scaling.PIXEL_PERFECT)
        val same =
            scalingProfile?.baseWidth != null &&
                kotlin.math.abs(fine.width() - perfect.width()) * viewWidth < 1.5f &&
                kotlin.math.abs(fine.height() - perfect.height()) * viewHeight < 1.5f
        if (same != fineSameAsPixelPerfect) fineSameAsPixelPerfect = same
        if (same && scaling == GameDisplayOptions.Scaling.FINE_INTEGER) {
            // Shown as Pixel perfect (identical picture); not saved, another screen may differ.
            viewModelScope.launch { scalingState.value = GameDisplayOptions.Scaling.PIXEL_PERFECT }
            return perfect
        }
        return viewport(scaling)
    }

    init {
        // Applies the filter remembered for this system (or reads the one from Settings) once the
        // game view exists.
        viewModelScope.launch {
            val gameView = retroGameView.retroGameViewFlow()
            val saved = displayOptions.savedFilter()
            if (saved != null) {
                gameView.shader = saved.shaderFor(system.id)
                filterState.value = saved
            } else {
                val fromSettings = GameDisplayOptions.Filter.fromShader(gameView.shader)
                // No LCD outside GB/GBC/GBA: Sharp instead.
                if (fromSettings != null && fromSettings !in displayOptions.filters()) {
                    gameView.shader = GameDisplayOptions.Filter.SHARP.shaderFor(system.id)
                    filterState.value = GameDisplayOptions.Filter.SHARP
                } else {
                    filterState.value = fromSettings
                }
            }
            // Glow follows the look (an arcade game saved with a colour falls back to Glow).
            gameView.immersivePlus = lookState.value == GameShellSkin.GLOW_PLUS
            gameView.immersiveModeEnabled = GameShellSkin.isGlow(lookState.value)
            // Starts muted if this game was left muted last time.
            applyAudio()
        }
    }

    /** Save from the menu: same as before, plus the "Saved to State N" card. */
    suspend fun saveSlotFromMenu(index: Int) {
        saveSlot(index)
        val slots = runCatching { statesManager.getSavedSlotsInfo(game, systemCoreConfig.coreID).size }.getOrDefault(4)
        overlayCardState.value =
            OverlayCard(
                appContext.getString(R.string.game_overlay_saved_title),
                appContext.getString(R.string.game_overlay_state_number, index + 1),
                index,
                slots,
            )
    }

    @Volatile
    private var quickSaveInProgress = false

    /**
     * Saves a state into the first empty slot, or over the oldest one when all four are used.
     * Runs in the background without the loading state, so the game screen and its buttons stay put.
     */
    fun quickSaveToNextSlot() {
        // The Select+R1 combo also lands here on systems without save states (bug hunt 2026-11-27).
        if (!areStatesSupported() || loadingState.value || quickSaveInProgress) return
        // No manual save while the game auto-saves (button and combo): say so instead (owner, 2026-12-07).
        if (isAutoSaveBusy()) {
            showCard(appContext.getString(R.string.game_card_auto_save_title), appContext.getString(R.string.game_card_auto_save_busy))
            return
        }
        quickSaveInProgress = true
        viewModelScope.launch {
            try {
                val slots = statesManager.getSavedSlotsInfo(game, systemCoreConfig.coreID)
                if (slots.isEmpty()) return@launch
                val index =
                    slots.indexOfFirst { !it.exists }
                        .takeIf { it >= 0 }
                        ?: slots.indices.minBy { slots[it].date }
                // Only claim "Saved" when something was saved.
                if (!saves.saveSlot(index)) return@launch
                // Same card as filter/scaling: "Saved to" / "State 3", with the slot highlighted.
                overlayCardState.value =
                    OverlayCard(
                        appContext.getString(R.string.game_overlay_saved_title),
                        appContext.getString(R.string.game_overlay_state_number, index + 1),
                        index,
                        slots.size,
                    )
            } catch (e: Throwable) {
                Timber.e(e, "Quick save failed")
            } finally {
                quickSaveInProgress = false
            }
        }
    }

    suspend fun reset() =
        withLoading {
            try {
                delay(appContext.longAnimationDuration().toLong())
                retroGameView.retroGameViewFlow().reset()
            } catch (e: Throwable) {
                Timber.e(e, "Error in reset")
            }
        }

    /** Quit (menu, Back): saves where you are, then closes. */
    fun requestFinish() = leaveGame(useEmulationThread = true)

    /**
     * Closes the game after it was left with Home (home screen mode). The game view is already
     * paused, so the save is captured without the emulation thread, like a background save.
     */
    fun requestFinishFromBackground() = leaveGame(useEmulationThread = false)

    // Main thread only.
    private var leaving = false

    /**
     * Save, then close, and always close (owner, 2026-12-29: a PS2 game never quit). Every step has a
     * time limit; past it the game closes anyway and the last good save stays, because a save file is
     * only replaced once the new one is complete. Before, a quit was ignored for good when an earlier
     * one came while the game was still loading, and the game kept running while it was saved.
     */
    @OptIn(kotlinx.coroutines.DelicateCoroutinesApi::class)
    private fun leaveGame(useEmulationThread: Boolean) {
        if (leaving) return
        leaving = true
        viewModelScope.launch {
            val steps = mutableListOf<String>()
            val startedAt = android.os.SystemClock.uptimeMillis()
            var failed = false

            suspend fun <T> step(
                name: String,
                limitMillis: Long,
                work: suspend () -> T,
            ): T? {
                val stepStart = android.os.SystemClock.uptimeMillis()
                // Not a child of this coroutine: a stuck emulator call can't be cancelled, only left behind.
                val job = GlobalScope.async(Dispatchers.IO) { runCatching { work() } }
                val result = withTimeoutOrNull(limitMillis) { job.await() }
                val error = result?.exceptionOrNull()
                if (result == null || error != null) failed = true
                val outcome = if (result == null) "gave up" else error?.toString() ?: "ok"
                steps += "$name: ${android.os.SystemClock.uptimeMillis() - stepStart} ms, $outcome"
                return result?.getOrNull()
            }

            // A save or load in progress finishes first.
            if (loadingState.value) step("Wait for a save or load", QUIT_BUSY_LIMIT_MILLIS) { loadingState.first { !it } }
            loadingState.value = true
            // A quick save or timed auto-save runs without the loading dots: closing now would lose it.
            if (quickSaveInProgress || autoSaving) {
                step("Wait for a save in the background", QUIT_BUSY_LIMIT_MILLIS) {
                    while (quickSaveInProgress || autoSaving) delay(50)
                }
            }

            val snapshot = step("Take the save", QUIT_CAPTURE_LIMIT_MILLIS) { snapshotToKeep(useEmulationThread) }
            if (snapshot != null) {
                // Nothing played from here on would be kept: stop the game, which also frees the CPU.
                // Between two frames (on the emulator's thread), never in the middle of one.
                if (useEmulationThread) retroGameView.retroGameView?.let { view -> view.queueEvent { view.setUserPaused(true) } }
                // Leaving: the Resume save, no picture (owner, 2026-12-24).
                step("Write the save (${(snapshot.autoSave?.state?.size ?: 0) / 1024} KB)", QUIT_WRITE_LIMIT_MILLIS) {
                    saves.writeSaveSnapshot(snapshot, resume = true)
                }
            }

            val total = android.os.SystemClock.uptimeMillis() - startedAt
            Timber.i("Leaving the game: %d ms, %s", total, steps)
            if (failed || total > QUIT_SLOW_MILLIS) {
                val details = listOf("Core: ${systemCoreConfig.coreID.coreDisplayName}", "Total: $total ms") + steps
                step("Log", QUIT_LOG_LIMIT_MILLIS) { com.swordfish.lemuroid.app.shared.CrashLog.writeSlowQuit(appContext, details) }
            }
            sideEffects.requestSuccessfulFinish()
        }
    }

    /**
     * What to save when leaving. Until the last save is back in the game, the game is only at its
     * start screen: saving that would replace the player's progress, so nothing new is saved.
     */
    private suspend fun snapshotToKeep(useEmulationThread: Boolean): GameViewModelSaves.SaveSnapshot? =
        if (restorePending) restoringStash else saves.captureSaveSnapshot(useEmulationThread)

    fun requestBackgroundSave() {
        if (loadingState.value) return
        GameService.schedule {
            saves.writeSaveSnapshot(snapshotToKeep(false), resume = true)
        }
    }

    /** When the touch controls last reported anything (a press, a release, a move). */
    @Volatile
    var lastTouchControlInputAt = 0L
        private set

    fun handleVirtualInputEvent(events: List<InputEvent>) {
        if (events.isNotEmpty()) {
            lastTouchControlInputAt = android.os.SystemClock.uptimeMillis()
            lastPlayerInputAt = lastTouchControlInputAt
        }
        touchControls.handleVirtualInputEvent(events)
    }

    override fun onCreate(owner: LifecycleOwner) {
        super.onCreate(owner)

        owner.lifecycle.addObserver(tilt)
        owner.lifecycle.addObserver(inputs)
        owner.lifecycle.addObserver(retroGameView)
        owner.lifecycle.addObserver(touchControls)
    }

    fun sendKeyEvent(
        keyCode: Int,
        event: KeyEvent,
    ): Boolean {
        lastPlayerInputAt = android.os.SystemClock.uptimeMillis()
        return inputs.sendKeyEvent(keyCode, event)
    }

    fun sendMotionEvent(event: MotionEvent): Boolean {
        lastPlayerInputAt = android.os.SystemClock.uptimeMillis()
        return inputs.sendMotionEvent(event)
    }

    // Arcade and DOS: read the picture size from the core while the game runs (it is only known
    // once the game has loaded, and a few games change it).
    init {
        if (staticProfile == null || coreSizeSetting) {
            viewModelScope.launch {
                while (true) {
                    delay(RUNTIME_SIZE_POLL_MILLIS)
                    val profile = runCatching { coreReportedProfile() }.getOrNull() ?: continue
                    if (profile != runtimeProfile.value) runtimeProfile.value = profile
                }
            }
        }
    }

    private fun coreReportedProfile(): GameDisplayOptions.Companion.Profile? {
        val width = com.swordfish.libretrodroid.LibretroDroid.getGameWidth()
        val height = com.swordfish.libretrodroid.LibretroDroid.getGameHeight()
        if (width <= 0 || height <= 0) return null
        // Consoles keep their usual shape (today's look); only the size in pixels comes from the
        // core. Arcade and DOS take the core's shape too.
        val aspect =
            staticProfile?.aspectRatio?.takeIf { !isDs }
                ?: com.swordfish.libretrodroid.LibretroDroid.getGameAspectRatio().takeIf { it > 0f }
                ?: (width.toFloat() / height)
        // A core that asks for a quarter turn (vertical arcade, Lynx, WonderSwan) is shown on its side.
        return if (com.swordfish.libretrodroid.LibretroDroid.getGameRotation() % 2 == 1) {
            GameDisplayOptions.Companion.Profile(width, 1f / aspect, height)
        } else {
            GameDisplayOptions.Companion.Profile(height, aspect, width)
        }
    }

    // Timed auto-save: every 5 minutes of play (game on screen, menu closed) into the regular
    // auto-save, the one also written when leaving the game. Skipped while nothing was pressed
    // since the last one; then it checks again every second. Each one flashes the save shortcut.
    @Volatile
    private var lastPlayerInputAt = 0L

    @Volatile
    private var gameResumed = false

    private val autoSaveFlashes = MutableStateFlow(0)

    /** A timed auto-save is being written, or its pulse is still showing (owner, 2026-12-07). */
    @Volatile
    private var autoSaving = false

    @Volatile
    private var autoSaveBusyUntil = 0L

    fun isAutoSaveBusy(): Boolean = autoSaving || android.os.SystemClock.uptimeMillis() < autoSaveBusyUntil

    /** Counts screenshots taken; the game screen flashes white on each (visual confirmation). */
    private val screenshotFlashes = MutableStateFlow(0)

    fun getScreenshotFlashes(): StateFlow<Int> = screenshotFlashes

    fun getAutoSaveFlashes(): StateFlow<Int> = autoSaveFlashes

    override fun onResume(owner: LifecycleOwner) {
        super.onResume(owner)
        gameResumed = true
    }

    override fun onPause(owner: LifecycleOwner) {
        super.onPause(owner)
        gameResumed = false
        // The game view drops a tap pause when the app is paused (menu, Home); so does the card.
        tapPausedState.value = false
    }

    init {
        viewModelScope.launch {
            var playedMillis = 0L
            var lastAutoSaveAt = 0L
            while (true) {
                delay(AUTO_SAVE_TICK_MILLIS)
                if (!gameResumed) continue
                // No regular picture grab: the Auto save takes its picture when it saves.
                // A load, save or restart just happened: start the interval again, so the game
                // doesn't auto-save (and flash) right after you load.
                if (loadingState.value || autoSaveTimerRestart) {
                    autoSaveTimerRestart = false
                    playedMillis = 0L
                    lastAutoSaveAt = android.os.SystemClock.uptimeMillis()
                    continue
                }
                playedMillis += AUTO_SAVE_TICK_MILLIS
                if (playedMillis < AutoSaveIntervalSetting.millis(appContext)) continue
                if (lastPlayerInputAt <= lastAutoSaveAt) continue
                try {
                    HiccupLog.note("auto-save")
                    autoSaving = true
                    val snapshot = saves.captureSaveSnapshot(true) ?: continue
                    // The timed save is the Auto save, with a picture taken right now.
                    saves.writeSaveSnapshot(snapshot, resume = false)
                    if (snapshot.autoSave != null) {
                        saves.takeAutoSavePreview()
                        autoSaveBusyUntil = android.os.SystemClock.uptimeMillis() + AUTO_SAVE_BUSY_MILLIS
                        autoSaveFlashes.value += 1
                    }
                } catch (e: Throwable) {
                    Timber.e(e, "Timed auto-save failed")
                } finally {
                    autoSaving = false
                }
                lastAutoSaveAt = android.os.SystemClock.uptimeMillis()
                playedMillis = 0L
            }
        }
    }

    companion object {
        private const val QUIT_BUSY_LIMIT_MILLIS = 8_000L
        private const val QUIT_CAPTURE_LIMIT_MILLIS = 6_000L
        private const val QUIT_WRITE_LIMIT_MILLIS = 15_000L
        private const val QUIT_LOG_LIMIT_MILLIS = 1_500L
        private const val QUIT_SLOW_MILLIS = 5_000L
        private const val COVER_LIMIT_MILLIS = 8_000L
        private const val COVER_AFTER_MILLIS = 50L
        private const val MUTE_NUDGE_REPEAT_MILLIS = 1_000L
        private val FAST_FORWARD_SPEEDS = listOf(1, 2)
        private const val AUTO_SAVE_TICK_MILLIS = 1_000L
        private const val RUNTIME_SIZE_POLL_MILLIS = 500L
        const val CORE_PICTURE_SIZE_KEY = "pref_key_core_picture_size"
        // Same length as the auto-save pulse on the save shortcut (AUTO_SAVE_FLASH_MILLIS).
        private const val AUTO_SAVE_BUSY_MILLIS = 3_000L
    }
}
