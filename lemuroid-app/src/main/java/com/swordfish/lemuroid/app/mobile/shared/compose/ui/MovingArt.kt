package com.swordfish.lemuroid.app.mobile.shared.compose.ui

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.round
import kotlin.math.sin

/**
 * Cartridge labels that move (owner, 2026-12-31: swirls, flowing, scenes, and the last five, made of
 * blocks, for Tetris games). Each is drawn from its phase, 0 to 1, pixel by pixel at the label's own
 * size on the 48 px carts, and ends where it began. Ported from mocks/moving_specials.py and
 * moving_blocks.py, which tools/moving-art compares with.
 */
enum class MovingArt {
    VORTEX,
    WHIRLPOOL,
    LOLLIPOP,
    OIL,
    CANDY_RIVER,
    GOLD,
    MERCURY,
    OP_ART,
    LAVA_LAMP,
    PLASMA,
    KALEIDOSCOPE,
    RIPPLES,
    AURORA,
    BLACK_HOLE,
    WARP,
    COMET,
    FIRE,
    SEA,
    RAIN,
    STORM,
    SNOW,
    PETALS,
    FIREFLIES,
    FIREWORKS,
    SYNTHWAVE,
    CODE_RAIN,
    CIRCUIT,
    SODA,
    HEARTBEAT,
    STATIC,
    BLOCK_RAIN,
    LINE_CLEAR,
    BLOCK_TOWER,
    BLOCK_SPIRAL,
    NEON_BLOCKS,
    ;

    /** The label at [phase], [width] x [height] opaque colours. */
    fun frame(
        width: Int,
        height: Int,
        phase: Double,
    ): IntArray = MovingPainter(width, height, phase % 1.0).apply { draw(this@MovingArt) }.pixels

    companion object {
        /** Steps of one round, ten a second. */
        const val STEPS = 30

        /** The step shown where nothing moves. */
        const val STILL = 8.0 / STEPS
    }
}

private const val T = 2 * PI
private const val OPAQUE = 0xFF shl 24

private fun colors(text: String) = text.split(' ').map { it.toInt(16) or OPAQUE }.toIntArray()

private val palettes = HashMap<String, IntArray>()

private fun palette(text: String) = synchronized(palettes) { palettes.getOrPut(text) { colors(text) } }

/** The colour at [u], 0 to 1, in flat steps. */
private fun IntArray.at(u: Double) = this[(u.coerceIn(0.0, 0.9999) * size).toInt().coerceIn(0, size - 1)]

/** The same, going round. */
private fun IntArray.round(u: Double) = this[floor(mod(u) * size).toInt() % size]

private fun mod(
    value: Double,
    by: Double = 1.0,
): Double = value - floor(value / by) * by

private fun chance(
    x: Int,
    y: Int,
    seed: Int,
): Double {
    var v = x * 374761393 + y * 668265263 + seed * 1274126177
    v = (v xor (v ushr 13)) * 1274126177
    v = v xor (v ushr 16)
    return (v and 0x7FFFFFFF) / 2147483648.0
}

private fun square(value: Double) = value * value

private class MovingPainter(private val w: Int, private val h: Int, private val p: Double) {
    val pixels = IntArray(w * h)
    private val cx = (w - 1) / 2.0
    private val cy = (h - 1) / 2.0
    private val step = (p * MovingArt.STEPS + 0.01).toInt()

    /** Every pixel. */
    private inline fun fill(color: (x: Double, y: Double) -> Int) {
        for (y in 0 until h) for (x in 0 until w) pixels[y * w + x] = color(x.toDouble(), y.toDouble())
    }

    /** Those where [test] holds. */
    private inline fun put(
        color: Int,
        test: (x: Double, y: Double) -> Boolean,
    ) {
        for (y in 0 until h) for (x in 0 until w) if (test(x.toDouble(), y.toDouble())) pixels[y * w + x] = color
    }

    /** Only near [x], [y]: for the many small things. */
    private inline fun near(
        x: Double,
        y: Double,
        reach: Double,
        color: Int,
        test: (x: Double, y: Double) -> Boolean,
    ) {
        for (yy in max(0, floor(y - reach).toInt())..min(h - 1, (y + reach + 1).toInt())) {
            for (xx in max(0, floor(x - reach).toInt())..min(w - 1, (x + reach + 1).toInt())) {
                if (test(xx.toDouble(), yy.toDouble())) pixels[yy * w + xx] = color
            }
        }
    }

    private fun dot(
        x: Int,
        y: Int,
        color: Int,
    ) {
        if (x in 0 until w && y in 0 until h) pixels[y * w + x] = color
    }

    private fun mix(
        from: Int,
        fromPart: Double,
        to: Int,
        toPart: Double,
    ): Int {
        fun part(shift: Int) = (((from shr shift) and 255) * fromPart + ((to shr shift) and 255) * toPart).toInt().coerceIn(0, 255)
        return OPAQUE or (part(16) shl 16) or (part(8) shl 8) or part(0)
    }

