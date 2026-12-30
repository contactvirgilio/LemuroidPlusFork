package com.swordfish.lemuroid.app.shared.activity

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import com.swordfish.lemuroid.lib.library.DiscNames
import com.swordfish.lemuroid.lib.storage.DirectoriesManager
import timber.log.Timber
import java.io.File
import kotlin.concurrent.thread

/**
 * Play time records for the Activity tab, kept in a small text file in the app's private folder.
 *
 * The game process appends one line per stretch of play (from the game appearing on screen until
 * it's paused, the menu opens or the game is left); the library reads them back. Nothing leaves
 * the device.
 *
 * Line format: sessionId,gameId,systemId,endTimeMillis,durationMillis,fileName
 *
 * The file name was added on 2026-12-25: game ids are only row numbers in the library, and they
 * are handed out again when the library is rebuilt, so Prince of Persia (PS2) showed a Pokémon
 * game's 6 hours. Lines from before have no file name: they only count for the game that has
 * that id now if it's on the same system ([matches]).
 */
object PlayActivityLog {
    private const val FILE_NAME = "play_activity.csv"
    private const val MIN_DURATION_MS = 1_000L

    data class Entry(
        val sessionId: Long,
        val gameId: Int,
        val systemId: String,
        val endTime: Long,
        val duration: Long,
        val fileName: String? = null,
    ) {
        /** Whether this line was recorded for [game] (see the note on the line format). */
        fun matches(game: com.swordfish.lemuroid.lib.library.db.entity.Game): Boolean =
            systemId == game.systemId &&
                if (fileName != null) {
                    // Played disc by disc before the discs became one game.
                    fileName == game.fileName ||
                        (game.fileName.endsWith(".${DiscNames.PLAYLIST}") && DiscNames.playlistFor(fileName) == game.fileName)
                } else {
                    // An old line's id may be another game's by now; never for a game that wasn't played.
                    gameId == game.id && game.lastPlayedAt != null
                }
    }

    /**
     * Lemuroid/settings/play_activity.csv when the app can write there (kept after uninstalling),
     * otherwise the app's private folder. History recorded in the private folder is moved over
     * the first time the public folder is available.
     */
    private fun file(context: Context): File {
        val privateFile = File(context.applicationContext.filesDir, FILE_NAME)
        if (!DirectoriesManager.hasPublicStorageAccess(context)) return privateFile

        val folder = File(DirectoriesManager.getPublicRootDirectory(), "settings")
        if (!folder.isDirectory && !folder.mkdirs()) return privateFile
        val publicFile = File(folder, FILE_NAME)

        if (privateFile.isFile) {
            runCatching {
                publicFile.appendText(privateFile.readText())
                privateFile.delete()
            }.onFailure { Timber.e(it, "Cannot move play history") }
        }
        return publicFile
    }

    fun append(
        context: Context,
        sessionId: Long,
        gameId: Int,
        systemId: String,
        endTime: Long,
        duration: Long,
        fileName: String,
    ) {
        if (duration < MIN_DURATION_MS) return
        runCatching {
            synchronized(this) {
                file(context).appendText("$sessionId,$gameId,$systemId,$endTime,$duration,${fileName.replace('\n', ' ')}\n")
            }
        }.onFailure { Timber.e(it, "Cannot record play time") }
    }

    /**
     * The whole log, for the backup. Lines from before file names were kept get their game's name now:
     * its number means nothing on another device.
     */
    fun export(
        context: Context,
        games: List<com.swordfish.lemuroid.lib.library.db.entity.Game>,
    ): ByteArray {
        val file = file(context)
        if (!file.isFile) return ByteArray(0)
        val byId = games.associateBy { it.id }
        return file.readLines().mapNotNull { line ->
            val entry = parseLine(line) ?: return@mapNotNull null
            if (entry.fileName != null) return@mapNotNull line
            val game = byId[entry.gameId]?.takeIf { entry.matches(it) }
            // A line of five parts may end in a comma.
            if (game == null) line else line.split(',').take(5).joinToString(",") + "," + game.fileName.replace('\n', ' ')
        }.joinToString("") { "$it\n" }.toByteArray()
    }

