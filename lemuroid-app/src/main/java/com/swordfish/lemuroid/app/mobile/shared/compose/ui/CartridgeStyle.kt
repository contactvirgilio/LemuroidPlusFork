package com.swordfish.lemuroid.app.mobile.shared.compose.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import com.swordfish.lemuroid.lib.library.db.entity.Game
import kotlin.random.Random

/** Predefined cartridge colors. The first 8 keep their indexes so saved colors stay the same. */
object CartridgePalette {
    val colors: List<Color> =
        listOf(
            Color(0xFFD63C3C),
            Color(0xFFEC8428),
            Color(0xFFE6BE32),
            Color(0xFF3CAA5A),
            Color(0xFF28AAAA),
            Color(0xFF3C6EDC),
            Color(0xFF8C50D2),
            Color(0xFFE864AA),
            // Added 2026-12-03 (owner): black, smoke grey, cream, navy, gold, silver, lime, atomic purple.
            Color(0xFF2B2B2E),
            Color(0xFF7C8088),
            Color(0xFFE9E0C8),
            Color(0xFF243A73),
            Color(0xFFC9A23A),
            Color(0xFFB8BEC6),
            Color(0xFF9BD43A),
            Color(0xFF7B4FB8),
        )
}

/** How the plastic (or disc) looks. [code] is what is saved; matte and sparkly keep their old codes. */
enum class CartridgeFinish(val code: Char) {
    MATTE('m'),
    SPARKLY('s'),
    CLEAR('c'),
    METALLIC('t'),
    PEARL('p'),
    GLOW('g'),
    RAINBOW('r'),
    ;

    companion object {
        /**
         * Matte, Clear and Glow removed for cartridges (owner, 2026-12-03); a saved one is drawn with the first
         * finish (Sparkly). Discs keep MATTE internally: colour only.
         */
        val forCartridges = listOf(SPARKLY, METALLIC, PEARL)

        /** Discs only take a colour, no finish (owner, 2026-12-03). RAINBOW stays readable but unused. */
        val forDiscs = listOf(MATTE)

        fun of(code: Char) = values().firstOrNull { it.code == code }
    }
}

/** A cartridge's chosen color ([color] indexes [CartridgePalette]) and finish. */
data class CartridgeStyle(val color: Int, val finish: CartridgeFinish) {
    fun encode(): String = "$color${finish.code}"

    companion object {
        fun parse(text: String?): CartridgeStyle? {
            if (text == null || text.length < 2) return null
            val color = text.dropLast(1).toIntOrNull() ?: return null
            if (color !in CartridgePalette.colors.indices) return null
            val finish = CartridgeFinish.of(text.last()) ?: return null
            return CartridgeStyle(color, finish)
        }
    }
}

/** The color each game's cartridge was given, kept on the device. Games without one stay as drawn. */
object CartridgeStyles {
    private const val PREFS = "cartridge_styles"

    private val styles = mutableStateMapOf<String, CartridgeStyle>()
    private var loaded = false

    // Same game after a rescan keeps its color: the key is the system and the file name.
    private fun key(game: Game) = "${game.systemId}/${game.fileName}"

    fun ensureLoaded(context: Context) {
        if (loaded) return
        loaded = true
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).all.forEach { (key, value) ->
            CartridgeStyle.parse(value as? String)?.let { styles[key] = it }
        }
    }

    fun get(game: Game): CartridgeStyle? = styles[key(game)]

    fun set(
        context: Context,
        game: Game,
        style: CartridgeStyle?,
    ) {
        ensureLoaded(context)
        val editor = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
        if (style == null) {
            styles.remove(key(game))
            editor.remove(key(game))
        } else {
            styles[key(game)] = style
            editor.putString(key(game), style.encode())
        }
        editor.apply()
    }
}

@Composable
fun rememberCartridgeStyle(game: Game): CartridgeStyle? {
    val context = LocalContext.current
    remember { CartridgeStyles.ensureLoaded(context) }
    return CartridgeStyles.get(game)
}

/** A painted cartridge or disc: the picture, and a mask of the painted part (for moving effects). */
class PaintedMedia(val image: ImageBitmap, val mask: ImageBitmap)

/**
 * Paints a cartridge picture in a chosen color. Only the plastic shell changes (low-saturation
 * pixels outside the label); label, gold contacts, stickers and the like keep their pixels.
 * Discs ([disc]) paint the ring between the hub and the edge of the disc instead.
 */
object CartridgeRecolor {
    private val cache = LruCache<String, PaintedMedia>(24)

    fun shell(
        context: Context,
        @DrawableRes res: Int,
        @DrawableRes labelRes: Int?,
        style: CartridgeStyle,
        disc: Boolean = false,
    ): PaintedMedia {
        val key = "shell:$res:${labelRes ?: 0}:${style.encode()}:$disc"
        cache.get(key)?.let { return it }
        val painted = paint(context, res, labelRes, style, disc)
        cache.put(key, painted)
        return painted
    }

