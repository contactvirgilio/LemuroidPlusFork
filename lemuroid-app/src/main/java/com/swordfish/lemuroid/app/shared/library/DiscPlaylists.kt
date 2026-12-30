package com.swordfish.lemuroid.app.shared.library

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import com.swordfish.lemuroid.app.mobile.feature.kids.KidsColors
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.CartridgeStyles
import com.swordfish.lemuroid.app.shared.game.GameSettings
import com.swordfish.lemuroid.app.shared.input.ButtonMapping
import com.swordfish.lemuroid.app.shared.screenshots.ScreenshotManager
import com.swordfish.lemuroid.lib.library.ArcadeFolders
import com.swordfish.lemuroid.lib.library.DiscNames
import com.swordfish.lemuroid.lib.library.SystemID
import com.swordfish.lemuroid.lib.library.db.RetrogradeDatabase
import com.swordfish.lemuroid.lib.library.db.entity.DataFile
import com.swordfish.lemuroid.lib.library.db.entity.Game
import com.swordfish.lemuroid.lib.storage.DirectoriesManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.io.File

/**
 * Games on several discs become one (owner, 2026-12-30): "Game (Disc 1).chd", "Game (Disc 2).chd" side
 * by side get a "Game.m3u" naming them, which the emulators read for changing discs.
 *
 * Done right after a scan, on the games it found, so their system is known. The entry of the disc
 * played last becomes the whole game's, so favourite, history and the game's own settings stay on it.
 * The game files are never touched, and a playlist someone else made is left as it is.
 */
object DiscPlaylists {
    /** File names of discs that became [playlist]. */
    class Merged(val discs: List<String>, val playlist: String)

    private class Disc(val game: Game, val file: File, val name: DiscNames.Disc)

    /** Before a scan: a playlist of ours whose discs aren't all there goes, so the others show again. */
    suspend fun removeBroken(
        context: Context,
        database: RetrogradeDatabase,
    ): Boolean =
        safely(false) {
            if (!DirectoriesManager.hasPublicStorageAccess(context)) return@safely false
            var removed = false
            database.gameDao().selectAll()
                .filter { it.systemId in EXTENSIONS && it.fileName.endsWith(".${DiscNames.PLAYLIST}", ignoreCase = true) }
                .mapNotNull { ArcadeFolders.directFileFor(Uri.parse(it.fileUri)) }
                .filter { isOurs(it) }
                .forEach { playlist ->
                    val there = playlist.parentFile?.list()?.toSet() ?: return@forEach
                    if (!there.containsAll(entries(playlist)) && playlist.delete()) removed = true
                }
            removed
        }

    /** After a complete scan. */
    suspend fun make(
        context: Context,
        database: RetrogradeDatabase,
    ): List<Merged> =
        safely(emptyList()) {
            if (!DirectoriesManager.hasPublicStorageAccess(context)) return@safely emptyList()
            val discs =
                database.gameDao().selectAll().mapNotNull { game ->
                    val extensions = EXTENSIONS[game.systemId] ?: return@mapNotNull null
                    val name = DiscNames.parse(game.fileName)?.takeIf { it.extension in extensions } ?: return@mapNotNull null
                    // A disc inside a zip has another name than its file: those can't be swapped.
                    val file = ArcadeFolders.directFileFor(Uri.parse(game.fileUri))?.takeIf { it.name == game.fileName }
                    file?.let { Disc(game, it, name) }
                }
            discs.groupBy { listOf(it.game.systemId, it.file.parent, it.name.base.lowercase(), it.name.extension) }
                .values
                .mapNotNull { set ->
                    currentCoroutineContext().ensureActive()
                    // One set going wrong doesn't keep the others.
                    safely(null) { withContext(NonCancellable) { merge(context, database, set.sortedBy { it.name.number }) } }
                }
        }

