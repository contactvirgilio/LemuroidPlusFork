package com.swordfish.lemuroid.app.mobile.shared.compose.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.swordfish.lemuroid.R
import com.swordfish.lemuroid.lib.library.db.entity.Game
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.floor
import kotlin.math.sin

/**
 * Cartridges and discs drawn as real pixel art, in the console's own colours (owner, 2026-12-28):
 * 30 pictures on one 48 x 48 grid. A game's colour goes on the label, a disc case's spine card, the
 * Master System's top strip, the CPS stripes or the arcade board; 3DS and PSP take none.
 *
 * The sheets are made by the handoffs repo's LemuroidPlus/mocks/pixart_export_carts.py.
 */
internal object PixelArtCarts {
    /** Every picture's square, in drawn pixels. */
    const val CELL = 48

    private const val COLUMNS = 6

    /** The sheets' order. */
    private val order =
        intArrayOf(
            R.drawable.media_nes, R.drawable.media_snes, R.drawable.media_n64,
            R.drawable.media_gc, R.drawable.media_gb, R.drawable.media_gbc,
            R.drawable.media_gba, R.drawable.media_nds, R.drawable.media_3ds,
            R.drawable.media_genesis, R.drawable.media_sms, R.drawable.media_gg,
            R.drawable.media_segacd, R.drawable.media_psx, R.drawable.media_ps2,
            R.drawable.media_psp, R.drawable.media_a2600, R.drawable.media_a7800,
            R.drawable.media_lynx, R.drawable.media_pce, R.drawable.media_ngp,
            R.drawable.media_ngc, R.drawable.media_ws, R.drawable.media_wsc,
            R.drawable.media_neogeo, R.drawable.media_dos, R.drawable.media_arcade,
            R.drawable.media_cps1, R.drawable.media_cps2, R.drawable.media_cps3,
        )

    private val pictures = PixelBitmapCache(2)
    private val masks = ConcurrentHashMap<Int, Bitmap>()
    private val starSpots = ConcurrentHashMap<Int, IntArray>()

    /** The game's picture in the sheets. */
    fun cellFor(game: Game): Int = order.indexOf(mediaArtResFor(game)).coerceAtLeast(0)

    fun peek(
        cell: Int,
        style: CartridgeStyle?,
    ): Bitmap? = pictures.get(key(cell, style))

    fun peekMask(cell: Int): Bitmap? = masks[cell]

    /** The turning part of a disc in its square: centre, and the ring between its hub and its rim. */
    class Disc(val x: Float, val y: Float, val inner: Float, val outer: Float)

    private val cdCase = Disc(26.5f, 23.5f, 6.3f, 16.9f)
    private val discs =
        mapOf(
            R.drawable.media_psx to cdCase,
            R.drawable.media_ps2 to cdCase,
            R.drawable.media_segacd to cdCase,
            R.drawable.media_gc to Disc(26.5f, 23.5f, 4.3f, 11f),
            R.drawable.media_psp to Disc(23.5f, 23.5f, 11.2f, 20.2f),
        )

    fun discFor(cell: Int): Disc? = discs[order[cell]]

    /** Sparkly: where the twinkling stars may go. */
    fun stars(cell: Int): IntArray? = starSpots[cell]

    // Sparkly only adds the moving stars: the picture itself is the same.
    private fun key(
        cell: Int,
        style: CartridgeStyle?,
    ) = "$cell/${style?.color}"

    /** The picture in [style] (null = no colour picked). Off the main thread. */
    fun get(
        context: Context,
        cell: Int,
        style: CartridgeStyle?,
    ): Bitmap? {
        peek(cell, style)?.let { return it }
        return synchronized(this) {
            peek(cell, style) ?: runCatching { paint(context, cell, style) }.getOrNull()?.also { pictures.put(key(cell, style), it) }
        }
    }

    private fun read(
        context: Context,
        sheet: Int,
        cell: Int,
    ): IntArray {
        val options = BitmapFactory.Options().apply { inScaled = false }
        val bitmap = BitmapFactory.decodeResource(context.resources, sheet, options)
        val pixels = IntArray(CELL * CELL)
        bitmap.getPixels(pixels, 0, CELL, cell % COLUMNS * CELL, cell / COLUMNS * CELL, CELL, CELL)
        return pixels
    }