    /** Adds the times of a backup that aren't there yet, so nothing counts twice. */
    fun import(
        context: Context,
        data: ByteArray,
    ): Int {
        val file = file(context)
        return synchronized(this) {
            val old = if (file.isFile) file.readLines().filter { it.isNotBlank() } else emptyList()
            val known = old.mapNotNull { parseLine(it)?.moment() }.toHashSet()
            val added =
                String(data).lines().filter { line ->
                    // Without a file name nobody knows whose time it is here.
                    val entry = parseLine(line)
                    entry?.fileName != null && known.add(entry.moment())
                }
            if (added.isNotEmpty()) {
                val temp = File(file.path + ".tmp")
                temp.writeText((old + added).sortedBy { parseLine(it)?.endTime ?: 0L }.joinToString("") { "$it\n" })
                if (!temp.renameTo(file)) throw java.io.IOException("Cannot write play history")
            }
            added.size
        }
    }

    /** What makes a line the same as another: nobody plays two games at once. */
    private fun Entry.moment() = Triple(sessionId, systemId, endTime)

    /** Hours in a log, in milliseconds. */
    fun totalOf(data: ByteArray): Long = String(data).lineSequence().sumOf { parseLine(it)?.duration ?: 0L }

    /** Total time played for one game, from every session in the log (0 when none). */
    fun totalFor(
        context: Context,
        game: com.swordfish.lemuroid.lib.library.db.entity.Game,
    ): Long = runCatching { readAll(context).filter { it.matches(game) }.sumOf { it.duration } }.getOrDefault(0L)

    // The file read once and kept until it changes (owner, 2026-12-26: Pixel read the whole history
    // each time the cursor moved to another game).
    @Volatile private var cached: Pair<String, List<Entry>>? = null

    fun readAll(context: Context): List<Entry> {
        val file = file(context)
        if (!file.exists()) return emptyList()
        val stamp = "${file.length()}:${file.lastModified()}"
        cached?.takeIf { it.first == stamp }?.let { return it.second }
        return parse(file).also { cached = stamp to it }
    }

    private fun parseLine(line: String): Entry? {
        // The file name is last and may hold commas itself.
        val parts = line.split(',', limit = 6)
        if (parts.size < 5) return null
        return Entry(
            sessionId = parts[0].toLongOrNull() ?: return null,
            gameId = parts[1].toIntOrNull() ?: return null,
            systemId = parts[2],
            endTime = parts[3].toLongOrNull() ?: return null,
            duration = parts[4].toLongOrNull() ?: return null,
            fileName = parts.getOrNull(5)?.takeIf { it.isNotEmpty() },
        )
    }

    private fun parse(file: java.io.File): List<Entry> {
        return runCatching {
            file.readLines().mapNotNull { parseLine(it) }
        }.getOrElse {
            Timber.e(it, "Cannot read play time")
            emptyList()
        }
    }
}

/**
 * Counts how long a game is actually on screen and writes it to [PlayActivityLog]: when it leaves
 * the screen, and every few minutes so a crash loses little (it lost everything since the last
 * pause). Main thread only.
 */
class PlayTimeTracker(
    private val context: Context,
    private val gameId: Int,
    private val systemId: String,
    private val fileName: String,
) {
    private val sessionId = System.currentTimeMillis()

    // Time since the device started: the clock being set during a game doesn't change the total.
    private var resumedAt: Long? = null
    private val handler = Handler(Looper.getMainLooper())
    private val checkpoint =
        object : Runnable {
            override fun run() {
                val start = resumedAt ?: return
                val now = SystemClock.elapsedRealtime()
                resumedAt = now
                val end = System.currentTimeMillis()
                // Not on the main thread: the game is running.
                thread(name = "play-time") { write(end, now - start) }
                handler.postDelayed(this, CHECKPOINT_MS)
            }
        }

    fun onGameVisible() {
        if (resumedAt != null) return
        resumedAt = SystemClock.elapsedRealtime()
        handler.postDelayed(checkpoint, CHECKPOINT_MS)
    }

    fun onGameHidden() {
        handler.removeCallbacks(checkpoint)
        val start = resumedAt ?: return
        resumedAt = null
        write(System.currentTimeMillis(), SystemClock.elapsedRealtime() - start)
    }

    private fun write(
        end: Long,
        duration: Long,
    ) = PlayActivityLog.append(context, sessionId, gameId, systemId, end, duration, fileName)

    private companion object {
        const val CHECKPOINT_MS = 5 * 60 * 1000L
    }
}
