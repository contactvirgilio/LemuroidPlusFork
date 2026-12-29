package com.swordfish.lemuroid.app.shared.game

import android.app.Activity
import android.content.Context
import com.swordfish.lemuroid.R
import com.swordfish.lemuroid.app.shared.launcher.HomeLauncher
import com.swordfish.lemuroid.app.shared.main.GameLaunchTaskHandler
import com.swordfish.lemuroid.app.shared.ui.CenterCards
import com.swordfish.lemuroid.lib.core.CoresSelection
import com.swordfish.lemuroid.lib.library.GameSystem
import com.swordfish.lemuroid.lib.library.Paprium
import com.swordfish.lemuroid.lib.library.db.entity.Game
import kotlinx.coroutines.DelicateCoroutinesApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class GameLauncher(
    private val coresSelection: CoresSelection,
    private val gameLaunchTaskHandler: GameLaunchTaskHandler,
) {
    @OptIn(DelicateCoroutinesApi::class)
    fun launchGameAsync(
        activity: Activity,
        game: Game,
        loadSave: Boolean,
        leanback: Boolean,
    ): Boolean {
        val appContext = activity.applicationContext
        val gameStillClosing = GameProcessLock.isHeldByAnotherProcess(appContext)

        // As home screen, a game left with Home closes in the background (saving first), which takes
        // a moment. Wait for it instead of asking to close it. Otherwise keep the usual message.
        if (gameStillClosing && !HomeLauncher.isDefaultHome(activity)) {
            askToSwitch(activity, game, loadSave, leanback)
            return false
        }
        if (launchInProgress) return true
        launchInProgress = true

        if (gameStillClosing) {
            CenterCards.showOrToast(
                activity,
                activity.getString(R.string.game_card_wait_title),
                activity.getString(R.string.game_card_closing_previous),
                CLOSING_CARD_MILLIS,
            )
        }

        GlobalScope.launch {
            try {
                if (gameStillClosing && !waitForPreviousGameToClose(appContext)) {
                    withContext(Dispatchers.Main) {
                        showAnotherGameRunning(activity)
                    }
                    return@launch
                }
                CenterCards.dismiss()
                startGame(activity, game, loadSave, leanback)
            } finally {
                launchInProgress = false
            }
        }

        return true
    }

    /**
     * A game is still open in the background (owner's mock, 2026-12-19): go back to it, or close
     * it (it saves first) and start the one tapped.
     */
    @OptIn(DelicateCoroutinesApi::class)
    private fun askToSwitch(
        activity: Activity,
        game: Game,
        loadSave: Boolean,
        leanback: Boolean,
    ) {
        if (!CenterCards.hostAttached) {
            showAnotherGameRunning(activity)
            return
        }
        val appContext = activity.applicationContext
        val running = RunningGame.name(appContext) ?: activity.getString(R.string.game_switch_unknown)
        CenterCards.ask(
            CenterCards.Choice(
                title = activity.getString(R.string.game_card_running_title),
                value = running,
                hint = activity.getString(R.string.game_switch_hint),
                secondary = activity.getString(R.string.game_switch_back),
                primary = activity.getString(R.string.game_switch_switch),
                onSecondary = {
                    if (!RunningGame.bringToFront(activity)) showAnotherGameRunning(activity)
                },
                onPrimary = onPrimary@{
                    if (launchInProgress) return@onPrimary
                    launchInProgress = true
                    RunningGame.requestClose(appContext)
                    CenterCards.showOrToast(
                        activity,
                        activity.getString(R.string.game_card_wait_title),
                        activity.getString(R.string.game_switch_closing, running),
                        SWITCH_TIMEOUT_MS,
                    )
                    GlobalScope.launch {
                        try {
                            if (!waitForPreviousGameToClose(appContext, SWITCH_TIMEOUT_MS)) {
                                withContext(Dispatchers.Main) { showAnotherGameRunning(activity) }
                                return@launch
                            }
                            CenterCards.dismiss()
                            startGame(activity, game, loadSave, leanback)
                        } finally {
                            launchInProgress = false
                        }
                    }
                },
            ),
        )
    }

    private fun showAnotherGameRunning(activity: Activity) {
        CenterCards.showOrToast(
            activity,
            activity.getString(R.string.game_card_running_title),
            activity.getString(R.string.game_card_running_value),
        )
    }

    private suspend fun waitForPreviousGameToClose(
        appContext: Context,
        timeoutMillis: Long = PREVIOUS_GAME_CLOSE_TIMEOUT_MS,
    ): Boolean {
        val deadline = System.currentTimeMillis() + timeoutMillis
        while (System.currentTimeMillis() < deadline) {
            delay(PREVIOUS_GAME_POLL_MS)
            if (!GameProcessLock.isHeldByAnotherProcess(appContext)) return true
        }
        return false
    }

    private suspend fun startGame(
        activity: Activity,
        game: Game,
        loadSave: Boolean,
        leanback: Boolean,
    ) {
        val system = GameSystem.findById(game.systemId)
        val coreConfig =
            if (Paprium.isPaprium(game)) {
                Paprium.CORE_CONFIG
            } else {
                coresSelection.getCoreConfigForSystem(system)
            }
        gameLaunchTaskHandler.handleGameStart(activity.applicationContext, game)
        // Pixel: let the cartridge finish dropping, or the disc spin up, first.
        delay(com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelGameStart.remaining())
        // As home screen, games run in their own task so Home goes back to the library.
        val ownTask = !leanback && HomeLauncher.isDefaultHome(activity)
        if (ownTask) pendingBackgroundWork = true
        BaseGameActivity.launchGame(activity, coreConfig, game, loadSave, leanback, ownTask)
    }

    companion object {
        /** A game was started in its own task; background work is rescheduled when the library returns. */
        @Volatile
        var pendingBackgroundWork = false

        @Volatile
        private var launchInProgress = false

        private const val PREVIOUS_GAME_CLOSE_TIMEOUT_MS = 8_000L
        private const val PREVIOUS_GAME_POLL_MS = 150L
        private const val CLOSING_CARD_MILLIS = 9_000L

        // A PS2 game's save state takes a few seconds to write.
        private const val SWITCH_TIMEOUT_MS = 20_000L
    }
}
