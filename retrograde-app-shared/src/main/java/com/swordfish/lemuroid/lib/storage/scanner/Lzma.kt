package com.swordfish.lemuroid.lib.storage.scanner

import java.io.IOException

/**
 * Unpacks one piece of LZMA data of a known size, without a header, with the usual settings
 * (lc 3, lp 0, pb 2) that .chd files use. After the public domain LZMA specification by Igor Pavlov.
 */
internal object Lzma {
    fun decode(
        data: ByteArray,
        start: Int,
        size: Int,
        wanted: Int,
    ): ByteArray = Decoder(data, start, start + size, wanted).run()

    private const val HALF: Short = 1024
    private const val POS_STATES = 4

    private fun probs(size: Int) = ShortArray(size) { HALF }

    private class Decoder(
        private val data: ByteArray,
        private var at: Int,
        private val end: Int,
        wanted: Int,
    ) {
        private val out = ByteArray(wanted)
        private var done = 0
        private var range = -1
        private var code = 0

        private val literal = probs(0x300 shl 3)
        private val isMatch = probs(12 shl 4)
        private val isRep = probs(12)
        private val isRepG0 = probs(12)
        private val isRepG1 = probs(12)
        private val isRepG2 = probs(12)
        private val isRep0Long = probs(12 shl 4)
        private val slots = Array(4) { probs(64) }
        private val special = probs(1 + 128 - 14)
        private val align = probs(16)
        private val matchLength = Length()
        private val repLength = Length()

        private fun byte(): Int {
            // A few bytes past the end are asked for at the very end; many mean it is broken.
            if (at >= end + 8) throw IOException("Cut short")
            return if (at < end) data[at++].toInt() and 0xFF else 0.also { at++ }
        }

        private fun normalize() {
            if (range ushr 24 == 0) {
                range = range shl 8
                code = (code shl 8) or byte()
            }
        }

        fun bit(
            probs: ShortArray,
            index: Int,
        ): Int {
            normalize()
            val prob = probs[index].toInt()
            val bound = (range ushr 11) * prob
            return if (code + Int.MIN_VALUE < bound + Int.MIN_VALUE) {
                range = bound
                probs[index] = (prob + ((2048 - prob) shr 5)).toShort()
                0
            } else {
                range -= bound
                code -= bound
                probs[index] = (prob - (prob shr 5)).toShort()
                1
            }
        }

        private fun direct(count: Int): Int {
            var value = 0
            repeat(count) {
                normalize()
                range = range ushr 1
                val smaller = code + Int.MIN_VALUE < range + Int.MIN_VALUE
                if (!smaller) code -= range
                value = (value shl 1) or (if (smaller) 0 else 1)
            }
            return value
        }

        fun tree(
            probs: ShortArray,
            bits: Int,
            base: Int = 0,
        ): Int {
            var node = 1
            repeat(bits) { node = (node shl 1) or bit(probs, base + node) }
            return node - (1 shl bits)
        }

        private fun reverseTree(
            probs: ShortArray,
            bits: Int,
            base: Int = 0,
        ): Int {
            var node = 1
            var value = 0
            for (i in 0 until bits) {
                val bit = bit(probs, base + node)
                node = (node shl 1) or bit
                value = value or (bit shl i)
            }
            return value
        }

        private inner class Length {
            private val choice = probs(2)
            private val low = Array(POS_STATES) { probs(8) }
            private val mid = Array(POS_STATES) { probs(8) }
            private val high = probs(256)

            fun next(posState: Int): Int =
                when {
                    bit(choice, 0) == 0 -> tree(low[posState], 3)
                    bit(choice, 1) == 0 -> 8 + tree(mid[posState], 3)
                    else -> 16 + tree(high, 8)
                }
        }

        private fun nextLiteral(
            state: Int,
            rep0: Int,
        ) {
            val previous = if (done > 0) out[done - 1].toInt() and 0xFF else 0
            val base = 0x300 * (previous shr 5)
            var symbol = 1
            if (state >= 7) {
                var match = out[done - rep0 - 1].toInt() and 0xFF
                while (symbol < 0x100) {
                    val matchBit = (match shr 7) and 1
                    match = match shl 1
                    val bit = bit(literal, base + ((1 + matchBit) shl 8) + symbol)
                    symbol = (symbol shl 1) or bit
                    if (matchBit != bit) break
                }
            }
            while (symbol < 0x100) symbol = (symbol shl 1) or bit(literal, base + symbol)
            out[done++] = symbol.toByte()
        }

        private fun distance(length: Int): Int {
            val slot = tree(slots[length.coerceAtMost(3)], 6)
            if (slot < 4) return slot
            val directBits = (slot shr 1) - 1
            val base = (2 or (slot and 1)) shl directBits
            return if (slot < 14) {
                base + reverseTree(special, directBits, base - slot)
            } else {
                base + (direct(directBits - 4) shl 4) + reverseTree(align, 4)
            }
        }

        fun run(): ByteArray {
            byte()
            repeat(4) { code = (code shl 8) or byte() }
            var state = 0
            var rep0 = 0
            var rep1 = 0
            var rep2 = 0
            var rep3 = 0
            while (done < out.size) {
                val posState = done and (POS_STATES - 1)
                if (bit(isMatch, (state shl 4) + posState) == 0) {
                    nextLiteral(state, rep0)
                    state = if (state < 4) 0 else if (state < 10) state - 3 else state - 6
                    continue
                }
                var length: Int
                if (bit(isRep, state) != 0) {
                    if (bit(isRepG0, state) == 0) {
                        if (bit(isRep0Long, (state shl 4) + posState) == 0) {
                            state = if (state < 7) 9 else 11
                            copy(rep0, 1)
                            continue
                        }
                    } else {
                        val found: Int
                        if (bit(isRepG1, state) == 0) {
                            found = rep1
                        } else {
                            if (bit(isRepG2, state) == 0) {
                                found = rep2
                            } else {
                                found = rep3
                                rep3 = rep2
                            }
                            rep2 = rep1
                        }
                        rep1 = rep0
                        rep0 = found
                    }
                    length = repLength.next(posState)
                    state = if (state < 7) 8 else 11
                } else {
                    rep3 = rep2
                    rep2 = rep1
                    rep1 = rep0
                    length = matchLength.next(posState)
                    state = if (state < 7) 7 else 10
                    rep0 = distance(length)
                    if (rep0 == -1) throw IOException("Ends too soon")
                }
                copy(rep0, length + 2)
            }
            return out
        }

        private fun copy(
            distance: Int,
            length: Int,
        ) {
            if (distance < 0 || distance >= done) throw IOException("Strange data")
            repeat(length.coerceAtMost(out.size - done)) {
                out[done] = out[done - distance - 1]
                done++
            }
        }
    }
}