    private fun c(text: String) = palette(text)[0]

    fun draw(art: MovingArt) =
        when (art) {
            MovingArt.VORTEX -> vortex()
            MovingArt.WHIRLPOOL -> whirlpool()
            MovingArt.LOLLIPOP -> lollipop()
            MovingArt.OIL -> oil()
            MovingArt.CANDY_RIVER -> candyRiver()
            MovingArt.GOLD -> gold()
            MovingArt.MERCURY -> mercury()
            MovingArt.OP_ART -> opArt()
            MovingArt.LAVA_LAMP -> lavaLamp()
            MovingArt.PLASMA -> plasma()
            MovingArt.KALEIDOSCOPE -> kaleidoscope()
            MovingArt.RIPPLES -> ripples()
            MovingArt.AURORA -> aurora()
            MovingArt.BLACK_HOLE -> blackHole()
            MovingArt.WARP -> warp()
            MovingArt.COMET -> comet()
            MovingArt.FIRE -> fire()
            MovingArt.SEA -> sea()
            MovingArt.RAIN -> rain()
            MovingArt.STORM -> storm()
            MovingArt.SNOW -> snow()
            MovingArt.PETALS -> petals()
            MovingArt.FIREFLIES -> fireflies()
            MovingArt.FIREWORKS -> fireworks()
            MovingArt.SYNTHWAVE -> synthwave()
            MovingArt.CODE_RAIN -> codeRain()
            MovingArt.CIRCUIT -> circuit()
            MovingArt.SODA -> soda()
            MovingArt.HEARTBEAT -> heartbeat()
            MovingArt.STATIC -> static()
            MovingArt.BLOCK_RAIN -> blockRain()
            MovingArt.LINE_CLEAR -> lineClear()
            MovingArt.BLOCK_TOWER -> blockTower()
            MovingArt.BLOCK_SPIRAL -> blockSpiral()
            MovingArt.NEON_BLOCKS -> neonBlocks()
        }

    private fun vortex() {
        val colors = palette("1b0b3f 3a1a8c 6a35d8 b06bff ffb8f5 b06bff 6a35d8 3a1a8c")
        fill { x, y -> colors.round(atan2(y - cy, x - cx) / T * 2 + ln(hypot(x - cx, y - cy) + 1.5) * 0.9 - p) }
    }

    private fun whirlpool() {
        val colors = palette("04324f 065a7e 0a86a4 2cc3cf d8fbff 2cc3cf 0a86a4 065a7e")
        fill { x, y -> colors.round(atan2(y - cy, x - cx) / T * 3 + hypot(x - cx, y - cy) * 0.075 + p) }
        put(c("021a2c")) { x, y -> hypot(x - cx, y - cy) < 2.2 }
    }

    private fun lollipop() {
        val colors = palette("ff3d6e ff3d6e fff4f6 fff4f6")
        fill { x, y -> colors.round(atan2(y - cy, x - cx) / T * 5 + hypot(x - cx, y - cy) * 0.05 - p) }
    }

    private fun oil() {
        val colors = palette("2b1055 5b2a9d c73fa2 ff8a5c ffd75c 7be495 27b5c9 2b62c9")
        fill { x, y ->
            val q = sin(x * 0.16 + T * p) + sin(y * 0.21 - T * p + 1.3 * sin(x * 0.11))
            colors.round((sin(x * 0.13 + q * 1.1) + cos(y * 0.17 + q * 0.9 + T * p)) * 0.32 + q * 0.08)
        }
    }

    private fun candyRiver() {
        val colors = palette("ffb3d9 ffd6a5 fdffb6 caffbf 9bf6ff a0c4ff bdb2ff")
        fill { x, y -> colors.round(x * 0.09 + y * 0.05 + 0.22 * sin(y * 0.3 + T * p) + 0.12 * sin(x * 0.25 - T * p) - p) }
    }

    private fun gold() {
        val colors = palette("6a3a08 a8660f d8941a f2bc3a ffe07a fff6cc")
        fill { x, y ->
            val q = sin(x * 0.2 + T * p) + 0.8 * sin(y * 0.35 - T * p + sin(x * 0.15 + 1))
            colors.at(0.5 + 0.5 * sin(x * 0.12 + y * 0.3 + q * 1.5 + T * p))
        }
    }

    private fun mercury() {
        val colors = palette("16202e 2f3f55 5a6f8a 92a8c0 cbd9e8 ffffff 92a8c0")
        fill { x, y ->
            val q = 1.4 * sin(x * 0.17 - T * p) + sin(y * 0.27 + T * p)
            colors.at(0.5 + 0.5 * sin(y * 0.42 + q + 0.6 * sin(x * 0.31 + T * p)))
        }
    }