    private suspend fun merge(
        context: Context,
        database: RetrogradeDatabase,
        found: List<Disc>,
    ): Merged? {
        val folder = found.first().file.parentFile ?: return null
        val playlist = File(folder, "${found.first().name.base}.${DiscNames.PLAYLIST}")
        if (playlist.exists()) return extend(database, playlist, found)
        if (!DiscNames.isWholeSet(found.map { it.name })) return null

        val uri = uriBeside(found.first().game, playlist.name) ?: return null
        val keeper = found.filter { it.game.lastPlayedAt != null }.maxByOrNull { it.game.lastPlayedAt!! } ?: found.first()
        val games = found.map { it.game }
        val whole =
            keeper.game.copy(
                fileName = playlist.name,
                fileUri = uri.toString(),
                title = DiscNames.withoutDisc(keeper.game.title),
                isFavorite = games.any { it.isFavorite },
                customName = keeper.game.customName ?: games.firstNotNullOfOrNull { it.customName },
            )

        if (!write(playlist, found.map { it.file.name })) return null
        if (!canBeRead(context, uri)) {
            // The next scan wouldn't find it under this address either.
            Timber.e("Playlist not seen by Android: $uri")
            playlist.delete()
            return null
        }
        copySaves(context, keeper, found, playlist.name)
        copyLooks(context, keeper.game, whole)

        val files = found.flatMap { filesOf(database, it, whole) }
        val gone = games.filter { it.id != whole.id }
        val old = database.dataFileDao().selectDataFilesForGame(whole.id)
        database.runInTransaction(
            Runnable {
                database.dataFileDao().delete(old)
                database.dataFileDao().insert(files)
                database.gameDao().update(listOf(whole))
                database.gameDao().delete(gone)
            },
        )
        Timber.i("Discs merged into ${playlist.name}")
        return Merged(games.map { it.fileName }, playlist.name)
    }

    /** More discs of a game whose playlist we made before: they join it. */
    private fun extend(
        database: RetrogradeDatabase,
        playlist: File,
        found: List<Disc>,
    ): Merged? {
        if (!isOurs(playlist)) return null
        val whole = uriBeside(found.first().game, playlist.name)?.let { database.gameDao().selectByFileUri(it.toString()) } ?: return null
        val names = (entries(playlist) + found.map { it.file.name }).distinct().mapNotNull { name -> DiscNames.parse(name)?.let { it to name } }
        if (names.map { it.first.extension }.distinct().size != 1 || !DiscNames.isWholeSet(names.map { it.first })) return null
        if (!write(playlist, names.sortedBy { it.first.number }.map { it.second })) return null

        val files = found.flatMap { filesOf(database, it, whole) }
        val games = found.map { it.game }
        database.runInTransaction(
            Runnable {
                database.dataFileDao().insert(files)
                if (games.any { it.isFavorite }) database.gameDao().update(listOf(whole.copy(isFavorite = true)))
                database.gameDao().delete(games)
            },
        )
        return Merged(games.map { it.fileName }, playlist.name)
    }

    /** The disc and what belongs to it (the .bin files of a .cue), as files of the whole game. */
    private fun filesOf(
        database: RetrogradeDatabase,
        disc: Disc,
        whole: Game,
    ): List<DataFile> {
        val own =
            DataFile(
                gameId = whole.id,
                fileName = disc.game.fileName,
                fileUri = disc.game.fileUri,
                lastIndexedAt = whole.lastIndexedAt,
                path = Uri.parse(disc.game.fileUri).path,
            )
        return listOf(own) +
            database.dataFileDao().selectDataFilesForGame(disc.game.id)
                .distinctBy { it.fileUri }
                .map { it.copy(id = 0, gameId = whole.id, lastIndexedAt = whole.lastIndexedAt) }
    }

    /** The address Android's file service gives a file next to [game], as the scan will see it. */
    private fun uriBeside(
        game: Game,
        name: String,
    ): Uri? =
        runCatching {
            val uri = Uri.parse(game.fileUri)
            val id = DocumentsContract.getDocumentId(uri)
            val folder = id.substring(0, maxOf(id.lastIndexOf('/'), id.indexOf(':')) + 1)
            DocumentsContract.buildDocumentUriUsingTree(uri, folder + name)
        }.getOrNull()

    private fun canBeRead(
        context: Context,
        uri: Uri,
    ): Boolean =
        runCatching {
            context.contentResolver.openInputStream(uri)?.use { it.read() >= 0 } ?: false
        }.getOrDefault(false)

