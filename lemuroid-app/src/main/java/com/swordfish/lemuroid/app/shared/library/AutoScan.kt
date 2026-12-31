package com.swordfish.lemuroid.app.shared.library

import android.content.Context
import android.net.Uri
import android.os.Environment
import android.os.SystemClock
import android.provider.DocumentsContract
import android.system.Os
import android.system.OsConstants
import com.swordfish.lemuroid.R
import com.swordfish.lemuroid.app.shared.KidsMode
import com.swordfish.lemuroid.app.shared.backup.LibraryExtras
import com.swordfish.lemuroid.app.shared.game.GameProcessLock
import com.swordfish.lemuroid.app.shared.ui.CenterCards
import com.swordfish.lemuroid.lib.library.HiddenGamesStash
import com.swordfish.lemuroid.lib.library.LemuroidLibrary
import com.swordfish.lemuroid.lib.library.UnsureDiscs
import com.swordfish.lemuroid.lib.library.db.RetrogradeDatabase
import com.swordfish.lemuroid.lib.preferences.SharedPreferencesHelper
import com.swordfish.lemuroid.lib.storage.DirectoriesManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.io.File
import kotlin.coroutines.coroutineContext

/**
 * Finds new games by itself (owner, 2026-12-30). A little after the library comes up, the names and
 * sizes in the games folders are compared with those of the last scan, without reading any game. Only
 * when they differ does the normal scan run, and only added games are told (card A of the mock).
 *
 * It runs only while the library is on screen: starting a game cancels it, and as nothing was noted
 * down yet, the next time picks it up again. No notification and no busy sign.
 */
object AutoScan {
    /** A folder's contents: [content] for comparing with the last scan, [moving] also changes during a copy. */
    data class Look(val content: String, val moving: Long)

    suspend fun run(
        context: Context,
        library: LemuroidLibrary,
        database: RetrogradeDatabase,
    ) {
        delay(SETTLE_MILLIS)
        val last = lastLook
        if (last != null && SystemClock.elapsedRealtime() - last < GAP_MILLIS) return
        while (true) {
            val done =
                try {
                    lookAndScan(context, library, database)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Throwable) {
                    Timber.e(e, "Auto scan failed")
                    true
                }
            if (done) break
            delay(RETRY_MILLIS)
        }
        lastLook = SystemClock.elapsedRealtime()
    }

    /** False when it isn't a good moment: a game still closing, a scan under way, files still being copied. */
    private suspend fun lookAndScan(
        context: Context,
        library: LemuroidLibrary,
        database: RetrogradeDatabase,
    ): Boolean {
        if (!isOn(context) || KidsMode.state.value) return true
        if (withContext(Dispatchers.IO) { GameProcessLock.isHeldByAnotherProcess(context) }) return false
        if (PendingOperationsMonitor(context).isDirectoryScanInProgress().first()) return false

        val looks = look(context)
        if (!differs(context, looks)) return true
        delay(COPY_CHECK_MILLIS)
        if (look(context) != looks) return false

        val added = withContext(Dispatchers.IO) { scan(context, library, database, looks) }
        val toSort = UnsureDiscs.takeNew(context)
        if (added > 0 || toSort > 0) {
            // Never on top of a question or another message.
            while (CenterCards.choices.value != null || CenterCards.messages.value != null) delay(500)
            CenterCards.show(
                context.getString(R.string.auto_scan_card_title),
                found(context, added, toSort),
                CARD_MILLIS,
            )
        }
        return true
    }

    /** "2 new games", "1 disc to sort" or "2 new games · 1 to sort". */
    private fun found(
        context: Context,
        added: Int,
        toSort: Int,
    ): String {
        if (added == 0) return toSortText(context, toSort)
        val games = context.resources.getQuantityString(R.plurals.auto_scan_new_games, added, added)
        return if (toSort == 0) games else "$games · " + context.getString(R.string.auto_scan_to_sort_short, toSort)
    }

    private fun toSortText(
        context: Context,
        count: Int,
    ) = context.resources.getQuantityString(R.plurals.auto_scan_to_sort, count, count)

    /** After a scan by hand, which tells nothing else. */
    fun tellToSort(context: Context) {
        val count = UnsureDiscs.takeNew(context)
        if (count > 0) CenterCards.show(context.getString(R.string.auto_scan_card_title), toSortText(context, count), CARD_MILLIS)
    }

    /** How many games are new. Moved, renamed-folder and SD card games coming back don't count. */
    private suspend fun scan(
        context: Context,
        library: LemuroidLibrary,
        database: RetrogradeDatabase,
        looks: Map<String, Look>,
    ): Int {
        val systems = database.gameDao().selectSystems().toSet()
        // Kept over a scan cut short, so the games it already added are still told.
        val before =
            known ?: (gameNames(database) + HiddenGamesStash(context).uris().map { nameOf(it) }).also { known = it }

        var now = looks
        var merged = emptyList<DiscPlaylists.Merged>()
        val complete =
            library.indexLibrary(
                before = { if (DiscPlaylists.removeBroken(context, database)) now = look(context) },
                after = {
                    merged = DiscPlaylists.make(context, database)
                    if (merged.isNotEmpty()) now = look(context)
                },
            )
        if (!complete) return 0
        remember(context, now)
        NewGames.scanned(context, database)

        // Discs that were there already and became one game aren't a new game.
        val joined = merged.filter { set -> set.discs.any { it.lowercase() in before } }.map { it.playlist.lowercase() }
        val added = (gameNames(database) - before - joined.toSet()).size
        if (added > 0) LibraryExtras.applyPending(context, database)
        // Only a system seen for the first time can need an emulator that isn't there yet.
        if ((database.gameDao().selectSystems() - systems).isNotEmpty()) LibraryIndexScheduler.scheduleCoreUpdate(context)
        return added
    }

