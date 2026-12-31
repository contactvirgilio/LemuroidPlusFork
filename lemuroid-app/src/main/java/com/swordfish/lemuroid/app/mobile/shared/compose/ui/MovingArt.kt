package com.swordfish.lemuroid.app.mobile.shared.compose.ui

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.round
import kotlin.math.sign
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Cartridge labels that move (owner, 2026-12-31: swirls, flowing, scenes, five made of blocks for Tetris
 * games, scenes in the mood of old games, and one for each genre). Each is drawn from its phase, 0 to 1, pixel by pixel at the label's own
 * size on the 48 px carts, and ends where it began. Ported from mocks/moving_specials.py,
 * moving_blocks.py, moving_eras.py and moving_genres(_alt).py, which tools/moving-art compares
 * with; spine.py has the ones for the strip on a disc's case.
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
    DUNGEON,
    CRYSTAL,
    SKY_ISLANDS,
    SNOW_RALLY,
    STAR_BATTLE,
    SPEED_TUNNEL,
    LOW_POLY_PLANET,
    DARK_HALLWAY,
    RADAR,
    GENRE_RPG,
    GENRE_ADVENTURE,
    GENRE_ACTION,
    GENRE_FIGHTING,
    GENRE_SHOOTERS,
    GENRE_PLATFORM,
    GENRE_PUZZLE,
    GENRE_STRATEGY,
    GENRE_RACING,
    GENRE_SPORTS,
    GENRE_HORROR,
    GENRE_MUSIC,
    ;

    /** The label at [phase], [width] x [height] opaque colours. */
    fun frame(
        width: Int,
        height: Int,
        phase: Double,
    ): IntArray {
        // The strip on a disc's case is wider on the 80 px and normal pictures: its versions grow with it.
        if (width > SPINE_WIDTH && height > width * 4 && this in SPINES) {
            val small = frame(SPINE_WIDTH, SPINE_HEIGHT, phase)
            return IntArray(width * height) { i ->
                small[i / width * SPINE_HEIGHT / height * SPINE_WIDTH + i % width * SPINE_WIDTH / width]
            }
        }
        return MovingPainter(width, height, phase % 1.0).apply { draw(this@MovingArt) }.pixels
    }

    companion object {
        /** Steps of one round, ten a second. */
        const val STEPS = 30

        /** The step shown where nothing moves. */
        const val STILL = 8.0 / STEPS

        /** The strip on a disc's case, on the pixel art discs. */
        const val SPINE_WIDTH = 4
        const val SPINE_HEIGHT = 38

        /** Those redrawn for it. */
        private val SPINES by lazy {
            setOf(
                BLACK_HOLE, WARP, COMET, FIREWORKS, CODE_RAIN, CIRCUIT, HEARTBEAT, LAVA_LAMP, LINE_CLEAR, BLOCK_SPIRAL,
                NEON_BLOCKS, DUNGEON, CRYSTAL, STAR_BATTLE, SPEED_TUNNEL, DARK_HALLWAY, RADAR, STORM, PETALS, LOW_POLY_PLANET,
            )
        }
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

    fun draw(art: MovingArt) {
        if (w != MovingArt.SPINE_WIDTH || h < 20 || !drawSpine(art)) drawLabel(art)
    }

    private fun drawLabel(art: MovingArt) =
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
            MovingArt.DUNGEON -> dungeon()
            MovingArt.CRYSTAL -> crystal()
            MovingArt.SKY_ISLANDS -> skyIslands()
            MovingArt.SNOW_RALLY -> snowRally()
            MovingArt.STAR_BATTLE -> starBattle()
            MovingArt.SPEED_TUNNEL -> speedTunnel()
            MovingArt.LOW_POLY_PLANET -> lowPolyPlanet()
            MovingArt.DARK_HALLWAY -> darkHallway()
            MovingArt.RADAR -> radar()
            MovingArt.GENRE_RPG -> genreRpg()
            MovingArt.GENRE_ADVENTURE -> genreAdventure()
            MovingArt.GENRE_ACTION -> genreAction()
            MovingArt.GENRE_FIGHTING -> genreFighting()
            MovingArt.GENRE_SHOOTERS -> genreShooters()
            MovingArt.GENRE_PLATFORM -> genrePlatform()
            MovingArt.GENRE_PUZZLE -> genrePuzzle()
            MovingArt.GENRE_STRATEGY -> genreStrategy()
            MovingArt.GENRE_RACING -> genreRacing()
            MovingArt.GENRE_SPORTS -> genreSports()
            MovingArt.GENRE_HORROR -> genreHorror()
            MovingArt.GENRE_MUSIC -> genreMusic()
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

    // Scenes in the mood of old adventure, arcade and early 3D games (mocks/moving_eras.py).

    /** Every pixel again, from its colour so far. */
    private inline fun change(color: (x: Double, y: Double, now: Int) -> Int) {
        for (y in 0 until h) for (x in 0 until w) pixels[y * w + x] = color(x.toDouble(), y.toDouble(), pixels[y * w + x])
    }

    private fun lit(
        color: Int,
        light: Double,
    ) = mix(color, light, color, 0.0)

    private fun dungeon() {
        val bricks = palette("3a3050 463a60")
        val torches = doubleArrayOf(0.22, 0.78)
        fill { x, y ->
            val row = y.toInt() / 4
            val along = x.toInt() + row % 2 * 4
            val wall = if (y.toInt() % 4 == 3 || along % 8 == 7) c("1a1428") else bricks.at(chance(along / 8, row, 4))
            var light = 0.0
            torches.forEachIndexed { i, a ->
                val flicker = 1 + 0.12 * sin(T * (p * 3 + i * 0.4)) + 0.08 * sin(T * (p * 5 + i * 0.7))
                light += exp(-square(hypot(x - a * w, y - h * 0.42) / (9 * flicker)))
            }
            mix(wall, 0.35 + 1.2 * light, c("602808"), light)
        }
        put(c("0a0610")) { x, y -> (abs(x - cx) < 4.6 && y > h * 0.42) || hypot(x - cx, y - h * 0.45) < 4.8 }
        if (p > 0.15 && p < 0.85 && !(p > 0.46 && p < 0.52)) {
            for (s in listOf(-2, 1)) dot(cx.toInt() + s, (h * 0.55).toInt(), c("ffd23f"))
        }
        torches.forEachIndexed { i, a ->
            val left = (a * w).toInt()
            val top = (h * 0.5).toInt()
            put(c("8a5a2a")) { x, y -> abs(x - left) < 1 && y >= top && y < top + 5 }
            put(c("c8943a")) { x, y -> abs(x - left) <= 1 && y == top.toDouble() }

            fun flame(
                x: Double,
                y: Double,
                high: Double,
                wide: Double,
                more: Double,
            ): Boolean {
                val t = (top - y) / (6 + 1.2 * sin(T * (p * 3 + i * 0.4)))
                val b = abs(x - left - 1.1 * t * sin(T * (p * 2 + i * 0.5) + y * 0.5))
                return t > 0 && t < high && b < wide * (1 - t) + more
            }
            put(c("ff7a1a")) { x, y -> flame(x, y, 1.0, 2.4, 0.3) }
            put(c("ffe07a")) { x, y -> flame(x, y, 0.65, 1.4, 0.0) }
        }
    }

    private fun crystal() {
        val back = palette("0a1230 101c48 182a66")
        val upper = palette("8a1f5a c83a7a ff7aa0 ffe0e4 ff7aa0 c83a7a")
        val lower = palette("5a1650 8a2468 c84a88 ffa8b8 c84a88 8a2468")
        val size = min(w, h) * 0.3
        fill { x, y ->
            val r = hypot(x - cx, y - cy)
            val v = (y - cy - 1.2 * sin(T * p)) / (size * 1.35)
            val u = (x - cx) / max((if (v < -0.35) (v + 1) / 0.65 else (1 - v) / 1.35) * size, 0.01)
            if (abs(v) < 1 && abs(u) <= 1) {
                val facet = mod(floor((asin(u) / T + p) * 6), 6.0) / 6 + 0.01
                (if (v > -0.35) lower else upper).at(facet)
            } else if (r > 6 && mod(floor((atan2(y - cy, x - cx) / T + p / 6) * 12), 2.0) == 0.0) {
                c("1c3070")
            } else {
                back.at(1 - r / 24)
            }
        }
        for (i in 0 until 7) {
            val s = mod(p + chance(i, 2, 41))
            if (s >= 0.35) continue
            val x = (chance(i, 0, 41) * w).toInt()
            val y = (chance(i, 1, 41) * h).toInt()
            dot(x, y, c("ffffff"))
            if (s > 0.1 && s < 0.25) for (d in listOf(-1, 1)) listOf(x + d to y, x to y + d).forEach { (a, b) -> dot(a, b, c("ffffff")) }
        }
    }

    private fun skyIslands() {
        val sky = palette("3a2a6a 6a3a8a b0558a f08a7a ffc48a")
        fill { _, y -> sky.at(y / h) }
        put(c("fff0c8")) { x, y -> hypot(x - w * 0.75, y - h * 0.3) < 4 }
        val round = w + 16
        for (i in 0..1) {
            val left = mod((if (i == 0) 0.1 else 0.6) - p) * round - 8
            val top = h * (if (i == 0) 0.24 else 0.5)
            val s = if (i == 0) 3.2 else 4.0
            for ((dx, q) in listOf(-4.0 to 0.6, 0.0 to 1.0, 4.0 to 0.65)) {
                put(c(if (i == 0) "d880a0" else "e8a0a8")) { x, y -> hypot(x - left - dx, (y - top) * 1.5) < s * q && y < top + 1 }
            }
        }
        for (i in 0..1) {
            val s = 7.0 + i
            val left = mod((if (i == 0) 0.15 else 0.65) - p) * round - 8
            val top = round((if (i == 0) 0.5 else 0.72) * h + 1.2 * sin(T * (p + i * 0.5)))
            put(c("5a3448")) { x, y -> y - top >= 2 && y - top < s && abs(x - left) < s - (y - top) + 1.2 * sin(x * 2.1) }
            put(c("7a4a50")) { x, y -> y - top >= 2 && y - top < s && abs(x - left) < s - (y - top) - 2.5 }
            put(c("2f8a78")) { x, y -> y >= top && y < top + 3 && abs(x - left) < s }
            put(c("7ae0a8")) { x, y -> y == top && abs(x - left) < s }
            put(c("4a2a3a")) { x, y -> abs(x - left - 2) < 0.6 && y < top && y > top - 4 }
            put(c("f0a0d0")) { x, y -> hypot(x - left - 2, y - top + 5) < 2.4 }
            if (i == 1) {
                put(c("c8f4ff")) { x, y -> abs(x - left + 4) < 0.6 && y - top < 8 && y - top >= 2 }
                put(c("70c0f0")) { x, y -> abs(x - left + 4) < 0.6 && y - top >= 2 && mod(y - top + step, 3.0) == 0.0 }
            }
        }
    }

    private fun snowRally() {
        val far = h * 0.42
        val sky = palette("16305a 2a5a8a 6aa0c0 f0c8b0")
        val sway = 2 * sin(T * p)
        fill { x, y ->
            val t = ((y - far) / (h - far)).coerceIn(0.02, 1.0)
            val stripe = mod(floor(1 / t * 1.6 + p * 6), 2.0) == 0.0
            val d = abs(x - cx - square(1 - t) * 9 * sin(T * p))
            val road = 1.5 + t * w * 0.36
            when {
                y < far ->
                    if (y > far - 1.5 - 2.5 * abs(sin((x + sway * 1.6) * 0.27 + 2))) {
                        c("7a98c0")
                    } else if (y > far - 3 - 3.5 * abs(sin((x + sway) * 0.19)) - 2 * abs(sin((x + sway) * 0.43 + 1))) {
                        c("e8f0fa")
                    } else {
                        sky.at(y / far)
                    }
                d < road * 0.05 + 0.3 && stripe -> c("ffe07a")
                d < road -> c("3a4258")
                d < road * 1.18 -> c(if (stripe) "f0603a" else "fff4e0")
                else -> c(if (stripe) "f4f8ff" else "d0dff0")
            }
        }
        for (i in 0 until 6) {
            val q = mod(i / 6.0 + p).pow(2.4)
            if (q < 0.03) continue
            val foot = far + q * (h - far)
            val left = cx + square(1 - q) * 9 * sin(T * p) + (if (i % 2 == 0) 1 else -1) * (3 + q * w * 0.55)
            val high = 2 + q * 13
            put(c(if (i % 2 == 1) "1a5a50" else "1f6a58")) { x, y ->
                val f = (foot - y) / high
                f >= 0 && f < 1 && abs(x - left) < (1 - f) * high * 0.38
            }
        }
    }

    private fun starBattle() {
        val sky = palette("08061c 100a30 1a1040")
        fill { _, y -> sky.at(y / h) }
        val stars = palette("4a4a80 8a8ac0 ffffff")
        for (i in 0 until 16) dot((chance(i, 0, 51) * w).toInt(), (mod(chance(i, 1, 51) + p * (1 + i % 3)) * h).toInt(), stars[i % 3])
        val shipY = h - 6.0
        for (i in 0 until 3) {
            val left = round(w * (0.2 + 0.3 * i) + 2 * sin(T * (p * 2 + i * 0.3)))
            val top = round(h * 0.2 + 2 * cos(T * (p + i * 0.33)) + i % 2 * 4)
            val boom = mod(p - (0.2 + i * 0.28))
            if (boom < 0.12) {
                val r = 1 + boom * 40
                put(c("ffb03a")) { x, y -> abs(hypot(x - left, y - top) - r) < 1 }
                put(c("fff4c0")) { x, y -> hypot(x - left, y - top) < r * 0.5 }
            } else if (boom > 0.3) {
                put(c("d83a8a")) { x, y -> hypot((x - left) * 0.8, (y - top) * 1.3) < 3 }
                put(c("8a2a9a")) { x, y -> abs(x - left) in 3.0..4.0 && abs(y - top + 1) <= 1 }
                put(c("ffe0f0")) { x, y -> abs(x - left) <= 1 && y == top }
            }
        }
        for (i in 0 until 4) {
            val q = mod(p * 2 + i / 4.0)
            val left = round(cx + w * 0.26 * sin(T * (p - q / 2)))
            put(c("7affd0")) { x, y -> abs(x - left) < 0.6 && abs(y - (shipY - 3 - q * h)) < 1.6 }
        }
        val left = round(cx + w * 0.26 * sin(T * p))
        put(c("d0e4f0")) { x, y -> y - shipY >= -3 && y - shipY <= 3 && abs(x - left) <= (y - shipY + 3) * 0.5 }
        put(c("2aa0a0")) { x, y -> y - shipY >= 1 && y - shipY <= 3 && abs(x - left) in 2.0..4.0 }
        put(c("ff9a3a")) { x, y -> y - shipY >= -1 && y - shipY <= 0 && abs(x - left) < 1 }
        put(c("ffd23f")) { x, y -> y - shipY > 3 && y - shipY <= 4 + step % 2 && abs(x - left) <= 1 }
    }

    private fun speedTunnel() {
        val walls = palette("1a0a4a 2a1478 1a0a4a 0f0630")
        fill { px, py ->
            val x = px - cx - 4 * sin(T * p)
            val y = (py - cy - 3 * cos(T * p)) * w / h
            val r = max(abs(x), abs(y)) + 0.6
            val z = 11 / r + p
            val k = mod(floor(z * 4), 4.0)
            val panel = mod(floor((if (abs(x) > abs(y)) y else x) / r * 3 + 3), 2.0) == 0.0
            val dim = (r / 9).coerceIn(0.2, 1.0)
            when {
                r < 2.2 -> c("f0fff8")
                k == 0.0 -> lit(c(if (panel && mod(floor(z), 2.0) == 0.0) "ff9a2a" else "20e0d0"), dim)
                else -> lit(walls.at(k / 4 + 0.01), dim * if (panel) 1.25 else 0.85)
            }
        }
    }

    private fun lowPolyPlanet() {
        val lands = palette("3a8a4a 58a858 88c060 c8b070")
        val seas = palette("1a3a8a 2450a8 2f68c0")
        fill { _, _ -> c("0a0c1a") }
        for (i in 0 until 18) {
            if (mod(p + chance(i, 2, 61)) < 0.8) dot((chance(i, 0, 61) * w).toInt(), (chance(i, 1, 61) * h).toInt(), c("8a90b8"))
        }
        val size = min(w, h) * 0.37
        change { px, py, now ->
            val dx = px - cx
            val dy = py - cy
            val x = dx / size
            val y = dy / size
            val r = hypot(x, y)
            var color = now
            if (r < 1) {
                val z = sqrt(max(0.0, 1 - r * r))
                val up = asin(y.coerceIn(-1.0, 1.0)) / T * 12
                val row = floor(up)
                val along = (atan2(x, z) + T * p) / T * 12 + mod(row, 2.0) * 0.5
                val half = if (mod(along) + mod(up) > 1) 1 else 0
                val n = chance((mod(floor(along), 12.0) * 2 + half).toInt(), row.toInt() + 9, 5)
                val light = (0.35 + 0.8 * (-0.55 * x - 0.45 * y + 0.65 * z)).coerceIn(0.22, 1.15)
                color = lit(if (n > 0.52) lands.at((n - 0.52) / 0.48) else seas.at(n / 0.52), floor(light * 6) / 6 + 0.08)
            }
            // The ring, behind the planet at the top.
            val u = dx * 0.95 + dy * 0.35
            val v = dy * 0.95 - dx * 0.35
            val e = hypot(u, v * 4.2) / size
            if (e > 1.22 && e < 1.5 && !(r < 1 && v < 0)) {
                color = c(if (mod(floor((atan2(v * 4.2, u) / T - p) * 16), 2.0) > 0) "e8b87a" else "a8784a")
            }
            color
        }
    }

    private fun darkHallway() {
        val flicker = if (step in intArrayOf(6, 7, 9, 19, 22, 23)) 0.45 else 1.0
        fill { px, py ->
            val x = px - cx
            val y = (py - cy) * w / h
            val r = max(abs(x), abs(y)) + 0.5
            val v = w * 0.5 / r * 1.5 + p * 2
            val q = mod(v)
            val color =
                if (abs(x) >= abs(y)) {
                    if (q > 0.25 && q < 0.75 && y / r > -0.55) {
                        c(if (q < 0.32 || q > 0.68 || y / r < -0.45) "2a1410" else "6a2a24")
                    } else {
                        c("5a6a58")
                    }
                } else if (y < 0) {
                    c(if (abs(x / r) < 0.25 && q > 0.35 && q < 0.65) "f4ffd8" else "3a4440")
                } else {
                    c(if (mod(floor(v * 2) + floor(x / r * 3 + 9), 2.0) == 0.0) "6a5444" else "4a3a34")
                }
            if (step in 10..18 && abs(y) < 0.6 && (abs(x - 1.2) < 0.6 || abs(x + 1.2) < 0.6)) {
                c("ff4a3a")
            } else {
                lit(color, (r / (w * 0.42)).coerceIn(0.0, 1.0).pow(1.1) * flicker)
            }
        }
    }

    private fun radar() {
        val size = min(w, h) * 0.47
        fill { x, y ->
            val r = hypot(x - cx, y - cy)
            var color = c(if (x.toInt() % 5 == cx.toInt() % 5 || y.toInt() % 5 == cy.toInt() % 5) "0a2a1c" else "04140e")
            if (r < size) color = mix(color, 1.0, c("2ae08a"), 0.75 * exp(-mod(p - atan2(y - cy, x - cx) / T) * 4))
            for (q in RINGS) if (abs(r - size * q) < 0.5) color = c("1f8a5a")
            color
        }
        for ((b, far) in listOf(0.1 to 0.7, 0.37 to 0.45, 0.6 to 0.8, 0.82 to 0.3)) {
            val s = mod(p - b)
            if (s >= 0.7) continue
            val left = cx + size * far * cos(T * b)
            val top = cy + size * far * sin(T * b)
            put(c(if (s < 0.12) "fff0a0" else if (s < 0.4) "ff8a3a" else "8a5a2a")) { x, y -> hypot(x - left, y - top) < (if (s < 0.3) 1.6 else 1.0) }
        }
    }

    // One for each genre, to group games by (mocks/moving_genres.py and moving_genres_alt.py).

    /**
     * A symbol with a dark outline over slow slanted [bands]. Measured from the label's middle in halves
     * of its short side, so it fits every label; [px] is one drawn pixel.
     */
    private inner class Symbol(bands: String) {
        val size = min(w, h) / 2.0
        val px = 1 / size
        val halfWidth = w / 2.0 / size
        private val on = BooleanArray(w * h)
        private val drawn = IntArray(w * h)

        init {
            val colors = palette(bands)
            fill { x, y -> colors.round((x + y) / 16 - p) }
        }

        inline fun back(color: (x: Double, y: Double, now: Int) -> Int) = change { x, y, now -> color((x - cx) / size, (y - cy) / size, now) }

        inline fun put(
            color: String,
            test: (x: Double, y: Double) -> Boolean,
        ) = paint(c(color), false, test)

        /** Only on what's drawn already. */
        inline fun over(
            color: String,
            test: (x: Double, y: Double) -> Boolean,
        ) = paint(c(color), true, test)

        inline fun paint(
            color: Int,
            inside: Boolean,
            test: (x: Double, y: Double) -> Boolean,
        ) {
            for (y in 0 until h) {
                for (x in 0 until w) {
                    val i = y * w + x
                    if ((inside && !on[i]) || !test((x - cx) / size, (y - cy) / size)) continue
                    on[i] = true
                    drawn[i] = color
                }
            }
        }

        /** The same in whole pixels from the top left. */
        inline fun pixel(
            color: String,
            inside: Boolean = false,
            test: (x: Int, y: Int) -> Boolean,
        ) = paint(c(color), inside) { x, y -> test(round(x * size + cx).toInt(), round(y * size + cy).toInt()) }

        fun done(outline: String = "140c20") {
            fun has(
                x: Int,
                y: Int,
            ) = x in 0 until w && y in 0 until h && on[y * w + x]
            for (y in 0 until h) {
                for (x in 0 until w) {
                    if (has(x, y)) {
                        pixels[y * w + x] = drawn[y * w + x]
                    } else if (has(x - 1, y) || has(x + 1, y) || has(x, y - 1) || has(x, y + 1)) {
                        pixels[y * w + x] = c(outline)
                    }
                }
            }
        }
    }

    private fun ease(t: Double) = t.coerceIn(0.0, 1.0).let { it * it * (3 - 2 * it) }

    private fun genreRpg() =
        Symbol("4a2a8a 5a34a0").run {
            val s = sin(0.785)
            val k = cos(0.785)
            // Along and across the sword.
            fun u(
                x: Double,
                y: Double,
            ) = x * k + y * s

            fun v(
                x: Double,
                y: Double,
            ) = -x * s + y * k
            val blade = 0.13 + px * 0.3
            put("dfe8f4") { x, y -> abs(u(x, y)) < blade && v(x, y) > -1.02 && v(x, y) < 0.35 }
            over("9fb0cc") { x, y -> u(x, y) > 0 && v(x, y) < 0.35 }
            put("ffc83a") { x, y -> abs(v(x, y) - 0.38) < 0.1 + px * 0.2 && abs(u(x, y)) < 0.42 }
            put("8a4a2a") { x, y -> abs(u(x, y)) < 0.1 + px * 0.2 && v(x, y) >= 0.45 && v(x, y) < 0.85 }
            put("ff5a7a") { x, y -> hypot(u(x, y), v(x, y) - 0.9) < 0.15 }
            val shine = 2.4 * mod(p * 1.6, 1.6)
            over("ffffff") { x, y -> abs(v(x, y) + 1.1 - shine) < 0.13 && v(x, y) < 0.3 }
            for (i in 0..1) {
                val t = mod(p + i * 0.5)
                if (t >= 0.4) continue
                val r = 0.3 * sin(t / 0.4 * PI)
                val left = if (i == 0) -0.62 else 0.55
                val top = if (i == 0) -0.45 else 0.55
                put("ffe88a") { x, y ->
                    (abs(x - left) < px * 0.6 && abs(y - top) < r) || (abs(y - top) < px * 0.6 && abs(x - left) < r)
                }
            }
            done()
        }

    private fun genreAdventure() =
        Symbol("1f7a5a 268a66").run {
            val t = mod(p + 0.5)
            val open = ease(t / 0.2) * (1 - ease((t - 0.8) / 0.15))
            val top = 0.02
            val wide = 0.78
            if (open > 0.02) {
                back { x, y, now ->
                    val ray = y < top && hypot(x, y - top) < 1.25 * open && sin(atan2(y - top, x) * 9 + T * p * 2) > 0.1
                    if (ray) mix(now, 0.4, c("ffe07a"), 0.6) else now
                }
            }
            val lidFoot = top - 0.5 * open
            val lidHigh = 0.42 * (1 - 0.35 * open)

            fun lid(
                x: Double,
                y: Double,
            ) = abs(x) < wide && y <= lidFoot + 0.02 && y > lidFoot - lidHigh * sqrt(max(0.0, 1 - square(square(x / wide))))

            fun box(
                x: Double,
                y: Double,
            ) = abs(x) < wide && y > top && y < 0.72

            fun coins(
                x: Double,
                y: Double,
            ) = abs(x) < 0.6 && y > top - 0.26 * open * (1 - square(x / 0.62)) - 0.05 * sin(x * 14) && y < top + 0.1
            if (open > 0.02) {
                put("3a1a14") { x, y -> abs(x) < wide - 0.06 && y > lidFoot && y < top + 0.1 }
                over("ffd23f") { x, y -> coins(x, y) }
                over("fff6c0") { x, y -> coins(x, y) && mod(floor(x / px) * 2 + floor(y / px) + step / 3, 5.0) == 0.0 }
            }
            put("b0602a") { x, y -> lid(x, y) }
            put("9a4e22") { x, y -> box(x, y) }
            over("7a3a1a") { x, y -> box(x, y) && y > 0.55 }
            over("ffc83a") { x, y -> abs(abs(x) - wide + 0.1) < 0.09 && (lid(x, y) || box(x, y)) }
            over("ffc83a") { x, y -> box(x, y) && y < top + 0.1 + px * 0.2 }
            put("ffe88a") { x, y -> abs(x) < 0.13 && y > top - 0.03 && y < top + 0.28 }
            over("5a2a14") { x, y -> abs(x) < px * 0.5 && y > top + 0.08 && y < top + 0.2 }
            done()
        }

    private fun genreAction() =
        Symbol("e0561a ea661e").run {
            val q = mod(p * 2)
            val grown = 1 - (1 - min(1.0, q / 0.35)).pow(3)
            val fade = max(0.0, (q - 0.55) / 0.45)
            val size = if (q < 0.06) 0.15 else 0.78 * grown * (1 - fade)

            fun spikes(
                x: Double,
                y: Double,
            ) = 1 + 0.38 * sin(atan2(y, x) * 9 + q)
            put("fff0a0") { x, y -> hypot(x, y) < size * spikes(x, y) }
            over("ffc02a") { x, y -> hypot(x, y) > size * 0.72 * spikes(x, y) }
            over("ffffff") { x, y -> hypot(x, y) < size * 0.42 }
            val bit = 0.13 * (1 - fade)
            if (bit > 0.03) {
                for (i in 0 until 8) {
                    val a = i * T / 8 + 0.3
                    val far = 0.2 + grown + 0.25 * fade
                    put(if (i % 2 == 1) "4a2018" else "ffe07a") { x, y ->
                        abs(x - far * cos(a) * 1.1) < bit + px * 0.2 && abs(y - far * sin(a) * 0.85) < bit + px * 0.2
                    }
                }
            }
            done("5a1408")
        }

    /** Whether [x], [y] is on in a [picture] of # and dots, a row per word. */
    private fun mark(
        picture: List<String>,
        x: Int,
        y: Int,
    ) = picture.getOrNull(y)?.getOrNull(x) ?: '.'

    private fun genreFighting() =
        Symbol("a81c2c c02a34").run {
            val q = mod(p * 2 + 0.8)
            val blue = palette("1f58b8 2a68cc")
            val ray = q > 0.28 && q < 0.6
            back { x, y, now ->
                if (ray && hypot(x, y) < 1.2 && sin(atan2(y, x) * 8) > 0.2) {
                    c("ffe07a")
                } else if (x + y * 0.45 + 0.05 * sign(sin(y * 9)) < 0) {
                    blue.round(((x + y) * size + cx + cy) / 16 - p)
                } else {
                    now
                }
            }
            val s = if (min(w, h) >= 20) 2 else 1
            val apart = round(7 * square(1 - min(1.0, q / 0.3)) + 7 * square(max(0.0, (q - 0.8) / 0.2))).toInt()
            val top = Math.floorDiv(h - 5 * s, 2)
            val leftV = w / 2 - 5 * s - 1 - apart
            val leftS = w / 2 + 1 + apart

            fun v(
                x: Int,
                y: Int,
            ) = mark(LETTER_V, Math.floorDiv(x - leftV, s), Math.floorDiv(y - top + s, s)) == '#'

            fun z(
                x: Int,
                y: Int,
            ) = mark(LETTER_S, Math.floorDiv(x - leftS, s), Math.floorDiv(y - top - s, s)) == '#'
            pixel("ffffff") { x, y -> v(x, y) }
            pixel("ffe04a") { x, y -> z(x, y) }
            pixel("a8d4ff", true) { x, y -> v(x, y) && y >= top + 2 * s }
            pixel("ff9a2a", true) { x, y -> z(x, y) && y >= top + 4 * s }
            done()
        }

    private fun genreShooters() =
        Symbol("0a5a9a 0f68ae").run {
            for (i in 0 until 7) {
                val y = (mod(i * 0.37) * h).toInt()
                val moved = (p * w * (1 + i % 2)).toInt()
                for (x in 0 until w) if (Math.floorMod(x + moved - i * 5, w) < 2 + 2 * (i % 2)) dot(x, y, c("4a98d0"))
            }

            fun height(at: Double) = round((h - 9) / 2.0 + (h - 9) / 2.0 * 0.55 * sin(T * at)).toInt()
            val top = height(p)
            for (i in 0 until 3) {
                val q = mod(p * 3 + i / 3.0)
                val row = height(p - q / 3) + 4
                val left = 11 + q * (w - 8)
                pixel("ffe04a") { x, y -> y == row && x >= left && x < left + 4 }
            }
            for (i in 0..1) {
                val q = mod(p + i * 0.5)
                val left = w + 3 - min(q, 0.8) * (w * 0.38 + 4)
                val middle = (h * (if (i == 0) 0.25 else 0.72)).toInt() + 1.5 * sin(T * (q * 2))
                if (q < 0.8) {
                    for ((r, color) in listOf(3.3 to "ff5a4a", 1.6 to "ffe0d0", 0.8 to "5a1430")) {
                        pixel(color) { x, y -> hypot(x - left, y - middle) < r }
                    }
                } else {
                    val z = (q - 0.8) / 0.2
                    pixel("ffb03a") { x, y -> hypot(x - left, y - middle).let { it < 2 + 4 * z && it > 5.2 * z } }
                }
            }
            pixel("f0f4fa") { x, y -> mark(SHIP, x - 2, y - top) == '#' }
            pixel("a8b8d0", true) { x, y -> mark(SHIP, x - 2, y - top) == '#' && y - top > 4 }
            pixel("ff8a3a") { x, y -> mark(SHIP, x - 2, y - top).let { it == 'w' || it == 'o' } }
            pixel("3ac0e8") { x, y -> mark(SHIP, x - 2, y - top) == 'c' }
            if (step % 2 == 1) pixel("ffe04a") { x, y -> x < 2 && y == top + 4 }
            done()
        }

    private fun genrePlatform() =
        Symbol("3a9ad8 48a8e4").run {
            val gap = 0.95
            val heights = doubleArrayOf(0.45, 0.2, 0.6)
            val many = (halfWidth / gap).toInt() + 3
            for (i in -many..many + 3) {
                val left = i * gap - p * 3 * gap
                val top = heights[Math.floorMod(i, 3)]
                put("8a78b8") { x, y -> abs(x - left) < 0.34 && y > top }
                over("6a5898") { x, y -> x - left > 0.12 && x - left < 0.34 && y > top }
                over("a898d0") { x, y -> x - left < -0.2 && x - left > -0.34 && y > top }
                put("ffd8a0") { x, y -> abs(x - left) < 0.38 && y >= top && y < top + 0.14 + px * 0.3 }
            }
            // A little robot: antenna, box, screen, feet.
            val on = (p * 3 + 1e-6).toInt() % 3
            val f = mod(p * 3 + 1e-6)
            val top = heights[on] + (heights[(on + 1) % 3] - heights[on]) * f - 4 * 0.62 * f * (1 - f) - 0.22
            val flat = if (f < 0.12 || f > 0.9) 0.06 else 0.0
            put("5a6478") { x, y -> abs(x) < px * 0.6 && y - top < -0.2 && y - top > -0.45 + flat }
            put("ff5a4a") { x, y -> hypot(x, y - top + 0.44 - flat) < 0.05 + px * 0.4 }
            put("ffe05a") { x, y -> abs(x) < 0.27 + flat && y - top > -0.25 + flat && y - top < 0.13 }
            over("d8a02a") { x, y -> abs(x) < 0.27 + flat && y - top > 0.02 && y - top < 0.13 }
            over("1a3a4a") { x, y -> abs(x - 0.05) < 0.2 && abs(y - top + 0.09) < 0.08 + px * 0.2 }
            over("7affe0") { x, y -> abs(abs(x - 0.06) - 0.09) < px * 0.55 && abs(y - top + 0.09) < px * 0.6 }
            put("5a6478") { x, y -> abs(abs(x) - 0.15) < 0.07 + px * 0.2 && y - top >= 0.13 && y - top < 0.22 }
            done()
        }

    /** Two gems change places, three alike flash and go, and it all grows back as it was. */
    private fun genrePuzzle() =
        Symbol("c8641a d87222").run {
            val gap = 0.62
            val swap = ease((p - 0.12) / 0.18)
            val flash = p > 0.42 && p < 0.62 && step % 2 == 1
            val gone = p >= 0.62 && p < 0.82
            val back = ease((p - 0.82) / 0.14)
            val many = (halfWidth / gap).toInt() + 2
            for (row in 0 until 3) {
                for (i in -many..many) {
                    val fallen = row == 1 && i == 1
                    val risen = row == 2 && i == 1
                    val three = risen || (row == 1 && (i == -1 || i == 0))
                    if (three && gone) continue
                    var kind = if (abs(i) <= 1) GEMS[row][i + 1] else (row * 2 + i * i) % 3
                    var top = (row - 1) * gap
                    var s = 0.25
                    if (fallen) {
                        top = swap * gap
                        kind = 2
                    }
                    if (risen) {
                        top = gap - swap * gap
                        kind = 0
                    }
                    if (p >= 0.82) {
                        if (three) s = 0.25 * back
                        if (risen) kind = 2
                        if (fallen) {
                            s = 0.25 * abs(1 - 2 * back)
                            kind = if (back < 0.5) 2 else 0
                        }
                    }

                    fun gem(
                        x: Double,
                        y: Double,
                    ) = when (kind) {
                        0 -> abs(x) + abs(y) < s * 1.18
                        1 -> hypot(x, y) < s * 1.05
                        else -> max(abs(x), abs(y)) * 1.15 < s * 1.18
                    }
                    val left = i * gap
                    val colors = GEM_COLORS[kind]
                    put(if (three && flash) "ffffff" else colors[0]) { x, y -> gem(x - left, y - top) }
                    if (three && flash) continue
                    over(colors[2]) { x, y -> gem(x - left, y - top) && x - left + y - top > 0.12 }
                    over(colors[1]) { x, y -> gem(x - left, y - top) && x - left + y - top < -0.14 }
                }
            }
            done()
        }

    private fun genreStrategy() =
        Symbol("2a4a4a 2f5252").run {
            val field = 0.5
            val path = listOf(-1 to 0, 0 to 0, 1 to 0, 1 to 1, 0 to 1, -1 to 1)
            val at = (p * 6 + 1e-6).toInt() % 6
            val moved = ease((mod(p * 6 + 1e-6) - 0.35) / 0.5)
            val (fromX, fromY) = path[at]
            val (toX, toY) = path[(at + 1) % 6]
            back { x, y, _ ->
                val column = floor((x + field / 2) / field)
                val row = floor((y + field / 2) / field)
                c(if (column == toX.toDouble() && row == toY.toDouble()) "ffd85a" else if (mod(column + row, 2.0) == 0.0) "e0d0a8" else "3f7a6a")
            }
            val left = (fromX + (toX - fromX) * moved) * field
            val top = (fromY + (toY - fromY) * moved) * field - 0.12 - 0.16 * sin(PI * moved)

            fun pawn(
                x: Double,
                y: Double,
            ) = hypot(x, y + 0.3) < 0.2 || (y >= 0.2 && y < 0.36 && abs(x) < 0.3) || (abs(y + 0.1) < 0.06 && abs(x) < 0.2) ||
                (y > -0.2 && y < 0.25 && abs(x) < 0.09 + 0.16 * ((y + 0.2) / 0.45).coerceIn(0.0, 1.0).pow(1.5) + px * 0.2)
            put("e84a5a") { x, y -> pawn(x - left, y - top) }
            over("a82a48") { x, y -> pawn(x - left, y - top) && x - left > 0.05 }
            over("ffb0b0") { x, y -> hypot(x - left + 0.07, y - top + 0.36) < 0.07 }
            done()
        }

    private fun genreRacing() =
        Symbol("d8a010 e6b020").run {
            val wide = min(halfWidth - 0.2, 1.1)

            fun flag(
                x: Double,
                y: Double,
                dark: Boolean,
            ): Boolean {
                val along = x + wide
                val high = y - 0.13 * sin(x * 3.4 - T * p * 2) * (along / wide).coerceIn(0.0, 1.0) + 0.18
                val odd = mod(floor(along / 0.3) + floor((high + 0.6) / 0.3), 2.0) == 1.0
                return along > 0 && along < 2 * wide && abs(high) < 0.6 && odd == dark
            }

            fun fold(x: Double) = cos(x * 3.4 - T * p * 2) > 0.45
            put("f8f8f4") { x, y -> flag(x, y, false) }
            put("20202c") { x, y -> flag(x, y, true) }
            over("c4c8d4") { x, y -> fold(x) && flag(x, y, false) }
            over("3c3c50") { x, y -> fold(x) && flag(x, y, true) }
            put("8a4a2a") { x, y -> abs(x + wide) < 0.06 + px * 0.4 && y > -0.9 }
            done()
        }

    /** A ball that's another sport's after each bounce. */
    private fun genreSports() =
        Symbol("2a8a3a 329844").run {
            val kind = (p * 3 + 1e-6).toInt() % 3
            val f = mod(p * 3 + 1e-6)
            val up = 4 * f * (1 - f)
            val flat = if (f < 0.1 || f > 0.92) 1.12 else 1.0
            val turn = T * f * 0.5 * (if (kind % 2 == 1) 1 else -1)
            val cos = cos(turn)
            val sin = sin(turn)

            // The ball's own directions: before and after its turning.
            fun ballY(y: Double) = (y - (0.5 - up * 0.85)) * flat + (flat - 1) * 0.5

            fun ball(
                x: Double,
                y: Double,
            ) = hypot(x / flat, ballY(y)) < 0.44

            fun u(
                x: Double,
                y: Double,
            ) = x / flat * cos + ballY(y) * sin

            fun v(
                x: Double,
                y: Double,
            ) = -x / flat * sin + ballY(y) * cos
            put("1a5a28") { x, y -> abs(y - 0.94) < px * 0.6 && abs(x) < 0.5 - 0.3 * up }
            when (kind) {
                0 -> {
                    put("f08a3a") { x, y -> ball(x, y) }
                    over("5a2a14") { x, y ->
                        val a = u(x, y)
                        val b = v(x, y)
                        ball(x, y) && (abs(a) < px * 0.5 || abs(b) < px * 0.5 || (abs(abs(a) - 0.36) < px * 0.45 && abs(b) < 0.3))
                    }
                }
                1 -> {
                    put("ffffff") { x, y -> ball(x, y) }
                    over("20202c") { x, y ->
                        val r = hypot(u(x, y), v(x, y))
                        ball(x, y) && (r < 0.14 || (r > 0.33 && sin(atan2(v(x, y), u(x, y)) * 5) > 0.35))
                    }
                }
                else -> {
                    put("d8f04a") { x, y -> ball(x, y) }
                    over("ffffff") { x, y -> ball(x, y) && abs(hypot(abs(u(x, y)) - 0.52, v(x, y)) - 0.32) < px * 0.5 }
                }
            }
            if (kind != 1) over(if (kind == 0) "c8642a" else "a8c030") { x, y -> ball(x, y) && x / flat + ballY(y) > 0.42 }
            done()
        }

    private fun genreHorror() =
        Symbol("1a1424 221a30").run {
            val blinks = p >= 0.42 && p <= 0.58
            val open = if (blinks) abs(p - 0.5) / 0.08 else 1.0
            val look = if (blinks) 0.0 else 0.24 * sin(T * p * 2)
            val wide = min(halfWidth - 0.1, 1.05)

            fun eye(
                x: Double,
                y: Double,
            ) = abs(x) < wide && abs(y) < max(0.62 * open * max(0.0, 1 - square(x / wide)), px * 0.55)
            put(if (open > 0.15) "f4e8c8" else "7a2030") { x, y -> eye(x, y) }
            if (open > 0.15) {
                over("d84a4a") { x, y ->
                    eye(x, y) && abs(sin(atan2(y, x) * 4 + hypot(x - look, y) * 3)) < 0.16 && hypot(x, y) > 0.6
                }
                over("c8201c") { x, y -> hypot(x - look, y) < 0.42 }
                over("ff7a1a") { x, y -> hypot(x - look, y) < 0.32 }
                over("0a0408") { x, y -> abs(x - look) < 0.11 && abs(y) < 0.36 }
                over("ffffff") { x, y -> hypot(x - look + 0.15, y + 0.2) < 0.08 + px * 0.2 }
            }
            done("8a1420")
        }

    private fun genreMusic() =
        Symbol("c02a8a d03698").run {
            listOf("5af0ff", "5affa0", "ffe85a", "ff9a4a", "fff0f8").forEachIndexed { i, color ->
                val left = (i - 2) * 0.4
                val high = 0.55 + 0.38 * sin(T * (p * (2 + i % 2) + i * 0.27)) + 0.1 * sin(T * (p * 5 + i * 0.4))
                val top = 0.8 - 1.5 * high.coerceIn(0.12, 1.0)

                fun bar(
                    x: Double,
                    y: Double,
                ) = abs(x - left) < 0.15 + px * 0.1 && y < 0.8 && y > top
                put(color) { x, y -> bar(x, y) }
                over("5a1040") { x, y -> bar(x, y) && mod(floor(y / px + 50), 3.0) == 0.0 }
            }
            done("4a0a3a")
        }

    // The strip on a disc's case, 4 x 38: scenes redrawn so that the action runs up and down (mocks/spine.py).

    /** Draws [art]'s own version for the strip; false if it has none and the usual one does. */
    private fun drawSpine(art: MovingArt): Boolean {
        when (art) {
            MovingArt.BLACK_HOLE -> spineBlackHole()
            MovingArt.WARP -> spineWarp()
            MovingArt.COMET -> spineComet()
            MovingArt.FIREWORKS -> spineFireworks()
            MovingArt.CODE_RAIN -> spineCodeRain()
            MovingArt.CIRCUIT -> spineCircuit()
            MovingArt.HEARTBEAT -> spineHeartbeat()
            MovingArt.LAVA_LAMP -> spineLavaLamp()
            MovingArt.LINE_CLEAR -> spineLineClear()
            MovingArt.BLOCK_SPIRAL -> spineBlockSpiral()
            MovingArt.NEON_BLOCKS -> spineNeonBlocks()
            MovingArt.DUNGEON -> spineDungeon()
            MovingArt.CRYSTAL -> spineCrystal()
            MovingArt.STAR_BATTLE -> spineStarBattle()
            MovingArt.SPEED_TUNNEL -> spineSpeedTunnel()
            MovingArt.DARK_HALLWAY -> spineDarkHallway()
            MovingArt.RADAR -> spineRadar()
            MovingArt.STORM -> spineStorm()
            MovingArt.PETALS -> spinePetals()
            MovingArt.LOW_POLY_PLANET -> {
                // A slice of the whole picture.
                val whole = MovingPainter(h, h, p).apply { lowPolyPlanet() }.pixels
                for (y in 0 until h) for (x in 0 until w) pixels[y * w + x] = whole[y * h + (h - w) / 2 + x]
            }
            else -> return false
        }
        return true
    }

    private fun spineBlackHole() {
        val disc = palette("5a1a0a a83a10 ff7a1a ffc24a fff2c0")
        fill { x, y ->
            val d = abs(y - cy)
            when {
                d <= 2.6 -> c("000000")
                d <= 3.7 -> c("fff2c0")
                d < 15 -> disc.at((1.15 - (d - 3) / 13) * (0.45 + 0.55 * mod(sqrt(d + 1) * 1.1 + p * 2 + x * 0.09 * sign(y - cy))))
                else -> c("05030f")
            }
        }
        for (i in 0 until 6) {
            val b = chance(i, 1, 71)
            if (mod(p + b) < 0.7) dot((chance(i, 0, 71) * w).toInt(), (if (i % 2 == 1) b * 5 else h - 1 - b * 5).toInt(), c("9a92c8"))
        }
    }

    private fun spineWarp() {
        val colors = palette("3a3a78 7a86d8 bcd4ff ffffff")
        fill { _, _ -> c("04040f") }
        for (i in 0 until 14) {
            val q = mod(p * (1 + i % 2) + chance(i, 1, 72))
            val far = q * q * (cy + 5)
            val length = 1 + q * q * 7
            val up = i % 2 == 0
            val head = if (up) cy - far else cy + far
            put(colors[min(3, (q * 4).toInt())]) { x, y ->
                x == (i % w).toDouble() && if (up) y <= head && y > head - length else y >= head && y < head + length
            }
        }
    }

    private fun spineComet() {
        val sky = palette("0a0a2e 161650 2a1f6a")
        val tail = palette("ffffff fff0b0 7ff0ff 3aa8ff 3a5ae0 33309a")
        fill { _, y -> sky.at(y / h) }
        for (i in 0 until 9) {
            if (mod(p * 2 + chance(i, 2, 73)) < 0.75) dot((chance(i, 0, 73) * w).toInt(), (chance(i, 1, 73) * h).toInt(), c("c8c8ff"))
        }
        change { x, y, now ->
            val d = p * (h + 18) - 1 - y
            val wide = if (d < 2) 1.2 else if (d < 8) 2.1 - d * 0.12 else 0.6
            if (d >= 0 && d < 17 && abs(x - 1.5) < wide) tail.at(d / 17) else now
        }
    }

    private fun spineFireworks() {
        val night = palette("060818 0b1030 141a48")
        fill { _, y -> night.at(y / h) }
        listOf(0.3 to "ff5c7a", 0.62 to "ffd23f", 0.16 to "4df0ff").forEachIndexed { i, (at, color) ->
            val q = mod(p + i / 3.0)
            val top = h * at
            if (q < 0.3) {
                put(c("fff2c0")) { x, y -> x == (1 + i % 2).toDouble() && abs(y - (h - (h - top) * q / 0.3)) < 1.4 }
            } else if (q < 0.95) {
                val z = (q - 0.3) / 0.65
                val r = 9 * (1 - square(1 - z))
                put(c(if (z < 0.15) "ffffff" else color)) { x, y ->
                    abs(y - top) <= r && abs(y - top) > r * z - 1 && ((x + y).toInt() + if (z > 0.5) step else 0) % 2 == 0
                }
            }
        }
    }

    private fun spineCodeRain() {
        val green = palette("d8ffe0 5cff7a 2ad84a 179a34 0c5a20 063512")
        fill { x, y ->
            val i = x.toInt()
            val length = doubleArrayOf(13.0, 9.0, 16.0, 8.0)[i % 4]
            val d = mod(p * (1 + i % 2) + doubleArrayOf(0.0, 0.55, 0.3, 0.8)[i % 4]) * (h + 12) - y
            if (d >= 0 && d < length && chance(i, y.toInt(), 2) > 0.15) green.at(d / length) else c("020a04")
        }
    }

    private fun spineCircuit() {
        fill { px, py ->
            val x = px.toInt()
            val y = py.toInt()
            val left = y / 8 % 2 == 0
            val d = mod(p * 2 * h - y, h.toDouble())
            when {
                y % 8 == 4 && x == (if (left) 3 else 0) -> c("e8c04a")
                y % 8 == 4 && x == (if (left) 2 else 1) -> c("14523e")
                x == (if (left) 1 else 2) || (y % 8 == 0 && (x == 1 || x == 2)) ->
                    c(if (d < 2) "eafff4" else if (d < 5) "4dffb0" else if (d < 8) "1fae78" else "14523e")
                else -> c("06241c")
            }
        }
    }

    private fun spineHeartbeat() {
        fun line(y: Double): Double {
            val u = y / h
            val beat = 2.2 * exp(-square((u - 0.42) * 16)) - 1.4 * exp(-square((u - 0.52) * 18)) + 0.9 * exp(-square((u - 0.75) * 12))
            return round(1 + beat).coerceIn(0.0, 3.0)
        }
        fill { x, y ->
            val a = line(y)
            val b = line(y - 1)
            val d = mod(p * (h + 6) - y, h + 6.0)
            if (x >= min(a, b) && x <= max(a, b)) {
                c(if (d < 2) "f0fff6" else if (d < 10) "3dffa0" else if (d < 18) "1fae6a" else "115a3a")
            } else {
                c(if (y.toInt() % 5 == 0) "0c2a20" else "061410")
            }
        }
    }

    private fun spineLavaLamp() {
        val colors = palette("2a0a3a 4a0f4f 8a1650 e0392f ff7a1f ffd23f")
        val sizes = doubleArrayOf(3.4, 2.6, 2.2, 1.8)
        val starts = doubleArrayOf(0.0, 0.45, 0.2, 0.75)
        fill { x, y ->
            var f = 0.0
            for (i in 0 until 4) {
                val top = h * (0.5 + 0.56 * cos(T * (p * (if (i == 2) 2 else 1) + starts[i])))
                f += square(sizes[i]) / (square(x - 1.5 - 0.7 * sin(T * (p + starts[i]))) + square(y - top) + 1)
            }
            colors.at((f - 0.35) * 0.75)
        }
    }

    /** A block of 2 x 2, its corner lit. */
    private fun smallBlock(
        x: Int,
        y: Int,
        colors: IntArray,
    ) {
        for (v in 0..1) for (u in 0..1) dot(x + u, y + v, if (u + v == 0) colors[0] else colors[1])
    }

    private fun spineLineClear() {
        val back = palette("10203a 16304e")
        fill { _, y -> back.at(y / h) }
        val gone = step >= 20
        val drop = if (!gone) 0 else if (step < 25) min(2, step - 20) else max(0, 2 - (step - 24))
        for (r in 0 until 7) {
            for (column in 0 until w / 2) {
                if ((r == 6 && ((gone && step < 25) || column == 1)) || (r == 0 && column == 1)) continue
                smallBlock(column * 2, h - 14 + r * 2 + drop, blockColors[(column * 3 + r * 5) % 7])
            }
        }
        if (!gone) smallBlock(2, round(-2 + min(1.0, step / 11.0) * h).toInt(), blockColors[1])
        if (step in 12..19) put(c(if (step % 2 == 1) "ffffff" else "fff0a0")) { _, y -> y >= h - 2 }
    }

    /** Two strands of blocks winding round each other. */
    private fun spineBlockSpiral() {
        val back = palette("160a2e 220f44 2e155a")
        fill { _, y -> back.at(abs(y / h - 0.5) * 2) }
        for (strand in 0..1) {
            val way = if (strand == 1) 1 else -1
            for (i in 0 until h / 2) {
                val a = T * (i / 9.5 - p * 2)
                val x = round(1 + 1.2 * sin(a) * way).toInt()
                val colors = blockColors[(i / 2 + strand * 3) % 7]
                if (cos(a) * way > 0) smallBlock(x, i * 2, colors) else dot(x, i * 2, colors[2])
            }
        }
    }

    private fun spineNeonBlocks() {
        fill { _, _ -> c("05060f") }
        for (i in 0 until 5) {
            val top = round((h + 8) * (1 - mod(p + i / 5.0)) - 6).toInt()
            val high = intArrayOf(4, 6, 4, 5, 4)[i]
            val colors = blockColors[i * 2 % 7]
            val glow = 0.8 + 0.2 * sin(T * (p * 2 + i / 5.0))
            for (y in top until top + high) {
                for (x in 0 until w) {
                    val edge = x == 0 || x == w - 1 || y == top || y == top + high - 1
                    dot(x, y, if (edge) lit(colors[0], glow) else lit(colors[2], 0.45))
                }
            }
        }
    }

    private fun spineDungeon() {
        val bricks = palette("4a3a58 5a4868")
        fill { x, y ->
            val row = y.toInt() / 3
            val along = x.toInt() + row % 2 * 2
            var light = 0.0
            for (i in 0..1) light += exp(-square((y - (8 + 19 * i)) / (7 + 1.2 * sin(T * (p * 3 + i * 0.4)))))
            val wall = if (y.toInt() % 3 == 2 || along % 4 == 3) c("1a1428") else bricks.at(chance(along / 4, row, 4))
            mix(wall, 0.3 + 1.1 * light, c("602808"), light)
        }
        for (i in 0..1) {
            val top = 9 + 19 * i
            put(c("8a5a2a")) { x, y -> (x == 1.0 || x == 2.0) && y >= top && y < top + 4 }

            fun flame(
                x: Double,
                y: Double,
                high: Double,
                wide: Double,
                more: Double,
            ): Boolean {
                val t = (top - y) / (6 + 1.3 * sin(T * (p * 3 + i * 0.4)))
                return t > 0 && t < high && abs(x - 1.5 - 0.9 * t * sin(T * (p * 2 + i * 0.5) + y * 0.6)) < wide * (1 - t) + more
            }
            put(c("ff7a1a")) { x, y -> flame(x, y, 1.0, 2.0, 0.3) }
            put(c("ffe07a")) { x, y -> flame(x, y, 0.6, 1.1, 0.0) }
        }
    }

    private fun spineCrystal() {
        val back = palette("0a1230 182a66 101c48 0a1230")
        val facets = palette("8a1f5a c83a7a ff7aa0 ffe0e4 ff7aa0 c83a7a")
        fill { x, py ->
            val y = (py - cy) / 13
            val u = (x - 1.5) / max((if (y < -0.3) (y + 1) / 0.7 else (1 - y) / 1.3) * 2.4, 0.01)
            if (abs(y) < 1 && abs(u) <= 1) {
                facets.at(mod(floor((asin(u) / T + p) * 6 + if (y > -0.3) 0.5 else 0.0), 6.0) / 6 + 0.01)
            } else {
                back.at(py / h)
            }
        }
        for (i in 0 until 5) {
            if (mod(p + chance(i, 2, 75)) < 0.35) dot((chance(i, 0, 75) * w).toInt(), ((i / 5.0 + 0.08) * h).toInt(), c("ffffff"))
        }
    }

    private fun spineStarBattle() {
        val sky = palette("08061c 100a30 1a1040")
        fill { _, y -> sky.at(y / h) }
        for (i in 0 until 8) {
            dot((chance(i, 0, 76) * w).toInt(), (mod(chance(i, 1, 76) + p * (1 + i % 2)) * h).toInt(), c(if (i % 2 == 0) "4a4a80" else "8a8ac0"))
        }
        val foes = listOf(5 to 0.3, 14 to 0.63, 23 to 0.96)
        foes.forEachIndexed { i, (at, time) ->
            val top = at + round(sin(T * (p + i * 0.3)))
            val hit = mod(p - time)
            if (hit < 0.14) {
                put(c(if (hit < 0.07) "ffd23f" else "ff8a3a")) { x, y -> hypot(x - 1.5, y - top).let { it < 1 + hit * 26 && it > hit * 18 - 0.5 } }
            } else if (hit > 0.4) {
                put(palette("d83a8a 9a5ce8 3aa0e0")[i]) { x, y -> abs(y - top) <= 1 && !(y == top + 1 && (x == 1.0 || x == 2.0)) }
                put(c("ffe0f0")) { x, y -> y == top && (x == 1.0 || x == 2.0) }
            }
        }
        // The shots stop at the nearest one.
        val nearest = foes.filter { mod(p - it.second) > 0.4 }.maxOfOrNull { it.first } ?: -5
        for (i in 0 until 3) {
            val top = h - 6 - mod(p * 3 + i / 3.0) * h
            put(c("7affd0")) { x, y -> (x == 1.0 || x == 2.0) && abs(y - top) < 1.2 && y > nearest + 1 }
        }
        val ship = h - 5
        for (y in ship until h) {
            for (x in 0 until 4) {
                val inside = x == 1 || x == 2
                if (inside && y < ship + 4) dot(x, y, c("d0e4f0"))
                if (inside && y == ship + 4 && step % 2 == 0) dot(x, y, c("ff9a3a"))
                if (!inside && y >= ship + 2 && y < ship + 4) dot(x, y, c("2aa0a0"))
            }
        }
    }

    private fun spineSpeedTunnel() {
        val walls = palette("1a0a4a 2a1478 1a0a4a 0f0630")
        fill { _, y ->
            val d = abs(y - cy) + 0.6
            val v = ln(d) * 1.25 - p * 2
            val dim = (d / 7).coerceIn(0.35, 1.0)
            when {
                d < 1.7 -> c("f0fff8")
                mod(v) < 0.28 -> lit(c(if (mod(floor(v), 2.0) == 0.0) "ff9a2a" else "20e0d0"), dim)
                else -> lit(walls.at(mod(floor((9 / d + p) * 4), 4.0) / 4 + 0.01), dim * (d / 9).coerceIn(0.3, 1.0))
            }
        }
    }

    private fun spineDarkHallway() {
        val out = step in intArrayOf(6, 7, 9, 19, 22, 23)
        fill { px, y ->
            val x = px.toInt()
            val side = x == 0 || x == 3
            val color =
                when {
                    y > h * 0.62 -> if ((x / 2 + y.toInt() / 3) % 2 == 0) "4a3a34" else "6a5444"
                    y > h * 0.3 -> if (side || y < h * 0.3 + 1) "2a1410" else "6a2a24"
                    else -> "5a6a58"
                }
            when {
                step in 10..18 && side && y == floor(h * 0.8) -> c("ff4a3a")
                y >= 1 && y < 3 -> c(if (out) "6a7058" else "f4ffd8")
                else -> lit(c(color), (1.1 - 1.1 * y / h).coerceIn(0.12, 1.0) * if (out) 0.35 else 1.0)
            }
        }
    }

    private fun spineRadar() {
        fill { x, y ->
            val d = mod(p * h - y, h.toDouble())
            val back = if (y.toInt() % 6 == 4 && x == 0.0) "1f8a5a" else if (y.toInt() % 6 == 1) "0f3a28" else "04140e"
            if (d < 1) c("c8ffe0") else mix(c(back), 1.0, c("2ae08a"), 0.8 * exp(-d / 7))
        }
        for ((left, top) in listOf(2 to 6, 1 to 17, 2 to 29)) {
            val s = mod(p - top / h.toDouble())
            if (s >= 0.75) continue
            val r = if (s < 0.3) 1 else 0
            put(c(if (s < 0.12) "fff0a0" else if (s < 0.45) "ff8a3a" else "8a5a2a")) { x, y -> abs(x - left) <= r && abs(y - top) <= r }
        }
    }

    private fun spineStorm() {
        val flash =
            when (step) {
                in 6..9 -> doubleArrayOf(1.0, 0.5, 0.9, 0.25)[step - 6]
                in 20..21 -> doubleArrayOf(0.9, 0.4)[step - 20]
                else -> 0.0
            }
        val clouds = palette("0d0f22 171a36 242a52 38406e")
        fill { x, y -> clouds.at(0.35 + (sin(y * 0.35 + T * p) + sin(y * 0.18 - T * p + 2) + 0.5 * sin(x * 0.9)) * 0.16 + flash * 0.35) }
        for (i in 0 until 7) {
            val top = mod(p * 3 + chance(i, 1, 78)) * (h + 4) - 4
            put(c("5a6aa8")) { x, y -> x == (i % w).toDouble() && y > top && y < top + 3 }
        }
        if (flash > 0.2) {
            put(c(if (flash > 0.6) "ffffff" else "c8b8ff")) { x, y ->
                val z = mod(y + if (p < 0.5) 0 else 5, 10.0)
                abs(x - round((if (z < 5) z else 10 - z) * 0.75)) <= (if (flash > 0.6) 0.9 else 0.4)
            }
        }
    }

    private fun spinePetals() {
        val sky = palette("ffe3ee ffd0e2 f9b8d4 e89cc4")
        fill { x, y -> if (abs(x - (1.5 + 1.6 * sin(y * 0.17 + 0.6))) < 0.7) c("8a5060") else sky.at(y / h) }
        for ((x, y) in listOf(0 to 3, 2 to 9, 1 to 19, 2 to 30)) {
            for (v in 0..1) for (u in 0..1) dot(x + u, y + v, c(if (u + v == 0) "fff2a8" else "ff8ab8"))
        }
        for (i in 0 until 6) {
            val x = round(1.5 + 1.6 * sin(T * (p * 2 + i * 0.23))).toInt()
            val y = round(mod(p + chance(i, 1, 79)) * (h + 3) - 2).toInt()
            val flat = sin(T * (p * 2 + i * 0.4)) > 0
            val color = c(if (i % 3 != 0) "ff3d8a" else "ffffff")
            dot(x, y, color)
            if (flat) dot(x + 1, y, color) else dot(x, y + 1, color)
        }
    }

    private companion object {
        val RINGS = doubleArrayOf(0.34, 0.67, 1.0)
        val LETTER_V = listOf("#...#", "#...#", "#...#", ".#.#.", "..#..")
        val LETTER_S = listOf("#####", "#....", "#####", "....#", "#####")
        val SHIP =
            listOf("#.........", "##........", "###ww.....", ".#######..", "o##ccc####", ".#######..", "###ww.....", "##........", "#.........")
        val GEMS = listOf(listOf(1, 2, 1), listOf(0, 0, 2), listOf(2, 1, 0))
        val GEM_COLORS =
            listOf(
                listOf("ff4a6a", "ffb0c0", "b02048"),
                listOf("4ae0a0", "c0ffe0", "1f9a68"),
                listOf("5aa8ff", "c8e4ff", "2a68c8"),
            )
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
