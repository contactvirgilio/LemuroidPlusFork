/*
 * GameLibrary.kt
 *
 * Copyright (C) 2017 Retrograde Project
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */

package com.swordfish.lemuroid.lib.library

import com.swordfish.lemuroid.common.coroutines.batchWithSizeAndTime
import com.swordfish.lemuroid.lib.bios.BiosManager
import com.swordfish.lemuroid.lib.library.db.RetrogradeDatabase
import com.swordfish.lemuroid.lib.library.db.entity.DataFile
import com.swordfish.lemuroid.lib.library.db.entity.Game
import com.swordfish.lemuroid.lib.library.metadata.GameMetadata
import com.swordfish.lemuroid.lib.library.metadata.GameMetadataProvider
import com.swordfish.lemuroid.lib.storage.BaseStorageFile
import com.swordfish.lemuroid.lib.storage.GroupedStorageFiles
import com.swordfish.lemuroid.lib.storage.RomFiles
import com.swordfish.lemuroid.lib.storage.StorageFile
import com.swordfish.lemuroid.lib.storage.StorageProvider
import com.swordfish.lemuroid.lib.storage.StorageProviderRegistry
import dagger.Lazy
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.asFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.filterNot
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flatMapConcat
import kotlinx.coroutines.flow.flatMapMerge
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import timber.log.Timber
import java.util.concurrent.ConcurrentHashMap

