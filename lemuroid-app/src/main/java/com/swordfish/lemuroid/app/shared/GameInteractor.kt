package com.swordfish.lemuroid.app.shared

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.swordfish.lemuroid.R
import com.swordfish.lemuroid.app.mobile.feature.shortcuts.ShortcutsGenerator
import com.swordfish.lemuroid.app.shared.game.GameLauncher
import com.swordfish.lemuroid.app.shared.main.BusyActivity
import com.swordfish.lemuroid.lib.library.db.RetrogradeDatabase
import com.swordfish.lemuroid.lib.library.db.entity.Game
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.launch

class GameInteractor(
    private val activity: BusyActivity,
    private val retrogradeDb: RetrogradeDatabase,
    private val useLeanback: Boolean,
    private val shortcutsGenerator: ShortcutsGenerator,
    private val gameLauncher: GameLauncher,
) {
    /**
     * Opens a game. It continues from the auto-save when "Resume where you left off" is on, or
     * always when [forceResume] (the Resume entry of the game's menu).
     */
    fun onGamePlay(
        game: Game,
        forceResume: Boolean = false,
    ) {
        if (!ensureNotBusy()) {
            return
        }
        if (!ensureNotificationsPermissionAvailable()) {
            return
        }
        val context = activity.activity()
        val autoResume =
            com.swordfish.lemuroid.lib.preferences.SharedPreferencesHelper.getSharedPreferences(context)
                .getBoolean(context.getString(com.swordfish.lemuroid.R.string.pref_key_autosave), true)
        gameLauncher.launchGameAsync(context, game, forceResume || autoResume, useLeanback)
    }

    fun onGameRestart(game: Game) {
        if (!ensureNotBusy()) {
            return
        }
        if (!ensureNotificationsPermissionAvailable()) {
            return
        }
        gameLauncher.launchGameAsync(activity.activity(), game, false, useLeanback)
    }

    fun onFavoriteToggle(
        game: Game,
        isFavorite: Boolean,
    ) {
        GlobalScope.launch {
            retrogradeDb.gameDao().update(game.copy(isFavorite = isFavorite))
        }
    }

    fun onCreateShortcut(game: Game) {
        GlobalScope.launch {
            shortcutsGenerator.pinShortcutForGame(game)
        }
    }

    fun supportShortcuts(): Boolean {
        return shortcutsGenerator.supportShortcuts()
    }

    private fun ensureNotificationsPermissionAvailable(): Boolean {
        // TVs show no notifications, so there is nothing to allow.
        if (useLeanback || com.swordfish.lemuroid.app.tv.shared.TVHelper.isTV(activity.activity()) || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            return true
        }

        val permissionResult =
            ContextCompat.checkSelfPermission(
                activity.activity(),
                Manifest.permission.POST_NOTIFICATIONS,
            )

        if (permissionResult == PackageManager.PERMISSION_GRANTED) {
            return true
        }

        // Our centre card, not Android's plain toast (owner, 2026-12-27: "an old Lemuroid pill").
        com.swordfish.lemuroid.app.shared.ui.CenterCards.showOrToast(
            activity.activity(),
            activity.activity().getString(R.string.game_card_wait_title),
            activity.activity().getString(R.string.game_interactor_notification_permission_required),
        )
        return false
    }

    private fun ensureNotBusy(): Boolean {
        if (activity.isBusy()) {
            com.swordfish.lemuroid.app.shared.ui.CenterCards.showOrToast(
                activity.activity(),
                activity.activity().getString(R.string.game_card_wait_title),
                activity.activity().getString(R.string.game_interactory_busy),
            )
            return false
        }
        return true
    }
}
