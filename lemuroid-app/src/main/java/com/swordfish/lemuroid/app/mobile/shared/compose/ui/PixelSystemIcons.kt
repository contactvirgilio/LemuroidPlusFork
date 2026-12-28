package com.swordfish.lemuroid.app.mobile.shared.compose.ui

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.core.graphics.ColorUtils
import com.swordfish.lemuroid.R
import com.swordfish.lemuroid.lib.library.MetaSystemID
import com.swordfish.lemuroid.lib.preferences.SharedPreferencesHelper
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.delay

/*
 * The systems' pictures in Pixel as real pixel art (owner, 2026-12-28), drawn on one 48 x 49 grid
 * from Lemuroid's own line pictures: white with coloured buttons, the consoles' own colours, or
 * plain white. The drawings are made by LemuroidPlus/mocks/pixart.py in the handoffs repo.
 */

/** Pixel system pictures: white with colour accents (default), console colours, or white. */
object PixelSystemIconsSetting {
    const val KEY = "pref_key_pixel_system_icons"

    // Before pixel art: true was colour on the buttons, false plain.
    private const val OLD_KEY = "pref_key_pixel_system_colour"

    const val ACCENTS = 0
    const val COLOUR = 1
    const val WHITE = 2

    var index by mutableIntStateOf(ACCENTS)
        private set

    private var listener: SharedPreferences.OnSharedPreferenceChangeListener? = null

    private fun read(preferences: SharedPreferences): Int =
        preferences.getInt(KEY, if (preferences.getBoolean(OLD_KEY, true)) ACCENTS else WHITE).coerceIn(ACCENTS, WHITE)

    fun ensureWatching(context: Context) {
        if (listener != null) return
        val preferences = SharedPreferencesHelper.getSharedPreferences(context.applicationContext)
        index = read(preferences)
        val created =
            SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
                if (key == KEY) index = read(preferences)
            }
        listener = created
        preferences.registerOnSharedPreferenceChangeListener(created)
    }

    fun set(
        context: Context,
        value: Int,
    ) {
        ensureWatching(context)
        SharedPreferencesHelper.getSharedPreferences(context.applicationContext).edit().putInt(KEY, value).apply()
        index = value.coerceIn(ACCENTS, WHITE)
    }
}

@Composable
fun rememberPixelSystemIcons(): Int {
    val context = LocalContext.current
    remember { PixelSystemIconsSetting.ensureWatching(context) }
    return PixelSystemIconsSetting.index
}

/**
 * The coloured parts of one white picture and their "oil spill": a small drift of hue inside each
 * part, while its own light and shade stay where they are.
 */
internal class PixelAccents(
    private val width: Int,
    private val height: Int,
    private val pixels: IntArray,
    private val waves: FloatArray,
    private val ramps: Array<IntArray>,
) {
    fun newBitmap(): Bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)

    fun paint(
        bitmap: Bitmap,
        phase: Float,
    ) {
        val out = IntArray(width * height)
        for (n in pixels.indices) {
            val v = sin(2.0 * PI * (waves[n] + phase))
            out[pixels[n]] = ramps[n][(v * 2.5).roundToInt().coerceIn(-2, 2) + 2]
        }
        bitmap.setPixels(out, 0, width, 0, 0, width, height)
    }

    companion object {
        /** From the accents drawing: 0 where the picture stays white. */
        fun build(
            colours: IntArray,
            width: Int,
            height: Int,
        ): PixelAccents? {
            val pixels = ArrayList<Int>()
            val waves = ArrayList<Float>()
            val ramps = ArrayList<IntArray>()
            val seen = BooleanArray(colours.size)
            for (first in colours.indices) {
                if (colours[first] == 0 || seen[first]) continue
                // One connected part: a button, a D-pad, a screen.
                val part = arrayListOf(first)
                seen[first] = true
                var next = 0
                while (next < part.size) {
                    val i = part[next++]
                    val x = i % width
                    for (j in intArrayOf(if (x > 0) i - 1 else -1, if (x < width - 1) i + 1 else -1, i - width, i + width)) {
                        if (j in colours.indices && colours[j] != 0 && !seen[j]) {
                            seen[j] = true
                            part += j
                        }
                    }
                }
                val left = part.minOf { it % width }
                val top = part.minOf { it / width }
                val span = maxOf(5, part.maxOf { it % width } - left + 1, part.maxOf { it / width } - top + 1).toFloat()
                part.forEach { i ->
                    val fx = (i % width - left) / span
                    val fy = (i / width - top) / span
                    pixels += i
                    waves += 0.75f * fx + 0.55f * fy + 0.12f * sin(5f * fy + 3f * fx)
                    ramps += ramp(colours[i])
                }
            }
            if (pixels.isEmpty()) return null
            return PixelAccents(width, height, pixels.toIntArray(), waves.toFloatArray(), ramps.toTypedArray())
        }

        /** Five steps around the pixel's own colour. Yellows and greens move less, or they'd turn orange. */
        private fun ramp(color: Int): IntArray {
            val hsl = FloatArray(3)
            ColorUtils.colorToHSL(color, hsl)
            val reach = if (hsl[0] > 38f && hsl[0] < 90f) 12.6f else 27f
            return IntArray(5) { step ->
                val q = (step - 2) * 0.4f
                ColorUtils.HSLToColor(
                    floatArrayOf(
                        (hsl[0] + q * reach + 360f) % 360f,
                        hsl[1],
                        (hsl[2] + q * 0.05f).coerceIn(0.12f, 0.92f),
                    ),
                )
            }
        }
    }
}

