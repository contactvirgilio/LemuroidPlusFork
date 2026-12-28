package com.swordfish.lemuroid.app.mobile.shared.compose.ui

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.swordfish.lemuroid.lib.library.MetaSystemID
import com.swordfish.lemuroid.lib.preferences.SharedPreferencesHelper
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

/** Pixel system pictures: colour on the buttons (default) or plain (owner, 2026-12-28). */
object PixelSystemColorSetting {
    const val KEY = "pref_key_pixel_system_colour"

    var enabled by mutableStateOf(true)
        private set

    private var listener: android.content.SharedPreferences.OnSharedPreferenceChangeListener? = null

    fun ensureWatching(context: Context) {
        if (listener != null) return
        val preferences = SharedPreferencesHelper.getSharedPreferences(context.applicationContext)
        enabled = preferences.getBoolean(KEY, true)
        val created =
            android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
                if (key == KEY) enabled = preferences.getBoolean(KEY, true)
            }
        listener = created
        preferences.registerOnSharedPreferenceChangeListener(created)
    }

    fun set(
        context: Context,
        value: Boolean,
    ) {
        ensureWatching(context)
        SharedPreferencesHelper.getSharedPreferences(context.applicationContext).edit().putBoolean(KEY, value).apply()
        enabled = value
    }
}

@Composable
fun rememberPixelSystemColor(): Boolean {
    val context = LocalContext.current
    remember { PixelSystemColorSetting.ensureWatching(context) }
    return PixelSystemColorSetting.enabled
}

/**
 * The coloured buttons of one system picture: which pixels, and their "oil spill" colours, a small
 * drift of hue and light inside each button (owner's pick B, 2026-12-28). [paint] writes them for a
 * moment of the drift; the picture itself stays white (or black on light Pixel) underneath.
 */
internal class PixelAccents(
    private val width: Int,
    private val height: Int,
    private val pixels: IntArray,
    private val waves: FloatArray,
    private val ramps: Array<IntArray>,
) {
    private val out = IntArray(width * height)

    fun newBitmap(): Bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)

    @Synchronized
    fun paint(
        bitmap: Bitmap,
        phase: Float,
    ) {
        for (n in pixels.indices) {
            val v = sin(2.0 * PI * (waves[n] + phase))
            out[pixels[n]] = ramps[n][(v * 2.5).roundToInt().coerceIn(-2, 2) + 2]
        }
        bitmap.setPixels(out, 0, width, 0, 0, width, height)
    }
}

internal object PixelSystemAccents {
    /** A point inside a button on the 96 px wide picture, about how many pixels it has, its colour. */
    private class Spot(val x: Int, val y: Int, val size: Int, val color: Int, val hue: Float = 0.06f)

    /** Finds each system's buttons in its picture ([solid]: which pixels are drawn); null if it has none. */
    fun build(
        res: Int,
        solid: BooleanArray,
        width: Int,
        height: Int,
    ): PixelAccents? {
        val system = MetaSystemID.values().firstOrNull { it.imageResId == res } ?: return null
        val pixels = ArrayList<Int>()
        val waves = ArrayList<Float>()
        val ramps = ArrayList<IntArray>()
        SPOTS[system].orEmpty().forEach { spot ->
            val area = fill(solid, width, height, spot)
            // Far bigger than the button: its outline has a gap here, so leave it plain.
            if (area.isEmpty() || area.size > maxOf(spot.size * 8 / 5, spot.size + 6)) return@forEach
            val left = area.minOf { it % width }
            val top = area.minOf { it / width }
            val span = maxOf(8, area.maxOf { it % width } - left + 1, area.maxOf { it / width } - top + 1).toFloat()
            val ramp = ramp(spot)
            area.forEach { i ->
                val fx = (i % width - left) / span
                val fy = (i / width - top) / span
                pixels += i
                waves += 0.75f * fx + 0.55f * fy + 0.12f * sin(5f * fy + 3f * fx)
                ramps += ramp
            }
        }
        if (pixels.isEmpty()) return null
        return PixelAccents(width, height, pixels.toIntArray(), waves.toFloatArray(), ramps.toTypedArray())
    }

    /** Five steps around the colour: hue one way, light with it. */
    private fun ramp(spot: Spot): IntArray {
        val hsl = FloatArray(3)
        androidx.core.graphics.ColorUtils.colorToHSL(0xFF000000.toInt() or spot.color, hsl)
        return IntArray(5) { step ->
            val q = (step - 2) * 0.4f
            androidx.core.graphics.ColorUtils.HSLToColor(
                floatArrayOf(
                    ((hsl[0] + q * spot.hue * 360f) + 360f) % 360f,
                    hsl[1],
                    (hsl[2] + q * 0.09f).coerceIn(0.2f, 0.82f),
                ),
            )
        }
    }

