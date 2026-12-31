package com.swordfish.lemuroid.app.mobile.shared.compose.ui

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.sin

/** What a cartridge colour does across the label (owner, 2026-12-24). */
enum class PaintKind {
    SOLID,
    FADE,
    DIAGONAL,
    SPLIT,
    GALAXY,
    RAINBOW,
    HOLO,
    CAMO,
    LAVA,
    MARBLE,
    CANDY,
    CHECKER,
    DOTS,
    DMG,
    CHROME,
    NEON,
    GLITCH,

    /** Two or more colours in flat bands, top to bottom (two-tone, three-tone, tones; 2026-12-27). */
    BANDS,

    /** A smooth fade through two to four colours, top to bottom (gradients, 2026-12-27). */
    STOPS,

    /** A drawing that moves on the pixel art carts and stands still elsewhere ([MovingArt], 2026-12-31). */
    MOVING,
}

/**
 * One entry of [CartridgePalette]: a plain colour or a special. [shade] gives the final colour of a
 * label pixel from where it sits on the label (fx, fy 0..1, [aspect] = label width / height) and the
 * label's own light texture (t 0..1, dark to light), so every special keeps the mottled look.
 */
data class CartridgePaint(
    val kind: PaintKind,
    val a: Color,
    val b: Color = a,
    /** [PaintKind.BANDS] and [PaintKind.STOPS]: the colours, top to bottom. */
    val stops: List<Color> = emptyList(),
    /** [PaintKind.MOVING]: which. */
    val art: MovingArt? = null,
) {
    val special: Boolean get() = kind != PaintKind.SOLID

    /** The one colour that stands for it (arcade stripes and board, motion effects). */
    val base: Color
        get() =
            when (kind) {
                PaintKind.SOLID, PaintKind.DOTS, PaintKind.NEON, PaintKind.GLITCH, PaintKind.MOVING -> a
                PaintKind.LAVA -> b
                PaintKind.BANDS, PaintKind.STOPS -> stops[stops.size / 2]
                else -> androidx.compose.ui.graphics.lerp(a, b, 0.5f)
            }

    /**
     * Final colour (opaque RGB int). [dark], [lift] and [curve] are the plain-colour ramp of the
     * finish (see CartridgeRecolor.paint); specials with their own look ignore them.
     */
    fun shade(
        fx: Float,
        fy: Float,
        aspect: Float,
        t: Float,
        x: Int,
        y: Int,
        dark: Float = 0.22f,
        lift: Float = 56f,
        curve: Float = 1f,
    ): Int {
        val tc = if (curve != 1f) t.toDouble().pow(curve.toDouble()).toFloat() else t
        return when (kind) {
            PaintKind.SOLID -> ramp(a, tc, dark, lift)
            PaintKind.FADE -> ramp(mix(a, b, fy), tc, dark, lift)
            PaintKind.DIAGONAL -> ramp(mix(a, b, (fx + fy) / 2f), tc, dark, lift)
            PaintKind.SPLIT -> ramp(if (fy < 0.5f) a else b, tc, dark, lift)
            PaintKind.GALAXY -> {
                // Tiny fixed stars over a navy-to-purple fade.
                if (hash(x, y) % 70 == 0) rgb(1f, 1f, 1f) else ramp(mix(a, b, fy), tc, dark, lift)
            }
            PaintKind.RAINBOW -> scaled(hsv(fx * 0.85f, 0.8f, 0.92f), 0.6f + 0.4f * tc)
            PaintKind.HOLO -> scaled(hsv((fx * 0.6f + fy * 0.4f + tc * 0.5f) % 1f, 0.45f, 1f), 0.75f + 0.25f * tc)
            PaintKind.CAMO -> {
                val n = noise(fx * 5f * aspect, fy * 5f) * 0.75f + tc * 0.25f
                val c =
                    when {
                        n < 0.4f -> a
                        n < 0.58f -> Color(0xFF7A8A44)
                        else -> b
                    }
                scaled(c, 0.85f + 0.3f * tc)
            }
            PaintKind.LAVA -> {
                val n = noise(fx * 4f * aspect, fy * 4f) * 0.6f + tc * 0.4f
                val k = ((n - 0.45f) * 3f).coerceIn(0f, 1f)
                val c = mix(a, b, k)
                if (k > 0.8f) scaled(mix(c, Color(0xFFFFD24A), 0.5f), 1f) else scaled(c, 1f)
            }
            PaintKind.MARBLE -> {
                val k = ((sin(((fx * 6f + fy * 3f + tc * 6f) * PI).toFloat()) + 1f) / 2f)
                scaled(mix(a, b, k * 0.5f), 1f)
            }
            PaintKind.CANDY -> {
                val stripe = floor((fx * aspect + fy) * 8f).toInt() % 2 == 0
                scaled(if (stripe) a else b, 0.8f + 0.2f * tc)
            }
            PaintKind.CHECKER -> {
                val on = (floor(fx * aspect * 6f).toInt() + floor(fy * 6f).toInt()) % 2 == 0
                scaled(if (on) a else b, 0.85f + 0.15f * tc)
            }
            PaintKind.DOTS -> {
                val cx = frac(fx * aspect * 8f) - 0.5f
                val cy = frac(fy * 8f) - 0.5f
                scaled(if (cx * cx + cy * cy < 0.06f) b else a, 0.8f + 0.2f * tc)
            }
            PaintKind.DMG -> {
                val greens = DMG_GREENS
                scaled(greens[(tc * 4f).toInt().coerceIn(0, 3)], 1f)
            }
            PaintKind.CHROME -> {
                val k = abs(sin((fy * PI * 1.5 + 0.3).toFloat()))
                val v = (k * 200f + 40f + tc * 30f).coerceIn(0f, 255f) / 255f
                rgb(v, v, (v * 1.03f).coerceAtMost(1f))
            }
            PaintKind.NEON -> {
                if (abs(fx - 0.5f) > 0.46f || abs(fy - 0.5f) > 0.46f) scaled(b, 1f) else scaled(a, 0.55f + 0.45f * tc)
            }
            PaintKind.GLITCH -> {
                val band = floor(fy * 30f).toInt() % 5 == 0
                scaled(if (band) b else a, 0.6f + 0.4f * tc)
            }
            PaintKind.MOVING -> Color(stillPixel(fx, fy, aspect)).let { scaled(it, 0.8f + 0.2f * tc) }
            PaintKind.BANDS -> ramp(stops[(fy * stops.size).toInt().coerceIn(0, stops.size - 1)], tc, dark, lift)
            PaintKind.STOPS -> {
                val p = fy.coerceIn(0f, 1f) * (stops.size - 1)
                val i = p.toInt().coerceIn(0, stops.size - 2)
                ramp(mix(stops[i], stops[i + 1], p - i), tc, dark, lift)
            }
        }
    }

    /** On a picture with small pixels: still, in drawn pixels of about a pixel art cart's size. */
    private fun stillPixel(
        fx: Float,
        fy: Float,
        aspect: Float,
    ): Int {
        val spine = aspect < 0.25f
        val w = if (spine) MovingArt.SPINE_WIDTH else if (aspect >= 1f) 36 else (36 * aspect).toInt()
        val h = if (spine) MovingArt.SPINE_HEIGHT else if (aspect >= 1f) (36 / aspect).toInt().coerceAtLeast(4) else 36
        val kept = lastStill
        val still =
            if (kept != null && kept.art == art && kept.width == w && kept.pixels.size == w * h) {
                kept
            } else {
                Still(art!!, w, art.frame(w, h, MovingArt.STILL)).also { lastStill = it }
            }
        return still.pixels[(fy * h).toInt().coerceIn(0, h - 1) * w + (fx * w).toInt().coerceIn(0, w - 1)]
    }

    private class Still(val art: MovingArt, val width: Int, val pixels: IntArray)

    /** Swatch for the colour picker. */
    fun swatch(): Brush =
        when (kind) {
            PaintKind.SOLID -> Brush.linearGradient(listOf(a, a))
            PaintKind.RAINBOW ->
                Brush.horizontalGradient(
                    listOf(Color(0xFFE84848), Color(0xFFF2D02E), Color(0xFF3CC870), Color(0xFF4878E8), Color(0xFF9A50D8)),
                )
            PaintKind.HOLO -> Brush.linearGradient(listOf(Color(0xFFA8F0F0), Color(0xFFF0B8E8), Color(0xFFF0F0A8), Color(0xFFA8C8F8)))
            PaintKind.DMG -> Brush.verticalGradient(DMG_GREENS)
            PaintKind.CHROME -> Brush.verticalGradient(listOf(Color(0xFF5A5E64), Color(0xFFF0F2F4), Color(0xFF7A7E84)))
            PaintKind.NEON -> Brush.radialGradient(listOf(a, mix(a, Color.Black, 0.35f)))
            PaintKind.CAMO -> Brush.linearGradient(listOf(a, Color(0xFF7A8A44), b, a))
            PaintKind.LAVA -> Brush.linearGradient(listOf(a, b, a))
            PaintKind.SPLIT -> Brush.verticalGradient(0f to a, 0.5f to a, 0.5f to b, 1f to b)
            PaintKind.BANDS ->
                Brush.verticalGradient(
                    *stops.flatMapIndexed { i, c ->
                        listOf(i.toFloat() / stops.size to c, (i + 1).toFloat() / stops.size to c)
                    }.toTypedArray(),
                )
            PaintKind.STOPS -> Brush.verticalGradient(stops)
            PaintKind.CANDY, PaintKind.CHECKER, PaintKind.DOTS, PaintKind.GLITCH ->
                Brush.linearGradient(listOf(a, b, a, b, a))
            else -> Brush.verticalGradient(listOf(a, b))
        }

    companion object {
        // A picture is asked for pixel by pixel: the one being painted is kept.
        @Volatile
        private var lastStill: Still? = null

        private val DMG_GREENS = listOf(Color(0xFF0F380F), Color(0xFF306230), Color(0xFF8BAC0F), Color(0xFF9BBC0F))

        private fun ramp(
            c: Color,
            t: Float,
            dark: Float,
            lift: Float,
        ): Int {
            val r = c.red * 255f
            val g = c.green * 255f
            val b = c.blue * 255f
            val lr = minOf(255f, r * 0.95f + lift)
            val lg = minOf(255f, g * 0.95f + lift)
            val lb = minOf(255f, b * 0.95f + lift)
            return pack(r * dark * (1f - t) + lr * t, g * dark * (1f - t) + lg * t, b * dark * (1f - t) + lb * t)
        }

        private fun scaled(
            c: Color,
            k: Float,
        ): Int = pack(c.red * 255f * k, c.green * 255f * k, c.blue * 255f * k)

        private fun rgb(
            r: Float,
            g: Float,
            b: Float,
        ): Int = pack(r * 255f, g * 255f, b * 255f)

        private fun pack(
            r: Float,
            g: Float,
            b: Float,
        ): Int =
            (0xFF shl 24) or (r.toInt().coerceIn(0, 255) shl 16) or (g.toInt().coerceIn(0, 255) shl 8) or
                b.toInt().coerceIn(0, 255)

        private fun mix(
            a: Color,
            b: Color,
            k: Float,
        ): Color = androidx.compose.ui.graphics.lerp(a, b, k.coerceIn(0f, 1f))

        private fun hsv(
            h: Float,
            s: Float,
            v: Float,
        ): Color = Color.hsv((((h % 1f) + 1f) % 1f) * 360f, s, v)

        private fun frac(v: Float): Float = v - floor(v)

        private fun hash(
            x: Int,
            y: Int,
        ): Int {
            var h = x * 374761393 + y * 668265263
            h = (h xor (h ushr 13)) * 1274126177
            return (h xor (h ushr 16)) and 0x7FFFFFFF
        }

        /** Smooth value noise 0..1 (camo and lava blobs). */
        private fun noise(
            x: Float,
            y: Float,
        ): Float {
            val x0 = floor(x).toInt()
            val y0 = floor(y).toInt()
            val fx = x - x0
            val fy = y - y0
            val sx = fx * fx * (3 - 2 * fx)
            val sy = fy * fy * (3 - 2 * fy)
            fun v(
                i: Int,
                j: Int,
            ) = (hash(i, j) % 1000) / 999f
            val top = v(x0, y0) * (1 - sx) + v(x0 + 1, y0) * sx
            val bottom = v(x0, y0 + 1) * (1 - sx) + v(x0 + 1, y0 + 1) * sx
            return top * (1 - sy) + bottom * sy
        }
    }
}