    private fun opArt() {
        val colors = palette("0c0c10 0c0c10 f4f4f0 f4f4f0")
        fill { x, y -> colors.round(x * 0.13 + 0.55 * sin(y * 0.27 + T * p) + 0.3 * sin(y * 0.13 - T * p + x * 0.1)) }
    }

    private fun lavaLamp() {
        val colors = palette("2a0a3a 4a0f4f 8a1650 e0392f ff7a1f ffd23f")
        fill { x, y ->
            var f = 0.0
            for (i in 0 until 6) {
                val left = w * (0.12 + 0.76 * chance(i, 0, 3)) + 2 * sin(T * (p + chance(i, 3, 3)))
                val top = h * (0.5 + 0.55 * sin(T * (p * (1 + i % 2) + chance(i, 1, 3))))
                f += square(3 + 3 * chance(i, 2, 3)) / (square(x - left) + square(y - top) + 2)
            }
            colors.at(((f - 0.35) * 0.75).coerceIn(0.0, 1.0))
        }
    }

    private fun plasma() {
        val colors = palette("ff2a8a ff6ad5 c774e8 8795e8 2ae0ff 05ffa1 2ae0ff 8795e8 c774e8")
        fill { x, y ->
            val v =
                sin(x * 0.24 + T * p) + sin(y * 0.28 - T * p) + sin((x + y) * 0.17 + T * p) +
                    sin(hypot(x - w / 2.0 + 6 * sin(T * p), y - h / 2.0) * 0.38)
            colors.round(v * 0.16 + p)
        }
    }

    private fun kaleidoscope() {
        val colors = palette("ff3d6e ff9a3d ffe45c 3ddc97 2ec4ff 6a5cff c74dff")
        val slice = T / 8
        fill { x, y ->
            val r = hypot(x - cx, y - cy)
            val b = abs(mod(atan2(y - cy, x - cx) + T * p / 8, slice) - slice / 2)
            val a = r * cos(b)
            val o = r * sin(b)
            colors.round((sin(a * 0.55 - T * p) + cos(o * 1.1 + T * p) + sin((a + o) * 0.45)) * 0.24 + 0.1)
        }
    }

    private fun ripples() {
        val colors = palette("063a5e 0a5a86 1482b0 35aed0 8adcec eafcff")
        fill { x, y ->
            fun ring(
                a: Double,
                b: Double,
                o: Double,
            ): Double {
                val r = hypot(x - a * w, y - b * h)
                return sin(r * 0.95 - T * p * 2 + o * T) * (1 - r / 26).coerceIn(0.0, 1.0)
            }
            colors.at(0.45 + (ring(0.3, 0.35, 0.0) + ring(0.72, 0.6, 0.5)) * 0.42)
        }
    }

    private fun aurora() {
        val sky = palette("050a24 0a1438 102050")
        fill { _, y -> sky.at(y / h) }
        val curtains = palette("1f9e7a 4df0a0 b06bff")
        for (i in 0 until 3) {
            val s = doubleArrayOf(0.0, 0.33, 0.66)[i]
            for (y in 0 until h) {
                for (x in 0 until w) {
                    val edge = h * (0.3 + 0.14 * i) + 3.2 * sin(x * 0.2 + T * (p + s)) + 2 * sin(x * 0.33 - T * p + i * 2)
                    val d = y - edge
                    if (d >= 0 || d <= -(7 + 3 * sin(x * 0.5 + T * (p + s)))) continue
                    val glow = (1 + d / 11) * 0.9
                    pixels[y * w + x] = mix(pixels[y * w + x], 1 - glow, curtains[i], glow)
                }
            }
        }
        for (i in 0 until 9) {
            val x = (chance(i, 0, 5) * w).toInt()
            val y = (chance(i, 1, 5) * h * 0.5).toInt()
            val under = pixels[y * w + x]
            val light = ((under shr 16) and 255) + ((under shr 8) and 255) + (under and 255)
            if (light < 200 && mod(p * 2 + chance(i, 2, 5)) < 0.7) dot(x, y, c("ffffff"))
        }
        put(c("02040c")) { x, y -> y > h - 3 - 1.6 * sin(x * 0.35) - sin(x * 0.8) }
    }

    private fun blackHole() {
        fill { _, _ -> c("05030f") }
        for (i in 0 until 22) {
            if (mod(p + chance(i, 2, 8)) < 0.8) dot((chance(i, 0, 8) * w).toInt(), (chance(i, 1, 8) * h).toInt(), c("9a92c8"))
        }
        val disc = palette("5a1a0a a83a10 ff7a1a ffc24a fff2c0")
        val hot = palette("ff7a1a ffc24a fff2c0")
        for (py in 0 until h) {
            for (px in 0 until w) {
                val x = px - cx
                val y = py - cy
                val r = hypot(x, y)
                val tilted = y * 2.5 + x * 0.35
                val e = hypot(x * 0.8, tilted)
                val a = atan2(tilted, x)
                val i = py * w + px
                val inDisc = e < 14 && e > 4.6
                if (inDisc) pixels[i] = disc.at((1.15 - (e - 4.6) / 9.4 + 0.28 * sin(a * 2 - T * p * 2 + e * 0.7)).coerceIn(0.0, 1.0))
                if (r < 8.2 && r > 6.4) pixels[i] = hot.at(0.5 + 0.5 * sin(a + T * p))
                if (r <= 6.4) pixels[i] = c("000000")
                if (inDisc && y > 0 && r < 8.2 && abs(tilted) < 13) pixels[i] = hot.at(0.5 + 0.5 * sin(a * 2 - T * p * 2))
            }
        }
    }