    private fun fill(
        solid: BooleanArray,
        width: Int,
        height: Int,
        spot: Spot,
    ): List<Int> {
        // The nearest drawn pixel within 2, in case the drawing lands a pixel off.
        val start =
            (-2..2).flatMap { dy -> (-2..2).map { dx -> dx to dy } }
                .sortedBy { (dx, dy) -> abs(dx) + abs(dy) }
                .map { (dx, dy) -> spot.x + dx to spot.y + dy }
                .firstOrNull { (x, y) -> x in 0 until width && y in 0 until height && solid[y * width + x] }
                ?: return emptyList()
        val seen = BooleanArray(solid.size)
        val area = ArrayList<Int>()
        area += start.second * width + start.first
        seen[area[0]] = true
        var next = 0
        while (next < area.size) {
            val i = area[next++]
            val x = i % width
            if (x > 0) visit(i - 1, solid, seen, area)
            if (x < width - 1) visit(i + 1, solid, seen, area)
            if (i >= width) visit(i - width, solid, seen, area)
            if (i + width < solid.size) visit(i + width, solid, seen, area)
        }
        return area
    }

    private fun visit(
        i: Int,
        solid: BooleanArray,
        seen: BooleanArray,
        area: MutableList<Int>,
    ) {
        if (!solid[i] || seen[i]) return
        seen[i] = true
        area += i
    }