    private fun paint(
        context: Context,
        cell: Int,
        style: CartridgeStyle?,
    ): Bitmap {
        // Red: the coloured part. Green / blue: how much its light / shaded pixels lean to white / dark.
        return paint(cell, style, read(context, R.drawable.pixel_carts, cell), read(context, R.drawable.pixel_carts_areas, cell), MovingArt.STILL)
    }

    /** Every step of a moving label, or null for one that stands still. Off the main thread. */
    fun frames(
        context: Context,
        cell: Int,
        style: CartridgeStyle?,
    ): List<Bitmap>? {
        if (style == null || CartridgePalette.paints.getOrNull(style.color)?.art == null) return null
        val picture = read(context, R.drawable.pixel_carts, cell)
        val areas = read(context, R.drawable.pixel_carts_areas, cell)
        // 3DS and PSP take no colour.
        if (areas.none { (it shr 16) and 0xFF > 127 }) return null
        return List(MovingArt.STEPS) { paint(cell, style, picture.copyOf(), areas, it / MovingArt.STEPS.toDouble()) }
    }

    /** Paints on [pixels], the plain picture. [phase] is for the labels that move. */
    private fun paint(
        cell: Int,
        style: CartridgeStyle?,
        pixels: IntArray,
        areas: IntArray,
        phase: Double,
    ): Bitmap {
        val inside = areas.indices.filter { (areas[it] shr 16) and 0xFF > 127 }
        if (inside.isNotEmpty() && masks[cell] == null) {
            val alpha = IntArray(CELL * CELL)
            inside.forEach { alpha[it] = -1 }
            masks[cell] = Bitmap.createBitmap(alpha, CELL, CELL, Bitmap.Config.ARGB_8888)
            val random = java.util.Random(cell * 31L + CELL)
            starSpots[cell] = IntArray(minOf(8, inside.size)) { inside[random.nextInt(inside.size)] }
        }
        val paint = style?.let { CartridgePalette.paints.getOrNull(it.color) }
        if (paint != null && inside.isNotEmpty()) {
            val minX = inside.minOf { it % CELL }
            val minY = inside.minOf { it / CELL }
            val spanX = (inside.maxOf { it % CELL } - minX).coerceAtLeast(1).toFloat()
            val spanY = (inside.maxOf { it / CELL } - minY).coerceAtLeast(1).toFloat()
            val moving = paint.art?.frame(spanX.toInt() + 1, spanY.toInt() + 1, phase)
            // Smooth fades run in wavy flat steps, like spilled oil; the rest get it as light and shade.
            val flows = paint.kind == PaintKind.FADE || paint.kind == PaintKind.DIAGONAL || paint.kind == PaintKind.STOPS
            for (i in inside) {
                val x = i % CELL
                val y = i / CELL
                val wave = (sin(x * 0.17f + y * 0.23f + 1.1f * sin(y * 0.21f + cell) + cell) + 1f) / 2f
                val step = (wave * 5).toInt().coerceIn(0, 4)
                val fx = (x - minX) / spanX
                val straight = (y - minY) / spanY
                val fy = if (flows) (Math.round((straight + (wave - 0.5f) * 0.3f) * 8f) / 8f).coerceIn(0f, 1f) else straight
                val t = if (flows) 0.72f + 0.04f * step else 0.5f + 0.11f * step
                val color =
                    if (moving != null) {
                        Color(moving[(y - minY) * (spanX.toInt() + 1) + x - minX])
                    } else if (paint.kind == PaintKind.DOTS) {
                        // Whole drawn pixels, or the dots come out uneven at this size.
                        val c = if (x % 4 < 2 && y % 4 < 2) paint.b else paint.a
                        val k = 0.8f + 0.2f * t
                        Color(c.red * k, c.green * k, c.blue * k)
                    } else {
                        Color(paint.shade(fx, fy, spanX / spanY, t, x, y))
                    }
                val light = ((areas[i] shr 8) and 0xFF) / 255f
                val dark = (areas[i] and 0xFF) / 255f
                fun channel(
                    value: Float,
                    shade: Int,
                ): Int {
                    val lit = value * 255f + (255f - value * 255f) * light
                    return (lit + (shade - lit) * dark).toInt().coerceIn(0, 255)
                }
                pixels[i] =
                    (0xFF shl 24) or (channel(color.red, 20) shl 16) or (channel(color.green, 10) shl 8) or channel(color.blue, 50)
            }
        }
        return Bitmap.createBitmap(pixels, CELL, CELL, Bitmap.Config.ARGB_8888)
    }
}