/** One system's drawings, all the same size. */
internal class PixelSystemPic(
    val colour: ImageBitmap,
    val white: ImageBitmap,
    // White turned black, for light Pixel.
    val black: ImageBitmap,
    val accents: PixelAccents?,
) {
    val width get() = colour.width
    val height get() = colour.height
}

internal object PixelSystemPics {
    const val CELL_WIDTH = 48
    const val CELL_HEIGHT = 49

    private val cache = ConcurrentHashMap<MetaSystemID, PixelSystemPic>()

    fun peek(system: MetaSystemID): PixelSystemPic? = cache[system]

    /** Cuts the system's drawings out of the sheets when needed; off the main thread. */
    fun get(
        context: Context,
        system: MetaSystemID,
    ): PixelSystemPic? =
        cache[system] ?: synchronized(this) {
            cache[system] ?: runCatching { cut(context, system) }.getOrNull()?.also { cache[system] = it }
        }

    private fun cut(
        context: Context,
        system: MetaSystemID,
    ): PixelSystemPic? {
        val colour = cell(context, R.drawable.pixel_systems_colour, system) ?: return null
        val white = cell(context, R.drawable.pixel_systems_white, system) ?: return null
        val accents = cell(context, R.drawable.pixel_systems_accents, system) ?: return null
        // The drawing sits at the cell's top left; the rest of the cell is empty.
        val solid = colour.indices.filter { colour[it] != 0 }
        if (solid.isEmpty()) return null
        val width = solid.maxOf { it % CELL_WIDTH } + 1
        val height = solid.maxOf { it / CELL_WIDTH } + 1

        fun crop(pixels: IntArray) = IntArray(width * height) { pixels[it / width * CELL_WIDTH + it % width] }

        fun image(pixels: IntArray) = Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888).asImageBitmap()
        val whitePixels = crop(white)
        return PixelSystemPic(
            colour = image(crop(colour)),
            white = image(whitePixels),
            black = image(IntArray(whitePixels.size) { inverted(whitePixels[it]) }),
            accents = PixelAccents.build(crop(accents), width, height),
        )
    }

    private fun inverted(color: Int): Int {
        if (color == 0) return 0

        fun channel(shift: Int) = (250 - ((color shr shift) and 0xFF)).coerceIn(0, 255) shl shift
        return (0xFF shl 24) or channel(16) or channel(8) or channel(0)
    }

    /** One cell of a sheet; the systems are in [MetaSystemID]'s order. */
    private fun cell(
        context: Context,
        sheet: Int,
        system: MetaSystemID,
    ): IntArray? {
        val options =
            BitmapFactory.Options().apply {
                inScaled = false
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
        val bitmap = BitmapFactory.decodeResource(context.resources, sheet, options) ?: return null
        val left = system.ordinal * CELL_WIDTH
        if (left + CELL_WIDTH > bitmap.width || bitmap.height < CELL_HEIGHT) return null
        val pixels = IntArray(CELL_WIDTH * CELL_HEIGHT)
        bitmap.getPixels(pixels, 0, CELL_WIDTH, left, 0, CELL_WIDTH, CELL_HEIGHT)
        bitmap.recycle()
        return pixels
    }
}

/** A picture with its accents painted, ready to draw at any whole step. */
private class PixelSystemLayers(val base: ImageBitmap, val accents: PixelAccents?) {
    val paint: Bitmap? = accents?.newBitmap()?.also { accents.paint(it, 0f) }
    val image: ImageBitmap? = paint?.asImageBitmap()
}

@Composable
private fun rememberLayers(system: MetaSystemID): PixelSystemLayers? {
    val context = LocalContext.current
    val pic = rememberPainted(system, peek = { PixelSystemPics.peek(system) }) { PixelSystemPics.get(context, system)!! }
    val icons = rememberPixelSystemIcons()
    val light = rememberPixelLight()
    return remember(pic, icons, light) {
        pic?.let {
            val base = if (icons == PixelSystemIconsSetting.COLOUR) it.colour else if (light) it.black else it.white
            PixelSystemLayers(base, it.accents.takeIf { icons == PixelSystemIconsSetting.ACCENTS })
        }
    }
}

