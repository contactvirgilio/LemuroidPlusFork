package com.swordfish.lemuroid.lib.storage.scanner

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.zip.Inflater

/** Reads up to [size] bytes at [offset]; fewer at the end of the file. */
fun interface RandomSource {
    fun read(
        offset: Long,
        size: Int,
    ): ByteArray
}

/**
 * Just enough of a .chd to read a few sectors of its first track: enough to tell what disc it is.
 * Version 5 (all since 2012), compressed with LZMA or zlib, or not at all. Follows the format as
 * documented by MAME's chd.cpp; written anew for this.
 */
internal class ChdFile(private val source: RandomSource) {
    private val header = source.read(0, HEADER_SIZE).also { if (it.size < HEADER_SIZE) throw IOException("Not a chd") }
    private val codecs = (0 until 4).map { String(header, 16 + it * 4, 4, Charsets.US_ASCII) }
    private val compressed = u32(header, 16) != 0L
    private val logicalBytes = u64(header, 32)
    private val mapOffset = u64(header, 40)
    private val hunkBytes = u32(header, 56).toInt()
    private val unitBytes = u32(header, 60).toInt()
    private val hunkCount: Int

    init {
        if (String(header, 0, 8, Charsets.US_ASCII) != "MComprHD" || u32(header, 12) != 5L) throw IOException("Not a chd v5")
        if (hunkBytes !in 1..MAX_HUNK || unitBytes !in 1..hunkBytes) throw IOException("Strange chd")
        val count = (logicalBytes + hunkBytes - 1) / hunkBytes
        if (count !in 1..MAX_HUNKS) throw IOException("Strange chd")
        hunkCount = count.toInt()
    }

    /** A DVD holds plain 2048 byte sectors, a CD 2352 of a sector plus 96 of subcode. */
    val isDvd = unitBytes == 2048

    /** "MODE1_RAW", "MODE2_RAW", "AUDIO"...; null for a DVD. */
    val firstTrackType: String? by lazy { if (isDvd) null else readFirstTrackType() }

    private val map by lazy { HunkMap() }
    private var cachedIndex = -1
    private var cached = ByteArray(0)

    private class Hunk(val type: Int, val offset: Long, val length: Int)

    /** The [index]th sector as stored: 2352 bytes of a CD (the check codes may be missing), 2048 of a DVD. */
    fun sector(index: Int): ByteArray {
        val position = index.toLong() * unitBytes
        if (index < 0 || position + unitBytes > logicalBytes) throw IOException("After the end")
        val hunk = hunk((position / hunkBytes).toInt(), 0)
        val start = (position % hunkBytes).toInt()
        return hunk.copyOfRange(start, start + (if (isDvd) 2048 else CD_SECTOR))
    }

    private fun hunk(
        index: Int,
        depth: Int,
    ): ByteArray {
        if (index == cachedIndex) return cached
        val data = if (compressed) readCompressed(index, depth) else readPlain(index)
        cachedIndex = index
        cached = data
        return data
    }

    private fun readPlain(index: Int): ByteArray {
        val offset = u32(exactly(mapOffset + index * 4L, 4), 0) * hunkBytes
        return if (offset == 0L) ByteArray(hunkBytes) else exactly(offset, hunkBytes)
    }

    private fun readCompressed(
        index: Int,
        depth: Int,
    ): ByteArray {
        val hunk = map.get(index)
        return when (hunk.type) {
            in 0..3 -> decompress(codecs[hunk.type], exactly(hunk.offset, hunk.length))
            TYPE_NONE -> exactly(hunk.offset, hunkBytes)
            TYPE_SELF -> {
                if (depth > 4 || hunk.offset > Int.MAX_VALUE) throw IOException("Strange chd")
                hunk(hunk.offset.toInt(), depth + 1)
            }
            else -> throw IOException("Needs another chd")
        }
    }