    private fun warp() {
        val colors = palette("3a3a78 7a86d8 bcd4ff ffffff")
        fill { _, _ -> c("04040f") }
        for (i in 0 until 70) {
            val z = mod(p * (1 + i % 2) + chance(i, 1, 12))
            val sin = sin(chance(i, 0, 12) * T)
            val cos = cos(chance(i, 0, 12) * T)
            val from = z * z * 30 + 1.5
            val to = from + 1 + z * 6
            put(colors.at(z)) { x, y ->
                val along = (x - cx) * cos + (y - cy) * sin
                along > from && along < to && abs(-(x - cx) * sin + (y - cy) * cos) < 0.55
            }
        }
    }

    private fun comet() {
        val sky = palette("0a0a2e 161650 2a1f6a")
        fill { x, y -> sky.at((x + y) / (w + h)) }
        for (i in 0 until 16) {
            if (mod(p * 2 + chance(i, 2, 30)) < 0.75) dot((chance(i, 0, 30) * w).toInt(), (chance(i, 1, 30) * h).toInt(), c("c8c8ff"))
        }
        val tail = palette("ffffff fff0b0 7ff0ff 3aa8ff 3a5ae0 33309a")
        for (n in 0 until 2) {
            val off = n * 0.5
            val s = if (n == 0) 1.0 else 0.6
            val q = mod(p + off)
            val headX = -6 + q * (w + 34)
            val headY = h * (0.12 + 0.3 * off) + q * h * 0.75
            val length = 20 * s
            for (y in 0 until h) {
                for (x in 0 until w) {
                    val dx = headX - x
                    val dy = headY - y - dx * 0.62 * h / w * 1.1
                    if (dx >= 0 && dx < length && abs(dy) < 2.3 * s * (1 - dx / length) + 0.35) pixels[y * w + x] = tail.at(dx / length)
                }
            }
        }
    }

    private fun fire() {
        val colors = palette("1a0508 4a0a0a a81c0c f0540f ff9a1f ffd84a fff6c0")
        fill { x, y ->
            fun lick(
                f: Double,
                s: Int,
                a: Double,
            ) = a * sin(x * f + sin(y * 0.4 + T * p * s) * 1.6 + s) * cos(y * f * 0.9 + T * p * s + x * 0.2)
            colors.at(1.05 - (h - 1 - y) / h * 1.25 + (lick(0.45, 2, 0.5) + lick(0.9, 3, 0.3) + lick(1.7, 5, 0.2)) * 0.42)
        }
    }

    private fun sea() {
        val sky = palette("ffd9a0 ffb37a ff8a7a")
        fill { _, y -> sky.at(y / h * 2) }
        put(c("fff3c4")) { x, y -> hypot(x - w * 0.7, y - h * 0.26) < 4.3 }
        val water = palette("2c8ab8 1d6a9e 124c80 0a3260")
        for (i in 0 until 4) {
            val way = if (i % 2 == 0) 1 else -1
            for (y in 0 until h) {
                for (x in 0 until w) {
                    val edge = h * (0.4 + 0.16 * i) + 1.8 * sin(x * T / w * (if (i % 2 == 1) 2.0 else 1.5) + way * T * p + i * 2)
                    if (y > edge) pixels[y * w + x] = if (y <= edge + 1) c(if (i < 2) "bfeaf5" else "6fc0d8") else water[i]
                }
            }
        }
    }

    private fun rain() {
        val glass = palette("1a2740 22334f 2e4562 3b5674")
        fill { x, y -> glass.at(y / h + 0.12 * sin(x * 0.4) * sin(y * 0.3)) }
        val lamp = c("8a4a08")
        for ((a, b) in listOf(0.2 to 0.3, 0.72 to 0.42, 0.5 to 0.75)) {
            for (y in 0 until h) {
                for (x in 0 until w) {
                    val r = hypot(x - a * w, y - b * h)
                    if (r < 4.2) pixels[y * w + x] = mix(pixels[y * w + x], 1.0, lamp, if (r < 2.4) 1.3 else 0.7)
                }
            }
        }
        for (i in 0 until 11) {
            val top = mod(p * (1 + i % 2) + chance(i, 1, 4)) * (h + 10) - 5
            val x0 = (chance(i, 0, 4) * w).toInt() + if (sin(top * 0.5 + i) > 0.5) 1 else 0
            near(x0.toDouble(), top, 7.0, c("5f86a8")) { x, y -> x == x0.toDouble() && y < top && y > top - 6 }
            near(x0.toDouble(), top, 2.0, c("dff4ff")) { x, y -> abs(x - x0) <= 0.6 && abs(y - top) <= 1 }
        }
    }

