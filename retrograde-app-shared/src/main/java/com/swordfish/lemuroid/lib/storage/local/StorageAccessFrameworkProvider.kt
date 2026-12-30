package com.swordfish.lemuroid.lib.storage.local

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import androidx.documentfile.provider.DocumentFile
import androidx.leanback.preference.LeanbackPreferenceFragment
import com.swordfish.lemuroid.common.kotlin.extractEntryToFile
import com.swordfish.lemuroid.common.kotlin.isZipped
import com.swordfish.lemuroid.common.kotlin.writeToFile
import com.swordfish.lemuroid.lib.R
import com.swordfish.lemuroid.lib.library.ArcadeFolders
import com.swordfish.lemuroid.lib.library.Paprium
import com.swordfish.lemuroid.lib.library.db.entity.DataFile
import com.swordfish.lemuroid.lib.library.db.entity.Game
import com.swordfish.lemuroid.lib.preferences.SharedPreferencesHelper
import com.swordfish.lemuroid.lib.storage.BaseStorageFile
import com.swordfish.lemuroid.lib.storage.RomFiles
import com.swordfish.lemuroid.lib.storage.StorageFile
import com.swordfish.lemuroid.lib.storage.StorageProvider
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flow
import timber.log.Timber
import java.io.File
import java.io.InputStream
import java.util.zip.ZipInputStream

class StorageAccessFrameworkProvider(private val context: Context) : StorageProvider {
    override val id: String = "access_framework"

    override val name: String = context.getString(R.string.local_storage)

    override val uriSchemes = listOf("content")

    override val prefsFragmentClass: Class<LeanbackPreferenceFragment>? = null

    override val enabledByDefault = true

    @Volatile
    private var listingIncomplete = false

    override fun isListingIncomplete(): Boolean = listingIncomplete

    override fun listBaseStorageFiles(): Flow<List<BaseStorageFile>> {
        listingIncomplete = false
        val reachableFolders = getExternalFolders().map { Uri.parse(it) }.filter { isReachable(it) }
        if (reachableFolders.isEmpty()) return emptyFlow()
        return flow {
            // First folder first: when a game is in both, the first one is the one kept.
            reachableFolders.forEach { emitAll(traverseDirectoryEntries(it)) }
        }
    }

    override fun unavailableUriPrefixes(): List<String> {
        return getExternalFolders()
            .map { Uri.parse(it) }
            .filterNot { isReachable(it) }
            .mapNotNull { documentUriPrefix(it) }
    }

