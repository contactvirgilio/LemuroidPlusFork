package com.swordfish.lemuroid.app.shared.game

import android.content.Context
import com.swordfish.lemuroid.lib.preferences.SharedPreferencesHelper

/** How often the timed Auto save runs while playing: 5, 10 (default), 15 or 30 minutes (owner, 2026-12-24). */
object AutoSaveIntervalSetting {
    const val KEY = "pref_key_auto_save_interval"
    const val DEFAULT = "10"
    val VALUES = listOf("5", "10", "15", "30")

    fun millis(context: Context): Long {
        val minutes =
            runCatching {
                SharedPreferencesHelper.getSharedPreferences(context.applicationContext).getString(KEY, DEFAULT)?.toLongOrNull()
            }.getOrNull() ?: DEFAULT.toLong()
        return minutes.coerceIn(1, 60) * 60_000L
    }
}
