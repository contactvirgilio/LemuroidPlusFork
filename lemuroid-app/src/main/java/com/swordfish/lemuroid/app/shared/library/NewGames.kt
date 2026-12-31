package com.swordfish.lemuroid.app.shared.library

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import com.swordfish.lemuroid.lib.library.db.RetrogradeDatabase
import com.swordfish.lemuroid.lib.library.db.entity.Game
import com.swordfish.lemuroid.lib.preferences.SharedPreferencesHelper
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf

/**
 * Home's New games (owner, 2026-12-31): games a scan added after the first full scan of their folder,
 * newest first, until they are played or [DAYS] days old. Kept here: when each games folder's first
 * full scan was done. When a game was added is in the library itself ([Game.lastIndexedAt]).
 */
object NewGames {
    private const val FILE = "new_games"
    private const val KEY_READY = "ready"
    private const val DAYS = 14
    private const val DAY_MILLIS = 24L * 60 * 60 * 1000

    private val changes = MutableStateFlow(0)

    /**
     * Before this version nothing was kept: folders that have games already count as scanned by now.
     * On a new install there are none yet, so they wait for their first scan.
     */
    @Synchronized
    fun prepare(
        context: Context,
        database: RetrogradeDatabase,
    ) {
        if (prefs(context).getBoolean(KEY_READY, false)) return
        keep(context, database)
        prefs(context).edit().putBoolean(KEY_READY, true).apply()
    }

    /** After every scan that saw everything. */
    @Synchronized
    fun scanned(
        context: Context,
        database: RetrogradeDatabase,
    ) {
        keep(context, database)
        prefs(context).edit().putBoolean(KEY_READY, true).apply()
    }

    /** A folder without games (empty, or on an SD card that is out) still has its first scan to come. */
    private fun keep(
        context: Context,
        database: RetrogradeDatabase,
    ) {
        val prefs = prefs(context)
        val folders = folders(context)
        val editor = prefs.edit()
        // A folder no longer used starts again if it comes back.
        (prefs.all.keys - folders.toSet() - KEY_READY).forEach { editor.remove(it) }
        folders
            .filter { !prefs.contains(it) && database.gameDao().hasGamesIn(it) }
            .forEach { editor.putLong(it, System.currentTimeMillis()) }
        editor.apply()
        changes.value++
    }

    /** [days] says when a new day begins, so old ones go while the app is open. */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun games(
        context: Context,
        database: RetrogradeDatabase,
        days: Flow<Long>,
        limit: Int,
    ): Flow<List<Game>> =
        combine(changes, days) { _, _ -> since(context) }
            .flatMapLatest { since ->
                if (since.isEmpty()) return@flatMapLatest flowOf(emptyList())
                val first = since.first()
                val second = since.getOrNull(1) ?: first
                database.gameDao().selectNewGames(first.first, first.second, second.first, second.second, limit)
            }

    /** The folders whose first scan is done, and from when on a game in them is new. */
    private fun since(context: Context): List<Pair<String, Long>> {
        val oldest = System.currentTimeMillis() - DAYS * DAY_MILLIS
        val prefs = prefs(context)
        return folders(context).filter { prefs.contains(it) }.map { it to maxOf(prefs.getLong(it, 0), oldest) }
    }

    /** What the files of games folder 1 and 2 start with. */
    private fun folders(context: Context): List<String> {
        val legacy = SharedPreferencesHelper.getLegacySharedPreferences(context)
        return listOf(
            com.swordfish.lemuroid.lib.R.string.pref_key_extenral_folder,
            com.swordfish.lemuroid.lib.R.string.pref_key_extenral_folder_2,
        )
            .mapNotNull { legacy.getString(context.getString(it), null) }
            .filter { it.isNotBlank() }
            .mapNotNull { startOfFiles(Uri.parse(it)) }
            .distinct()
    }

    // Built as the scanner does, see StorageAccessFrameworkProvider.
    private fun startOfFiles(folder: Uri): String? =
        runCatching {
            val root = DocumentsContract.buildDocumentUriUsingTree(folder, DocumentsContract.getTreeDocumentId(folder)).toString()
            root.substring(0, root.indexOf(DOCUMENT) + DOCUMENT.length)
        }.getOrNull()

    private const val DOCUMENT = "/document/"

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
}
