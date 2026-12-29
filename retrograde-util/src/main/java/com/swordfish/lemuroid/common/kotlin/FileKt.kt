/*
 * FileKt.kt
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

package com.swordfish.lemuroid.common.kotlin

import android.util.AtomicFile
import androidx.documentfile.provider.DocumentFile
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.io.PushbackInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import java.util.zip.CRC32
import java.util.zip.CheckedInputStream
import java.util.zip.Deflater
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import java.util.zip.ZipInputStream

private const val CRC32_BYTE_ARRAY_SIZE = 16 * 1024
private const val GZIP_INPUT_STREAM_BUFFER_SIZE = 64 * 1024
private const val GZIP_MIN_SIZE = 18
private const val GZIP_MAX_RATIO = 1040L
private const val MAX_EXPECTED_SIZE = 256L * 1024 * 1024
private const val FAST_GZIP_BUFFER_SIZE = 256 * 1024
private const val COPY_BUFFER_SIZE = 256 * 1024

fun InputStream.calculateCrc32(): String =
    this.use { fileStream ->
        val buffer = ByteArray(CRC32_BYTE_ARRAY_SIZE)
        return CheckedInputStream(fileStream, CRC32()).use { crcStream ->
            while (crcStream.read(buffer) != -1) {
                // Read file in completely
            }
            crcStream.checksum.value.toStringCRC32()
        }
    }

fun File.calculateMd5(): String {
    val bytes =
        MessageDigest
            .getInstance("MD5")
            .digest(this.readBytes())
    return bytes.toHexString()
}

/**
 * Copies the stream to [file]. The copy gets its name only once it is complete: a copy cut short (the
 * game was closed while its disc was still being copied) would otherwise be taken for the whole file.
 */
fun InputStream.writeToFile(file: File) {
    val partial = File(file.parentFile, "${file.name}.part")
    try {
        this.use { inputStream ->
            partial.outputStream().use { outputStream ->
                inputStream.copyTo(outputStream, COPY_BUFFER_SIZE)
            }
        }
        if (!partial.renameTo(file)) throw IOException("Cannot rename ${partial.name}")
    } catch (e: Throwable) {
        partial.delete()
        throw e
    }
}

fun ZipInputStream.extractEntryToFile(
    entryName: String,
    gameFile: File,
) {
    this.use { inputStream ->
        while (true) {
            val entry = inputStream.nextEntry
            if (entry.name == entryName) break
        }
        inputStream.writeToFile(gameFile)
    }
}

fun File.isZipped() = extension == "zip"

fun DocumentFile.isZipped() = type == "application/zip"

/** Returns the uncompressed input stream if gzip compressed. */
private fun InputStream.uncompressedInputStream(): InputStream {
    val pb = PushbackInputStream(this, 2)
    val signature = ByteArray(2)
    val len = pb.read(signature)
    pb.unread(signature, 0, len)
    return if (signature[0] == 0x1f.toByte() && signature[1] == 0x8b.toByte()) {
        GZIPInputStream(pb, GZIP_INPUT_STREAM_BUFFER_SIZE)
    } else {
        pb
    }
}

/** Read bytes from input stream. If the stream is compressed with GZIP the uncompressed data is returned.*/
private fun readBytesUncompressedStream(
    inputStream: InputStream,
    expectedSize: Int,
): ByteArray =
    inputStream.use { input ->
        // One buffer of the right size: growing one doubles it and copies it again at the end, about
        // three times a 68 MB PS2 state.
        val bytes = ByteArray(expectedSize)
        var filled = 0
        while (filled < bytes.size) {
            val count = input.read(bytes, filled, bytes.size - filled)
            if (count < 0) return bytes.copyOf(filled)
            filled += count
        }
        // Also reaches the end of the file, where GZIP checks that the data is intact.
        val next = input.read()
        if (next < 0) return bytes
        // Longer than expected: carry on the usual way.
        val os = ByteArrayOutputStream()
        os.write(bytes)
        os.write(next)
        input.copyTo(os)
        return os.toByteArray()
    }

/** Size of the data once uncompressed: the last 4 bytes of a GZIP file, the file's own size otherwise. */
private fun FileInputStream.uncompressedSize(): Int {
    val length = channel.size()
    val head = ByteBuffer.allocate(2)
    val tail = ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN)
    // Reading at a position leaves the stream at its start.
    val isGzip = length >= GZIP_MIN_SIZE && channel.read(head, 0) == 2 && head[0] == 0x1f.toByte() && head[1] == 0x8b.toByte()
    val size = if (isGzip && channel.read(tail, length - 4) == 4) tail.getInt(0).toLong() and 0xffffffffL else length
    // A damaged file can claim anything; GZIP never shrinks data more than about 1032 times.
    val possible = minOf(length * GZIP_MAX_RATIO, MAX_EXPECTED_SIZE)
    return if (size in 0..possible) size.toInt() else 0
}

/** Write bytes to file using AtomicFile to prevent corruption. */
fun File.writeBytesAtomic(data: ByteArray) {
    val atomicFile = AtomicFile(this)
    val outputStream = atomicFile.startWrite()
    try {
        outputStream.use { it.write(data) }
        atomicFile.finishWrite(outputStream)
    } catch (e: Throwable) {
        atomicFile.failWrite(outputStream)
        throw e
    }
}

/** Read text from file using AtomicFile. */
fun File.readTextAtomic(): String {
    val atomicFile = AtomicFile(this)
    return atomicFile.openRead().bufferedReader().use { it.readText() }
}

/** Write text to file using AtomicFile. */
fun File.writeTextAtomic(text: String) {
    val atomicFile = AtomicFile(this)
    val outputStream = atomicFile.startWrite()
    try {
        outputStream.writer().use { it.write(text) }
        atomicFile.finishWrite(outputStream)
    } catch (e: Throwable) {
        atomicFile.failWrite(outputStream)
        throw e
    }
}

/**
 * GZIP at its fastest level with a big buffer. A PS2 state is 68 MB: the defaults (level 6, 512
 * bytes at a time, so ~60,000 writes) kept the player waiting when leaving a game (owner, 2026-12-29).
 */
private class FastGzipOutputStream(out: OutputStream) : GZIPOutputStream(out, FAST_GZIP_BUFFER_SIZE) {
    init {
        def.setLevel(Deflater.BEST_SPEED)
    }
}

/** Write bytes to file using GZIP compression via AtomicFile. */
fun File.writeBytesCompressedAtomic(array: ByteArray) {
    val atomicFile = AtomicFile(this)
    val outputStream = atomicFile.startWrite()
    try {
        FastGzipOutputStream(outputStream).use { it.write(array) }
        atomicFile.finishWrite(outputStream)
    } catch (e: Throwable) {
        atomicFile.failWrite(outputStream)
        throw e
    }
}

/** Read bytes using AtomicFile. If the file is compressed with GZIP the uncompressed data is returned. */
fun File.readBytesUncompressedAtomic(): ByteArray {
    val atomicFile = AtomicFile(this)
    return atomicFile.openRead().use { input ->
        val size = input.uncompressedSize()
        readBytesUncompressedStream(input.uncompressedInputStream(), size)
    }
}
