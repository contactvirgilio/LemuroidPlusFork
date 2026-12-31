package com.swordfish.lemuroid.metadata.libretrodb.db

import android.content.Context
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.swordfish.lemuroid.lib.library.SystemID
import com.swordfish.lemuroid.lib.library.UnsureDiscs
import com.swordfish.lemuroid.lib.storage.StorageFile
import timber.log.Timber

class LibretroDBManager(private val context: Context) {
    companion object {
        private const val DB_NAME = "libretro-db"
        private const val ARCADE_MAP_ASSET = "arcade_map.txt"
        private const val DISC_NAMES_ASSET = "disc_names.txt"
        private const val PSX_TITLES_ASSET = "psx_titles.txt"
        private const val NOCASE_INDEX_SQL =
            "CREATE INDEX IF NOT EXISTS lemuroidplus_games_romName_nocase ON games(romName COLLATE NOCASE)"
    }

    /**
     * Arcade romset file name (e.g. "sf2.zip") to title, from Cannoli's arcade_map.txt (GPL-3.0).
     * Titles starting with "." are BIOS/system sets, not games.
     */
    val arcadeTitles: Map<String, String> by lazy {
        runCatching {
            context.assets.open(ARCADE_MAP_ASSET).bufferedReader().useLines { lines ->
                lines.filter { '\t' in it }
                    .associate { line ->
                        val (fileName, title) = line.split('\t', limit = 2)
                        fileName.trim().lowercase() to title.trim()
                    }
            }
        }.getOrDefault(emptyMap())
    }

    /**
     * The systems that have a disc game of this title (DiscTitles.key), from the owner's lists and the
     * database (tools/disc_names.py). Read from the file each time: it is hardly ever needed.
     */
    fun systemsWithDisc(key: String): List<String> =
        if (key.length < 2) {
            emptyList()
        } else {
            runCatching {
                context.assets.open(DISC_NAMES_ASSET).bufferedReader().useLines { lines ->
                    lines.firstOrNull { it.startsWith(key) && it.getOrNull(key.length) == '\t' }
                }
            }.getOrNull()?.substringAfter('\t')?.split(' ').orEmpty()
        }

    fun answerForDisc(fileName: String): SystemID? = UnsureDiscs.answerFor(context, fileName)

    fun askAboutDisc(
        file: StorageFile,
        systems: List<SystemID>,
    ) = UnsureDiscs.ask(context, file.uri.toString(), file.name, systems)

    fun scanStarted() = UnsureDiscs.scanStarted()

    fun scanFinished(unread: Set<String>) = UnsureDiscs.scanFinished(context, unread)

    /** Titles of PS1 games by serial, for those the database doesn't have. */
    val morePsxTitles: Map<String, String> by lazy {
        runCatching {
            context.assets.open(PSX_TITLES_ASSET).bufferedReader().useLines { lines ->
                lines.filter { '\t' in it }.associate { it.substringBefore('\t') to it.substringAfter('\t') }
            }
        }.getOrDefault(emptyMap())
    }

    val dbInstance: LibretroDatabase by lazy {
        Room.databaseBuilder(context, LibretroDatabase::class.java, DB_NAME)
            .createFromAsset("libretro-db.sqlite")
            .fallbackToDestructiveMigration()
            .addCallback(
                object : RoomDatabase.Callback() {
                    // Looking a file name up ignoring letter case can't use the normal index and
                    // would read all ~100,000 entries for every new file. This index is built
                    // once (it is kept with the database) and makes those lookups instant.
                    override fun onOpen(db: SupportSQLiteDatabase) {
                        runCatching { db.execSQL(NOCASE_INDEX_SQL) }
                            .onFailure { Timber.e(it, "Cannot create the file name index") }
                    }
                },
            )
            .build()
    }
}