    private fun storm() {
        val flash =
            when (step) {
                in 6..9 -> doubleArrayOf(1.0, 0.5, 0.9, 0.25)[step - 6]
                in 20..21 -> doubleArrayOf(0.9, 0.4)[step - 20]
                else -> 0.0
            }
        val clouds = palette("0d0f22 171a36 242a52 38406e")
        fill { x, y ->
            clouds.at(0.35 + (sin(x * 0.25 + T * p) + sin(x * 0.13 - T * p + 2) + 0.8 * sin(y * 0.5 + x * 0.1)) * 0.16 + flash * 0.35)
        }
        if (flash > 0.2) {
            val seed = if (p < 0.5) 3 else 9
            var x0 = w * (if (p < 0.5) 0.62 else 0.3)
            for (y in 0 until h) {
                x0 += doubleArrayOf(-1.6, -0.8, 0.0, 0.8, 1.4)[(chance(y, 0, seed) * 5).toInt()]
                for (x in 0 until w) {
                    if (abs(x - x0) <= (if (flash > 0.6) 0.9 else 0.5)) dot(x, y, c(if (flash > 0.6) "ffffff" else "c8b8ff"))
                    if (abs(x - x0 - y * 0.35) <= 0.5 && y > h * 0.35 && y < h * 0.7) dot(x, y, c("b8a8ff"))
                }
            }
        }
        for (i in 0 until 18) {
            val top = mod(p * 3 + chance(i, 1, 18)) * (h + 4) - 4
            val left = chance(i, 0, 18) * w
            near(left, top + 2, 4.0, c("5a6aa8")) { x, y -> x == round(left + (y - top) * -0.3) && y > top && y < top + 3 }
        }
    }

    private fun snow() {
        val sky = palette("1a2a5a 27407a 3d5f9c 6a8cc0")
        fill { _, y -> sky.at(y / h) }
        put(c("c4d8ee")) { x, y -> y > h * 0.72 + 2.5 * sin(x * 0.18 + 1) }
        val tree = palette("0f4a3a 14604a 1a765a")
        for ((middle, s) in listOf(0.22 to 1.0, 0.78 to 1.25)) {
            for (k in 0 until 3) {
                val foot = h * 0.80 - k * 4 * s
                put(tree[k]) { x, y -> y <= foot && y > foot - 5 * s && abs(x - middle * w) < (y - foot + 5 * s) * 0.95 + 0.4 }
            }
        }
        put(c("ffffff")) { x, y -> y > h * 0.86 + 1.5 * sin(x * 0.3) }
        for (i in 0 until 24) {
            val y = (mod(p * (1 + i % 2) + chance(i, 1, 7)) * (h + 2) - 1).toInt()
            dot(round(chance(i, 0, 7) * w + 1.6 * sin(T * (p + chance(i, 2, 7)))).toInt(), y, c("ffffff"))
        }
    }

    private fun petals() {
        val sky = palette("ffe3ee ffd0e2 f9b8d4 e89cc4")
        fill { _, y -> sky.at(y / h) }
        put(c("6a3a4a")) { x, y -> abs(y - (3 + x * 0.16 + 1.2 * sin(x * 0.3))) < 1.1 && x < w * 0.75 }
        for ((a, top) in listOf(0.1 to 2, 0.28 to 5, 0.45 to 6, 0.6 to 9, 0.2 to 8)) {
            near(a * w, top.toDouble(), 3.0, c("ff8ab8")) { x, y -> hypot(x - a * w, y - top) < 2.4 }
            near(a * w, top.toDouble(), 3.0, c("fff2a8")) { x, y -> hypot(x - a * w, y - top) < 0.8 }
        }
        for (i in 0 until 13) {
            val q = mod(p + chance(i, 1, 15))
            val left = mod(chance(i, 0, 15) * w * 1.3 + q * 9 + 2.5 * sin(T * (p * 2 + chance(i, 2, 15))), w + 4.0) - 2
            val top = q * (h + 4) - 2
            val flat = sin(T * (p * 2 + chance(i, 3, 15))) > 0
            near(left, top, 2.0, c(if (i % 3 != 0) "ff5c9a" else "ffffff")) { x, y ->
                abs(x - left) <= (if (flat) 1.0 else 0.5) && abs(y - top) <= (if (flat) 0.5 else 1.0)
            }
        }
    }

