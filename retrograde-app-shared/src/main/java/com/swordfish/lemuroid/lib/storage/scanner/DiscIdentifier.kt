package com.swordfish.lemuroid.lib.storage.scanner

import com.swordfish.lemuroid.lib.library.SystemID
import java.io.ByteArrayInputStream
import java.io.IOException

/**
 * Tells what a disc is by looking inside, also when it is compressed (owner, 2026-12-31: games of
 * several systems in one folder). Only a few small pieces of the file are read.
 */
object DiscIdentifier {
    /**
     * [system] when it is certain. If not, [candidates] are the systems it can be: null for no idea,
     * empty for a disc of a system the app doesn't have.
     */
    data class Disc(
        val system: SystemID? = null,
        val serial: String? = null,
        val candidates: List<SystemID>? = system?.let { listOf(it) },
    )

    val COMPRESSED = setOf("chd", "cso", "zso", "ciso", "rvz", "gcz", "wia")
    private val PLAIN = setOf("iso", "bin", "img", "gcm")
    private const val SMALLEST_DISC = 1_000_000L

    fun isDisc(
        extension: String,
        size: Long,
    ): Boolean =
        when (extension.lowercase()) {
            in COMPRESSED -> true
            // Cartridge games are .bin too, and hardly any disc is this small.
            in PLAIN -> size <= 0 || size >= SMALLEST_DISC
            else -> false
        }

    fun identify(source: RandomSource): Disc = runCatching { look(source) }.getOrDefault(Disc())

    private fun look(source: RandomSource): Disc {
        val start = source.read(0, 0x100)
        if (start.size < 0x100) return Disc()
        return when (String(start, 0, 4, Charsets.ISO_8859_1)) {
            "MCom" -> lookInChd(ChdFile(source))
            // GameCube or Wii, told by a number of its own.
            "RVZ\u0001", "WIA\u0001" -> nintendo(ChdFile.u32(start, 0x48) == 1L)
            "\u0001\u00C0\u000B\u00B1" -> nintendo(start[4].toInt() == 0)
            "CISO" -> {
                val second = little(start, 4)
                // The GameCube's kind has the size of its pieces there, the PSP's that of its header.
                if (second >= 0x8000) nintendo(source.read(0x8000, 0x20)) ?: Disc() else lookInSectors(CsoSectors(source, start))
            }
            else -> nintendo(start) ?: lookInSectors(plainSectors(source, start))
        }
    }

    private fun nintendo(isGameCube: Boolean) = if (isGameCube) Disc(SystemID.GC) else Disc(candidates = emptyList())

    private fun nintendo(start: ByteArray): Disc? =
        when {
            start.size < 0x20 -> null
            ChdFile.u32(start, 0x1C) == 0xC2339F3DL -> nintendo(true)
            ChdFile.u32(start, 0x18) == 0x5D1C9EA3L -> nintendo(false)
            else -> null
        }

    private fun lookInChd(chd: ChdFile): Disc {
        if (chd.isDvd) {
            // The PSP's are read from .iso and .cso only, so a DVD that can't be read is a PS2 one.
            val disc = runCatching { lookInSectors { chd.sector(it) } }.getOrDefault(Disc())
            return if (disc.candidates == null) Disc(SystemID.PS2) else disc
        }
        val type = chd.firstTrackType
        val offset =
            when (type) {
                "MODE1_RAW" -> 16
                "MODE2_RAW" -> 24
                "MODE2", "MODE2_FORM_MIX" -> 8
                "MODE1", "MODE2_FORM1" -> 0
                // Starts with sound: a PC Engine CD or music.
                "AUDIO" -> return Disc(candidates = emptyList())
                else -> return Disc()
            }
        val disc = runCatching { lookInSectors { chd.sector(it).copyOfRange(offset, offset + 2048) } }.getOrDefault(Disc())
        if (disc.candidates != null) return disc
        return if (type.startsWith("MODE2")) Disc(candidates = PLAYSTATIONS) else Disc()
    }

    private val PLAYSTATIONS = listOf(SystemID.PSX, SystemID.PS2)

    /** [sector] gives the 2048 bytes of a sector, or throws. */
    private fun lookInSectors(sector: (Int) -> ByteArray): Disc {
        // Mostly empty on other discs, and then maybe packed in a way that isn't read here.
        val first = runCatching { sector(0) }.getOrDefault(ByteArray(2048))
        if (String(first, 0, 14, Charsets.US_ASCII) == "SEGADISCSYSTEM") return segaCd(first)
        val volume = sector(16)
        if (String(volume, 1, 5, Charsets.US_ASCII) != "CD001") return Disc()
        val maker = String(volume, 8, 32, Charsets.US_ASCII).trim()
        return when {
            maker.startsWith("PSP GAME") -> {
                val data = runCatching { file(sector, volume, "UMD_DATA.BIN") }.getOrNull()
                Disc(SystemID.PSP, data?.let { PSP_SERIAL.find(it) }?.let { "${it.groupValues[1]}-${it.groupValues[2]}" })
            }
            maker.startsWith("PLAYSTATION") -> playstation(sector, volume)
            else -> Disc()
        }
    }