    private fun decodeBitmap(
        context: Context,
        res: Int,
    ): Bitmap {
        val options =
            BitmapFactory.Options().apply {
                inScaled = false
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
        return BitmapFactory.decodeResource(context.resources, res, options)
    }

    /** The disc ring in the jewel-case pictures (PS1, Sega CD), as fractions of the picture width. */
    private fun discMask(
        w: Int,
        h: Int,
    ): BooleanArray {
        val cx = w * (398f / 720f)
        val cy = w * (315f / 720f)
        val outer = w * (266f / 720f)
        val inner = w * (99f / 720f)
        val mask = BooleanArray(w * h)
        for (y in 0 until h) {
            for (x in 0 until w) {
                val dx = x - cx
                val dy = y - cy
                val d2 = dx * dx + dy * dy
                mask[y * w + x] = d2 <= outer * outer && d2 >= inner * inner
            }
        }
        return mask
    }

    private fun paint(
        context: Context,
        res: Int,
        labelRes: Int?,
        style: CartridgeStyle,
        disc: Boolean,
    ): PaintedMedia {
        val source = decodeBitmap(context, res)
        val w = source.width
        val h = source.height
        val pixels = IntArray(w * h)
        source.getPixels(pixels, 0, w, 0, 0, w, h)
        val labelAlpha =
            labelRes?.let {
                val label = decodeBitmap(context, it)
                IntArray(w * h).also { out ->
                    if (label.width == w && label.height == h) label.getPixels(out, 0, w, 0, 0, w, h)
                }
            }

        val shell = if (disc) discMask(w, h) else BooleanArray(w * h)
        val histogram = IntArray(256)
        var count = 0
        for (i in pixels.indices) {
            val p = pixels[i]
            val r = (p shr 16) and 0xFF
            val g = (p shr 8) and 0xFF
            val b = p and 0xFF
            if (!disc) {
                if ((p ushr 24) <= 200) continue
                if (maxOf(r, g, b) - minOf(r, g, b) >= 45) continue
                if (labelAlpha != null && (labelAlpha[i] ushr 24) > 127) continue
                shell[i] = true
            } else if (!shell[i]) {
                continue
            }
            histogram[(r + g + b) / 3]++
            count++
        }
        if (count == 0) {
            val image = source.asImageBitmap()
            return PaintedMedia(image, Bitmap.createBitmap(w, h, Bitmap.Config.ALPHA_8).asImageBitmap())
        }

        // Stretch the shell's own light range over a dark-to-light ramp of the chosen color.
        var lo = 0
        var hi = 255
        var run = 0
        for (v in 0..255) {
            run += histogram[v]
            if (run >= count * 0.03) {
                lo = v
                break
            }
        }
        run = 0
        for (v in 255 downTo 0) {
            run += histogram[v]
            if (run >= count * 0.03) {
                hi = v
                break
            }
        }
        val range = (hi - lo).coerceAtLeast(1).toFloat()

        val color = CartridgePalette.colors[style.color]
        val cr = color.red * 255f
        val cg = color.green * 255f
        val cb = color.blue * 255f
        // Dark end, light end and curve of the ramp for each finish.
        val (dark, lift, curve) =
            when (style.finish) {
                CartridgeFinish.METALLIC -> Triple(0.12f, 110f, 1.5f)
                CartridgeFinish.PEARL -> Triple(0.45f, 90f, 0.8f)
                CartridgeFinish.CLEAR -> Triple(0.4f, 80f, 1f)
                // Discs are a lighter, shinier surface than plastic.
                else -> if (disc) Triple(0.35f, 80f, 1f) else Triple(0.22f, 56f, 1f)
            }
        val dr = cr * dark
        val dg = cg * dark
        val db = cb * dark
        val lr = minOf(255f, cr * 0.95f + lift)
        val lg = minOf(255f, cg * 0.95f + lift)
        val lb = minOf(255f, cb * 0.95f + lift)

        val out = pixels.copyOf()
        val maskPixels = IntArray(w * h)
        for (i in pixels.indices) {
            if (!shell[i]) continue
            val p = pixels[i]
            val l = (((p shr 16) and 0xFF) + ((p shr 8) and 0xFF) + (p and 0xFF)) / 3
            var t = ((l - lo) / range).coerceIn(0f, 1f)
            if (curve != 1f) t = Math.pow(t.toDouble(), curve.toDouble()).toFloat()
            val r = (dr * (1f - t) + lr * t).toInt().coerceIn(0, 255)
            val g = (dg * (1f - t) + lg * t).toInt().coerceIn(0, 255)
            val b = (db * (1f - t) + lb * t).toInt().coerceIn(0, 255)
            // Clear plastic: see-through, a little more where the picture was dark (edges stay solid).
            val alpha =
                if (style.finish == CartridgeFinish.CLEAR) ((p ushr 24) * (0.5f + 0.25f * (1f - t))).toInt() else (p ushr 24)
            out[i] = (alpha shl 24) or (r shl 16) or (g shl 8) or b
            maskPixels[i] = (p and (0xFF shl 24)) or 0xFFFFFF
        }

        if (style.finish == CartridgeFinish.SPARKLY) {
            val random = Random(res * 31 + 7)
            for (i in out.indices) {
                if (!shell[i] || random.nextInt(55) != 0) continue
                val boost = intArrayOf(70, 110, 160)[random.nextInt(3)]
                brighten(out, i, boost)
                if (random.nextInt(8) == 0) {
                    val x = i % w
                    if (x > 0 && shell[i - 1]) brighten(out, i - 1, 70)
                    if (x < w - 1 && shell[i + 1]) brighten(out, i + 1, 70)
                    if (i >= w && shell[i - w]) brighten(out, i - w, 70)
                    if (i + w < out.size && shell[i + w]) brighten(out, i + w, 70)
                }
            }
        }

        return PaintedMedia(
            Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888).asImageBitmap(),
            Bitmap.createBitmap(maskPixels, w, h, Bitmap.Config.ARGB_8888).asImageBitmap(),
        )
    }

    private fun brighten(
        pixels: IntArray,
        index: Int,
        amount: Int,
    ) {
        val p = pixels[index]
        val r = (((p shr 16) and 0xFF) + amount).coerceAtMost(255)
        val g = (((p shr 8) and 0xFF) + amount).coerceAtMost(255)
        val b = ((p and 0xFF) + amount).coerceAtMost(255)
        pixels[index] = (p and (0xFF shl 24)) or (r shl 16) or (g shl 8) or b
    }
}