    private fun fireflies() {
        val night = palette("071a24 0b2a30 0f3a34 0a2a1e")
        fill { _, y -> night.at(y / h) }
        put(c("04120c")) { x, y -> y > h - 3 - 3.5 * abs(sin(x * 0.9 + 1)) - 1.5 * sin(x * 0.3 + T * p) }
        for (i in 0 until 11) {
            val phase = chance(i, 2, 33)
            val left = w * (0.08 + 0.84 * chance(i, 0, 33)) + 3 * sin(T * (p + phase))
            val top = h * (0.12 + 0.62 * chance(i, 1, 33)) + 2.4 * cos(T * (p * (1 + i % 2) + chance(i, 3, 33)))
            val glow = 0.5 + 0.5 * sin(T * (p * 2 + phase))
            for (y in 0 until h) {
                for (x in 0 until w) {
                    if (hypot(x - left, y - top) < 3.2 * glow) pixels[y * w + x] = mix(pixels[y * w + x], 0.55, c("9adf3a"), 0.45)
                }
            }
            near(left, top, 2.0, c(if (glow > 0.4) "f6ffb0" else "7aa82a")) { x, y -> hypot(x - left, y - top) < 0.8 + 0.5 * glow }
        }
    }

    private fun fireworks() {
        val night = palette("060818 0b1030 141a48")
        fill { _, y -> night.at(y / h) }
        val sparks = palette("ff5c7a ffd23f 4df0ff b06bff 7dff8a")
        for (i in 0 until 5) {
            val q = mod(p + i / 5.0)
            val left = w * (0.18 + 0.64 * chance(i, 0, 21))
            val top = h * (0.22 + 0.35 * chance(i, 1, 21))
            if (q < 0.25) {
                val x0 = left.toInt().toDouble()
                put(c("fff2c0")) { x, y -> x == x0 && abs(y - (h - (h - top) * q * 4)) < 1.3 }
            } else if (q < 0.85) {
                val z = (q - 0.25) / 0.6
                for (k in 0 until 12) {
                    if (z >= 0.75 && (k + step) % 2 == 0) continue
                    for (late in 0..1) {
                        val zz = max(0.0, z - late * 0.18)
                        val r = 11 * (1 - square(1 - zz))
                        val color = if (late == 0 && z < 0.25) c("ffffff") else sparks[i]
                        dot(round(left + r * cos(k * T / 12)).toInt(), round(top + r * sin(k * T / 12) * 0.9 + 3 * zz * zz).toInt(), color)
                    }
                }
            }
        }
    }

    private fun synthwave() {
        val horizon = h * 0.55
        val sky = palette("1a0840 4a0f6a 9a1f7a e84a7a ff9a5c")
        val sun = palette("fff06a ffb84a ff6a6a ff3d9a")
        fill { x, y ->
            when {
                y >= horizon -> {
                    val d = y - horizon + 1.2
                    val near = abs(mod((x - cx) / d * 6.5 + 0.5, 5.0) - 2.5) < (3.6 / d).coerceIn(0.35, 2.2)
                    val across = mod(9 / d * 1.7 + p) < (0.1 + 0.05 * (9 / d)).coerceIn(0.1, 0.45)
                    c(if (near) "2ae0ff" else if (across) "c72aff" else "12052e")
                }
                hypot(x - cx, y - horizon * 0.72) < h * 0.3 ->
                    if (y > horizon * 0.5 && y.toInt() % 3 == 0) c("7a1a78") else sun.at((y - (horizon * 0.72 - h * 0.3)) / (h * 0.55))
                else -> sky.at(y / horizon)
            }
        }
        for (x in 0 until w) dot(x, horizon.toInt(), c("ff7ae0"))
    }

    private fun codeRain() {
        val green = palette("d8ffe0 5cff7a 2ad84a 179a34 0c5a20 063512")
        fill { _, _ -> c("020a04") }
        for (i in 0..w / 2) {
            val head = mod(p * (1 + i % 2) + chance(i, 0, 6)) * (h + 14)
            val length = 7 + chance(i, 1, 6) * 8
            val x = i * 2
            for (y in 0 until h) {
                val d = head - y
                if (d >= 0 && d < length && chance(x, y, 2) > 0.22) dot(x, y, green.at(d / length))
            }
        }
    }

    private fun circuit() {
        fill { _, _ -> c("06241c") }
        for (i in 0 until 9) {
            val y = 2 + i * 4
            val bend = (w * (0.25 + 0.5 * chance(i, 0, 11))).toInt()
            val turn = if (chance(i, 1, 11) > 0.5) 2 else -2
            val path =
                (0 until bend).map { it to y } + (1..2).map { bend + it to y + it * turn / 2 } + (bend + 3 until w).map { it to y + turn }
            path.forEachIndexed { j, (x, row) ->
                val d = mod(mod(p * (1 + i % 2) + i * 0.29) * path.size - j, path.size.toDouble())
                dot(x, row, c(if (d < 2) "eafff4" else if (d < 5) "4dffb0" else if (d < 8) "1fae78" else "14523e"))
            }
            path.getOrNull(bend)?.let { (x, row) -> dot(min(x, w - 1), row, c("e8c04a")) }
        }
    }