    private fun playstation(
        sector: (Int) -> ByteArray,
        volume: ByteArray,
    ): Disc {
        val settings =
            try {
                file(sector, volume, "SYSTEM.CNF")
            } catch (e: IOException) {
                return Disc(candidates = PLAYSTATIONS)
            }
        // The first PS1 games have no such file, only PSX.EXE.
        if (settings == null) return Disc(SystemID.PSX)
        if (Regex("BOOT2\\s*=").containsMatchIn(settings)) return Disc(SystemID.PS2)
        val serial = BOOT.find(settings)?.groupValues?.get(1)?.let { PS_SERIAL.find(it) }
        return Disc(SystemID.PSX, serial?.let { "${it.groupValues[1].uppercase()}-${it.groupValues[2]}${it.groupValues[3]}" })
    }

    private fun segaCd(first: ByteArray): Disc {
        // As in a .bin, where 16 bytes come before.
        val serial =
            runCatching { SerialScanner.extractInfo("disc.bin", ByteArrayInputStream(ByteArray(16) + first)).serial }.getOrNull()
        return Disc(SystemID.SEGACD, serial?.takeIf { it.isNotBlank() })
    }

    /** The start of a file in the disc's main folder, or null if it isn't there. */
    private fun file(
        sector: (Int) -> ByteArray,
        volume: ByteArray,
        name: String,
    ): String? {
        val folder = little(volume, 156 + 2).toInt()
        val sectors = ((little(volume, 156 + 10) + 2047) / 2048).coerceIn(1, 32).toInt()
        for (i in 0 until sectors) {
            val entries = sector(folder + i)
            var at = 0
            while (at + 33 < entries.size) {
                val length = ChdFile.u8(entries, at)
                if (length < 34 || at + length > entries.size) break
                val nameLength = ChdFile.u8(entries, at + 32).coerceAtMost(length - 33)
                val own = String(entries, at + 33, nameLength, Charsets.US_ASCII).substringBefore(';')
                if (own.equals(name, ignoreCase = true)) {
                    val size = little(entries, at + 10).coerceIn(0, 2048).toInt()
                    return String(sector(little(entries, at + 2).toInt()), 0, size, Charsets.US_ASCII)
                }
                at += length
            }
        }
        return null
    }

    private fun plainSectors(
        source: RandomSource,
        start: ByteArray,
    ): (Int) -> ByteArray {
        // Whole CD sectors begin with this; the mode says where the data starts.
        val raw = start[0].toInt() == 0 && (1..10).all { start[it].toInt() == -1 } && start[11].toInt() == 0
        val size = if (raw) 2352L else 2048L
        val offset = if (!raw) 0L else if (start[15].toInt() == 2) 24L else 16L
        return { index -> source.read(index * size + offset, 2048).also { if (it.size < 2048) throw IOException("After the end") } }
    }

    /** The PSP's .cso, also used for PS2 games. (.zso packs in another way and stays closed.) */
    private class CsoSectors(private val source: RandomSource, private val start: ByteArray) : (Int) -> ByteArray {
        private val block = little(start, 16).toInt()
        private val shift = start[21].toInt()

        init {
            if (block !in 2048..(1 shl 20) || shift !in 0..16) throw IOException("Strange cso")
        }

        override fun invoke(index: Int): ByteArray {
            val position = index * 2048L
            val ends = source.read(0x18 + position / block * 4, 8)
            if (index < 0 || ends.size < 8) throw IOException("After the end")
            val from = (little(ends, 0) and 0x7FFFFFFF) shl shift
            val to = (little(ends, 4) and 0x7FFFFFFF) shl shift
            if (to - from !in 1..(2L shl 20)) throw IOException("Strange cso")
            val packed = source.read(from, (to - from).toInt())
            val plain = little(ends, 0) and 0x80000000L != 0L
            val data = if (plain) packed else ChdFile.inflate(packed, 0, packed.size, block)
            val at = (position % block).toInt()
            return data.copyOfRange(at, at + 2048)
        }
    }

    private fun little(
        data: ByteArray,
        at: Int,
    ): Long = (3 downTo 0).fold(0L) { value, i -> (value shl 8) or ChdFile.u8(data, at + i).toLong() }

    private val BOOT = Regex("BOOT\\s*=\\s*(\\S+)")
    private val PS_SERIAL = Regex("([A-Z]{3,4})[_-]?([0-9]{3})\\.?([0-9]{2})", RegexOption.IGNORE_CASE)
    private val PSP_SERIAL = Regex("([A-Z]{4})-?([0-9]{5})")
}
