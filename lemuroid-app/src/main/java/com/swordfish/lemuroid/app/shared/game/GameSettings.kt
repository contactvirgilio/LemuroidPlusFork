package com.swordfish.lemuroid.app.shared.game

import android.content.Context
import com.swordfish.lemuroid.lib.library.db.RetrogradeDatabase
import com.swordfish.lemuroid.lib.library.db.entity.Game
import com.swordfish.lemuroid.lib.preferences.SharedPreferencesHelper

/**
 * What is remembered for one game (filter, scaling, mute, look, a few emulator options) is kept under
 * its system and file name ([Game.settingsKey]). It was under the game's number in the library until
 * 2026-12-30: numbers are handed out again after a reinstall, so a game could get another's settings.
 */
object GameSettings {
    private val BY_NUMBER =
        listOf(
            Regex("""(.+_game_)(\d+)"""),
            Regex("""(pref_key_game_(?:muted|shell_skin|immersive)_)(\d+)"""),
        )

    private fun byNumber(key: String): MatchResult? = BY_NUMBER.firstNotNullOfOrNull { it.matchEntire(key) }

    /** A setting saved the old way: nobody can tell whose it is in a backup or after a reinstall. */
    fun isByNumber(key: String): Boolean = byNumber(key) != null

    /** Gives the settings saved the old way to their games, once; those of games long gone are dropped. */
    suspend fun moveOldOnes(
        context: Context,
        database: RetrogradeDatabase,
    ) {
        val preferences = SharedPreferencesHelper.getSharedPreferences(context)
        val old = preferences.all.mapNotNull { (key, value) -> byNumber(key)?.let { Triple(it, key, value) } }
        if (old.isEmpty()) return
        val games = database.gameDao().selectAll().associateBy { it.id }
        val editor = preferences.edit()
        old.forEach { (match, key, value) ->
            match.groupValues[2].toIntOrNull()?.let { games[it] }?.let { editor.putAny(match.groupValues[1] + it.settingsKey(), value) }
            editor.remove(key)
        }
        editor.apply()
    }

    /** The settings of [from] for [to] too (its discs became one game). */
    fun copy(
        context: Context,
        from: Game,
        to: Game,
    ) {
        val preferences = SharedPreferencesHelper.getSharedPreferences(context)
        val ending = "_${from.settingsKey()}"
        val own = preferences.all.filterKeys { it.endsWith(ending) }
        if (own.isEmpty()) return
        val editor = preferences.edit()
        own.forEach { (key, value) -> editor.putAny(key.removeSuffix(ending) + "_${to.settingsKey()}", value) }
        editor.apply()
    }

    private fun android.content.SharedPreferences.Editor.putAny(
        key: String,
        value: Any?,
    ) {
        when (value) {
            is Boolean -> putBoolean(key, value)
            is Int -> putInt(key, value)
            is Long -> putLong(key, value)
            is Float -> putFloat(key, value)
            is String -> putString(key, value)
        }
    }
}
