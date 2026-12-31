package com.swordfish.lemuroid.lib.storage.local

import android.content.Context
import com.swordfish.lemuroid.common.kotlin.calculateCrc32
import com.swordfish.lemuroid.common.kotlin.toStringCRC32
import com.swordfish.lemuroid.lib.library.ArcadeFolders
import com.swordfish.lemuroid.lib.library.SystemID
import com.swordfish.lemuroid.lib.storage.BaseStorageFile
import com.swordfish.lemuroid.lib.storage.StorageFile
import com.swordfish.lemuroid.lib.storage.scanner.DiscIdentifier
import com.swordfish.lemuroid.lib.storage.scanner.SerialScanner
import timber.log.Timber
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream

object DocumentFileParser {
    private const val MAX_CHECKED_ENTRIES = 3
    private const val SINGLE_ARCHIVE_THRESHOLD = 0.9
    private const val MAX_SIZE_CRC32 = 1_000_000_000

    // No known game or BIOS has a compressed disc's checksum (the database holds those of the discs
    // themselves), so reading such a file whole told nothing. Nor are these two in the database.
    private val SYSTEMS_BY_DISC = setOf(SystemID.PS2, SystemID.GC)

    fun parseDocumentFile(
        context: Context,
        baseStorageFile: BaseStorageFile,
    ): StorageFile {
        // Arcade romsets are identified by their archive name (e.g. "sf2.zip"), never by the files
        // inside, and reading them whole is slow. Keep them as-is, like Cannoli does.
        if (ArcadeFolders.isRomset(baseStorageFile.name) && ArcadeFolders.isInArcadeFolder(baseStorageFile.uri.path)) {
            Timber.d("Detected arcade romset. ${baseStorageFile.name}")
            return StorageFile(
                name = baseStorageFile.name,
                size = baseStorageFile.size,
                uri = baseStorageFile.uri,
                path = baseStorageFile.uri.path,
            )
        }

        return if (baseStorageFile.extension == "zip") {
            Timber.d("Detected zip file. ${baseStorageFile.name}")
            parseZipFile(context, baseStorageFile)
        } else {
            Timber.d("Detected standard file. ${baseStorageFile.name}")
            parseStandardFile(context, baseStorageFile)
        }
    }

    private fun parseZipFile(
        context: Context,
        baseStorageFile: BaseStorageFile,
    ): StorageFile {
        val inputStream = context.contentResolver.openInputStream(baseStorageFile.uri)
        return ZipInputStream(inputStream).use {
            val gameEntry = findGameEntry(it, baseStorageFile.size)
            if (gameEntry != null) {
                Timber.d("Handing zip file as compressed game: ${baseStorageFile.name}")
                parseCompressedGame(baseStorageFile, gameEntry, it)
            } else {
                Timber.d("Handing zip file as standard: ${baseStorageFile.name}")
                parseStandardFile(context, baseStorageFile)
            }
        }
    }

    private fun parseCompressedGame(
        baseStorageFile: BaseStorageFile,
        entry: ZipEntry,
        zipInputStream: ZipInputStream,
    ): StorageFile {
        Timber.d("Processing zipped entry: ${entry.name}")

        val diskInfo = SerialScanner.extractInfo(entry.name, zipInputStream)

        return StorageFile(
            entry.name,
            entry.size,
            entry.crc.toStringCRC32(),
            diskInfo.serial,
            baseStorageFile.uri,
            baseStorageFile.uri.path,
            diskInfo.systemID,
        )
    }

    private fun parseStandardFile(
        context: Context,
        baseStorageFile: BaseStorageFile,
    ): StorageFile {
        val disc = identifyDisc(context, baseStorageFile)
        // The rest is as it was: the older reader goes first for what it knows, but it takes a PS2 disc
        // for a PS1 one, as they carry the same mark.
        val diskInfo =
            if (disc?.system in SYSTEMS_BY_DISC) {
                SerialScanner.DiskInfo(null, disc?.system)
            } else {
                val older =
                    context.contentResolver.openInputStream(baseStorageFile.uri)
                        ?.let { inputStream -> SerialScanner.extractInfo(baseStorageFile.name, inputStream) }
                SerialScanner.DiskInfo(older?.serial ?: disc?.serial, older?.systemID ?: disc?.system)
            }

        val crc32 =
            if (
                baseStorageFile.size < MAX_SIZE_CRC32 &&
                diskInfo.serial == null &&
                diskInfo.systemID !in SYSTEMS_BY_DISC &&
                baseStorageFile.extension.lowercase() !in DiscIdentifier.COMPRESSED
            ) {
                context.contentResolver.openInputStream(baseStorageFile.uri)?.calculateCrc32()
            } else {
                null
            }

        Timber.d("Parsed standard file: $baseStorageFile")

        return StorageFile(
            baseStorageFile.name,
            baseStorageFile.size,
            crc32,
            diskInfo.serial,
            baseStorageFile.uri,
            baseStorageFile.uri.path,
            diskInfo.systemID,
            disc?.candidates,
        )
    }

    private fun identifyDisc(
        context: Context,
        file: BaseStorageFile,
    ): DiscIdentifier.Disc? {
        if (!DiscIdentifier.isDisc(file.extension, file.size)) return null
        return runCatching {
            context.contentResolver.openFileDescriptor(file.uri, "r")?.use { descriptor ->
                val channel = FileInputStream(descriptor.fileDescriptor).channel
                DiscIdentifier.identify { offset, size ->
                    val buffer = ByteBuffer.allocate(size)
                    while (buffer.hasRemaining()) {
                        if (channel.read(buffer, offset + buffer.position()) <= 0) break
                    }
                    buffer.array().copyOf(buffer.position())
                }
            }
        }.getOrNull()
    }

    /* Finds a zip entry which we assume is a game. Lemuroid only supports single archive games,
       so we are looking for an entry which occupies a large percentage of the archive space.
       This is very fast heuristic to compute and avoids reading the whole stream in most
       scenarios.*/
    fun findGameEntry(
        openedInputStream: ZipInputStream,
        fileSize: Long = -1,
    ): ZipEntry? {
        for (i in 0..MAX_CHECKED_ENTRIES) {
            val entry = openedInputStream.nextEntry ?: break
            if (!isGameEntry(entry, fileSize)) continue
            return entry
        }
        return null
    }

    private fun isGameEntry(
        entry: ZipEntry,
        fileSize: Long,
    ): Boolean {
        if (fileSize <= 0 || entry.compressedSize <= 0) return false
        return (entry.compressedSize.toFloat() / fileSize.toFloat()) > SINGLE_ARCHIVE_THRESHOLD
    }
}