/** Degrees a starting game's disc has turned; null where nothing spins. */
internal val LocalDiscSpin = androidx.compose.runtime.staticCompositionLocalOf<androidx.compose.runtime.State<Float>?> { null }

/**
 * A disc turning in whole drawn pixels (owner's pick A, 2026-12-29): only the light on it goes
 * round; rim, hub, case and spine card stay where they are.
 */
internal class PixelDiscTurner(
    disc: PixelArtCarts.Disc,
    picture: Bitmap,
) {
    private val size = PixelArtCarts.CELL
    private val source = IntArray(size * size).also { picture.getPixels(it, 0, size, 0, 0, size, size) }
    private val out = source.copyOf()
    private val centerX = disc.x
    private val centerY = disc.y

    // The turning pixels, each with its distance and direction from the centre.
    private val spots: IntArray
    private val radius: FloatArray
    private val direction: FloatArray

    // A few in turn: the one on screen may still be in use while the next is painted.
    private val frames = List(3) { Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888) }
    private var next = 0

    init {
        fun distance(i: Int) = kotlin.math.hypot(i % size - disc.x, i / size - disc.y)
        spots = source.indices.filter { distance(it) > disc.inner && distance(it) <= disc.outer }.toIntArray()
        // Kept just inside the ring, so no rim or hub pixel is dragged along.
        radius = FloatArray(spots.size) { distance(spots[it]).coerceIn(disc.inner + 0.6f, disc.outer - 0.7f) }
        direction = FloatArray(spots.size) { kotlin.math.atan2(spots[it] / size - disc.y, spots[it] % size - disc.x) }
    }

    fun at(degrees: Float): Bitmap {
        val turned = Math.toRadians(degrees.toDouble()).toFloat()
        for (n in spots.indices) {
            val angle = direction[n] - turned
            val x = Math.round(centerX + radius[n] * kotlin.math.cos(angle)).coerceIn(0, size - 1)
            val y = Math.round(centerY + radius[n] * sin(angle)).coerceIn(0, size - 1)
            out[spots[n]] = source[y * size + x]
        }
        val frame = frames[next]
        next = (next + 1) % frames.size
        frame.setPixels(out, 0, size, 0, 0, size, size)
        return frame
    }
}

/**
 * Screen pixels per drawn pixel: whole steps, the same for every system, so none looks bigger than
 * the others. A hair over the space (a pixel or two) still counts as fitting.
 */
internal fun pixelArtStep(size: Size): Float =
    floor(minOf(size.width, size.height) / PixelArtCarts.CELL + 0.1f).coerceAtLeast(1f)

/** Sparkly: each star fades in and out at its own pace and flashes into a small 4-point star. */
internal fun DrawScope.drawTwinkles(
    stars: IntArray,
    picture: ImageBitmap,
    topLeft: Offset,
    scale: Float,
    phase: Float,
) {
    stars.forEachIndexed { n, index ->
        val v = (sin(2.0 * Math.PI * (phase + n * 0.137)).toFloat() + 1f) / 2f
        if (v < 0.55f) return@forEachIndexed
        val alpha = ((v - 0.55f) / 0.45f).coerceIn(0f, 1f)
        val cx = topLeft.x + index % picture.width * scale
        val cy = topLeft.y + index / picture.width * scale
        drawRect(Color.White.copy(alpha = alpha), Offset(cx, cy), Size(scale, scale))
        if (v > 0.85f) {
            listOf(-1 to 0, 1 to 0, 0 to -1, 0 to 1).forEach { (ox, oy) ->
                drawRect(Color(0xFFFFFFF0).copy(alpha = alpha * 0.8f), Offset(cx + ox * scale, cy + oy * scale), Size(scale, scale))
            }
        }
    }
}