    private fun isReachable(treeUri: Uri): Boolean {
        return runCatching {
            val documentId = DocumentsContract.getTreeDocumentId(treeUri)
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, documentId)
            val projection = arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
            context.contentResolver.query(childrenUri, projection, null, null, null)?.use { true } ?: false
        }.getOrDefault(false)
    }

    // Games of this folder have uris built the same way, so they all start with this.
    private fun documentUriPrefix(treeUri: Uri): String? {
        return runCatching {
            val documentId = DocumentsContract.getTreeDocumentId(treeUri)
            val rootDocument = DocumentsContract.buildDocumentUriUsingTree(treeUri, documentId).toString()
            val marker = "/document/"
            rootDocument.substring(0, rootDocument.indexOf(marker) + marker.length)
        }.getOrNull()
    }

    override fun getStorageFile(baseStorageFile: BaseStorageFile): StorageFile? {
        return DocumentFileParser.parseDocumentFile(context, baseStorageFile)
    }

    private fun getExternalFolders(): List<String> {
        val preferenceManager = SharedPreferencesHelper.getLegacySharedPreferences(context)
        return listOf(R.string.pref_key_extenral_folder, R.string.pref_key_extenral_folder_2)
            .mapNotNull { preferenceManager.getString(context.getString(it), null) }
            .filter { it.isNotBlank() }
            .distinct()
    }

    private fun traverseDirectoryEntries(rootUri: Uri): Flow<List<BaseStorageFile>> =
        flow {
            val directoryDocumentIds = mutableListOf<String>()
            DocumentsContract.getTreeDocumentId(rootUri)?.let { directoryDocumentIds.add(it) }

            while (directoryDocumentIds.isNotEmpty()) {
                val currentDirectoryDocumentId = directoryDocumentIds.removeAt(0)

                val result =
                    runCatching {
                        listBaseStorageFiles(rootUri, currentDirectoryDocumentId)
                    }
                if (result.isFailure) {
                    Timber.e(result.exceptionOrNull(), "Error while listing files")
                    listingIncomplete = true
                }

                val (files, directories) =
                    result.getOrDefault(
                        listOf<BaseStorageFile>() to listOf<String>(),
                    )

                emit(files)
                directoryDocumentIds.addAll(directories)
            }
        }

    private fun listBaseStorageFiles(
        treeUri: Uri,
        rootDocumentId: String,
    ): Pair<List<BaseStorageFile>, List<String>> {
        val resultFiles = mutableListOf<BaseStorageFile>()
        val resultDirectories = mutableListOf<String>()

        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, rootDocumentId)

        Timber.d("Querying files in directory: $childrenUri")

        val projection =
            arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_SIZE,
                DocumentsContract.Document.COLUMN_MIME_TYPE,
                DocumentsContract.Document.COLUMN_LAST_MODIFIED,
            )
        val cursor =
            context.contentResolver.query(childrenUri, projection, null, null, null)
                ?: throw java.io.IOException("Folder not listed: $childrenUri")
        cursor.use {
            while (it.moveToNext()) {
                val documentId = it.getString(0)
                val documentName = it.getString(1)
                val documentSize = it.getLong(2)
                val mimeType = it.getString(3)
                val lastModified = if (it.isNull(4)) 0L else it.getLong(4)

                if (mimeType == DocumentsContract.Document.MIME_TYPE_DIR) {
                    resultDirectories.add(documentId)
                } else {
                    val documentUri =
                        DocumentsContract.buildDocumentUriUsingTree(
                            treeUri,
                            documentId,
                        )
                    resultFiles.add(
                        BaseStorageFile(
                            name = documentName,
                            size = documentSize,
                            uri = documentUri,
                            path = documentUri.path,
                            lastModified = lastModified,
                        ),
                    )
                }
            }
        }

        return resultFiles to resultDirectories
    }

    override fun getGameRomFiles(
        game: Game,
        dataFiles: List<DataFile>,
        allowVirtualFiles: Boolean,
    ): RomFiles {
        val originalDocumentUri = Uri.parse(game.fileUri)
        val originalDocument = DocumentFile.fromSingleUri(context, originalDocumentUri)!!

        val isZipped = originalDocument.isZipped() && originalDocument.name != game.fileName

        return when {
            isZipped && dataFiles.isEmpty() -> getGameRomFilesZipped(game, originalDocument)
            allowVirtualFiles -> getGameRomFilesVirtual(game, dataFiles)
            else -> getGameRomFilesStandard(game, dataFiles, originalDocument)
        }
    }

    private fun getGameRomFilesStandard(
        game: Game,
        dataFiles: List<DataFile>,
        originalDocument: DocumentFile,
    ): RomFiles {
        getDirectFiles(dataFiles, originalDocument)?.let { files ->
            // No copy needed (any more): free the space an older one takes.
            GameCacheUtils.getCacheFileForGame(SAF_CACHE_SUBFOLDER, context, game).delete()
            dataFiles.forEach { GameCacheUtils.getDataFileForGame(SAF_CACHE_SUBFOLDER, context, game, it).delete() }
            return RomFiles.Standard(files)
        }
        val gameEntry = getGameRomStandard(game, originalDocument)
        val dataEntries = dataFiles.map { getDataFileStandard(game, it) }
        return RomFiles.Standard(listOf(gameEntry) + dataEntries)
    }

    /**
     * The game's own files, when the app can read them where they are ("All files access"). Emulators
     * that only open real files got a full copy of the disc before every first start, and PS2 or
     * GameCube discs are often bigger than the cache keeps, so they were copied again each time
     * (owner, 2026-12-29). Null when any of them can't be read directly, or they aren't side by side
     * (a .cue or .m3u names its files as neighbours).
     */
    private fun getDirectFiles(
        dataFiles: List<DataFile>,
        originalDocument: DocumentFile,
    ): List<File>? {
        val game = ArcadeFolders.directFileFor(originalDocument.uri) ?: return null
        val data = dataFiles.map { ArcadeFolders.directFileFor(Uri.parse(it.fileUri)) ?: return null }
        return (listOf(game) + data).takeIf { files -> files.all { it.parentFile == game.parentFile } }
    }

    private fun getGameRomFilesZipped(
        game: Game,
        originalDocument: DocumentFile,
    ): RomFiles {
        val cacheFile = GameCacheUtils.getCacheFileForGame(SAF_CACHE_SUBFOLDER, context, game)
        if (cacheFile.exists()) {
            return RomFiles.Standard(listOf(cacheFile))
        }

        val stream =
            ZipInputStream(
                context.contentResolver.openInputStream(originalDocument.uri),
            )
        stream.extractEntryToFile(game.fileName, cacheFile)
        return RomFiles.Standard(listOf(cacheFile))
    }

    private fun getGameRomFilesVirtual(
        game: Game,
        dataFiles: List<DataFile>,
    ): RomFiles {
        val gameEntry = getGameRomVirtual(game)
        val dataEntries = dataFiles.map { getDataFileVirtual(it) }
        return RomFiles.Virtual(listOf(gameEntry) + dataEntries)
    }

    private fun getDataFileVirtual(dataFile: DataFile): RomFiles.Virtual.Entry {
        return RomFiles.Virtual.Entry(
            "$VIRTUAL_FILE_PATH/${dataFile.fileName}",
            context.contentResolver.openFileDescriptor(Uri.parse(dataFile.fileUri), "r")!!,
        )
    }

    private fun getDataFileStandard(
        game: Game,
        dataFile: DataFile,
    ): File {
        val cacheFile =
            GameCacheUtils.getDataFileForGame(
                SAF_CACHE_SUBFOLDER,
                context,
                game,
                dataFile,
            )

        if (isCompleteCopy(cacheFile, DocumentFile.fromSingleUri(context, Uri.parse(dataFile.fileUri)))) {
            return cacheFile
        }

        val stream = context.contentResolver.openInputStream(Uri.parse(dataFile.fileUri))!!
        stream.writeToFile(cacheFile)
        return cacheFile
    }

    private fun getGameRomVirtual(game: Game): RomFiles.Virtual.Entry {
        return RomFiles.Virtual.Entry(
            "$VIRTUAL_FILE_PATH/${game.fileName}",
            context.contentResolver.openFileDescriptor(Uri.parse(game.fileUri), "r")!!,
        )
    }

    private fun getGameRomStandard(
        game: Game,
        originalDocument: DocumentFile,
    ): File {
        // Arcade cores look for parent sets and BIOS zips (e.g. neogeo.zip) next to the game, so run
        // arcade games from their own folder when it can be read directly, instead of a lone copy.
        // Paprium reads its music from a "paprium" folder next to the ROM, so it runs from there too.
        if (ArcadeFolders.isArcadeSystem(game.systemId) || Paprium.isPaprium(game)) {
            ArcadeFolders.directFileFor(originalDocument.uri)?.let { return it }
        }

        val cacheFile = GameCacheUtils.getCacheFileForGame(SAF_CACHE_SUBFOLDER, context, game)

        if (isCompleteCopy(cacheFile, originalDocument)) {
            return cacheFile
        }

        val stream = context.contentResolver.openInputStream(originalDocument.uri)!!
        stream.writeToFile(cacheFile)
        return cacheFile
    }

    /** A copy from an older version may have been cut short: it has to be as long as the original. */
    private fun isCompleteCopy(
        cacheFile: File,
        original: DocumentFile?,
    ): Boolean {
        if (!cacheFile.exists()) return false
        val expected = original?.length() ?: 0L
        return expected <= 0L || cacheFile.length() == expected
    }

    override fun getInputStream(uri: Uri): InputStream? {
        return context.contentResolver.openInputStream(uri)
    }

    companion object {
        const val SAF_CACHE_SUBFOLDER = "storage-framework-games"
        const val VIRTUAL_FILE_PATH = "/virtual/file/path"
    }
}
