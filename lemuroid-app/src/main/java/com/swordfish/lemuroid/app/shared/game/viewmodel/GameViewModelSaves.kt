package com.swordfish.lemuroid.app.shared.game.viewmodel

import com.swordfish.lemuroid.app.shared.GameMenuContract
import android.content.Context
import android.graphics.Bitmap
import com.swordfish.lemuroid.R
import com.swordfish.lemuroid.app.mobile.feature.settings.SettingsManager
import com.swordfish.lemuroid.common.graphics.GraphicsUtils
import com.swordfish.lemuroid.common.graphics.takeScreenshot
import com.swordfish.lemuroid.lib.library.GameSystem
import com.swordfish.lemuroid.lib.library.SystemCoreConfig
import com.swordfish.lemuroid.lib.library.db.entity.Game
import com.swordfish.lemuroid.lib.saves.IncompatibleStateException
import com.swordfish.lemuroid.lib.saves.SaveState
import com.swordfish.lemuroid.lib.saves.SavesManager
import com.swordfish.lemuroid.lib.saves.StatesManager
import com.swordfish.lemuroid.lib.saves.StatesPreviewManager
import com.swordfish.libretrodroid.GLRetroView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import timber.log.Timber
import kotlin.math.roundToInt

class GameViewModelSaves(
    private val appContext: Context,
    private val system: GameSystem,
    private val game: Game,
    private val systemCoreConfig: SystemCoreConfig,
    private val retroGameView: GameViewModelRetroGameView,
    private val settingsManager: SettingsManager,
    private val savesManager: SavesManager,
    private val statesManager: StatesManager,
    private val statesPreviewManager: StatesPreviewManager,
    private val sideEffects: GameViewModelSideEffects,
) {
    private var currentQuickSave: SaveState? = null

    data class SaveSnapshot(
        val sram: ByteArray,
        val autoSave: SaveState?,
    )

    /** False when the core gave no state (nothing was saved). */
    suspend fun saveSlot(index: Int): Boolean {
        val state = getCurrentSaveState() ?: return false
        statesManager.setSlotSave(game, state, systemCoreConfig.coreID, index)
        runCatching {
            takeScreenshotPreview(index)
        }
        return true
    }

    /** Picture for the auto-save (shown in the Load menu); only while the game is on screen. */
    /** Picture for the timed Auto save, taken right after it (owner, 2026-12-24). */
    suspend fun takeAutoSavePreview() {
        runCatching { takeScreenshotPreview(GameMenuContract.AUTO_SLOT) }
    }

    /** True when the slot was loaded (failures show their own card). */
    suspend fun loadSlot(index: Int): Boolean {
        try {
            val saveState =
                if (index == GameMenuContract.AUTO_SLOT) {
                    // The timed Auto save (the Resume save isn't in the Load menu).
                    statesManager.getAutoSave(game, systemCoreConfig.coreID)
                } else {
                    statesManager.getSlotSave(game, systemCoreConfig.coreID, index)
                }
            saveState?.let {
                // Wait until the game is running again (the menu pauses it), then load, retrying a
                // few times like the resume does. ARMSX2 (PS2) loads on its own CPU thread and ignored
                // a load sent while the game was still paused (owner, 2026-12-18).
                withTimeoutOrNull(3_000) { retroGameView.waitGLEvent<GLRetroView.GLRetroEvents.FrameRendered>() }
                val loaded =
                    withContext(Dispatchers.IO) {
                        restoreQuickSave(it)
                    }

                if (loaded) watchForBlackScreen("slot ${if (index == GameMenuContract.AUTO_SLOT) "auto" else index.toString()}")
                if (!loaded) {
                    sideEffects.showCard(
                        appContext.getString(R.string.game_card_load_title),
                        appContext.getString(R.string.game_card_load_failed),
                    )
                }
                return loaded
            }
            return false
        } catch (e: Throwable) {
            val errorMessageId =
                when (e) {
                    is IncompatibleStateException -> R.string.game_card_load_incompatible
                    else -> R.string.game_card_load_failed
                }
            sideEffects.showCard(
                appContext.getString(R.string.game_card_load_title),
                appContext.getString(errorMessageId),
            )
            return false
        }
    }

    suspend fun captureSaveSnapshot(useEmulationThread: Boolean): SaveSnapshot? {
        val retroGameView = retroGameView.retroGameView ?: return null
        val sramState = retroGameView.serializeSRAM(useEmulationThread)
        val autoSaveState = if (isAutoSaveEnabled()) getCurrentSaveState(useEmulationThread) else null
        return SaveSnapshot(sramState, autoSaveState)
    }

    /**
     * [resume] true (leaving the game: menu Quit, Home, lock): the state goes to the Resume save, no
     * picture. false (the timed auto-save): the Auto save, whose picture the caller takes right after.
     */
    suspend fun writeSaveSnapshot(
        snapshot: SaveSnapshot?,
        resume: Boolean = true,
    ) {
        if (snapshot == null) return
        Timber.i(
            "GameViewModelSaves.write game=%s core=%s writingSram=%s writingAutoSave=%s",
            game.id,
            systemCoreConfig.coreID,
            true,
            snapshot.autoSave != null,
        )
        savesManager.setSaveRAM(game, snapshot.sram)
        snapshot.autoSave?.let {
            if (resume) {
                statesManager.setResumeSave(game, systemCoreConfig.coreID, it)
            } else {
                statesManager.setAutoSave(game, systemCoreConfig.coreID, it)
                // The old picture no longer matches; the timer takes a new one right after.
                runCatching { statesPreviewManager.deletePreviewForSlot(game, systemCoreConfig.coreID, GameMenuContract.AUTO_SLOT) }
            }
        }
    }

    /**
     * Arcade games: keep the game's own button names (e.g. "Attack", "Jump") for the button mapping
     * list. Read once the first frame is drawn, when the core has reported them.
     */
    suspend fun captureButtonNames(onButtons: (List<Int>) -> Unit) {
        val mappingId = com.swordfish.lemuroid.app.shared.input.ButtonMapping
        if (!mappingId.showsButtonNames(system.id.dbname)) return
        // Names from an earlier run: the pad is reduced straight away.
        mappingId.buttonNames(appContext, game.fileName).takeIf { it.isNotEmpty() }?.let { onButtons(mappingId.usedFireButtons(it)) }
        runCatching {
            retroGameView.waitGLEvent<GLRetroView.GLRetroEvents.FrameRendered>()
            val view = retroGameView.retroGameView ?: return
            val names =
                view.getInputDescriptors()
                    .mapNotNull { (id, name) ->
                        val key = mappingId.RETROPAD_TO_KEYCODE[id] ?: return@mapNotNull null
                        // "P1 Attack" / "Player 1 Attack" -> "Attack".
                        val clean = name.replace(Regex("^(P1|Player ?1)\\s+", RegexOption.IGNORE_CASE), "").trim()
                        if (clean.isEmpty()) null else key to clean
                    }.toMap()
            val named =
                mappingId.applyArcadeTable(appContext, game.fileName, mappingId.applyNeoGeoTable(appContext, game.fileName, names))
            if (named.isNotEmpty()) {
                mappingId.saveButtonNames(appContext, game.fileName, named)
                onButtons(mappingId.usedFireButtons(named))
            }
        }.onFailure { Timber.e(it, "Cannot read button names") }
    }

    // On some cores unserialize fails with no reason. So we need to try multiple times.
    suspend fun restoreAutoSaveAsync(saveState: SaveState) {
        // PPSSPP and Mupen64 initialize some state while rendering the first frame, so we have to wait before restoring
        // the autosave. Do not change thread here. Stick to the GL one to avoid issues with PPSSPP.
        if (!isAutoSaveEnabled()) return

        try {
            retroGameView.waitGLEvent<GLRetroView.GLRetroEvents.FrameRendered>()
            if (restoreQuickSave(saveState)) {
                watchForBlackScreen("resume")
                // Just "Resuming" (owner, 2026-11-23).
                sideEffects.showCard("", appContext.getString(R.string.game_card_auto_save_resumed))
            }
        } catch (e: Throwable) {
            Timber.e(e, "Error while loading auto-save")
        }
    }

    private fun getCurrentSaveState(useEmulationThread: Boolean = true): SaveState? {
        val retroGameView = retroGameView.retroGameView ?: return null
        val currentDisk =
            if (system.hasMultiDiskSupport) {
                retroGameView.getCurrentDisk(useEmulationThread)
            } else {
                0
            }
        return SaveState(
            retroGameView.serializeState(useEmulationThread),
            SaveState.Metadata(currentDisk, systemCoreConfig.statesVersion),
        )
    }

    private suspend fun isAutoSaveEnabled(): Boolean {
        // Always on (owner, 2026-11-19): saving costs the player nothing. The setting now only
        // decides whether games resume from it when opened (see GameInteractor.onGamePlay).
        return systemCoreConfig.statesSupported
    }

    /**
     * The game's own picture (no filter, no layout), refreshed every few seconds while playing, so
     * saves made after the game left the screen (Home, screen lock) still get a picture.
     */
    @Volatile
    private var lastRawFrame: Bitmap? = null

    /** Reads the game's own picture from the emulator (no filter). Null if the view isn't running. */
    /**
     * After a state load, checks the picture twice (2.5 s, then 3 s later). If both are black while
     * the game runs, a black screen log is written to Lemuroid/logs (owner, 2026-12-20). Loading
     * screens and fades can be black too, hence two looks.
     */
    @OptIn(kotlinx.coroutines.DelicateCoroutinesApi::class)
    private fun watchForBlackScreen(source: String) {
        kotlinx.coroutines.GlobalScope.launch(Dispatchers.Default) {
            runCatching {
                kotlinx.coroutines.delay(2_500)
                val first = captureRawFrame() ?: return@launch
                if (!isBlack(first)) return@launch
                kotlinx.coroutines.delay(3_000)
                val second = captureRawFrame() ?: return@launch
                if (!isBlack(second)) return@launch
                val variables =
                    retroGameView.retroGameView?.getVariables().orEmpty()
                        .filter { v ->
                            val key = v.key.orEmpty()
                            key.startsWith("lemuroidplus_") || key.contains("renderer", true) ||
                                key.contains("vu1", true) || key.contains("hw_download", true) ||
                                key.contains("upscale", true) || key.contains("resolution", true)
                        }
                        .map { "    ${it.key} = ${it.value}" }
                val details =
                    listOf(
                        "Loaded: $source",
                        "Core: ${systemCoreConfig.coreID.coreDisplayName}",
                        "Picture: ${second.width}x${second.height}, black at 2.5 s and 5.5 s after loading",
                        "Settings:",
                    ) + variables
                com.swordfish.lemuroid.app.shared.CrashLog.writeBlackScreen(appContext, details)
                Timber.w("Black screen after loading ($source)")
            }
        }
    }

    /** True when every sampled pixel is (almost) black. */
    private fun isBlack(frame: Bitmap): Boolean {
        val steps = 24
        for (y in 0 until steps) {
            for (x in 0 until steps) {
                val px = frame.getPixel(x * (frame.width - 1) / (steps - 1), y * (frame.height - 1) / (steps - 1))
                val r = (px shr 16) and 0xFF
                val g = (px shr 8) and 0xFF
                val b = px and 0xFF
                if (r > 12 || g > 12 || b > 12) return false
            }
        }
        return true
    }

    /**
     * The game's picture for saves: copied from the core's memory when the game draws in software
     * (no GPU read, so no dropped frame); 3D games drawn on the GPU fall back to captureRawFrame.
     */
    private suspend fun captureSaveFrame(): Bitmap? {
        val gameView = retroGameView.retroGameView ?: return null
        val software =
            withTimeoutOrNull(RAW_FRAME_TIMEOUT_MILLIS) {
                suspendCancellableCoroutine<Bitmap?> { cont ->
                    gameView.captureSoftwareFrame { bitmap -> if (cont.isActive) cont.resumeWith(Result.success(bitmap)) }
                }
            }
        if (software != null) {
            lastRawFrame = software
            return software
        }
        return captureRawFrame()
    }

    private suspend fun captureRawFrame(): Bitmap? {
        val gameView = retroGameView.retroGameView ?: return null
        val frame =
            withTimeoutOrNull(RAW_FRAME_TIMEOUT_MILLIS) {
                suspendCancellableCoroutine<Bitmap?> { cont ->
                    gameView.captureRawFrame { bitmap -> if (cont.isActive) cont.resumeWith(Result.success(bitmap)) }
                }
            }
        if (frame != null) lastRawFrame = frame
        return frame
    }

    // DS with one screen shown: the game's own picture has both screens, so use the screen capture.
    private fun rawFrameFits(): Boolean = !(system.id == com.swordfish.lemuroid.lib.library.SystemID.NDS && com.swordfish.lemuroid.app.shared.game.DsSingleScreen.active)

    /**
     * Save picture from the game's own pixels, enlarged with crisp square pixels (whole-number
     * enlargement, then a smooth shrink to the preview size) and the system's screen shape.
     */
    /**
     * "Take screenshot": the game's own picture (no filter), crisp and in the system's screen shape,
     * saved as Lemuroid/Screenshots/<ROM name> [SYSTEM].png over the previous one. False if it failed.
     */
    suspend fun saveScreenshot(): Boolean {
        val isDs = system.id == com.swordfish.lemuroid.lib.library.SystemID.NDS
        // DS: the game's own picture always has both screens, so it is used (and cut) even in one-screen mode.
        val frame = (if (rawFrameFits() || isDs) runCatching { captureSaveFrame() }.getOrNull() else null) ?: lastRawFrame ?: return false
        return withContext(Dispatchers.IO) {
            val picture =
                if (isDs) {
                    // Top screen only (owner, 2026-11-27): upper half when stacked, left half side by side.
                    val top =
                        if (frame.height >= frame.width) {
                            Bitmap.createBitmap(frame, 0, 0, frame.width, frame.height / 2)
                        } else {
                            Bitmap.createBitmap(frame, 0, 0, frame.width / 2, frame.height)
                        }
                    sharpPreview(top, SCREENSHOT_SIZE_DP, aspectOverride = 4f / 3f)
                } else {
                    sharpPreview(frame, SCREENSHOT_SIZE_DP)
                }
            com.swordfish.lemuroid.app.shared.screenshots.ScreenshotManager.saveScreenshot(appContext, game, picture)
        }
    }

    private fun sharpPreview(
        frame: Bitmap,
        sizeInDp: Float = StatesPreviewManager.PREVIEW_SIZE_DP,
        aspectOverride: Float? = null,
    ): Bitmap {
        val previewSize = GraphicsUtils.convertDpToPixel(sizeInDp, appContext).roundToInt().coerceAtLeast(16)
        val aspect =
            aspectOverride
                ?: GamePreviewCropper.aspectRatioFor(system.id)
                ?: if (frame.width >= frame.height) 4f / 3f else 3f / 4f
        val width: Int
        val height: Int
        if (aspect >= 1f) {
            width = previewSize
            height = (previewSize / aspect).roundToInt().coerceAtLeast(1)
        } else {
            height = previewSize
            width = (previewSize * aspect).roundToInt().coerceAtLeast(1)
        }
        val factor =
            maxOf(
                1,
                kotlin.math.ceil(maxOf(width.toFloat() / frame.width, height.toFloat() / frame.height)).toInt(),
            )
        val enlarged =
            if (factor == 1) frame else Bitmap.createScaledBitmap(frame, frame.width * factor, frame.height * factor, false)
        return Bitmap.createScaledBitmap(enlarged, width, height, true)
    }

    private suspend fun takeScreenshotPreview(index: Int) {
        // Preferred: the game's own picture, with no filter (owner, 2026-11-23).
        if (rawFrameFits()) {
            val frame = runCatching { captureSaveFrame() }.getOrNull()
            if (frame != null) {
                val preview = withContext(Dispatchers.Default) { sharpPreview(frame) }
                statesPreviewManager.setPreviewForSlot(game, preview, systemCoreConfig.coreID, index)
                return
            }
        }
        val gameView = retroGameView.retroGameView ?: return
        val sizeInDp = StatesPreviewManager.PREVIEW_SIZE_DP
        val previewSize = GraphicsUtils.convertDpToPixel(sizeInDp, appContext).roundToInt()

        // The view covers the whole screen; the game is only a part of it. Capture at a higher
        // resolution, then keep just the game picture.
        val viewport = gameView.viewport
        val viewportFraction = maxOf(viewport.width(), viewport.height()).coerceIn(0.1f, 1f)
        val captureSize = (previewSize / viewportFraction).roundToInt()
        // The capture sometimes comes back empty (the frame isn't ready): try again a few times.
        var captured: Bitmap? = null
        for (attempt in 0 until SCREENSHOT_ATTEMPTS) {
            captured = runCatching { gameView.takeScreenshot(captureSize, 3) }.getOrNull()
            if (captured != null) break
            kotlinx.coroutines.delay(SCREENSHOT_RETRY_MILLIS)
        }
        val screenshot =
            captured ?: run {
                Timber.w("Save-state picture: capture failed for slot %d", index)
                return
            }

        val preview =
            withContext(Dispatchers.Default) {
                val gameOnly =
                    runCatching {
                        GamePreviewCropper.crop(
                            screenshot,
                            viewport,
                            gameView.viewportAlignment,
                            // Stretched: the picture fills the viewport, so no shape to cut out.
                            if (gameView.stretch) null else GamePreviewCropper.aspectRatioFor(system.id),
                        )
                    }.getOrDefault(screenshot)
                val scale = previewSize.toFloat() / maxOf(gameOnly.width, gameOnly.height)
                if (scale < 1f) {
                    Bitmap.createScaledBitmap(
                        gameOnly,
                        (gameOnly.width * scale).roundToInt().coerceAtLeast(1),
                        (gameOnly.height * scale).roundToInt().coerceAtLeast(1),
                        true,
                    )
                } else {
                    gameOnly
                }
            }
        statesPreviewManager.setPreviewForSlot(game, preview, systemCoreConfig.coreID, index)
    }

    // Now that we wait for the first rendered frame this is probably no longer needed, but we'll keep it just to be sure
    private suspend fun restoreQuickSave(saveState: SaveState): Boolean {
        var times = 10

        switchDisk(saveState)
        while (!loadSaveState(saveState) && times > 0) {
            delay(200)
            times--
        }
        return times > 0
    }

    /**
     * The state's disc first. Dolphin takes a second of play to put the new one in, and a state
     * loaded before that would leave the drive empty.
     */
    private suspend fun switchDisk(saveState: SaveState) {
        if (system.id != com.swordfish.lemuroid.lib.library.SystemID.GC) return
        val view = retroGameView.retroGameView ?: return
        val disk = saveState.metadata.diskIndex
        if (view.getAvailableDisks() <= 1 || view.getCurrentDisk() == disk) return
        view.changeDisk(disk)
        delay(DISK_SWAP_MILLIS)
    }

    private fun loadSaveState(saveState: SaveState): Boolean {
        val retroGameView = retroGameView.retroGameView ?: return false

        if (systemCoreConfig.statesVersion != saveState.metadata.version) {
            throw IncompatibleStateException()
        }

        if (system.hasMultiDiskSupport &&
            retroGameView.getAvailableDisks() > 1 &&
            retroGameView.getCurrentDisk() != saveState.metadata.diskIndex
        ) {
            retroGameView.changeDisk(saveState.metadata.diskIndex)
        }

        return retroGameView.unserializeState(saveState.state)
    }

    fun saveQuickSave() {
        currentQuickSave = getCurrentSaveState()
        sideEffects.showCard(
            appContext.getString(R.string.game_card_quick_save_title),
            appContext.getString(R.string.game_card_quick_save_saved),
        )
    }

    fun loadQuickSave() {
        loadSaveState(currentQuickSave ?: return)
        sideEffects.showCard(
            appContext.getString(R.string.game_card_quick_save_title),
            appContext.getString(R.string.game_card_quick_save_loaded),
        )
    }
}

private const val SCREENSHOT_ATTEMPTS = 4
private const val DISK_SWAP_MILLIS = 2_000L
private const val RAW_FRAME_TIMEOUT_MILLIS = 600L

/** Size of the long side of a screenshot (big enough for the large picture in the List layout). */
private const val SCREENSHOT_SIZE_DP = 360f
private const val SCREENSHOT_RETRY_MILLIS = 150L