    private fun soda() {
        val drink = palette("ffb53d ff8a2a f0601f c43a18")
        fill { _, y -> drink.at(y / h) }
        put(c("fff2d0")) { x, y -> y < 3 + 1.2 * sin(x * 0.5 + T * p) + 0.8 * sin(x * 0.9 - T * p) }
        for (i in 0 until 17) {
            val top = h + 3 - mod(p * (1 + i % 2) + chance(i, 1, 25)) * (h + 3)
            val left = chance(i, 0, 25) * w + 1.3 * sin(T * (p * 2 + chance(i, 2, 25)))
            val r = 1 + chance(i, 3, 25) * 2.1
            near(left, top, 4.0, c("ffe6a8")) { x, y -> y > 3 && abs(hypot(x - left, y - top) - r) < 0.55 }
            near(left, top, 4.0, c("ffffff")) { x, y -> y > 3 && hypot(x - left + r * 0.4, y - top + r * 0.4) < 0.6 }
        }
    }

    private fun heartbeat() {
        fill { x, y -> c(if (x.toInt() % 6 == 0 || y.toInt() % 6 == 0) "0c2a20" else "061410") }

        fun line(x: Double): Double {
            fun bump(
                at: Double,
                tight: Double,
            ) = exp(-square((x - at) * tight))
            return h * 0.55 -
                (h * 0.36 * bump(0.42, 26.0) - h * 0.22 * bump(0.49, 30.0) + h * 0.07 * bump(0.7, 12.0) + h * 0.05 * bump(0.3, 18.0))
        }
        for (x in 0 until w) {
            val d = mod(p * (w + 8) - x, w + 8.0)
            val a = line(x / w.toDouble())
            val b = line(max(0, x - 1) / w.toDouble())
            val color = c(if (d < 2) "f0fff6" else if (d < 12) "3dffa0" else if (d < 22) "1fae6a" else "115a3a")
            for (y in 0 until h) if (y >= min(a, b) - 0.5 && y <= max(a, b) + 0.5) dot(x, y, color)
        }
    }

    private fun static() {
        val grey = palette("0c0c10 3a3a44 74747e b0b0ba f2f2f6")
        val bar = p * h
        val torn = step % 10 < 2
        fill { x, y ->
            var color = grey.at(chance(x.toInt(), y.toInt(), step))
            if (mod(y - bar, h.toDouble()) < 4) color = mix(color, 0.5, c("ffffff"), 110 / 255.0)
            if (torn && y > h * 0.3 && y < h * 0.45) color = mix(color, 0.4, c("2ae0ff"), 0.6)
            if (torn && y >= h * 0.45 && y < h * 0.55) color = mix(color, 0.4, c("ff2a8a"), 0.6)
            color
        }
    }

    /** One square of a piece: [colors] are its light, middle and dark. */
    private fun block(
        left: Int,
        top: Int,
        size: Int,
        colors: IntArray,
    ) {
        for (v in 0 until size) {
            for (u in 0 until size) {
                val color = if (u == size - 1 || v == size - 1) colors[2] else if (u == 0 || v == 0) colors[0] else colors[1]
                dot(left + u, top + v, color)
            }
        }
    }

    private fun piece(
        left: Double,
        top: Double,
        size: Int,
        kind: Int,
        turns: Int,
        colors: IntArray = blockColors[kind % 7],
    ) = turned(kind, turns).forEach { (i, j) -> block(round(left).toInt() + i * size, round(top).toInt() + j * size, size, colors) }

    private fun turned(
        kind: Int,
        turns: Int,
    ): List<Pair<Int, Int>> {
        var cells = shapes[kind % 7]
        repeat(turns % 4) { cells = cells.map { (x, y) -> -y to x } }
        val left = cells.minOf { it.first }
        val top = cells.minOf { it.second }
        return cells.map { (x, y) -> x - left to y - top }
    }

    private fun blockRain() {
        val night = palette("0c0a24 141238 1c1a4a")
        fill { _, y -> night.at(y / h) }
        for (i in 0 until 7) {
            val q = mod(p * (1 + i % 2) + mod(i * 0.37))
            val far = i % 3 == 2
            val left = mod(i * w / 7.0 + i * 3, w - 6.0)
            piece(left, q * (h + 16) - 13, if (far) 2 else 3, i, (q * 4).toInt() + i, if (far) palette("5a58a0 3a3880 24225a") else blockColors[i])
        }
    }