    fun isOn(context: Context): Boolean =
        SharedPreferencesHelper.getSharedPreferences(context)
            .getBoolean(context.getString(R.string.pref_key_auto_scan), true)

    private suspend fun gameNames(database: RetrogradeDatabase): Set<String> =
        database.gameDao().selectAll().map { nameOf(it.fileUri) }.toSet()

    private fun nameOf(uri: String): String = Uri.decode(uri).substringAfterLast('/').lowercase()

    private fun differs(
        context: Context,
        looks: Map<String, Look>,
    ): Boolean {
        val prefs = prefs(context)
        return looks.any { (folder, look) -> prefs.getString(folder, null) != look.content }
    }

    /**
     * After a finished scan, by hand too: what the folders looked like when it began. A folder that was
     * out is forgotten, so its games come back as soon as it does.
     */
    fun remember(
        context: Context,
        looks: Map<String, Look>,
    ) {
        val editor = prefs(context).edit().clear()
        looks.forEach { (folder, look) -> editor.putString(folder, look.content) }
        editor.apply()
        known = null
    }

    /** Only the folders that can be read now: without "All files access", or with the SD card out, none. */
    suspend fun look(context: Context): Map<String, Look> =
        withContext(Dispatchers.IO) {
            if (!DirectoriesManager.hasPublicStorageAccess(context)) return@withContext emptyMap()
            val legacy = SharedPreferencesHelper.getLegacySharedPreferences(context)
            listOf(
                com.swordfish.lemuroid.lib.R.string.pref_key_extenral_folder,
                com.swordfish.lemuroid.lib.R.string.pref_key_extenral_folder_2,
            )
                .mapNotNull { legacy.getString(context.getString(it), null) }
                .filter { it.isNotBlank() }
                .distinct()
                .mapNotNull { uri -> folderOf(uri)?.let { lookAt(it) }?.let { uri to it } }
                .toMap()
        }

    private fun folderOf(treeUri: String): File? {
        val uri = Uri.parse(treeUri)
        if (uri.authority != "com.android.externalstorage.documents") return null
        val id = runCatching { DocumentsContract.getTreeDocumentId(uri) }.getOrNull() ?: return null
        val volume = id.substringBefore(':', "")
        val root =
            when {
                volume.isEmpty() -> return null
                volume.equals("primary", ignoreCase = true) -> Environment.getExternalStorageDirectory()
                else -> File("/storage/$volume")
            }
        return File(root, id.substringAfter(':')).takeIf { it.isDirectory && it.canRead() }
    }

    /** Null when it can't be read through, or is empty (as an SD card not ready yet can look). */
    private suspend fun lookAt(folder: File): Look? {
        // Saves, states and screenshots change with every game.
        val own = DirectoriesManager.getPublicRootDirectory().path
        val pending = ArrayDeque(listOf(folder))
        var count = 0
        var content = 0L
        var moving = 0L
        while (pending.isNotEmpty()) {
            coroutineContext.ensureActive()
            val directory = pending.removeLast()
            val names = directory.list() ?: return null
            for (name in names) {
                if (name.startsWith(".") || isNotAGame(name)) continue
                val path = "${directory.path}/$name"
                if (path == own) continue
                // Gone since the folder was listed: the next look sees that.
                val stat = runCatching { Os.stat(path) }.getOrNull() ?: continue
                if (OsConstants.S_ISDIR(stat.st_mode)) {
                    pending.add(File(path))
                    continue
                }
                count++
                // Added up, so the order the files are listed in doesn't matter.
                val file = hash("$path|${stat.st_size}")
                content += file
                moving += file * 31 + stat.st_mtime
            }
        }
        return if (count == 0) null else Look("$RULES:$count:$content", moving)
    }

    /** Pictures and the like, and what emulators write next to a game: never a reason to scan. */
    private fun isNotAGame(name: String): Boolean {
        val extension = name.substringAfterLast('.', "").lowercase()
        return extension in OTHER_EXTENSIONS || extension in LemuroidLibrary.IGNORED_EXTENSIONS ||
            extension.startsWith("state")
    }

    private fun hash(text: String): Long {
        var value = -0x340d631b7bdddcdbL
        for (char in text) value = (value xor char.code.toLong()) * 0x100000001b3L
        return value
    }

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    @Volatile
    private var lastLook: Long? = null

    @Volatile
    private var known: Set<String>? = null

    private val OTHER_EXTENSIONS =
        setOf("srm", "sav", "rtc", "eep", "fla", "mpk", "mcr", "mcd", "auto", "bak", "log", "cfg", "tmp", "part", "crdownload", "db")

    private const val FILE = "auto_scan"

    /** Goes up when a scan does more than before, so everyone gets one: 2 = games on several discs,
     * 3 = small .bin games, 4 = discs of several systems in one folder. */
    private const val RULES = 4
    private const val SETTLE_MILLIS = 4_000L
    private const val GAP_MILLIS = 60_000L
    private const val RETRY_MILLIS = 30_000L
    private const val COPY_CHECK_MILLIS = 3_000L
    private const val CARD_MILLIS = 2_500L
}