class LemuroidLibrary(
    private val hiddenGamesStash: HiddenGamesStash,
    private val retrogradedb: RetrogradeDatabase,
    private val storageProviderRegistry: Lazy<StorageProviderRegistry>,
    private val gameMetadataProvider: Lazy<GameMetadataProvider>,
    private val biosManager: BiosManager,
    private val unknownFiles: UnknownFiles,
) {
    // One scan at a time: a second one would take the first one's games for deleted.
    private val scanning = Mutex()

    /**
     * Returns whether everything was seen. If not (stopped halfway, a folder that couldn't be read),
     * nothing is removed: a game that wasn't reached is not a game that is gone. [before] and [after]
     * (only after a complete scan) run with no other scan under way. [everyFile] also reads again the
     * files known not to be games.
     */
    suspend fun indexLibrary(
        everyFile: Boolean = false,
        before: suspend () -> Unit = {},
        after: suspend () -> Unit = {},
    ): Boolean =
        scanning.withLock {
            before()
            index(everyFile).also { complete -> if (complete) after() }
        }

    private suspend fun index(everyFile: Boolean): Boolean {
        val startedAtMs = System.currentTimeMillis()
        val known =
            KnownGames(
                retrogradedb.gameDao().selectAll(),
                retrogradedb.dataFileDao().selectAll(),
                if (everyFile) emptyMap() else unknownFiles.load(),
            )
        // Games in a folder we cannot reach right now (SD card out) are hidden until it is back.
        val unavailablePrefixes = collectUnavailablePrefixes()

        gameMetadataProvider.get().scanStarted()
        try {
            indexProviders(startedAtMs, known)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            Timber.e(e, "Library indexing stopped due to exception")
            return false
        }
        currentCoroutineContext().ensureActive()
        val complete = storageProviderRegistry.get().enabledProviders.none { it.isListingIncomplete() }

        try {
            biosManager.importFromBiosFolder(startedAtMs)
        } catch (e: Throwable) {
            Timber.e(e, "BIOS folder import failed")
        }
        kotlin.runCatching { removeDuplicateGames(known) }
            .onFailure { Timber.e(it, "Removing duplicate games failed") }
        currentCoroutineContext().ensureActive()
        if (complete) {
            cleanUp(startedAtMs, known, unavailablePrefixes)
            unknownFiles.save(known.stillNoGame)
            gameMetadataProvider.get().scanFinished(known.stillNoGame.keys)
        }

        val executionTime = System.currentTimeMillis() - startedAtMs
        Timber.i("Library indexing completed in: $executionTime ms")
        return complete
    }

    @OptIn(FlowPreview::class)
    private suspend fun indexProviders(
        startedAtMs: Long,
        known: KnownGames,
    ) {
        val gameMetadata = gameMetadataProvider.get()
        val enabledProviders = storageProviderRegistry.get().enabledProviders
        enabledProviders.asFlow()
            .flatMapConcat { indexSingleProvider(it, startedAtMs, gameMetadata, known) }
            .collect()
    }

    @OptIn(FlowPreview::class)
    private fun indexSingleProvider(
        provider: StorageProvider,
        startedAtMs: Long,
        gameMetadata: GameMetadataProvider,
        known: KnownGames,
    ): Flow<Unit> {
        return provider.listBaseStorageFiles()
            .flatMapConcat { StorageFilesMerger.mergeDataFiles(provider, it).asFlow() }
            // Pictures, music and videos next to the games: never a game or a BIOS, so not even read.
            .filterNot { it.dataFiles.isEmpty() && it.primaryFile.extension.lowercase() in IGNORED_EXTENSIONS }
            .batchWithSizeAndTime(MAX_BUFFER_SIZE, MAX_TIME)
            .flatMapMerge { processBatch(it, provider, startedAtMs, gameMetadata, known) }
    }

    private suspend fun processBatch(
        batch: List<GroupedStorageFiles>,
        provider: StorageProvider,
        startedAtMs: Long,
        gameMetadata: GameMetadataProvider,
        known: KnownGames,
    ) = flow<Unit> {
        val entries = batch.map { buildScanEntry(it, known.byUri[it.primaryFile.uri.toString()]) }

        val existingEntries = entries.filterIsInstance<ScanEntry.GameFile>()
        handleExistingEntries(existingEntries, startedAtMs, known)

        val newEntries =
            entries.filterIsInstance<ScanEntry.File>()
                .filterNot { known.isNoGame(it.file) }
                .map { buildEntryFromMetadata(it.file, provider, gameMetadata, startedAtMs) }

        handleNewEntries(newEntries, startedAtMs, provider, known)
    }

    private fun buildScanEntry(
        storageFile: GroupedStorageFiles,
        game: Game?,
    ): ScanEntry {
        return if (game != null) {
            ScanEntry.GameFile(storageFile, game)
        } else {
            ScanEntry.File(storageFile)
        }
    }

    /** Nothing is written for a game that is as it was, so the lists on screen aren't refreshed for it. */
    private fun handleExistingEntries(
        entries: List<ScanEntry.GameFile>,
        startedAtMs: Long,
        known: KnownGames,
    ) {
        entries.forEach { (storageFile, game) ->
            known.seen += game.id
            val before = known.dataFiles[game.id].orEmpty()
            val now = storageFile.dataFiles.map { it.uri.toString() }
            if (before.map { it.fileUri }.sorted() == now.sorted()) return@forEach

            Timber.d("Updating data files of: $game")
            if (before.isNotEmpty()) retrogradedb.dataFileDao().delete(before)
            if (now.isNotEmpty()) {
                retrogradedb.dataFileDao().insert(storageFile.dataFiles.map { convertIntoDataFile(game.id, it, startedAtMs) })
            }
        }
    }

    private fun convertIntoDataFile(
        gameId: Int,
        baseStorageFile: BaseStorageFile,
        startedAtMs: Long,
    ): DataFile {
        return DataFile(
            gameId = gameId,
            fileUri = baseStorageFile.uri.toString(),
            fileName = baseStorageFile.name,
            lastIndexedAt = startedAtMs,
            path = baseStorageFile.path,
        )
    }

    private fun handleNewEntries(
        entries: List<ScanEntry>,
        startedAtMs: Long,
        provider: StorageProvider,
        known: KnownGames,
    ) {
        val gameFiles =
            entries
                .filterIsInstance<ScanEntry.GameFile>()

        val unknownEntries = entries.filterIsInstance<ScanEntry.File>()

        handleNewGames(gameFiles, startedAtMs, known)
        handleUnknownFiles(provider, unknownEntries, startedAtMs, known)
    }

    private fun handleNewGames(
        pairs: List<ScanEntry.GameFile>,
        startedAtMs: Long,
        known: KnownGames,
    ) {
        if (pairs.isEmpty()) return
        val games =
            pairs
                .map { restoreHiddenDetails(known.sameAge(it.game)) }

        games.forEach { Timber.d("Insert: $it") }

        val gameIds = retrogradedb.gameDao().insert(games)
        gameIds.forEach { known.seen += it.toInt() }
        val dataFiles =
            pairs
                .map { it.file.dataFiles }
                .zip(gameIds)
                .flatMap { (files, gameId) ->
                    files.map {
                        convertIntoDataFile(gameId.toInt(), it, startedAtMs)
                    }
                }

        if (dataFiles.isNotEmpty()) retrogradedb.dataFileDao().insert(dataFiles)
    }

    // A game whose folder was out comes back with its favorite, history and custom name.
    private fun restoreHiddenDetails(game: Game): Game {
        return hiddenGamesStash.restore(game) { id ->
            retrogradedb.gameDao().selectExistingIds(listOf(id)).isEmpty()
        }
    }

    private fun handleUnknownFiles(
        provider: StorageProvider,
        entries: List<ScanEntry.File>,
        startedAtMs: Long,
        known: KnownGames,
    ) {
        entries.forEach { entry ->
            // Null for a file that couldn't be read.
            val bios =
                entry.parsedFiles.map { storageFile ->
                    // A file that vanished meanwhile must not stop the scan.
                    runCatching { provider.getInputStream(storageFile.uri) }.getOrNull()?.use {
                        biosManager.tryAddBiosAfter(storageFile, it, startedAtMs)
                    }
                }
            // A BIOS has to be seen by every scan, or it counts as gone.
            if (bios.isNotEmpty() && bios.all { it == false }) known.rememberNoGame(entry.file)
        }
    }

    private suspend fun buildEntryFromMetadata(
        groupedStorageFile: GroupedStorageFiles,
        provider: StorageProvider,
        metadataProvider: GameMetadataProvider,
        startedAtMs: Long,
    ): ScanEntry {
        // Kept for the BIOS check: reading a file to identify it is the slow part.
        val parsedFiles = mutableListOf<StorageFile>()
        val game =
            sortedFilesForScanning(groupedStorageFile).asFlow()
                .mapNotNull { baseFile ->
                    val unread = StorageFile(baseFile.name, baseFile.size, uri = baseFile.uri, path = baseFile.uri.path)
                    val byFolder = metadataProvider.retrieveByFolder(unread)
                    if (byFolder != null) {
                        convertGameMetadataToGame(groupedStorageFile, unread, byFolder, startedAtMs)
                    } else {
                        val storageFile = safeStorageFile(provider, baseFile) ?: return@mapNotNull null
                        parsedFiles += storageFile
                        convertGameMetadataToGame(groupedStorageFile, storageFile, metadataProvider.retrieveMetadata(storageFile), startedAtMs)
                    }
                }
                .firstOrNull()

        return if (game != null) ScanEntry.GameFile(groupedStorageFile, game) else ScanEntry.File(groupedStorageFile, parsedFiles)
    }

    private fun safeStorageFile(
        provider: StorageProvider,
        baseStorageFile: BaseStorageFile,
    ): StorageFile? {
        return runCatching { provider.getStorageFile(baseStorageFile) }
            .getOrNull()
    }

    private fun collectUnavailablePrefixes(): List<String> {
        return runCatching {
            storageProviderRegistry.get().enabledProviders.flatMap { it.unavailableUriPrefixes() }
        }.getOrDefault(emptyList())
    }

    private suspend fun cleanUp(
        startedAtMs: Long,
        known: KnownGames,
        unavailablePrefixes: List<String>,
    ) {
        kotlin.runCatching {
            removeDeletedBios(startedAtMs)
        }
        kotlin.runCatching {
            removeDeletedGames(known, unavailablePrefixes)
        }
    }

    /**
     * The same game in two places (or two folders of one place) shares one save, so it is listed once.
     * The oldest entry stays, so favorites and play history stay on it; the newest data is merged in.
     */
    private suspend fun removeDuplicateGames(known: KnownGames) {
        val survivors =
            retrogradedb.gameDao().selectAll()
                .filter { it.id in known.seen }

        survivors
            .groupBy { it.systemId to it.fileName.lowercase() }
            .values
            .filter { it.size > 1 }
            .forEach { group ->
                val keeper = group.minByOrNull { it.id }!!
                val others = group.filter { it.id != keeper.id }

                val merged =
                    keeper.copy(
                        isFavorite = group.any { it.isFavorite },
                        lastPlayedAt = group.mapNotNull { it.lastPlayedAt }.maxOrNull(),
                        customName = keeper.customName ?: others.firstNotNullOfOrNull { it.customName },
                    )
                retrogradedb.gameDao().update(merged)
                retrogradedb.gameDao().delete(others)
            }
    }

    private fun removeDeletedBios(startedAtMs: Long) {
        biosManager.deleteBiosBefore(startedAtMs)
    }

    private fun sortedFilesForScanning(groupedStorageFile: GroupedStorageFiles): List<BaseStorageFile> {
        return groupedStorageFile.dataFiles.sortedBy { it.name } + listOf(groupedStorageFile.primaryFile)
    }

    private fun convertGameMetadataToGame(
        groupedStorageFile: GroupedStorageFiles,
        storageFile: StorageFile,
        gameMetadata: GameMetadata?,
        lastIndexedAt: Long,
    ): Game? {
        if (gameMetadata == null) {
            return null
        }

        val gameSystem = GameSystem.findById(gameMetadata.system!!)

        // If the databased matched a data file (as with bin/cue) we force link the primary filename
        val fileName =
            if (groupedStorageFile.dataFiles.isNotEmpty()) {
                groupedStorageFile.primaryFile.name
            } else {
                storageFile.name
            }

        return Game(
            fileName = fileName,
            fileUri = groupedStorageFile.primaryFile.uri.toString(),
            title = gameMetadata.name ?: groupedStorageFile.primaryFile.name,
            systemId = gameSystem.id.dbname,
            developer = gameMetadata.developer,
            lastIndexedAt = lastIndexedAt,
        )
    }

    /** Their data files go with them (foreign key). */
    private suspend fun removeDeletedGames(
        known: KnownGames,
        unavailablePrefixes: List<String>,
    ) {
        val games = retrogradedb.gameDao().selectAll().filter { it.id !in known.seen }
        if (games.isEmpty()) return
        Timber.d("Deleting ${games.size} games that are gone")

        // Games of a folder that is out are hidden, with what belongs to them kept for later.
        val hidden = games.filter { game -> unavailablePrefixes.any { game.fileUri.startsWith(it) } }
        hiddenGamesStash.put(hidden)

        retrogradedb.gameDao().delete(games)
    }

    fun getGameFiles(
        game: Game,
        dataFiles: List<DataFile>,
        allowVirtualFiles: Boolean,
    ): RomFiles {
        val provider = storageProviderRegistry.get()
        return provider.getProvider(game).getGameRomFiles(game, dataFiles, allowVirtualFiles)
    }

    /** The library as it was when the scan began, read once instead of asked about file by file. */
    private class KnownGames(games: List<Game>, dataFiles: List<DataFile>, private val noGame: Map<String, String>) {
        val byUri = games.associateBy { it.fileUri }
        val dataFiles = dataFiles.groupBy { it.gameId }

        private val added =
            games.groupBy { it.systemId to it.fileName.lowercase() }.mapValues { (_, same) -> same.minOf { it.lastIndexedAt } }

        /** A game that only moved to another folder isn't a new one. */
        fun sameAge(game: Game): Game =
            added[game.systemId to game.fileName.lowercase()]?.let { game.copy(lastIndexedAt = it) } ?: game

        /** The ids of the games found, known or new; the others are gone. */
        val seen: MutableSet<Int> = ConcurrentHashMap.newKeySet()

        /** Files that are neither a game nor a BIOS, for the next scan (see [UnknownFiles]). */
        val stillNoGame = ConcurrentHashMap<String, String>()

        fun isNoGame(file: GroupedStorageFiles): Boolean {
            val uri = file.primaryFile.uri.toString()
            val mark = noGame[uri] ?: return false
            if (file.dataFiles.isNotEmpty() || mark != UnknownFiles.mark(file.primaryFile)) return false
            stillNoGame[uri] = mark
            return true
        }

        fun rememberNoGame(file: GroupedStorageFiles) {
            if (file.dataFiles.isNotEmpty()) return
            UnknownFiles.mark(file.primaryFile)?.let { stillNoGame[file.primaryFile.uri.toString()] = it }
        }
    }

    private sealed class ScanEntry {
        data class GameFile(val file: GroupedStorageFiles, val game: Game) : ScanEntry()

        /** Not a known game. [parsedFiles] are its files once read (none when it comes from the database). */
        data class File(val file: GroupedStorageFiles, val parsedFiles: List<StorageFile> = emptyList()) : ScanEntry()
    }

    companion object {
        // We batch database updates to avoid unnecessary UI updates.
        const val MAX_BUFFER_SIZE = 200
        const val MAX_TIME = 5000

        val IGNORED_EXTENSIONS =
            setOf(
                "jpg", "jpeg", "png", "gif", "webp", "bmp",
                "mp3", "ogg", "flac", "wav", "m4a", "opus",
                "mp4", "mkv", "avi", "mov", "webm",
                "pdf", "txt", "xml", "html", "nfo", "json",
            )
    }
}