    /** The gap fills, the row flashes and goes, the pile comes down. */
    private fun lineClear() {
        val s = 4
        val columns = w / s + 1
        val back = palette("10203a 16304e")
        fill { _, y -> back.at(y / h) }
        val gap = columns / 2 - 1
        val gone = step >= 20
        // Down, then a new row pushes it up again.
        val drop = if (!gone) 0 else if (step < 26) min(s, step - 20) else s - (step - 25)
        for (r in 0 until 3) {
            for (column in 0 until columns) {
                if (r == 2 && ((gone && step < 26) || column == gap || column == gap + 1)) continue
                if (r < 2 && (column * 5 + r * 3) % 7 == 0) continue
                block(column * s - 1, h - 3 * s + r * s + drop, s, blockColors[(column * 3 + r * 5) % 7])
            }
        }
        if (!gone) {
            val y = round(-s + min(1.0, step / 11.0) * (h - s)).toInt()
            for ((i, j) in shapes[1]) block((gap + i) * s - 1, y + (j - 1) * s, s, blockColors[1])
        }
        if (step in 12..19) {
            val reach = (step - 12) / 8.0 * w / 2 + 1
            put(c(if (step % 2 == 1) "ffffff" else "fff0a0")) { x, y -> y >= h - s && abs(x - cx) < reach }
        }
    }

    /** A wall that keeps climbing, a band of light going over it. */
    private fun blockTower() {
        val s = 4
        val climbed = floor(p * s * 4).toInt()
        fill { x, y ->
            val row = y.toInt() + climbed
            val column = x.toInt() / s
            val r = row / s
            val colors = blockColors[(column * 3 + r % 4 * 5 + column * (r % 4)) % 7]
            val u = x.toInt() % s
            val v = row % s
            val color = if (u == s - 1 || v == s - 1) colors[2] else if (u == 0 || v == 0) colors[0] else colors[1]
            mix(color, 0.55 + 0.75 * exp(-square((mod((x + y) / (w + h) - p) - 0.5) * 7)), color, 0.0)
        }
    }

    private fun blockSpiral() {
        val back = palette("160a2e 220f44 2e155a")
        fill { x, y -> back.at((hypot(x - w / 2.0, y - h / 2.0) / 22).coerceIn(0.0, 1.0)) }
        for (i in 0 until 9) {
            val q = mod(p + i / 9.0)
            val r = (1 - q) * 0.62 * max(w, h)
            val a = T * (i / 9.0 * 2 + q)
            val s = if (q < 0.55) 3 else if (q < 0.85) 2 else 1
            piece(w / 2.0 + r * cos(a) - s * 1.5, h / 2.0 + r * sin(a) * 0.85 - s, s, i, (q * 8).toInt() + i)
        }
    }

    /** Outlined pieces going up, each brightening in turn. */
    private fun neonBlocks() {
        val shift = (p * 4).toInt()
        fill { x, y -> c(if ((x.toInt() + shift) % 4 == 0 && y.toInt() % 4 == 0) "141a38" else "05060f") }
        val s = 3
        for (i in 0 until 6) {
            val q = mod(p + i / 6.0)
            val left = mod(i * w / 6.0 + i * 5, w - 7.0).toInt()
            val top = round((h + 14) * (1 - q) - 12).toInt()
            val cells = turned(i * 2 + 1, i).toSet()

            fun inside(
                x: Int,
                y: Int,
            ) = x in 0 until w && y in 0 until h && Math.floorDiv(x - left, s) to Math.floorDiv(y - top, s) in cells
            val glow = 0.8 + 0.2 * sin(T * (p * 2 + i / 6.0))
            for (y in max(0, top) until min(h, top + 12)) {
                for (x in max(0, left) until min(w, left + 12)) {
                    if (!inside(x, y)) continue
                    val core = inside(x - 1, y) && inside(x + 1, y) && inside(x, y - 1) && inside(x, y + 1)
                    val color = blockColors[i][if (core) 2 else 0]
                    dot(x, y, mix(color, if (core) 0.45 else glow, color, 0.0))
                }
            }
        }
    }

    private companion object {
        val shapes =
            listOf(
                listOf(0 to 0, 1 to 0, 2 to 0, 3 to 0),
                listOf(0 to 0, 1 to 0, 0 to 1, 1 to 1),
                listOf(0 to 0, 1 to 0, 2 to 0, 1 to 1),
                listOf(1 to 0, 2 to 0, 0 to 1, 1 to 1),
                listOf(0 to 0, 1 to 0, 1 to 1, 2 to 1),
                listOf(0 to 0, 0 to 1, 1 to 1, 2 to 1),
                listOf(2 to 0, 0 to 1, 1 to 1, 2 to 1),
            )
        val blockColors =
            listOf(
                "ff8fb0 e0487a 9a2456",
                "8fe0ff 3aa0e0 1f5fa8",
                "ffe08a f0a92e a8661a",
                "a8f0a0 48b860 1f7a48",
                "d8b0ff 9a5ce8 5a2fa8",
                "ffb98a f0703a a83a1a",
                "a0f0e4 38bcae 1a7a7a",
            ).map { colors(it) }
    }
}
