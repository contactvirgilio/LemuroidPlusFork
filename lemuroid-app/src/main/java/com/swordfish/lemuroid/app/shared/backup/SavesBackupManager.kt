package com.swordfish.lemuroid.app.shared.backup

import android.content.Context
import android.net.Uri
import com.swordfish.lemuroid.app.shared.activity.PlayActivityLog
import com.swordfish.lemuroid.app.shared.input.ButtonMapping
import com.swordfish.lemuroid.app.shared.screenshots.ScreenshotManager
import com.swordfish.lemuroid.app.shared.settings.SettingsSnapshot
import com.swordfish.lemuroid.lib.library.db.RetrogradeDatabase
import com.swordfish.lemuroid.lib.storage.DirectoriesManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import timber.log.Timber
import java.io.File
import java.io.IOException
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Exports the chosen [BackupPart]s to a single zip file, and imports them back.
 *
 * In the zip: "backup.json" (what's inside and how much, read before asking what to import), then
 * "saves", "states" and "state-previews" mirroring the Lemuroid folder, library.json, "play",
 * "settings" and "screenshots". Import only ever writes files inside the folders they came from.
 * Backups from before 2026-12-30 have no backup.json: only the saves and library.json.
 */
class SavesBackupManager(
    private val appContext: Context,
    private val retrogradeDb: RetrogradeDatabase,
) {
    /**
     * [files] put in or brought back, for the [parts] that worked out, plus [looseSaves]: in-game save
     * files (.sav/.srm) found outside the backup's folders, e.g. a zip of saves from another emulator,
     * as (file name, data).
     */
    data class Result(
        val files: Int,
        val parts: Set<BackupPart> = emptySet(),
        val looseSaves: List<Pair<String, ByteArray>> = emptyList(),
    )

    /** What a zip holds, and when it was made (null when it doesn't say). */
    data class Contents(
        val parts: Map<BackupPart, BackupAmount>,
        val date: Long?,
    )

    private val directoriesManager = DirectoriesManager(appContext)

    private fun saveFolders(): Map<String, File> =
        mapOf(
            SAVES to directoriesManager.getSavesDirectory(),
            STATES to directoriesManager.getStatesDirectory(),
            STATE_PREVIEWS to directoriesManager.getStatesPreviewDirectory(),
        )

    private fun screenshotFolders(): Map<String, File> =
        ScreenshotManager.getScreenshotsFolder(appContext)?.let { mapOf(SCREENSHOTS to it) }.orEmpty()

    private fun filesIn(folders: Map<String, File>): List<Pair<String, File>> =
        folders.flatMap { (name, folder) ->
            folder.walkTopDown()
                .filter { it.isFile }
                .map { file -> "$name/${file.relativeTo(folder).invariantSeparatorsPath}" to file }
                .toList()
        }

    /** How much there is of each part on this device, to show while choosing. */
    suspend fun amounts(): Map<BackupPart, BackupAmount> =
        withContext(Dispatchers.IO) {
            BackupPart.entries.associateWith { part ->
                runCatching {
                    when (part) {
                        BackupPart.SAVES -> BackupAmount(bytes = filesIn(saveFolders()).sumOf { it.second.length() })
                        BackupPart.SCREENSHOTS -> BackupAmount(bytes = filesIn(screenshotFolders()).sumOf { it.second.length() })
                        BackupPart.PLAY_TIME -> BackupAmount(millis = PlayActivityLog.readAll(appContext).sumOf { it.duration })
                        BackupPart.LIBRARY, BackupPart.SETTINGS -> BackupAmount()
                    }
                }.getOrDefault(BackupAmount())
            }
        }

    /** Exports [parts] to [destination], reporting (files done, total files) to [onProgress]. */
    suspend fun export(
        destination: Uri,
        parts: Set<BackupPart>,
        onProgress: (done: Int, total: Int) -> Unit = { _, _ -> },
    ): Result =
        withContext(Dispatchers.IO) {
            // Everything small is made first: if it can't be, nothing is written.
            val texts = LinkedHashMap<String, ByteArray>()
            val amounts = LinkedHashMap<BackupPart, BackupAmount>()
            val files = mutableListOf<Pair<String, File>>()
            parts.sorted().forEach { part ->
                var amount = BackupAmount()
                when (part) {
                    BackupPart.SAVES, BackupPart.SCREENSHOTS -> {
                        val own = filesIn(if (part == BackupPart.SAVES) saveFolders() else screenshotFolders())
                        files += own
                        amount = BackupAmount(bytes = own.sumOf { it.second.length() })
                    }
                    BackupPart.LIBRARY -> texts[LibraryExtras.ENTRY] = LibraryExtras.export(appContext, retrogradeDb)
                    BackupPart.PLAY_TIME -> {
                        val log = PlayActivityLog.export(appContext, retrogradeDb.gameDao().selectAll())
                        amount = BackupAmount(millis = PlayActivityLog.totalOf(log))
                        texts[PLAY_LOG] = log
                        texts[LAST_PLAYED] = LibraryExtras.exportLastPlayed(retrogradeDb)
                    }
                    BackupPart.SETTINGS -> {
                        texts[SETTINGS] = SettingsSnapshot.export(appContext).toByteArray()
                        texts[SETTINGS_MORE] = SettingsSnapshot.exportMore(appContext).toByteArray()
                        texts[BUTTONS] = ButtonMapping.export(appContext)
                    }
                }
                amounts[part] = amount
            }
            val total = files.size + texts.size
            onProgress(0, total)

            val output =
                appContext.contentResolver.openOutputStream(destination, "wt")
                    ?: throw IOException("Cannot open $destination for writing")

            ZipOutputStream(output.buffered()).use { zip ->
                zip.putNextEntry(ZipEntry(MANIFEST))
                zip.write(manifest(amounts))
                zip.closeEntry()
                texts.entries.forEachIndexed { index, (name, data) ->
                    zip.putNextEntry(ZipEntry(name))
                    zip.write(data)
                    zip.closeEntry()
                    onProgress(index + 1, total)
                }
                files.forEachIndexed { index, (entryName, file) ->
                    zip.putNextEntry(ZipEntry(entryName).apply { time = file.lastModified() })
                    file.inputStream().use { it.copyTo(zip) }
                    zip.closeEntry()
                    onProgress(texts.size + index + 1, total)
                }
            }
            Result(total, parts)
        }

    private fun manifest(amounts: Map<BackupPart, BackupAmount>): ByteArray {
        val list = JSONObject()
        amounts.forEach { (part, amount) ->
            list.put(part.name, JSONObject().put("bytes", amount.bytes).put("millis", amount.millis))
        }
        return JSONObject().put("date", System.currentTimeMillis()).put("parts", list).toString(2).toByteArray()
    }

    /** What is in a zip. Quick for the ones made since 2026-12-30; others are read through. */
    suspend fun contents(source: Uri): Contents =
        withContext(Dispatchers.IO) {
            val parts = LinkedHashMap<BackupPart, BackupAmount>()
            var date: Long? = null
            open(source).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    if (entry.name == MANIFEST) {
                        val json = JSONObject(String(zip.readBytes()))
                        val list = json.getJSONObject("parts")
                        val listed =
                            BackupPart.entries.filter { list.has(it.name) }.associateWith {
                                val amount = list.getJSONObject(it.name)
                                BackupAmount(amount.optLong("bytes"), amount.optLong("millis"))
                            }
                        return@withContext Contents(listed, json.optLong("date").takeIf { it > 0 })
                    }
                    val part = partOf(entry)
                    if (part != null) {
                        // The size is only known once read.
                        var size = 0L
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            val read = zip.read(buffer)
                            if (read < 0) break
                            size += read
                        }
                        val counted = part == BackupPart.SAVES || part == BackupPart.SCREENSHOTS
                        parts[part] = (parts[part] ?: BackupAmount()) + BackupAmount(bytes = if (counted) size else 0L)
                        if (entry.name == LibraryExtras.ENTRY && entry.time > 0) date = entry.time
                    }
                    zip.closeEntry()
                    entry = zip.nextEntry
                }
            }
            if (parts.isEmpty()) throw IOException("No saves found in this file")
            Contents(parts, date)
        }

    /** Which part an entry belongs to; null for what isn't ours. */
    private fun partOf(entry: ZipEntry): BackupPart? =
        when {
            entry.isDirectory -> null
            entry.name == LibraryExtras.ENTRY -> BackupPart.LIBRARY
            entry.name == PLAY_LOG || entry.name == LAST_PLAYED -> BackupPart.PLAY_TIME
            entry.name == SETTINGS || entry.name == SETTINGS_MORE || entry.name == BUTTONS -> BackupPart.SETTINGS
            topFolder(entry) == SCREENSHOTS -> BackupPart.SCREENSHOTS
            topFolder(entry) in SAVE_FOLDERS || isLooseSaveFile(entry.name) -> BackupPart.SAVES
            else -> null
        }

    suspend fun import(
        source: Uri,
        parts: Set<BackupPart>,
    ): Result =
        withContext(Dispatchers.IO) {
            val folders = saveFolders() + screenshotFolders()
            var count = 0
            val done = LinkedHashSet<BackupPart>()
            var failure: Throwable? = null
            val looseSaves = mutableListOf<Pair<String, ByteArray>>()

            open(source).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    val part = partOf(entry)
                    if (part != null && part in parts) {
                        val target = resolveTarget(entry, folders)
                        if (target != null) {
                            target.parentFile?.mkdirs()
                            // Keep the in-game save being replaced, like the single save file import does.
                            if (target.extension.equals("srm", ignoreCase = true) && target.length() > 0) {
                                target.copyTo(File(target.path + ".bak"), overwrite = true)
                            }
                            target.outputStream().use { zip.copyTo(it) }
                            if (entry.time > 0) target.setLastModified(entry.time)
                            count++
                            done += part
                        } else if (part == BackupPart.SAVES && isLooseSaveFile(entry.name)) {
                            looseSaves += entry.name.replace('\\', '/').substringAfterLast('/') to zip.readBytes()
                        } else if (part != BackupPart.SAVES && part != BackupPart.SCREENSHOTS) {
                            // One that can't be read doesn't hold up the rest.
                            val name = entry.name
                            val data = zip.readBytes()
                            runCatching { importText(name, data) }
                                .onSuccess { done += part }
                                .onFailure {
                                    Timber.e(it, "Cannot import $name")
                                    failure = it
                                }
                        }
                    }
                    zip.closeEntry()
                    entry = zip.nextEntry
                }
            }

            if (BackupPart.SCREENSHOTS in done) ScreenshotManager.refresh()
            if (done.isEmpty() && looseSaves.isEmpty()) failure?.let { throw it }
            Result(count, done, looseSaves)
        }

    private suspend fun importText(
        name: String,
        data: ByteArray,
    ) {
        when (name) {
            LibraryExtras.ENTRY -> LibraryExtras.import(appContext, retrogradeDb, data)
            PLAY_LOG -> PlayActivityLog.import(appContext, data)
            LAST_PLAYED -> LibraryExtras.importLastPlayed(appContext, retrogradeDb, data)
            SETTINGS -> SettingsSnapshot.apply(appContext, String(data), replace = true)
            SETTINGS_MORE -> SettingsSnapshot.applyMore(appContext, String(data))
            BUTTONS -> ButtonMapping.import(appContext, data)
        }
    }

    private fun open(source: Uri): ZipInputStream {
        val input =
            appContext.contentResolver.openInputStream(source)
                ?: throw IOException("Cannot open $source for reading")
        return ZipInputStream(input.buffered())
    }

    private fun topFolder(entry: ZipEntry) = entry.name.replace('\\', '/').trimStart('/').substringBefore('/', "")

    private fun isLooseSaveFile(entryName: String): Boolean {
        val fileName = entryName.replace('\\', '/').substringAfterLast('/')
        if (fileName.startsWith(".") || fileName.startsWith("__MACOSX")) return false
        val extension = fileName.substringAfterLast('.', "").lowercase()
        return extension in LOOSE_SAVE_EXTENSIONS && entryName.substringBefore('/') !in SAVE_FOLDERS
    }

    /** Maps a zip entry to a file inside one of [folders], rejecting anything else. */
    private fun resolveTarget(
        entry: ZipEntry,
        folders: Map<String, File>,
    ): File? {
        if (entry.isDirectory) return null
        val name = entry.name.replace('\\', '/').trimStart('/')
        val topLevel = name.substringBefore('/')
        val relative = name.substringAfter('/', "")
        val folder = folders[topLevel] ?: return null
        if (relative.isEmpty()) return null

        val target = File(folder, relative).canonicalFile
        val root = folder.canonicalFile
        return target.takeIf { it.path.startsWith(root.path + File.separator) }
    }

    companion object {
        private const val MANIFEST = "backup.json"
        private const val SAVES = "saves"
        private const val STATES = "states"
        private const val STATE_PREVIEWS = "state-previews"
        private const val SCREENSHOTS = "screenshots"
        private const val PLAY_LOG = "play/play_activity.csv"
        private const val LAST_PLAYED = "play/${LibraryExtras.LAST_PLAYED_ENTRY}"
        private const val SETTINGS = "settings/settings.json"
        private const val SETTINGS_MORE = "settings/more.json"
        private const val BUTTONS = "settings/button_mapping.properties"
        private val SAVE_FOLDERS = setOf(SAVES, STATES, STATE_PREVIEWS)
        private val LOOSE_SAVE_EXTENSIONS = setOf("sav", "srm")
    }
}