    /** Real button colours where the console has them, else a colour linked to it (owner's mock, 2026-12-28). */
    private val SPOTS: Map<MetaSystemID, List<Spot>> by lazy {
        mapOf(
            MetaSystemID.NES to
                    listOf(
                    Spot(66, 29, 43, 0xE23B3B),
                    Spot(79, 29, 43, 0xE23B3B),
                ),
            MetaSystemID.SNES to
                    listOf(
                    Spot(76, 13, 30, 0x3C78E8),
                    Spot(67, 21, 27, 0x35B45A),
                    Spot(86, 21, 26, 0xE23B3B),
                    Spot(77, 29, 25, 0xF4C430),
                ),
            MetaSystemID.N64 to
                    listOf(
                    Spot(66, 31, 21, 0x35B45A),
                    Spot(73, 38, 22, 0x3C78E8),
                    Spot(48, 31, 32, 0xE23B3B),
                    Spot(80, 20, 10, 0xF4C430),
                    Spot(75, 25, 10, 0xF4C430),
                    Spot(85, 25, 11, 0xF4C430),
                    Spot(80, 30, 10, 0xF4C430),
                ),
            MetaSystemID.GC to
                    listOf(
                    Spot(76, 19, 54, 0x1FB59A),
                    Spot(65, 24, 15, 0xE23B3B),
                    Spot(62, 37, 20, 0xF4C430),
                ),
            MetaSystemID.GB to
                    listOf(
                    Spot(67, 109, 80, 0xB02C6E),
                    Spot(83, 102, 81, 0xB02C6E),
                    Spot(45, 40, 2250, 0x9BBC0F, 0.03f),
                ),
            MetaSystemID.GBC to
                    listOf(
                    Spot(65, 106, 81, 0x22B8B0),
                    Spot(82, 100, 83, 0xB02C6E),
                    Spot(20, 103, 211, 0x7A5BD6),
                ),
            MetaSystemID.GBA to
                    listOf(
                    Spot(79, 24, 21, 0x7A5BD6),
                    Spot(88, 21, 22, 0x7A5BD6),
                    Spot(11, 22, 64, 0x7A5BD6),
                ),
            MetaSystemID.NDS to
                    listOf(
                    Spot(83, 61, 10, 0x4FA8F0),
                    Spot(77, 67, 10, 0x4FA8F0),
                    Spot(89, 67, 11, 0x4FA8F0),
                    Spot(83, 73, 10, 0x4FA8F0),
                    Spot(12, 66, 98, 0x4FA8F0),
                ),
            MetaSystemID.NINTENDO_3DS to
                    listOf(
                    Spot(83, 61, 10, 0x3C78E8),
                    Spot(77, 67, 10, 0x35B45A),
                    Spot(89, 67, 11, 0xE23B3B),
                    Spot(83, 73, 10, 0xF4C430),
                    Spot(12, 66, 97, 0x22B8B0),
                ),
            MetaSystemID.GENESIS to
                    listOf(
                    Spot(65, 31, 45, 0xE23B3B),
                    Spot(74, 26, 42, 0xE23B3B),
                    Spot(84, 21, 43, 0xE23B3B),
                    Spot(67, 13, 2, 0x3C78E8),
                ),
            MetaSystemID.SMS to
                    listOf(
                    Spot(66, 24, 58, 0xE23B3B),
                    Spot(83, 24, 61, 0xE23B3B),
                ),
            MetaSystemID.GG to
                    listOf(
                    Spot(80, 24, 10, 0xE23B3B),
                    Spot(88, 18, 13, 0x35B45A),
                    Spot(82, 10, 5, 0x3C78E8),
                    Spot(9, 20, 44, 0xF4C430),
                ),
            MetaSystemID.PSX to
                    listOf(
                    Spot(75, 15, 32, 0x35B45A),
                    Spot(83, 23, 32, 0xE23B3B),
                    Spot(75, 31, 32, 0x3C78E8),
                    Spot(67, 23, 32, 0xE879B0),
                ),
            MetaSystemID.PS2 to
                    listOf(
                    Spot(75, 13, 12, 0x35B45A),
                    Spot(83, 20, 12, 0xE23B3B),
                    Spot(75, 27, 14, 0x3C78E8),
                    Spot(68, 20, 12, 0xE879B0),
                ),
            MetaSystemID.PSP to
                    listOf(
                    Spot(86, 11, 9, 0x35B45A),
                    Spot(92, 17, 11, 0xE23B3B),
                    Spot(86, 23, 10, 0x3C78E8),
                    Spot(80, 17, 11, 0xE879B0),
                ),
            MetaSystemID.ATARI2600 to
                    listOf(
                    Spot(15, 15, 120, 0xE23B3B),
                    Spot(25, 48, 392, 0xF07A28),
                ),
            MetaSystemID.ATARI7800 to
                    listOf(
                    Spot(50, 34, 83, 0xF07A28),
                    Spot(73, 34, 85, 0xF07A28),
                    Spot(17, 14, 111, 0xE23B3B),
                ),
            MetaSystemID.LYNX to
                    listOf(
                    Spot(81, 6, 10, 0xF07A28),
                    Spot(87, 5, 10, 0xF07A28),
                    Spot(81, 30, 10, 0xF07A28),
                    Spot(87, 31, 12, 0xF07A28),
                    Spot(13, 18, 34, 0xF4C430),
                ),
            MetaSystemID.PC_ENGINE to
                    listOf(
                    Spot(71, 35, 34, 0xF07A28),
                    Spot(82, 35, 32, 0xF07A28),
                    Spot(42, 35, 12, 0xF07A28),
                    Spot(53, 35, 12, 0xF07A28),
                ),
            MetaSystemID.NGP to
                    listOf(
                    Spot(78, 24, 28, 0xE23B3B),
                    Spot(87, 18, 29, 0xF4C430),
                    Spot(13, 23, 41, 0x3C78E8),
                ),
            MetaSystemID.WS to
                    listOf(
                    Spot(12, 9, 13, 0x22B8B0),
                    Spot(7, 15, 12, 0x22B8B0),
                    Spot(17, 15, 12, 0x22B8B0),
                    Spot(12, 20, 13, 0x22B8B0),
                    Spot(12, 35, 12, 0xE879B0),
                    Spot(7, 41, 10, 0xE879B0),
                    Spot(17, 41, 11, 0xE879B0),
                    Spot(12, 46, 13, 0xE879B0),
                    Spot(85, 45, 12, 0xF4C430),
                    Spot(91, 40, 12, 0xF4C430),
                ),
            MetaSystemID.ARCADE to
                    listOf(
                    Spot(19, 31, 100, 0xE23B3B),
                    Spot(52, 23, 67, 0x3C78E8),
                    Spot(67, 23, 68, 0xF4C430),
                    Spot(82, 23, 70, 0xE23B3B),
                    Spot(52, 39, 67, 0x3C78E8),
                    Spot(67, 39, 69, 0xF4C430),
                    Spot(82, 39, 71, 0xE23B3B),
                    Spot(78, 8, 16, 0x35B45A),
                    Spot(87, 8, 14, 0x35B45A),
                ),
            MetaSystemID.DOS to
                    listOf(
                    Spot(7, 9, 6, 0xFF55C8),
                    Spot(82, 28, 4, 0x35D6E6),
                    Spot(76, 34, 4, 0x35D6E6),
                    Spot(82, 34, 4, 0x35D6E6),
                    Spot(88, 34, 6, 0x35D6E6),
                    Spot(35, 33, 62, 0xF4C430),
                ),
        )
    }
}
