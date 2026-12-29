package com.swordfish.lemuroid.app.shared

import android.content.Context
import com.swordfish.lemuroid.lib.preferences.SharedPreferencesHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Kids mode (owner, 2026-12-20, for his son's Retroid Pocket 5): the library becomes big tiles
 * of games from a few systems, games get a cut-down shortcut row and menu, and a grown-up unlocks
 * the full app from the home screen (hold the top-right corner, then answer a question).
 * Stored in the shared (multi-process) settings so the game process sees it too.
 */
object KidsMode {
    const val KEY = "pref_key_kids_mode"

    /** SNES, N64, Arcade (Neo Geo included), Mega Drive, PS1, PS2 and GameCube. */
    val SYSTEMS = setOf("snes", "n64", "fbneo", "mame2003plus", "md", "psx", "ps2", "gc")

    /** Apps the kids' Apps tab shows (owner, 2026-12-20): an allow-list, empty until a grown-up picks. */
    const val ALLOWED_APPS_KEY = "pref_key_kids_allowed_apps"

    fun allowedApps(context: Context): Set<String> =
        SharedPreferencesHelper.getSharedPreferences(context).getStringSet(ALLOWED_APPS_KEY, emptySet())?.toSet() ?: emptySet()

    fun setAllowed(
        context: Context,
        appId: String,
        allowed: Boolean,
    ) {
        val current = allowedApps(context).toMutableSet()
        if (allowed) current.add(appId) else current.remove(appId)
        SharedPreferencesHelper.getSharedPreferences(context).edit().putStringSet(ALLOWED_APPS_KEY, current).apply()
    }

    private val stateFlow = MutableStateFlow(false)
    val state: StateFlow<Boolean> = stateFlow

    fun isOn(context: Context): Boolean =
        SharedPreferencesHelper.getSharedPreferences(context).getBoolean(KEY, false).also { stateFlow.value = it }

    fun set(
        context: Context,
        on: Boolean,
    ) {
        SharedPreferencesHelper.getSharedPreferences(context).edit().putBoolean(KEY, on).apply()
        com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelStyleSetting.refresh(context)
        stateFlow.value = on
    }
}