    private fun write(
        playlist: File,
        names: List<String>,
    ): Boolean {
        val temp = File(playlist.path + ".part")
        val written =
            runCatching {
                temp.writeText((listOf(REMARK) + names).joinToString("\n", postfix = "\n"))
                temp.renameTo(playlist)
            }.onFailure { Timber.e(it, "Cannot write playlist") }.getOrDefault(false)
        if (!written) temp.delete()
        return written
    }

    private fun isOurs(playlist: File): Boolean =
        runCatching { playlist.useLines { it.firstOrNull()?.trim() == REMARK } }.getOrDefault(false)

    private fun entries(playlist: File): List<String> = DiscNames.playlistEntries(playlist.readLines())

    /**
     * The in-game save of the disc played last, under the whole game's name; the old ones stay. Its save
     * states come along only from disc 1: one made on another disc running alone holds that disc as the
     * first, and would put disc 1 in the drive. PS2, GameCube and Sega CD keep theirs for all games together: nothing to do.
     */
    private fun copySaves(
        context: Context,
        keeper: Disc,
        discs: List<Disc>,
        playlist: String,
    ) {
        val directories = DirectoriesManager(context.applicationContext)
        val saves = directories.getSavesDirectory()

        fun save(name: String) = File(saves, "${name.substringBeforeLast('.')}.srm")
        val source =
            save(keeper.file.name).takeIf { it.length() > 0 }
                ?: discs.map { save(it.file.name) }.filter { it.length() > 0 }.maxByOrNull { it.lastModified() }
        source?.let { copy(it, save(playlist)) }

        if (keeper.name.number != 1) return
        val prefix = "${keeper.file.name}."
        listOf(directories.getStatesDirectory(), directories.getStatesPreviewDirectory())
            .flatMap { it.listFiles().orEmpty().filter { core -> core.isDirectory } }
            .forEach { core ->
                core.listFiles().orEmpty()
                    .filter { it.isFile && it.name.startsWith(prefix) && STATE_NAME.matches(it.name.removePrefix(prefix)) }
                    .forEach { copy(it, File(core, "$playlist.${it.name.removePrefix(prefix)}")) }
            }
    }

    /** Never over a file that is there, and with the same date: which save is newer decides what is loaded. */
    private fun copy(
        from: File,
        to: File,
    ) {
        if (to.exists()) return
        runCatching {
            from.copyTo(to)
            to.setLastModified(from.lastModified())
        }.onFailure {
            Timber.e(it, "Cannot copy ${from.name}")
            to.delete()
        }
    }

    /** What the app keeps by file name: the game's settings, colours, buttons and the picture. */
    private suspend fun copyLooks(
        context: Context,
        disc: Game,
        whole: Game,
    ) {
        withContext(Dispatchers.Main) {
            CartridgeStyles.ensureLoaded(context)
            CartridgeStyles.get(disc)?.let { CartridgeStyles.set(context, whole, it) }
        }
        runCatching { GameSettings.copy(context, disc, whole) }
        runCatching { KidsColors.copy(context, disc, whole) }
        runCatching { ButtonMapping.copyGame(context, disc.systemId, disc.fileName, whole.fileName) }
        runCatching { ScreenshotManager.copyScreenshot(context, disc, whole) }
    }

    private suspend fun <T> safely(
        otherwise: T,
        block: suspend () -> T,
    ): T =
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            Timber.e(e, "Games on several discs")
            otherwise
        }

    /** The disc files each system's emulators take in a playlist. */
    private val EXTENSIONS =
        mapOf(
            SystemID.PSX.dbname to setOf("cue", "chd", "pbp", "iso"),
            SystemID.PS2.dbname to setOf("iso", "chd", "cso", "zso", "ciso"),
            SystemID.SEGACD.dbname to setOf("cue", "chd", "iso"),
            SystemID.GC.dbname to setOf("iso", "gcm", "gcz", "rvz", "ciso"),
        )

    private val STATE_NAME = Regex("""((resume\.)?state|slot\d+)(\.metadata|\.jpg)?""")

    private const val REMARK = "# Made by Lemuroid"
}