    private fun decompress(
        codec: String,
        data: ByteArray,
    ): ByteArray =
        when (codec) {
            "lzma" -> Lzma.decode(data, 0, data.size, hunkBytes)
            "zlib" -> inflate(data, 0, data.size, hunkBytes)
            "cdlz" -> cd(data) { start, size, wanted -> Lzma.decode(data, start, size, wanted) }
            "cdzl" -> cd(data) { start, size, wanted -> inflate(data, start, size, wanted) }
            else -> throw IOException("Compressed with $codec")
        }

    /** The sectors come first, all together, then the subcode, which tells nothing here. */
    private fun cd(
        data: ByteArray,
        decode: (start: Int, size: Int, wanted: Int) -> ByteArray,
    ): ByteArray {
        val frames = hunkBytes / unitBytes
        val flags = (frames + 7) / 8
        val lengthBytes = if (hunkBytes < 65536) 2 else 3
        val start = flags + lengthBytes
        if (data.size < start) throw IOException("Cut short")
        var length = 0
        for (i in flags until start) length = (length shl 8) or u8(data, i)
        if (length > data.size - start) throw IOException("Cut short")
        val sectors = decode(start, length, frames * CD_SECTOR)
        val hunk = ByteArray(hunkBytes)
        for (frame in 0 until frames) System.arraycopy(sectors, frame * CD_SECTOR, hunk, frame * unitBytes, CD_SECTOR)
        return hunk
    }

    private fun readFirstTrackType(): String? {
        var offset = u64(header, 48)
        repeat(MAX_METADATA) {
            if (offset == 0L) return null
            val entry = exactly(offset, 16)
            val tag = String(entry, 0, 4, Charsets.US_ASCII)
            if (tag == "CHT2" || tag == "CHTR") {
                val text = String(exactly(offset + 16, (u32(entry, 4) and 0xFFFFFF).toInt().coerceAtMost(256)), Charsets.US_ASCII)
                if (Regex("TRACK:0*1 ").containsMatchIn(text)) return Regex("TYPE:(\\S+)").find(text)?.groupValues?.get(1)
            }
            offset = u64(entry, 8)
        }
        return null
    }

    /** Where each hunk is. Worked out only as far as asked: a PS2 disc has a million of them. */
    private inner class HunkMap {
        private val head = exactly(mapOffset, 16)
        private val bits: Bits
        private val types = ByteArray(hunkCount)
        private val lengthBits = u8(head, 12)
        private val selfBits = u8(head, 13)
        private val parentBits = u8(head, 14)
        private val known = ArrayList<Hunk>()
        private var offset = (u8(head, 4).toLong() shl 40) or (u8(head, 5).toLong() shl 32) or u32(head, 6)
        private var self = 0L

        init {
            val size = u32(head, 0)
            if (size !in 1..MAX_MAP) throw IOException("Strange chd")
            bits = Bits(exactly(mapOffset + 16, size.toInt()))
            val codes = Codes(bits)
            var last = 0
            var repeat = 0
            for (i in types.indices) {
                if (repeat > 0) {
                    repeat--
                } else {
                    when (val type = codes.next(bits)) {
                        TYPE_RLE_SMALL -> repeat = 2 + codes.next(bits)
                        TYPE_RLE_LARGE -> {
                            repeat = 2 + 16 + (codes.next(bits) shl 4)
                            repeat += codes.next(bits)
                        }
                        else -> last = type
                    }
                }
                types[i] = last.toByte()
            }
        }

        fun get(index: Int): Hunk {
            if (index !in types.indices || index > MAX_KNOWN) throw IOException("No such part")
            while (known.size <= index) known += next(types[known.size].toInt())
            return known[index]
        }

        private fun next(type: Int): Hunk =
            when (type) {
                in 0..3 -> {
                    val length = bits.read(lengthBits)
                    bits.read(16)
                    if (length > MAX_HUNK * 2L) throw IOException("Strange chd")
                    Hunk(type, offset, length.toInt()).also { offset += length }
                }
                TYPE_NONE -> {
                    bits.read(16)
                    Hunk(type, offset, hunkBytes).also { offset += hunkBytes }
                }
                TYPE_SELF -> {
                    self = bits.read(selfBits)
                    Hunk(TYPE_SELF, self, 0)
                }
                TYPE_SELF_SAME -> Hunk(TYPE_SELF, self, 0)
                TYPE_SELF_NEXT -> Hunk(TYPE_SELF, ++self, 0)
                TYPE_PARENT -> {
                    bits.read(parentBits)
                    Hunk(type, 0, 0)
                }
                else -> Hunk(TYPE_PARENT, 0, 0)
            }
    }