/** Screen pixels per drawn pixel: whole steps only, so every drawn pixel is the same square. */
private fun wholeStep(fit: Float): Float = if (fit >= 1f) floor(fit) else fit

private fun DrawScope.drawLayers(
    layers: PixelSystemLayers,
    centerX: Float,
    centerY: Float,
    step: Float,
) {
    val area = IntSize((layers.base.width * step).roundToInt(), (layers.base.height * step).roundToInt())
    val at = IntOffset((centerX - area.width / 2f).roundToInt(), (centerY - area.height / 2f).roundToInt())
    drawImage(layers.base, dstOffset = at, dstSize = area, filterQuality = FilterQuality.None)
    layers.image?.let { drawImage(it, dstOffset = at, dstSize = area, filterQuality = FilterQuality.None) }
}

/**
 * The chosen system. Every system is drawn at the same step (the one the whole 48 x 49 grid fits
 * in), so they keep their proportions to each other: a Game Boy is narrower and taller than a pad.
 */
@Composable
internal fun PixelSystemPicture(
    modifier: Modifier,
    system: MetaSystemID,
    // Its accents drift slowly.
    animate: Boolean = false,
) {
    val layers = rememberLayers(system) ?: return
    var tick by remember(layers) { mutableIntStateOf(0) }
    val accents = layers.accents
    val paint = layers.paint
    if (animate && accents != null && paint != null) {
        LaunchedEffect(layers) {
            while (true) {
                delay(90)
                // Waits here while the screen is off or a game is in front.
                withFrameNanos { }
                accents.paint(paint, (tick + 1) % DRIFT_STEPS / DRIFT_STEPS.toFloat())
                tick = (tick + 1) % DRIFT_STEPS
            }
        }
    }
    Canvas(modifier = modifier) {
        // Reading the tick redraws the accents after each step.
        if (tick < 0) return@Canvas
        val step = wholeStep(minOf(size.width / PixelSystemPics.CELL_WIDTH, size.height / PixelSystemPics.CELL_HEIGHT))
        drawLayers(layers, size.width / 2f, size.height / 2f, step)
    }
}

/**
 * "All systems": up to three of them, all at one step, in a row or two on top and one below,
 * whichever comes out bigger (owner, 2026-12-28): two and one beside the list on the RPC and RP5,
 * the row where the space is wide and short (phones, Stacked).
 */
@Composable
internal fun PixelSystemGroup(
    modifier: Modifier,
    systems: List<MetaSystemID>,
) {
    val all = systems.map { rememberLayers(it) }
    // All at once, not one by one: the step depends on every one of them.
    val shown = all.filterNotNull()
    if (shown.isEmpty() || shown.size < all.size) return
    Canvas(modifier = modifier) {
        val rowWidth = shown.sumOf { it.base.width } + ROW_GAP * (shown.size - 1)
        val rowStep = wholeStep(minOf(size.width / rowWidth, size.height / shown.maxOf { it.base.height }))

        // The one below is whichever leaves the most room; the last one when it makes no difference.
        val split =
            if (shown.size == 3) {
                listOf(2, 1, 0).map { below ->
                    val top = shown.filterIndexed { i, _ -> i != below }
                    val width = maxOf(top.sumOf { it.base.width } + GROUP_GAP, shown[below].base.width)
                    val height = top.maxOf { it.base.height } + GROUP_GAP + shown[below].base.height
                    Triple(top, shown[below], wholeStep(minOf(size.width / width, size.height / height)))
                }.maxBy { it.third }
            } else {
                null
            }

        if (split == null || split.third <= rowStep) {
            drawRow(shown, size.height / 2f, ROW_GAP, rowStep)
        } else {
            val (top, below, step) = split
            val topHeight = top.maxOf { it.base.height } * step
            val belowHeight = below.base.height * step
            val start = (size.height - topHeight - GROUP_GAP * step - belowHeight) / 2f
            drawRow(top, start + topHeight / 2f, GROUP_GAP, step)
            drawLayers(below, size.width / 2f, start + topHeight + GROUP_GAP * step + belowHeight / 2f, step)
        }
    }
}

private fun DrawScope.drawRow(
    items: List<PixelSystemLayers>,
    centerY: Float,
    gap: Int,
    step: Float,
) {
    var x = (size.width - (items.sumOf { it.base.width } + gap * (items.size - 1)) * step) / 2f
    items.forEach {
        val width = it.base.width * step
        drawLayers(it, x + width / 2f, centerY, step)
        x += width + gap * step
    }
}

// In drawn pixels.
private const val ROW_GAP = 3
private const val GROUP_GAP = 6

/** One full drift of the accents: 40 steps of 90 ms and a frame, about 4 s. */
private const val DRIFT_STEPS = 40