    private fun exactly(
        offset: Long,
        size: Int,
    ): ByteArray = source.read(offset, size).also { if (it.size != size) throw IOException("Cut short") }

    private class Bits(private val data: ByteArray) {
        private var position = 0L

        fun read(count: Int): Long {
            var value = 0L
            repeat(count) {
                val byte = (position shr 3).toInt()
                val bit = if (byte < data.size) (data[byte].toInt() shr (7 - (position and 7).toInt())) and 1 else 0
                value = (value shl 1) or bit.toLong()
                position++
            }
            if (position > data.size * 8L + 32) throw IOException("Cut short")
            return value
        }
    }

    /** The map's Huffman codes: 16 of them, of up to 8 bits. */
    private class Codes(bits: Bits) {
        private val byLength = Array(MAX_BITS + 1) { HashMap<Int, Int>() }

        init {
            val lengths = IntArray(16)
            var i = 0
            while (i < 16) {
                var length = bits.read(4).toInt()
                if (length != 1) {
                    lengths[i++] = length
                } else {
                    length = bits.read(4).toInt()
                    if (length == 1) {
                        lengths[i++] = 1
                    } else {
                        var times = bits.read(4).toInt() + 3
                        while (times-- > 0 && i < 16) lengths[i++] = length
                    }
                }
            }
            if (lengths.any { it > MAX_BITS }) throw IOException("Strange chd")
            var start = 0
            for (length in MAX_BITS downTo 1) {
                var code = start
                lengths.forEachIndexed { value, own -> if (own == length) byLength[length][code++] = value }
                start = code shr 1
            }
        }

        fun next(bits: Bits): Int {
            var code = 0
            for (length in 1..MAX_BITS) {
                code = (code shl 1) or bits.read(1).toInt()
                byLength[length][code]?.let { return it }
            }
            throw IOException("Strange chd")
        }

        companion object {
            private const val MAX_BITS = 8
        }
    }

    companion object {
        private const val HEADER_SIZE = 124
        private const val CD_SECTOR = 2352
        private const val MAX_HUNK = 1 shl 20
        private const val MAX_HUNKS = 8_000_000L
        private const val MAX_MAP = 32_000_000L
        private const val MAX_METADATA = 200

        // What is looked for is near the start; further would only cost memory.
        private const val MAX_KNOWN = 300_000

        private const val TYPE_NONE = 4
        private const val TYPE_SELF = 5
        private const val TYPE_PARENT = 6
        private const val TYPE_RLE_SMALL = 7
        private const val TYPE_RLE_LARGE = 8
        private const val TYPE_SELF_SAME = 9
        private const val TYPE_SELF_NEXT = 10

        fun u8(
            data: ByteArray,
            at: Int,
        ): Int = data[at].toInt() and 0xFF

        fun u32(
            data: ByteArray,
            at: Int,
        ): Long = (0 until 4).fold(0L) { value, i -> (value shl 8) or u8(data, at + i).toLong() }

        fun u64(
            data: ByteArray,
            at: Int,
        ): Long = (u32(data, at) shl 32) or u32(data, at + 4)

        fun inflate(
            data: ByteArray,
            start: Int,
            size: Int,
            wanted: Int,
        ): ByteArray {
            val inflater = Inflater(true)
            try {
                // One byte more than there is, as Java's own notes ask for.
                inflater.setInput(ByteArrayOutputStream(size + 1).apply { write(data, start, size); write(0) }.toByteArray())
                val out = ByteArray(wanted)
                var done = 0
                while (done < wanted) {
                    val count = inflater.inflate(out, done, wanted - done)
                    if (count == 0) throw IOException("Cut short")
                    done += count
                }
                return out
            } finally {
                inflater.end()
            }
        }
    }
}
