package com.swordfish.lemuroid.app.mobile.shared.compose.ui

import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.foundation.focusGroup
import androidx.compose.ui.focus.focusProperties
import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import android.view.KeyEvent
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import com.swordfish.lemuroid.lib.library.GameSystem
import kotlinx.coroutines.delay
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.swordfish.lemuroid.R
import com.swordfish.lemuroid.app.shared.systems.MetaSystemInfo
import com.swordfish.lemuroid.lib.library.db.entity.Game
import com.swordfish.lemuroid.lib.preferences.SharedPreferencesHelper

/*
 * "Pixel" library style (owner, 2026-12-21), our own take on the Analogue OS look some
 * EmulationStation themes copy (none of Analogue's or those themes' art is used): pure black, a
 * pixel font (Pixelify Sans, OFL), a list on the left whose chosen row is a white bar with black
 * text, and on the right the chosen game's cartridge pixelized in black and white, or the chosen
 * system's controller. Touch: the first tap chooses a row, a second tap opens it. Buttons: moving
 * chooses, A opens.
 */
object PixelStyleSetting {
    const val KEY = "pref_key_pixel_style"

    var enabled by mutableStateOf(false)
        private set

    private var listener: SharedPreferences.OnSharedPreferenceChangeListener? = null

    fun ensureWatching(context: Context) {
        if (listener != null) return
        val preferences = SharedPreferencesHelper.getSharedPreferences(context.applicationContext)
        default = defaultFor(context)
        enabled = read(preferences)
        val created =
            SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
                if (key == KEY || key == com.swordfish.lemuroid.app.shared.KidsMode.KEY) enabled = read(preferences)
            }
        listener = created
        preferences.registerOnSharedPreferenceChangeListener(created)
    }

    /** Pixel from the start on a TV (owner, 2026-12-29), with Pixel's usual choices. */
    fun defaultFor(context: Context): Boolean = com.swordfish.lemuroid.app.tv.shared.TVHelper.isTV(context)

    private var default = false

    /** Kids mode is always Pixel, in the library and in games; the chosen theme is kept for afterwards (owner, 2026-12-29). */
    private fun read(preferences: SharedPreferences): Boolean =
        com.swordfish.lemuroid.BuildConfig.PIXEL_ONLY ||
            preferences.getBoolean(KEY, default) ||
            preferences.getBoolean(com.swordfish.lemuroid.app.shared.KidsMode.KEY, false)

    /** After Kids mode was turned on or off. */
    fun refresh(context: Context) {
        ensureWatching(context)
        enabled = read(SharedPreferencesHelper.getSharedPreferences(context.applicationContext))
    }

    fun set(
        context: Context,
        value: Boolean,
    ) {
        ensureWatching(context)
        SharedPreferencesHelper.getSharedPreferences(context.applicationContext).edit().putBoolean(KEY, value).apply()
        refresh(context)
    }
}

@Composable
fun rememberPixelStyle(): Boolean {
    val context = LocalContext.current
    remember { PixelStyleSetting.ensureWatching(context) }
    return PixelStyleSetting.enabled
}

/*
 * Pixel font (owner, 2026-12-21): Pixelify Sans, Silkscreen (default since 2026-12-22) or Press Start 2P, all SIL OFL.
 * The other two draw bigger, so the whole Pixel theme scales its text to match (see LibraryTheme).
 */
object PixelFontSetting {
    const val KEY = "pref_key_pixel_font"

    val families =
        listOf(
            FontFamily(Font(R.font.pixelify_sans)),
            FontFamily(Font(R.font.silkscreen)),
            FontFamily(Font(R.font.press_start_2p)),
        )

    /** Silkscreen is the default (owner, 2026-12-22). */
    const val DEFAULT = 1

    /** Text size for each font, so they look about the same size. */
    val scales = listOf(1f, 0.85f, 0.66f)

    var index by mutableIntStateOf(DEFAULT)
        private set

    private var listener: SharedPreferences.OnSharedPreferenceChangeListener? = null

    fun ensureWatching(context: Context) {
        if (listener != null) return
        val preferences = SharedPreferencesHelper.getSharedPreferences(context.applicationContext)
        index = preferences.getInt(KEY, DEFAULT).coerceIn(0, families.size - 1)
        val created =
            SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
                if (key == KEY) index = preferences.getInt(KEY, DEFAULT).coerceIn(0, families.size - 1)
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
        index = value.coerceIn(0, families.size - 1)
    }
}

/** Pixel cartridges: real pixel art (default, owner, 2026-12-28), pixelized at 80 px, or the normal pictures. */
object PixelDetailSetting {
    // New key with every new list of choices; the one before stored 80 px (0) / Normal (1).
    const val KEY = "pref_key_pixel_cart_look"
    private const val OLD_KEY = "pref_key_pixel_carts"

    /** Drawn as pixel art ([PixelArtCarts]). */
    const val ART = 0

    /** The normal pictures, pixelized to [WIDTH]. */
    const val PIXELIZED = 1

    /** The normal (not pixelized) cartridges. */
    const val NORMAL = 2

    const val WIDTH = 80

    private const val CHOICES = 3

    var index by mutableIntStateOf(ART)
        private set

    private var listener: SharedPreferences.OnSharedPreferenceChangeListener? = null

    fun ensureWatching(context: Context) {
        if (listener != null) return
        val preferences = SharedPreferencesHelper.getSharedPreferences(context.applicationContext)
        // Someone who had picked Normal keeps it; everyone else gets the pixel art.
        fun saved(): Int {
            val before = if (preferences.getInt(OLD_KEY, 0) == 1) NORMAL else ART
            return preferences.getInt(KEY, before).coerceIn(0, CHOICES - 1)
        }
        index = saved()
        val created =
            SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
                if (key == KEY) index = saved()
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
        index = value.coerceIn(0, CHOICES - 1)
    }
}

@Composable
fun rememberPixelDetail(): Int {
    val context = LocalContext.current
    remember { PixelDetailSetting.ensureWatching(context) }
    return PixelDetailSetting.index
}

/** Pixel: in-game icons (shortcuts, touch controls, game menu) as pixel drawings, or the regular ones (owner, 2026-12-22). */
object PixelGameIconsSetting {
    // New key (owner, 2026-12-29): the new icons replace whatever was picked before.
    const val KEY = "pref_key_pixel_normal_game_icons"

    var regular by mutableStateOf(false)
        private set

    private var listener: SharedPreferences.OnSharedPreferenceChangeListener? = null

    fun ensureWatching(context: Context) {
        if (listener != null) return
        val preferences = SharedPreferencesHelper.getSharedPreferences(context.applicationContext)
        regular = preferences.getBoolean(KEY, false)
        val created =
            SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
                if (key == KEY) regular = preferences.getBoolean(KEY, false)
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
        regular = value
    }
}

/** Pixel: the top tab bar's icons as pixel drawings, or Lemuroid's normal ones (owner, 2026-12-22). */
object PixelTabIconsSetting {
    const val KEY = "pref_key_pixel_regular_tab_icons"

    var regular by mutableStateOf(false)
        private set

    private var listener: SharedPreferences.OnSharedPreferenceChangeListener? = null

    fun ensureWatching(context: Context) {
        if (listener != null) return
        val preferences = SharedPreferencesHelper.getSharedPreferences(context.applicationContext)
        regular = preferences.getBoolean(KEY, false)
        val created =
            SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
                if (key == KEY) regular = preferences.getBoolean(KEY, false)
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
        regular = value
    }
}

@Composable
fun rememberPixelRegularTabIcons(): Boolean {
    val context = LocalContext.current
    remember { PixelTabIconsSetting.ensureWatching(context) }
    return PixelTabIconsSetting.regular
}

/** Pixel carts: the colour on the label / disc spine drawn pixel, or as the regular smooth label (owner, 2026-12-22). */
object PixelLabelSetting {
    const val KEY = "pref_key_pixel_regular_labels"

    var regular by mutableStateOf(false)
        private set

    private var listener: SharedPreferences.OnSharedPreferenceChangeListener? = null

    fun ensureWatching(context: Context) {
        if (listener != null) return
        val preferences = SharedPreferencesHelper.getSharedPreferences(context.applicationContext)
        regular = preferences.getBoolean(KEY, false)
        val created =
            SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
                if (key == KEY) regular = preferences.getBoolean(KEY, false)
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
        regular = value
    }
}

@Composable
fun rememberPixelRegularLabels(): Boolean {
    val context = LocalContext.current
    remember { PixelLabelSetting.ensureWatching(context) }
    return PixelLabelSetting.regular
}

/** True when in-game icons should be pixel drawings: Pixel on, and Regular not picked. */
@Composable
fun rememberPixelGameIcons(): Boolean {
    val context = LocalContext.current
    remember { PixelGameIconsSetting.ensureWatching(context) }
    return rememberPixelStyle() && !PixelGameIconsSetting.regular
}

@Composable
fun rememberPixelFont(): Int {
    val context = LocalContext.current
    remember { PixelFontSetting.ensureWatching(context) }
    return PixelFontSetting.index
}

val PixelFont: FontFamily get() = PixelFontSetting.families[PixelFontSetting.index]


/*
 * Pixel colours: dark (black background, white text) or light (owner, 2026-12-22: off-white
 * background, black text). PIXEL_BLACK is always the background and PIXEL_WHITE the text.
 */
object PixelLightSetting {
    const val KEY = "pref_key_pixel_light"

    var enabled by mutableStateOf(false)
        private set

    private var listener: SharedPreferences.OnSharedPreferenceChangeListener? = null

    fun ensureWatching(context: Context) {
        if (listener != null) return
        val preferences = SharedPreferencesHelper.getSharedPreferences(context.applicationContext)
        enabled = preferences.getBoolean(KEY, false)
        val created =
            SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
                if (key == KEY) enabled = preferences.getBoolean(KEY, false)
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

/**
 * Pixel layout on screens wider than tall (RPC, Vert, RP5, phones sideways): list beside the
 * picture, or stacked like the phone with a bigger picture on top (owner, 2026-12-26).
 */
object PixelStackedSetting {
    const val KEY = "pref_key_pixel_stacked"

    var enabled by mutableStateOf(false)
        private set

    private var listener: SharedPreferences.OnSharedPreferenceChangeListener? = null

    fun ensureWatching(context: Context) {
        if (listener != null) return
        val preferences = SharedPreferencesHelper.getSharedPreferences(context.applicationContext)
        enabled = preferences.getBoolean(KEY, false)
        val created =
            SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
                if (key == KEY) enabled = preferences.getBoolean(KEY, false)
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
fun rememberPixelStacked(): Boolean {
    val context = LocalContext.current
    remember { PixelStackedSetting.ensureWatching(context) }
    return PixelStackedSetting.enabled
}

@Composable
fun rememberPixelLight(): Boolean {
    val context = LocalContext.current
    remember { PixelLightSetting.ensureWatching(context) }
    return PixelLightSetting.enabled
}

private val PIXEL_BLACK: Color get() = if (PixelLightSetting.enabled) Color(0xFFF5F5F0) else Color(0xFF000000)
private val PIXEL_WHITE: Color get() = if (PixelLightSetting.enabled) Color(0xFF000000) else Color(0xFFF5F5F0)
private val PIXEL_GREY: Color get() = if (PixelLightSetting.enabled) Color(0xFF8C8C88) else Color(0xFF7A7A76)

/** A cartridge or disc picture pixelized in black and white: 64 pixels wide, 8 greys, hard edges. */
/*
 * Cartridge colour in Pixel (owner, 2026-12-21, option A): the shell stays grey; a game's chosen
 * cartridge colour (the same one the Cartridges look uses) fills only the label area, in three
 * blocky shades taken from the grey picture. Sparkly adds a few light pixels on the label. Discs
 * have no label, so their colour goes on the jewel case's spine. Games without a colour stay grey.
 */
internal object PixelCarts {
    // Kept by size, oldest dropped first (owner, 2026-12-26: they were never freed).
    private val cache = PixelBitmapCache(8)

    /** Already made, no work: lets the screen show it at once and make the rest in the background. */
    fun peek(
        res: Int,
        label: Int?,
        disc: Boolean,
        style: CartridgeStyle?,
        width: Int,
        arcade: Int = ArcadeAreas.NONE,
    ): Bitmap? = cache.get(key(res, label, disc, style, width, arcade))

    fun peekMask(
        res: Int,
        label: Int?,
        disc: Boolean,
    ): Bitmap? = masks.get("$res/$label/$disc")

    /** Sparkly: where the twinkling stars may go (label or disc spine pixels), per picture. */
    val stars = HashMap<String, IntArray>()

    fun key(
        res: Int,
        label: Int?,
        disc: Boolean,
        style: CartridgeStyle?,
        width: Int,
        arcade: Int = ArcadeAreas.NONE,
    ) = "$res/$label/$disc/${style?.encode()}/$width/${PixelLightSetting.enabled}/$arcade"

    fun get(
        context: Context,
        res: Int,
        label: Int?,
        disc: Boolean,
        style: CartridgeStyle?,
        width: Int,
        arcade: Int = ArcadeAreas.NONE,
    ): Bitmap? {
        val light = PixelLightSetting.enabled
        val key = key(res, label, disc, style, width, arcade)
        cache.get(key)?.let { return it }
        return synchronized(this) {
            cache.get(key) ?: runCatching { pixelize(context, res, label, disc, style, width, light, key, arcade) }.getOrNull()?.also { cache.put(key, it) }
        }
    }

    private fun pixelize(
        context: Context,
        res: Int,
        label: Int?,
        disc: Boolean,
        style: CartridgeStyle?,
        width: Int,
        light: Boolean,
        key: String,
        arcade: Int,
    ): Bitmap {
        val source = BitmapFactory.decodeResource(context.resources, res)
        // 64 px, or 80 px as a test (owner, 2026-12-21; was 48: too blocky on the RPC). 8 or 10 greys.
        val steps = if (width >= 80) 9 else 7
        val height = (source.height * width / source.width.toFloat()).toInt().coerceAtLeast(1)
        val small = Bitmap.createScaledBitmap(source, width, height, true)
        val pixels = IntArray(width * height)
        small.getPixels(pixels, 0, width, 0, 0, width, height)
        val original = pixels.copyOf()
        val levels = IntArray(width * height) { -1 }
        for (i in pixels.indices) {
            val p = pixels[i]
            val alpha = (p ushr 24) and 0xFF
            if (alpha < 110) {
                pixels[i] = 0
                continue
            }
            val r = (p shr 16) and 0xFF
            val g = (p shr 8) and 0xFF
            val b = p and 0xFF
            val luma = (0.299f * r + 0.587f * g + 0.114f * b) / 255f
            val level = Math.round(luma * steps).coerceIn(0, steps)
            levels[i] = level
            val grey = level * 255 / steps
            pixels[i] = (0xFF shl 24) or (grey shl 16) or (grey shl 8) or grey
        }
        if (style != null) {
            val color = CartridgePalette.colors.getOrNull(style.color)
            if (color != null) {
                val inArea =
                    if (arcade != ArcadeAreas.NONE) {
                        // Arcade: the CPS stripes or the JAMMA board, found by their colours.
                        BooleanArray(width * height) { i ->
                            levels[i] >= 0 &&
                                if (arcade == ArcadeAreas.STRIPES) {
                                    ArcadeAreas.stripeWeight(original[i] or (0xFF shl 24), i % width, i / width, width, height) > 0.4f
                                } else {
                                    ArcadeAreas.isBoard(original[i] or (0xFF shl 24))
                                }
                        }
                    } else {
                        areaMask(context, label, disc, width, height, levels, steps)
                    }
                val sparkly = style.finish == CartridgeFinish.SPARKLY
                if (sparkly) {
                    // Up to ten star spots spread over the coloured area, always the same ones.
                    val spots = inArea.indices.filter { inArea[it] && levels[it] >= 0 }
                    val random = java.util.Random(res * 31L + width)
                    stars[key] = IntArray(minOf(10, spots.size)) { spots[random.nextInt(spots.size)] }
                }
                // Specials (fades, patterns) run across the coloured area (owner, 2026-12-24).
                val paint = CartridgePalette.paints[style.color]
                var minX = width
                var minY = height
                var maxX = 0
                var maxY = 0
                if (paint.special) {
                    for (i in inArea.indices) {
                        if (!inArea[i] || levels[i] < 0) continue
                        minX = minOf(minX, i % width)
                        maxX = maxOf(maxX, i % width)
                        minY = minOf(minY, i / width)
                        maxY = maxOf(maxY, i / width)
                    }
                }
                val spanX = (maxX - minX).coerceAtLeast(1).toFloat()
                val spanY = (maxY - minY).coerceAtLeast(1).toFloat()
                // A moving label stands still on these.
                val still = paint.art?.frame(spanX.toInt() + 1, spanY.toInt() + 1, MovingArt.STILL)
                for (y in 0 until height) {
                    for (x in 0 until width) {
                        val i = y * width + x
                        if (levels[i] < 0 || !inArea[i]) continue
                        val shade =
                            when {
                                levels[i] * 100 <= steps * 43 -> 0.55f
                                levels[i] * 100 <= steps * 72 -> 0.8f
                                else -> 1f
                            }
                        val base =
                            if (paint.special) {
                                val t = (shade - 0.45f) / 0.55f
                                if (still != null) {
                                    Color(still[(y - minY) * (spanX.toInt() + 1) + x - minX])
                                } else {
                                    Color(paint.shade((x - minX) / spanX, (y - minY) / spanY, spanX / spanY, t, x, y))
                                }
                            } else {
                                color
                            }
                        var r = base.red * (if (paint.special) 1f else shade)
                        var g = base.green * (if (paint.special) 1f else shade)
                        var b = base.blue * (if (paint.special) 1f else shade)
                        if (sparkly && (x * 7 + y * 13) % 17 == 0) {
                            r += (1f - r) * 0.65f
                            g += (1f - g) * 0.65f
                            b += (1f - b) * 0.65f
                        }
                        pixels[i] =
                            (0xFF shl 24) or ((r * 255).toInt() shl 16) or ((g * 255).toInt() shl 8) or (b * 255).toInt()
                    }
                }
            }
        }
        if (light) softenOuterEdge(pixels, width, height)
        return Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888)
    }

    /*
     * Light Pixel (owner, 2026-12-22): only the outermost dark pixels (next to transparent) turn
     * mid-grey, so the shape isn't drawn with a harsh black line on the light background. The
     * picture inside is untouched.
     */
    private fun softenOuterEdge(
        pixels: IntArray,
        width: Int,
        height: Int,
    ) {
        val soft = 0xFF969692.toInt()
        val edge = ArrayList<Int>()
        for (y in 0 until height) {
            for (x in 0 until width) {
                val i = y * width + x
                if ((pixels[i] ushr 24) == 0) continue
                val outer =
                    x == 0 || y == 0 || x == width - 1 || y == height - 1 ||
                        (pixels[i - 1] ushr 24) == 0 || (pixels[i + 1] ushr 24) == 0 ||
                        (pixels[i - width] ushr 24) == 0 || (pixels[i + width] ushr 24) == 0
                if (outer && ((pixels[i] shr 16) and 0xFF) < 140) edge.add(i)
            }
        }
        edge.forEach { pixels[it] = soft }
    }

    // Full-size masks, one per picture: kept by size.
    private val masks = PixelBitmapCache(16)

    /** Regular labels: an alpha mask, the size of the picture, that lets only the label or disc spine through. */
    fun regularMask(
        context: Context,
        res: Int,
        label: Int?,
        disc: Boolean,
    ): Bitmap? =
        masks.get("$res/$label/$disc") ?: synchronized(masks) {
            masks.get("$res/$label/$disc") ?: runCatching {
                val source = BitmapFactory.decodeResource(context.resources, res)
                val w = source.width
                val h = source.height
                val alpha = IntArray(w * h)
                if (label != null) {
                    val scaled = Bitmap.createScaledBitmap(BitmapFactory.decodeResource(context.resources, label), w, h, true)
                    scaled.getPixels(alpha, 0, w, 0, 0, w, h)
                    for (i in alpha.indices) alpha[i] = if ((alpha[i] ushr 24) > 128) -1 else 0
                } else {
                    // The spine card, the same area CartridgeRecolor.disc colours.
                    for (y in (h * 0.04f).toInt() until (h * 0.944f).toInt()) {
                        for (x in (w * 0.025f).toInt() until (w * 0.14f).toInt()) alpha[y * w + x] = -1
                    }
                }
                Bitmap.createBitmap(alpha, w, h, Bitmap.Config.ARGB_8888)
            }.getOrNull()?.also { masks.put("$res/$label/$disc", it) }
        }

    /** Where the colour goes: the label's own shape, or a disc case's spine (left band). */
    private fun areaMask(
        context: Context,
        label: Int?,
        disc: Boolean,
        width: Int,
        height: Int,
        levels: IntArray,
        steps: Int,
    ): BooleanArray {
        val mask = BooleanArray(width * height)
        if (label != null) {
            val labelBitmap = BitmapFactory.decodeResource(context.resources, label) ?: return mask
            val scaled = Bitmap.createScaledBitmap(labelBitmap, width, height, true)
            val alpha = IntArray(width * height)
            scaled.getPixels(alpha, 0, width, 0, 0, width, height)
            for (i in alpha.indices) mask[i] = (alpha[i] ushr 24) > 128
        } else if (disc) {
            val spine = (width * 0.14f).toInt()
            for (y in 1 until height - 1) {
                for (x in 2..spine) {
                    val i = y * width + x
                    if (levels[i] >= 0 && levels[i] * 100 <= steps * 43) mask[i] = true
                }
            }
        }
        return mask
    }
}

@Composable
private fun PixelCart(
    modifier: Modifier,
    game: Game,
) {
    PixelGameMedia(modifier = modifier, game = game, style = rememberCartridgeStyle(game), animate = true)
}

/**
 * The game's cartridge in the Pixel theme, in [style] (the colour dialog previews a choice with it):
 * pixel art, pixelized (80 px) or, with Cartridges > Normal, the normal picture. [animate]: Sparkly stars
 * twinkle (the big picture and the colour dialog only; small pictures stay still).
 */
@Composable
fun PixelGameMedia(
    modifier: Modifier,
    game: Game,
    style: CartridgeStyle?,
    animate: Boolean = false,
) {
    val context = LocalContext.current
    val res = remember(game.systemId, game.fileName) { mediaResFor(game) }
    val label = remember(game.systemId, game.fileName) { mediaLabelResFor(game) }
    val disc = remember(game.systemId, game.fileName) { isDiscMedia(game) }
    val arcade = remember(game.systemId, game.fileName) { mediaArcadeFor(game) }
    val shown = style?.takeIf { isCartridgeColorable(game) }
    val detail = rememberPixelDetail()
    val light = rememberPixelLight()
    if (detail == PixelDetailSetting.ART) {
        PixelArtMedia(modifier = modifier, cell = remember(game.systemId, game.fileName) { PixelArtCarts.cellFor(game) }, style = shown, animate = animate)
        return
    }
    if (detail == PixelDetailSetting.NORMAL) {
        // Normal cartridges (owner, 2026-12-22); on Light their dark outer rim is softened.
        Box(modifier = modifier) {
            GameMediaImage(modifier = Modifier.matchParentSize(), game = game, style = shown)
            if (light) {
                val edge = rememberPainted(res, peek = { SoftEdges.peek(res)?.asImageBitmap() }) { SoftEdges.get(context, res)!!.asImageBitmap() }
                if (edge != null) {
                    Image(
                        bitmap = edge,
                        contentDescription = null,
                        modifier = Modifier.matchParentSize(),
                        contentScale = ContentScale.Fit,
                    )
                }
            }
        }
        return
    }
    val width = PixelDetailSetting.WIDTH
    val regularLabels = rememberPixelRegularLabels()
    if (regularLabels && shown != null && arcade == ArcadeAreas.NONE && (label != null || disc)) {
        // Regular labels (owner, 2026-12-22): the pixel case in grey, with the normal coloured
        // picture shown only through the label (or the disc case's spine).
        val plain =
            rememberPainted(res, width, light, peek = { PixelCarts.peek(res, label, disc, null, width)?.asImageBitmap() }) {
                PixelCarts.get(context, res, label, disc, null, width)!!.asImageBitmap()
            } ?: return
        val mask =
            rememberPainted(res, label, disc, peek = { PixelCarts.peekMask(res, label, disc)?.asImageBitmap() }) {
                PixelCarts.regularMask(context, res, label, disc)!!.asImageBitmap()
            } ?: return
        Box(modifier = modifier) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val scale = minOf(size.width / plain.width, size.height / plain.height)
                val dw = plain.width * scale
                val dh = plain.height * scale
                drawImage(
                    plain,
                    dstOffset = androidx.compose.ui.unit.IntOffset(((size.width - dw) / 2f).toInt(), ((size.height - dh) / 2f).toInt()),
                    dstSize = androidx.compose.ui.unit.IntSize(dw.toInt(), dh.toInt()),
                    filterQuality = FilterQuality.None,
                )
            }
            GameMediaImage(
                modifier =
                    Modifier
                        .matchParentSize()
                        .graphicsLayer(compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen)
                        .drawWithContent {
                            drawContent()
                            val scale = minOf(size.width / mask.width, size.height / mask.height)
                            val dw = mask.width * scale
                            val dh = mask.height * scale
                            drawImage(
                                mask,
                                dstOffset = androidx.compose.ui.unit.IntOffset(((size.width - dw) / 2f).toInt(), ((size.height - dh) / 2f).toInt()),
                                dstSize = androidx.compose.ui.unit.IntSize(dw.toInt(), dh.toInt()),
                                blendMode = androidx.compose.ui.graphics.BlendMode.DstIn,
                            )
                        },
                game = game,
                style = shown,
            )
        }
        return
    }
    val bitmap =
        rememberPainted(res, shown, width, light, peek = { PixelCarts.peek(res, label, disc, shown, width, arcade)?.asImageBitmap() }) {
            PixelCarts.get(context, res, label, disc, shown, width, arcade)!!.asImageBitmap()
        } ?: return
    val stars =
        if (animate && shown?.finish == CartridgeFinish.SPARKLY) {
            remember(bitmap) { PixelCarts.stars[PixelCarts.key(res, label, disc, shown, width, arcade)] }
        } else {
            null
        }
    val phase =
        if (stars != null && stars.isNotEmpty()) {
            rememberMotionPhase(2600, "twinkle")
        } else {
            null
        }
    Canvas(modifier = modifier) {
        val scale = minOf(size.width / bitmap.width, size.height / bitmap.height)
        val dw = bitmap.width * scale
        val dh = bitmap.height * scale
        val left = (size.width - dw) / 2f
        val top = (size.height - dh) / 2f
        drawImage(
            bitmap,
            dstOffset = androidx.compose.ui.unit.IntOffset(left.toInt(), top.toInt()),
            dstSize = androidx.compose.ui.unit.IntSize(dw.toInt(), dh.toInt()),
            filterQuality = FilterQuality.None,
        )
        // Sparkly (owner, 2026-12-22): stars twinkle on the coloured part.
        if (stars != null && phase != null) drawTwinkles(stars, bitmap, Offset(left, top), scale, phase.value)
    }
}

/** Kids mode: the game's pixel art picture in [color], whatever the Cartridges setting says. */
@Composable
internal fun PixelKidsCart(
    modifier: Modifier,
    game: Game,
    color: Int?,
    animate: Boolean,
) {
    // A colour picked for the game by hand comes first.
    val style = rememberCartridgeStyle(game) ?: color?.let { CartridgeStyle(it, CartridgeFinish.SPARKLY) }
    PixelArtMedia(modifier, remember(game.id) { PixelArtCarts.cellFor(game) }, style, animate)
}

/**
 * Kids mode, a game starting: its cartridge or disc comes from its tile to the middle, growing in
 * whole steps, then goes in or spins up (owner's pick B, 2026-12-29). [time] is in ms since the tap.
 */
@Composable
internal fun PixelKidsStart(
    modifier: Modifier,
    game: Game,
    color: Int?,
    // Where the picture is in its tile, and the space it has there.
    from: Offset,
    fromSize: Size,
    // Its middle once it came forward, as a share of the height.
    middle: Float,
    time: androidx.compose.runtime.State<Float>,
) {
    val style = rememberCartridgeStyle(game) ?: color?.let { CartridgeStyle(it, CartridgeFinish.SPARKLY) }
    val cell = remember(game.id) { PixelArtCarts.cellFor(game) }
    val context = LocalContext.current
    val bitmap =
        rememberPainted(cell, style?.color, peek = { PixelArtCarts.peek(cell, style)?.asImageBitmap() }) {
            PixelArtCarts.get(context, cell, style)!!.asImageBitmap()
        } ?: return
    val turner = remember(bitmap) { PixelArtCarts.discFor(cell)?.let { PixelDiscTurner(it, bitmap.asAndroidBitmap()) } }
    Canvas(modifier = modifier) {
        val t = time.value
        val small = pixelArtStep(fromSize)
        val big = maxOf(small, pixelKidsStep(size))
        val p = androidx.compose.animation.core.LinearOutSlowInEasing.transform((t / 280f).coerceIn(0f, 1f))
        val step = kotlin.math.round(small + (big - small) * p)
        val side = PixelArtCarts.CELL * step
        val center =
            androidx.compose.ui.geometry.lerp(
                from + Offset(fromSize.width / 2f, fromSize.height / 2f),
                Offset(size.width / 2f, size.height * middle),
                p,
            )
        // A share of its height, like the library's drop: a small lift, then down.
        val since = t - PIXEL_KIDS_FORWARD
        val drop =
            when {
                turner != null || since <= 0f -> 0f
                since < 115f -> -0.05f * androidx.compose.animation.core.LinearOutSlowInEasing.transform(since / 115f)
                since < 500f -> -0.05f + 1.1f * androidx.compose.animation.core.FastOutLinearInEasing.transform((since - 115f) / 385f)
                else -> 1.05f
            }
        val spun = (t - 150f).coerceAtLeast(0f)
        // Up to two turns a second over half a second.
        val degrees = if (spun < 500f) 0.72f * spun * spun / 1000f else 0.72f * (spun - 250f)
        val top = center.y - side / 2f + kotlin.math.round(drop * PixelArtCarts.CELL) * step
        clipRect(bottom = if (drop > 0f) center.y + side / 2f else size.height) {
            drawImage(
                if (turner != null && degrees > 0f) turner.at(degrees % 360f).asImageBitmap() else bitmap,
                dstOffset = androidx.compose.ui.unit.IntOffset((center.x - side / 2f).toInt(), top.toInt()),
                dstSize = androidx.compose.ui.unit.IntSize(side.toInt(), side.toInt()),
                filterQuality = FilterQuality.None,
            )
        }
    }
}

/** Screen pixels per drawn pixel of the picture that came forward, for a screen of [size]. */
internal fun pixelKidsStep(size: Size): Float = pixelArtStep(Size(size.width * 0.72f, size.height * 0.5f))

/** When it's in the middle and starts to go in. */
private const val PIXEL_KIDS_FORWARD = 300f

/** The pixel art cartridge or disc: every system at the same whole step, on one 48 x 48 square. */
@Composable
private fun PixelArtMedia(
    modifier: Modifier,
    cell: Int,
    style: CartridgeStyle?,
    animate: Boolean,
) {
    val context = LocalContext.current
    val bitmap =
        rememberPainted(cell, style?.color, peek = { PixelArtCarts.peek(cell, style)?.asImageBitmap() }) {
            PixelArtCarts.get(context, cell, style)!!.asImageBitmap()
        } ?: return
    val stars =
        if (animate && style?.finish == CartridgeFinish.SPARKLY) {
            remember(bitmap) { PixelArtCarts.stars(cell) }
        } else {
            null
        }
    val phase = if (stars != null) rememberMotionPhase(2600, "twinkle") else null
    // A moving label (owner, 2026-12-31): only on the big picture, drawn beforehand, ten steps a second.
    val moving = Triple(cell, style?.color, animate)
    val drawn by
        androidx.compose.runtime.produceState<Pair<Any, List<androidx.compose.ui.graphics.ImageBitmap>>?>(null, moving) {
            value = null
            if (!animate) return@produceState
            // Not for each one passed by while scrolling.
            delay(150)
            value =
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                    runCatching { PixelArtCarts.frames(context, cell, style)?.map { it.asImageBitmap() } }.getOrNull()
                }?.let { moving to it }
        }
    // The one before stays in there for a moment after a change: not to be shown.
    val frames = drawn?.takeIf { it.first == moving }?.second
    val tick = if (frames != null) rememberPixelFlow() else null
    val spin = LocalDiscSpin.current
    val turner = remember(bitmap) { if (spin == null) null else PixelArtCarts.discFor(cell)?.let { PixelDiscTurner(it, bitmap.asAndroidBitmap()) } }
    Canvas(modifier = modifier) {
        val turned = spin?.value ?: 0f
        val step = pixelArtStep(size)
        val side = (PixelArtCarts.CELL * step).toInt()
        val left = ((size.width - side) / 2f).toInt()
        val top = ((size.height - side) / 2f).toInt()
        drawImage(
            if (turner != null && turned != 0f) {
                turner.at(turned).asImageBitmap()
            } else {
                frames?.let { it[((tick?.value ?: 0) + STILL_STEP) % it.size] } ?: bitmap
            },
            dstOffset = androidx.compose.ui.unit.IntOffset(left, top),
            dstSize = androidx.compose.ui.unit.IntSize(side, side),
            filterQuality = FilterQuality.None,
        )
        if (stars != null && phase != null) drawTwinkles(stars, bitmap, Offset(left.toFloat(), top.toFloat()), step, phase.value)
    }
}

/** Where a moving label starts: as it looks while still. */
private const val STILL_STEP = 8

/*
 * Light Pixel with normal cartridges (owner, 2026-12-22): a see-through layer that lifts the
 * picture's dark outer rim (about 1% of its width) to a soft grey. The inside is untouched.
 */
private object SoftEdges {
    private val cache = PixelBitmapCache(16)

    fun peek(res: Int): Bitmap? = cache.get(res.toString())

    fun get(
        context: Context,
        res: Int,
    ): Bitmap? =
        cache.get(res.toString()) ?: synchronized(this) {
            cache.get(res.toString()) ?: runCatching { build(context, res) }.getOrNull()?.also { cache.put(res.toString(), it) }
        }

    private fun build(
        context: Context,
        res: Int,
    ): Bitmap {
        val source = BitmapFactory.decodeResource(context.resources, res)
        val w = source.width
        val h = source.height
        val pixels = IntArray(w * h)
        source.getPixels(pixels, 0, w, 0, 0, w, h)
        val r = (w / 100).coerceAtLeast(2)
        // Distance to the outside, as a square window: inside = solid within r pixels each way.
        val solid = BooleanArray(w * h) { (pixels[it] ushr 24) > 128 }
        val rows = BooleanArray(w * h)
        for (y in 0 until h) {
            var run = 0
            val line = BooleanArray(w)
            for (x in 0 until w) {
                run = if (solid[y * w + x]) run + 1 else 0
                line[x] = run > 2 * r
            }
            for (x in 0 until w) {
                val end = (x + r).coerceAtMost(w - 1)
                rows[y * w + x] = solid[y * w + x] && line[end] && end - x == r
            }
        }
        val inner = BooleanArray(w * h)
        for (x in 0 until w) {
            var run = 0
            val column = BooleanArray(h)
            for (y in 0 until h) {
                run = if (rows[y * w + x]) run + 1 else 0
                column[y] = run > 2 * r
            }
            for (y in 0 until h) {
                val end = (y + r).coerceAtMost(h - 1)
                inner[y * w + x] = rows[y * w + x] && column[end] && end - y == r
            }
        }
        val soft = (0xA6 shl 24) or 0x969692
        val out = IntArray(w * h)
        for (i in out.indices) {
            val p = pixels[i]
            if ((p ushr 24) == 0 || inner[i]) continue
            val l = (((p shr 16) and 0xFF) + ((p shr 8) and 0xFF) + (p and 0xFF)) / 3
            if (l < 140) out[i] = soft
        }
        return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
    }
}

/** A small pixel heart for favourites. */
@Composable
fun PixelHeart(color: Color) {
    val rows = listOf("01100110", "11111111", "11111111", "01111110", "00111100", "00011000")
    Canvas(modifier = Modifier.size(width = 16.dp, height = 12.dp)) {
        val cell = size.width / 8f
        rows.forEachIndexed { y, row ->
            row.forEachIndexed { x, c ->
                if (c == '1') drawRect(color, Offset(x * cell, y * cell), Size(cell, cell))
            }
        }
    }
}

/** Shorter list rows (phones held upright, and Home everywhere). */
private val LocalPixelCompact = androidx.compose.runtime.staticCompositionLocalOf { false }

/** A row of a Pixel list: a grey section title, or a game. */
sealed class PixelEntry {
    data class Title(val text: String) : PixelEntry()

    data class Item(val game: Game) : PixelEntry()
}

@OptIn(ExperimentalFoundationApi::class)
/**
 * With a controller, only the spot the cursor is on is solid white (owner, 2026-12-24: on the RPC
 * the chosen tab and the chosen row looked the same). A list without the cursor shows no mark at all
 * (owner picked "no mark"); the picture above still shows the game. Touch: always solid.
 */
private val LocalPixelCursorHere = androidx.compose.runtime.compositionLocalOf { true }

@Composable
fun rememberPixelCursorHere(hasFocus: Boolean): Boolean {
    val gamepad = com.swordfish.lemuroid.app.mobile.feature.buttonmapping.rememberHasGamepad()
    return !gamepad || hasFocus
}

/** Whether the last thing used was the touch screen, also on a device with buttons. */
@Composable
private fun rememberTouching(): Boolean =
    androidx.compose.ui.platform.LocalInputModeManager.current.inputMode == androidx.compose.ui.input.InputMode.Touch

/**
 * The cursor of the page's list, for when nothing has it: Android drops it when the screen is locked
 * or touched, and the next press then started at the tabs before the list took it back (owner on the
 * RPC, 2026-12-30: "the tabs up top flash quickly"). MainActivity puts it back before that press, so
 * the press already moves from the chosen row.
 */
object PixelListCursor {
    /** Whether anything on screen has the cursor. */
    var present = false

    internal var restore: (() -> Unit)? = null

    fun restoreIfLost() {
        if (!present) restore?.let { runCatching(it) }
    }
}

@Composable
private fun RegisterListCursor(
    enabled: Boolean,
    requester: FocusRequester,
) {
    androidx.compose.runtime.DisposableEffect(enabled, requester) {
        // Fails while the chosen row is scrolled away: then the press goes its usual way.
        val restore: () -> Unit = { requester.requestFocus() }
        if (enabled) PixelListCursor.restore = restore
        // Not when the next page has already put its own here.
        onDispose { if (PixelListCursor.restore === restore) PixelListCursor.restore = null }
    }
}

/**
 * After touching the screen, the first press on the D-pad brings the cursor to the row chosen by
 * touch, instead of starting at the tabs.
 */
@Composable
private fun FocusChosenAfterTouch(
    enabled: Boolean,
    listHasFocus: Boolean,
    requester: FocusRequester,
) {
    val touching = rememberTouching()
    val touched = remember { booleanArrayOf(touching) }
    val hasFocus by androidx.compose.runtime.rememberUpdatedState(listHasFocus)
    LaunchedEffect(touching) {
        val before = touched[0]
        touched[0] = touching
        if (enabled && before && !touching && !hasFocus) runCatching { requester.requestFocus() }
    }
}

@Composable
private fun PixelRow(
    text: String,
    selected: Boolean,
    onFocused: () -> Unit,
    onClick: () -> Unit,
    onLongClick: () -> Unit = {},
    onFavorite: (() -> Unit)? = null,
    focusRequester: FocusRequester? = null,
    trailing: @Composable (Color) -> Unit = {},
) {
    val solid = selected && LocalPixelCursorHere.current
    val color = if (solid) PIXEL_BLACK else PIXEL_WHITE
    // The white bar is the list's (pixelBar) and glides here; the text turns with it (2026-12-28).
    // Another game in this row starts in its own colour, and so does it when the cursor comes to or
    // leaves the list: the bar is there or gone at once, so a fading text was unreadable for a moment
    // (black on black, recording from the RPC, 2026-12-29).
    val textColor =
        androidx.compose.runtime.key(text, LocalPixelCursorHere.current) {
            androidx.compose.animation.animateColorAsState(color, androidx.compose.animation.core.tween(90), label = "rowText").value
        }
    // OK on a TV remote (or Enter): pressed on this row, and its long press already used.
    val okPress = remember { booleanArrayOf(false, false) }
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 2.dp)
                .clip(RoundedCornerShape(6.dp))
                // Buttons: A opens, Y favourite, X options (as a long press).
                .onPreviewKeyEvent { event ->
                    val native = event.nativeKeyEvent
                    // A remote has no X: holding OK opens the options, a short press opens the game.
                    if (native.keyCode in OK_KEYS) {
                        if (native.action == KeyEvent.ACTION_DOWN) {
                            if (native.repeatCount == 0) {
                                okPress[0] = true
                                okPress[1] = false
                            } else if (okPress[0] && !okPress[1] && native.eventTime - native.downTime >= OK_HOLD_MILLIS) {
                                okPress[1] = true
                                onLongClick()
                            }
                        } else if (native.action == KeyEvent.ACTION_UP) {
                            val opens = okPress[0] && !okPress[1] && !native.isCanceled
                            okPress[0] = false
                            if (opens) onClick()
                        }
                        return@onPreviewKeyEvent true
                    }
                    if (event.nativeKeyEvent.action != KeyEvent.ACTION_DOWN) return@onPreviewKeyEvent false
                    when (event.nativeKeyEvent.keyCode) {
                        KeyEvent.KEYCODE_BUTTON_A -> {
                            onClick()
                            true
                        }
                        KeyEvent.KEYCODE_BUTTON_Y -> {
                            onFavorite?.invoke()
                            onFavorite != null
                        }
                        KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_MENU -> {
                            onLongClick()
                            true
                        }
                        // A one-column list: left / right do nothing, instead of jumping to whatever
                        // is nearest (owner, 2026-12-22). L1 / R1 switch tabs.
                        KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT -> true
                        else -> false
                    }
                }
                .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
                .onFocusChanged { if (it.isFocused) onFocused() }
                .combinedClickable(onClick = onClick, onLongClick = onLongClick)
                .padding(horizontal = 14.dp, vertical = if (LocalPixelCompact.current) 6.dp else 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // The chosen row's name scrolls when it's too long (owner, 2026-12-21).
        Text(
            // Long names stop short of the heart or number.
            modifier = Modifier.weight(1f).padding(end = 8.dp).then(if (selected) Modifier.basicMarquee(initialDelayMillis = 800) else Modifier),
            text = text,
            color = textColor,
            fontFamily = PixelFont,
            fontSize = 18.sp,
            maxLines = 1,
            overflow = if (selected) TextOverflow.Clip else TextOverflow.Ellipsis,
        )
        trailing(color)
    }
}

private val OK_KEYS = setOf(KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER)
private const val OK_HOLD_MILLIS = 500L

/** The two section titles' icons on Home, 11 x 11: a clock and a sparkle. */
private val recentIcon =
    listOf(
        "...#####...",
        "..#.....#..",
        ".#...#...#.",
        "#....#....#",
        "#....#....#",
        "#....###..#",
        "#.........#",
        "#.........#",
        ".#.......#.",
        "..#.....#..",
        "...#####...",
    )
private val newIcon =
    listOf(
        "...#####...",
        "...#...#...",
        "...#...#...",
        "####...####",
        "#.........#",
        "#.........#",
        "#.........#",
        "####...####",
        "...#...#...",
        "...#...#...",
        "...#####...",
    )
private val discoverIcon =
    listOf(
        ".....#.....",
        ".....#.....",
        "....###....",
        "....###....",
        "..#######..",
        "###########",
        "..#######..",
        "....###....",
        "....###....",
        ".....#.....",
        ".....#.....",
    )

/**
 * Home's titles (owner's pick G1, 2026-12-29; they were small and dark grey, hard to see): an icon
 * and the name in the section's own colours, which flow slowly through it. Recent games is blue to
 * mint, Discover amber to pink.
 */
@Composable
private fun PixelSectionTitle(text: String) {
    val icon =
        when (text) {
            stringResource(R.string.recent) -> recentIcon
            stringResource(R.string.new_games) -> newIcon
            stringResource(R.string.discover) -> discoverIcon
            else -> null
        }
    val light = rememberPixelLight()
    val colors = remember(icon, light) { pixelFlowColors(if (icon === discoverIcon) 1 else if (icon === newIcon) 2 else 3) }
    val tick = rememberPixelFlow()
    PixelFlowTitle(
        text = text,
        icon = icon,
        colors = colors,
        tick = tick,
        modifier = Modifier.padding(start = 26.dp, top = if (LocalPixelCompact.current) 8.dp else 14.dp, bottom = 4.dp),
    )
}

/** A title with an 11 x 11 icon, both in slowly flowing [colors]: Home's sections and the topics of Help. */
@Composable
internal fun PixelFlowTitle(
    text: String,
    icon: List<String>?,
    colors: List<Color>,
    tick: androidx.compose.runtime.State<Int>,
    modifier: Modifier = Modifier,
) {
    Row(modifier = modifier.pixelFlow(colors, tick), verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) {
            Canvas(modifier = Modifier.padding(end = 8.dp).size(13.2.dp)) {
                val cell = size.width / icon.size
                icon.forEachIndexed { y, row ->
                    row.forEachIndexed { x, c ->
                        if (c == '#') drawRect(Color.White, Offset(x * cell, y * cell), Size(cell + 0.5f, cell + 0.5f))
                    }
                }
            }
        }
        Text(
            text = text.uppercase(),
            color = Color.White,
            fontFamily = PixelFont,
            fontSize = 16.sp,
            maxLines = 1,
        )
    }
}

/** The flowing colours go round once in 6 seconds. */
private const val FLOW_STEPS = 60

/** Where the flowing colours are now. Read only while drawing. */
@Composable
fun rememberPixelFlow(): androidx.compose.runtime.State<Int> {
    val tick = remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        if (coroutineContext[androidx.compose.ui.MotionDurationScale]?.scaleFactor == 0f) return@LaunchedEffect
        while (true) {
            delay(100)
            // Waits here while the screen is off or a game is in front.
            androidx.compose.runtime.withFrameNanos { }
            tick.intValue = (tick.intValue + 1) % FLOW_STEPS
        }
    }
    return tick
}

/** Colours to flow through text, around one of [pixelPalette]'s: 0 red, 1 amber, 2 mint, 3 blue, 4 violet. */
fun pixelFlowColors(index: Int): List<Color> {
    val dark =
        listOf(
            listOf(0xFFEC8078, 0xFFF09A78, 0xFFF08CB4, 0xFFEC8078, 0xFFF0A8A0),
            listOf(0xFFF0BE5A, 0xFFF09A5A, 0xFFF08C9A, 0xFFF0A05A, 0xFFF0D878),
            listOf(0xFF6EC8AA, 0xFF96D88C, 0xFF6EC8AA, 0xFF6EC0D8, 0xFF8CE0C0),
            listOf(0xFF78A0F0, 0xFF78C8F0, 0xFF6EC8AA, 0xFF78A0F0, 0xFFA08CF0),
            listOf(0xFFB48CE6, 0xFFE08CD8, 0xFFB48CE6, 0xFF8C9CF0, 0xFFC8A8F0),
        )
    val light =
        listOf(
            listOf(0xFFC8504A, 0xFFB8602A, 0xFFB84878, 0xFFC8504A, 0xFFA84040),
            listOf(0xFFB07A1E, 0xFFB8602A, 0xFFC8504A, 0xFFC0702A, 0xFF9A7E1C),
            listOf(0xFF2E9A78, 0xFF4A8A3A, 0xFF2E9A78, 0xFF2A7E98, 0xFF2A8A60),
            listOf(0xFF3F6CC8, 0xFF2A86B8, 0xFF2E9A78, 0xFF3F6CC8, 0xFF6A56C0),
            listOf(0xFF7E56B8, 0xFFA84898, 0xFF7E56B8, 0xFF4F60C0, 0xFF8A4AA8),
        )
    val colors = (if (PixelLightSetting.enabled) light else dark)[index.mod(5)]
    // Ends where it starts, so it goes round without a seam.
    return (colors + colors.first()).map { Color(it) }
}

/** The same around Backup's pink, which isn't in the palette. */
fun pixelBackupFlowColors(): List<Color> {
    val colors =
        if (PixelLightSetting.enabled) {
            listOf(0xFFC04C96, 0xFFC04C6A, 0xFFC04C96, 0xFF9A50B8, 0xFFA83A80)
        } else {
            listOf(0xFFF09AD2, 0xFFF08CA8, 0xFFF09AD2, 0xFFD09AF0, 0xFFF8B8E0)
        }
    return (colors + colors.first()).map { Color(it) }
}

/**
 * Each system's flowing colours, picked by hand after its console (owner, 2026-12-29), so no
 * setting changes them. By the system's database name.
 */
private val systemFlows =
    listOf(
        setOf("nes", "sms", "fbneo", "mame2003plus", "3ds"), // red
        setOf("n64", "atari2600", "atari7800", "lynx", "pce"), // amber
        setOf("gb", "gbc", "gg", "nds", "dos"), // mint
        setOf("psx", "ps2", "psp", "md", "scd", "ws", "ngp"), // blue
        setOf("snes", "gc", "gba", "wsc", "ngc"), // violet
    )

fun pixelFlowColorsFor(systemId: String): List<Color> = pixelFlowColors(systemFlows.indexOfFirst { systemId in it }.coerceAtLeast(0))

/** Fills what's drawn (text, icons) with [colors], slowly moving through it. */
fun Modifier.pixelFlow(
    colors: List<Color>,
    tick: androidx.compose.runtime.State<Int>,
): Modifier =
    this
        .graphicsLayer(compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen)
        .drawWithCache {
            // One gradient, moved along; not a new one on every step.
            val round = Offset(224.dp.toPx(), 28.dp.toPx())
            val brush =
                androidx.compose.ui.graphics.Brush.linearGradient(
                    colors,
                    start = Offset.Zero,
                    end = round,
                    tileMode = androidx.compose.ui.graphics.TileMode.Repeated,
                )
            onDrawWithContent {
                drawContent()
                val start = round * (tick.value / FLOW_STEPS.toFloat())
                translate(start.x, start.y) {
                    drawRect(
                        brush = brush,
                        topLeft = Offset(-start.x, -start.y),
                        size = this@onDrawWithContent.size,
                        blendMode = androidx.compose.ui.graphics.BlendMode.SrcIn,
                    )
                }
            }
        }

/** List on one side, the chosen item's picture on the other (on top when the screen is tall). */
@Composable
private fun PixelPane(
    modifier: Modifier,
    list: @Composable (Modifier) -> Unit,
    preview: @Composable (Modifier) -> Unit,
    // Beside the picture too, like on a phone: more rows fit (Home, owner's pick B, 2026-12-31).
    shortRows: Boolean = false,
) {
    val stacked = rememberPixelStacked()
    BoxWithConstraints(modifier = modifier.fillMaxSize().background(PIXEL_BLACK)) {
        val tall = maxHeight
        if (maxWidth > maxHeight && stacked) {
            // Stacked on a wide screen: like the phone, with a bigger picture (40%, owner 2026-12-26).
            Column(modifier = Modifier.fillMaxSize()) {
                preview(Modifier.fillMaxWidth().height(tall * 0.4f).padding(horizontal = 12.dp, vertical = 6.dp))
                androidx.compose.runtime.CompositionLocalProvider(LocalPixelCompact provides true) {
                    list(Modifier.fillMaxWidth().weight(1f))
                }
            }
        } else if (maxWidth > maxHeight) {
            Row(modifier = Modifier.fillMaxSize()) {
                val listModifier = Modifier.weight(0.55f).fillMaxHeight()
                androidx.compose.runtime.CompositionLocalProvider(LocalPixelCompact provides shortRows) { list(listModifier) }
                preview(Modifier.weight(0.45f).fillMaxHeight().padding(16.dp))
            }
        } else {
            // Phones (owner, 2026-12-21, option A): smaller picture, less gap, shorter rows.
            Column(modifier = Modifier.fillMaxSize()) {
                preview(Modifier.fillMaxWidth().height(tall * 0.29f).padding(horizontal = 12.dp, vertical = 6.dp))
                androidx.compose.runtime.CompositionLocalProvider(LocalPixelCompact provides true) {
                    list(Modifier.fillMaxWidth().weight(1f))
                }
            }
        }
    }
}

/**
 * The list is one focus group: coming back into it (down from the tabs, or after its rows changed)
 * lands on the chosen row, not on whichever row is nearest (owner, 2026-12-22).
 */
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
private fun Modifier.pixelListFocus(
    state: androidx.compose.foundation.lazy.LazyListState,
    selected: Int,
    requester: FocusRequester,
): Modifier =
    this
        .focusProperties {
            enter = {
                if (state.layoutInfo.visibleItemsInfo.any { it.index == selected }) requester else FocusRequester.Default
            }
        }.focusGroup()

/** Keeps the chosen row on screen when it moves (Recent reordering) without a key press. */
@Composable
private fun KeepChosenVisible(
    state: androidx.compose.foundation.lazy.LazyListState,
    selected: Int,
) {
    LaunchedEffect(selected) {
        if (selected < 0) return@LaunchedEffect
        // Let a D-pad move scroll the list itself first: checking at once caught the row before it
        // was on screen and jumped it to the top of the list (owner, 2026-12-23). So wait for that
        // scroll to finish instead of a fixed 250 ms (owner, 2026-12-28: quicker catch-up).
        delay(32)
        androidx.compose.runtime.snapshotFlow { state.isScrollInProgress }.first { !it }
        val visible = state.layoutInfo.visibleItemsInfo
        if (visible.isEmpty() || visible.any { it.index == selected }) return@LaunchedEffect
        // Glides there instead of jumping (2026-12-28).
        if (selected < visible.first().index) {
            state.animateScrollToItem(selected)
        } else {
            // Below the screen: bring it in at the bottom, not the top.
            state.animateScrollToItem((selected - visible.size + 2).coerceAtLeast(0))
        }
    }
}

/**
 * Paints the carts of the games next to the chosen one in the background (3 above, 3 below), so
 * moving the cursor shows each picture at once (owner, 2026-12-28: more fluid). Same choices as
 * [PixelGameMedia]: pixel or Normal cartridges, regular labels, light.
 */
@Composable
private fun PrefetchNeighbours(
    selected: Int,
    count: Int,
    entryAt: (Int) -> PixelEntry?,
) {
    val context = LocalContext.current
    val detail = rememberPixelDetail()
    val regularLabels = rememberPixelRegularLabels()
    val light = rememberPixelLight()
    LaunchedEffect(selected, detail, regularLabels, light) {
        if (selected < 0) return@LaunchedEffect
        // After the cursor settles a moment, so fast scrolling isn't slowed by painting.
        delay(80)
        val games =
            listOf(1, -1, 2, -2, 3, -3).mapNotNull { offset ->
                (entryAt((selected + offset).takeIf { it in 0 until count } ?: return@mapNotNull null) as? PixelEntry.Item)?.game
            }
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            games.forEach { game ->
                ensureActive()
                paintPixelCart(context, game, detail, regularLabels, light)
            }
        }
    }
}

/** Paints what [PixelGameMedia] will show for [game], so it is there at once. Off the main thread. */
private fun paintPixelCart(
    context: Context,
    game: Game,
    detail: Int,
    regularLabels: Boolean,
    light: Boolean,
) {
    runCatching {
        val style = CartridgeStyles.get(game)?.takeIf { isCartridgeColorable(game) }
        if (detail == PixelDetailSetting.ART) {
            PixelArtCarts.get(context, PixelArtCarts.cellFor(game), style)
            return
        }
        val res = mediaResFor(game)
        val label = mediaLabelResFor(game)
        val disc = isDiscMedia(game)
        val arcade = mediaArcadeFor(game)
        // For the light on the label when the game changes.
        if (label != null || disc) PixelCarts.regularMask(context, res, label, disc)
        when {
            detail == PixelDetailSetting.NORMAL -> {
                prefetchMedia(context, game, style)
                if (light) SoftEdges.get(context, res)
            }
            regularLabels && style != null && arcade == ArcadeAreas.NONE && (label != null || disc) -> {
                val width = PixelDetailSetting.WIDTH
                PixelCarts.get(context, res, label, disc, null, width)
                PixelCarts.regularMask(context, res, label, disc)
                prefetchMedia(context, game, style)
            }
            else -> PixelCarts.get(context, res, label, disc, style, PixelDetailSetting.WIDTH, arcade)
        }
    }
}

/** Takes the keyboard / gamepad focus to the chosen row once the list has rows. */
@Composable
private fun rememberInitialFocus(hasRows: Boolean): FocusRequester {
    val requester = remember { FocusRequester() }
    LaunchedEffect(hasRows) {
        if (!hasRows) return@LaunchedEffect
        // As soon as the row is there, while the page before is still fading out: once that one goes,
        // a cursor nobody took jumps to the tabs for a moment (owner's recording, 2026-12-29).
        // Asking fails until the row is on screen.
        var frames = 0
        do {
            androidx.compose.runtime.withFrameNanos { }
            frames++
        } while (runCatching { requester.requestFocus() }.isFailure && frames < 30)
        // Once more after the page change, in case the cursor went elsewhere during it.
        delay(120)
        runCatching { requester.requestFocus() }
    }
    return requester
}

/** Games (with optional section titles) in the Pixel style: list plus the chosen game's cartridge. */
@Composable
fun PixelGameEntries(
    modifier: Modifier = Modifier,
    count: Int,
    entryAt: (Int) -> PixelEntry?,
    onGameClick: (Game) -> Unit,
    onGameLongClick: (Game) -> Unit,
    onGameFavoriteToggle: ((Game, Boolean) -> Unit)? = null,
    indexOfGame: ((Int) -> Int?)? = null,
    shortRows: Boolean = false,
    // Search: results must not take the focus from the box while you type.
    autoFocus: Boolean = true,
) {
    var chosen by remember { mutableIntStateOf(-1) }
    var chosenId by remember { mutableStateOf<Int?>(null) }
    // Lists that reorder (Home's recent games): the choice follows the game, not the row
    // (owner, 2026-12-22).
    val followed =
        if (indexOfGame != null && chosenId != null && (entryAt(chosen) as? PixelEntry.Item)?.game?.id != chosenId) {
            indexOfGame(chosenId!!)
        } else {
            null
        }
    // Until something is chosen, the first game (skipping titles) is.
    val selected =
        if (followed != null) {
            followed
        } else if (chosen in 0 until count && entryAt(chosen) is PixelEntry.Item) {
            chosen
        } else {
            (0 until minOf(count, 8)).firstOrNull { entryAt(it) is PixelEntry.Item } ?: -1
        }
    val requester = rememberInitialFocus(autoFocus && count > 0)
    val state = rememberLazyListState()
    // Games started from this list: each one drops the cart (2026-12-28).
    var launches by remember { mutableIntStateOf(0) }
    // A row that goes away under the focus (Y on Favorites removes the game) hands the focus to
    // the row now in its place, instead of dropping it (owner review, 2026-12-22).
    var focusLostAt by remember { mutableStateOf(0L) }
    var listHasFocus by remember { mutableStateOf(false) }
    LaunchedEffect(count) {
        if (!listHasFocus && System.currentTimeMillis() - focusLostAt < 600) {
            delay(60)
            runCatching { requester.requestFocus() }
        }
    }
    // The chosen game moved to another row (back from a game, it's first in Recent): the real cursor
    // follows it too. It stayed on the old row, so A and the D-pad acted on another game than the
    // white one (owner's recording, 2026-12-29).
    LaunchedEffect(followed) {
        if (followed == null) return@LaunchedEffect
        var frames = 0
        do {
            androidx.compose.runtime.withFrameNanos { }
            if (!listHasFocus) return@LaunchedEffect
            frames++
        } while (runCatching { requester.requestFocus() }.isFailure && frames < 30)
    }
    PixelPane(
        modifier = modifier,
        list = { listModifier ->
            KeepChosenVisible(state, selected)
            FocusChosenAfterTouch(autoFocus, listHasFocus, requester)
            RegisterListCursor(autoFocus, requester)
            PrefetchNeighbours(selected, count, entryAt)
            val selectedState = androidx.compose.runtime.rememberUpdatedState(selected)
            // Chosen by touch, the row is white too, buttons or not (owner, 2026-12-29).
            val cursorHere = rememberPixelCursorHere(listHasFocus) || rememberTouching()
            val bar = rememberPixelBar(state, selected, on = (if (selected >= 0) entryAt(selected) as? PixelEntry.Item else null)?.game?.id)
            val barVisible = androidx.compose.runtime.rememberUpdatedState(cursorHere && selected >= 0)
            androidx.compose.runtime.CompositionLocalProvider(LocalPixelCursorHere provides cursorHere) {
            LazyColumn(
                modifier =
                    listModifier
                        .pixelBar(state, bar, barVisible)
                        .onFocusChanged {
                            if (listHasFocus && !it.hasFocus) focusLostAt = System.currentTimeMillis()
                            listHasFocus = it.hasFocus
                        }.pixelListFocus(state, selected, requester),
                state = state,
                contentPadding = PaddingValues(vertical = 6.dp),
            ) {
                items(count) { index ->
                    // Only the rows that gain or lose the cursor redraw when it moves (2026-12-26).
                    val isSelected by remember(index) { androidx.compose.runtime.derivedStateOf { selectedState.value == index } }
                    when (val entry = entryAt(index)) {
                        null -> Box(modifier = Modifier.height(46.dp))
                        is PixelEntry.Title -> PixelSectionTitle(entry.text)
                        is PixelEntry.Item -> {
                            val game = entry.game
                            PixelRow(
                                text = game.displayName(),
                                selected = isSelected,
                                onFocused = {
                                    chosen = index
                                    chosenId = game.id
                                },
                                onClick = {
                                    if (index == selectedState.value) {
                                        launches++
                                        PixelGameStart.played()
                                        onGameClick(game)
                                    } else {
                                        chosen = index
                                        chosenId = game.id
                                    }
                                },
                                onLongClick = { onGameLongClick(game) },
                                onFavorite = onGameFavoriteToggle?.let { toggle -> { toggle(game, !game.isFavorite) } },
                                focusRequester = if (isSelected) requester else null,
                                // Soft red hearts, a shade deeper on the white chosen row (owner, 2026-12-22, option B).
                                trailing = { color ->
                                    PixelHeartPop(game.id, game.isFavorite, if (color == PIXEL_BLACK) Color(0xFFD65450) else Color(0xFFEC8078))
                                },
                            )
                        }
                    }
                }
            }
            }
        },
        shortRows = shortRows,
        preview = { previewModifier ->
            val game = (if (selected >= 0) entryAt(selected) as? PixelEntry.Item else null)?.game
            PixelGamePreview(previewModifier, game, launches)
        },
    )
}


@Composable
private fun PixelGamePreview(
    modifier: Modifier,
    game: Game?,
    launches: Int,
) {
    val spins =
        rememberPixelDetail() == PixelDetailSetting.ART &&
            remember(game?.id) { game != null && PixelArtCarts.discFor(PixelArtCarts.cellFor(game)) != null }
    val drop = rememberPixelCartDrop(launches, enabled = !spins)
    val spin = rememberPixelDiscSpin(launches, enabled = spins, game = game?.id)
    // Faded by game id: a new favourite or play time isn't another cart, so it doesn't blink.
    val seenGames = remember { HashMap<Int, Game>() }
    if (game != null) seenGames[game.id] = game
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        if (game == null) return@Column
        // The next cart waits until it's painted; the current one stays meanwhile, never a gap.
        val painter = LocalContext.current
        val detail = rememberPixelDetail()
        val regularLabels = rememberPixelRegularLabels()
        val light = rememberPixelLight()
        // Pixel dissolve (owner's pick B, 2026-12-28): the new cart appears block by block over the
        // old one, so between games of one system only the label changes. The 0.1 s fade before it
        // dimmed the whole cart for a moment, a flicker.
        var front by remember { mutableIntStateOf(game.id) }
        var back by remember { mutableStateOf<Int?>(null) }
        // 0..1 the dissolve, then on to DISSOLVE_END while the last blocks' light fades.
        val reveal = remember { androidx.compose.animation.core.Animatable(DISSOLVE_END) }
        LaunchedEffect(game.id) {
            if (front != game.id) {
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                    paintPixelCart(painter, game, detail, regularLabels, light)
                }
                reveal.snapTo(0f)
                back = front
                front = game.id
            }
            reveal.animateTo(
                DISSOLVE_END,
                androidx.compose.animation.core.tween((DISSOLVE_MILLIS * DISSOLVE_END).toInt(), easing = androidx.compose.animation.core.LinearEasing),
            )
            back = null
        }
        val behind = back?.let { seenGames[it] }
        val ahead = if (front == game.id) game else seenGames[front]
        val sameKind = behind != null && ahead != null && mediaArtResFor(behind) == mediaArtResFor(ahead)
        Box(
            // Cut off at the bottom only: a starting game's cart goes down out of sight there.
            modifier =
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .drawWithContent {
                        clipRect(top = -size.height, bottom = if (drop.value > 0f) size.height else size.height * 2) {
                            this@drawWithContent.drawContent()
                        }
                    },
        ) {
            listOfNotNull(behind, ahead).distinctBy { it.id }.forEach { shown ->
                val isFront = shown.id == front
                // By id, so a cart keeps its painted picture when it moves from front to back.
                androidx.compose.runtime.key(shown.id) {
                    // The sparkle goes on where it was instead of starting over with every game.
                    androidx.compose.runtime.CompositionLocalProvider(LocalSharedMotion provides true, LocalDiscSpin provides spin) {
                        Box(
                            modifier = Modifier.fillMaxSize().graphicsLayer { translationY = size.height * drop.value },
                            contentAlignment = Alignment.Center,
                        ) {
                            PixelCart(
                                modifier =
                                    Modifier
                                        // One square for every system: fitted to the full height, wide, low
                                        // carts (GBA, N64) came out far bigger than the rest (owner, 2026-12-28).
                                        .aspectRatio(1f)
                                        // Another kind of cart has another outline: the old one goes
                                        // block by block too. The same kind stays whole underneath.
                                        .then(if (isFront || !sameKind) Modifier.pixelDissolve(isFront) { reveal.value } else Modifier),
                                game = shown,
                            )
                        }
                    }
                }
            }
            // Same system: each block of the label (or a disc's spine card) lights up as it switches
            // (owner's pick B1, 2026-12-28), so a change shows even between games of one colour.
            if (sameKind && ahead != null) {
                val art = detail == PixelDetailSetting.ART
                val lightMask =
                    remember(ahead.id, art) {
                        if (art) {
                            PixelArtCarts.peekMask(PixelArtCarts.cellFor(ahead))?.asImageBitmap()
                        } else {
                            PixelCarts.peekMask(mediaResFor(ahead), mediaLabelResFor(ahead), isDiscMedia(ahead))?.asImageBitmap()
                        }
                    }
                if (lightMask != null) {
                    Canvas(
                        modifier =
                            Modifier
                                .align(Alignment.Center)
                                .aspectRatio(1f)
                                .graphicsLayer(compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen),
                    ) {
                        if (art) drawDissolveLight(lightMask, reveal.value, pixelArtStep(size)) else drawDissolveLight(lightMask, reveal.value)
                    }
                }
            }
        }
        // No name here: the chosen row already shows it (owner, 2026-12-21).
        val context = LocalContext.current
        val system =
            runCatching { context.getString(GameSystem.findById(game.systemId).shortTitleResId) }.getOrDefault("")
        // Time played in total, not when it was last played (owner, 2026-12-23), from the Activity log.
        var total by remember(game.id) { mutableStateOf<Long?>(null) }
        LaunchedEffect(game.id, game.lastPlayedAt) {
            total =
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    com.swordfish.lemuroid.app.shared.activity.PlayActivityLog.totalFor(context, game)
                }
        }
        val played =
            when (val millis = total) {
                null -> ""
                // Played before the log existed: no total to show, so just the system.
                0L -> if (game.lastPlayedAt == null) context.getString(R.string.text_style_never_played) else ""
                else -> formatPlayTime(millis)
            }
        Text(
            modifier = Modifier.padding(top = 4.dp),
            text = listOf(system, played).filter { it.isNotEmpty() }.joinToString(" · "),
            color = PIXEL_GREY,
            fontFamily = PixelFont,
            fontSize = 14.sp,
            textAlign = TextAlign.Center,
        )
    }
}

/** A system's (or all systems') games in the Pixel style. */
@Composable
fun PixelGamesList(
    modifier: Modifier = Modifier,
    count: Int,
    gameAt: (Int) -> Game?,
    onGameClick: (Game) -> Unit,
    onGameLongClick: (Game) -> Unit,
    onGameFavoriteToggle: ((Game, Boolean) -> Unit)? = null,
    autoFocus: Boolean = true,
) {
    PixelGameEntries(
        modifier = modifier,
        count = count,
        entryAt = { index -> gameAt(index)?.let { PixelEntry.Item(it) } },
        onGameClick = onGameClick,
        onGameLongClick = onGameLongClick,
        onGameFavoriteToggle = onGameFavoriteToggle,
        autoFocus = autoFocus,
    )
}

/**
 * Sections (Home: Recent, New games, Discover) as one Pixel list with coloured titles, which never
 * scrolls (owner, 2026-12-31): [counts] says how many games of each to show, given the pixels the list
 * has, those a title takes and those a game takes.
 */
@Composable
fun PixelSections(
    modifier: Modifier = Modifier,
    sections: List<Pair<String, List<Game>>>,
    counts: (height: Int, title: Int, row: Int) -> List<Int>,
    onGameClick: (Game) -> Unit,
    onGameLongClick: (Game) -> Unit,
    onGameFavoriteToggle: ((Game, Boolean) -> Unit)? = null,
) {
    val density = androidx.compose.ui.platform.LocalDensity.current
    val stacked = rememberPixelStacked()
    // Measured, not worked out: the text size can be changed.
    val measurer = androidx.compose.ui.text.rememberTextMeasurer()
    val style = androidx.compose.material3.LocalTextStyle.current
    val titleText = measurer.measure("A", style.merge(androidx.compose.ui.text.TextStyle(fontFamily = PixelFont, fontSize = 16.sp))).size.height
    val rowText = measurer.measure("A", style.merge(androidx.compose.ui.text.TextStyle(fontFamily = PixelFont, fontSize = 18.sp))).size.height
    // Opening a game makes it the most recent, so Recent reorders. Keep the list as it was for a
    // moment, until the game is on screen, so the picture doesn't jump to another game (owner, 2026-12-22).
    var frozen by remember { mutableStateOf<List<PixelEntry>?>(null) }
    LaunchedEffect(frozen) {
        if (frozen != null) {
            delay(3000)
            frozen = null
        }
    }
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        // The same parts as PixelPane, PixelSectionTitle and PixelRow with short rows.
        val wide = constraints.maxWidth > constraints.maxHeight
        val height =
            with(density) {
                val preview = if (!wide) (maxHeight * 0.29f).roundToPx() else if (stacked) (maxHeight * 0.4f).roundToPx() else 0
                constraints.maxHeight - preview - 2 * 6.dp.roundToPx()
            }
        val title = with(density) { 8.dp.roundToPx() + 4.dp.roundToPx() + maxOf(titleText, 13.2.dp.roundToPx()) }
        val row = with(density) { 2 * 2.dp.roundToPx() + 2 * 6.dp.roundToPx() + maxOf(rowText, 12.dp.roundToPx()) }
        val live =
            remember(sections, height, title, row) {
                sections.zip(counts(height, title, row)).filter { (section, count) -> count > 0 && section.second.isNotEmpty() }
                    .flatMap { (section, count) ->
                        listOf<PixelEntry>(PixelEntry.Title(section.first)) + section.second.take(count).map { PixelEntry.Item(it) }
                    }
            }
        val entries = frozen ?: live
        PixelGameEntries(
            count = entries.size,
            entryAt = { entries.getOrNull(it) },
            onGameClick = {
                frozen = entries
                onGameClick(it)
            },
            onGameLongClick = onGameLongClick,
            onGameFavoriteToggle = onGameFavoriteToggle,
            indexOfGame = { id -> entries.indexOfFirst { (it as? PixelEntry.Item)?.game?.id == id }.takeIf { it >= 0 } },
            shortRows = true,
        )
    }
}

/** The systems list in the Pixel style. */
@Composable
fun PixelSystemsList(
    modifier: Modifier = Modifier,
    systems: List<MetaSystemInfo>,
    allSystemsName: String?,
    onSystemClick: (MetaSystemInfo) -> Unit,
    onAllSystemsClick: () -> Unit,
) {
    val context = LocalContext.current
    // Row 0 is "All systems" when shown.
    val offset = if (allSystemsName != null) 1 else 0
    var selected by remember { mutableIntStateOf(0) }
    val requester = rememberInitialFocus(systems.isNotEmpty())
    val state = rememberLazyListState()
    var listHasFocus by remember { mutableStateOf(false) }
    // Every picture made ahead in the background, so moving down the list never waits for one.
    LaunchedEffect(systems.map { it.metaSystem }) {
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            systems.forEach {
                ensureActive()
                PixelSystemPics.get(context, it.metaSystem)
            }
        }
    }
    PixelPane(
        modifier = modifier,
        list = { listModifier ->
            FocusChosenAfterTouch(true, listHasFocus, requester)
            RegisterListCursor(true, requester)
            // Chosen by touch, the row is white too, buttons or not (owner, 2026-12-29).
            val cursorHere = rememberPixelCursorHere(listHasFocus) || rememberTouching()
            val bar = rememberPixelBar(state, selected)
            val barVisible = androidx.compose.runtime.rememberUpdatedState(cursorHere)
            androidx.compose.runtime.CompositionLocalProvider(LocalPixelCursorHere provides cursorHere) {
            LazyColumn(
                modifier = listModifier.pixelBar(state, bar, barVisible).onFocusChanged { listHasFocus = it.hasFocus }.pixelListFocus(state, selected, requester),
                state = state,
                contentPadding = PaddingValues(vertical = 6.dp),
            ) {
                if (allSystemsName != null) {
                    item {
                        PixelRow(
                            text = allSystemsName,
                            selected = selected == 0,
                            onFocused = { selected = 0 },
                            onClick = { if (selected == 0) onAllSystemsClick() else selected = 0 },
                            focusRequester = if (selected == 0) requester else null,
                            trailing = { color -> PixelCount(systems.sumOf { it.count }, color) },
                        )
                    }
                }
                items(systems.size) { i ->
                    val index = i + offset
                    val system = systems[i]
                    PixelRow(
                        text = system.getName(context),
                        selected = selected == index,
                        onFocused = { selected = index },
                        onClick = { if (selected == index) onSystemClick(system) else selected = index },
                        focusRequester = if (selected == index) requester else null,
                        trailing = { color -> PixelCount(system.count, color) },
                    )
                }
            }
            }
        },
        preview = { previewModifier ->
            val system = systems.getOrNull(selected - offset)
            Column(
                modifier = previewModifier,
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                // The picture says which system it is, no name (owner, 2026-12-21). "All systems"
                // shows three of your systems, picked at random, in proportion (see PixelSystemGroup).
                // The next one appears block by block, like the carts (owner's pick S1, 2026-12-28).
                val picks = remember(systems.map { it.metaSystem }) { systems.shuffled().take(3).map { it.metaSystem } }
                PixelDissolveBox(
                    target = system?.metaSystem,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    prepare = { next -> (if (next != null) listOf(next) else picks).forEach { PixelSystemPics.get(context, it) } },
                ) { shown, isFront ->
                    if (shown != null) {
                        PixelSystemPicture(
                            modifier = Modifier.fillMaxHeight().fillMaxWidth(0.82f),
                            system = shown,
                            animate = isFront,
                        )
                    } else {
                        PixelSystemGroup(modifier = Modifier.fillMaxHeight().fillMaxWidth(0.95f), systems = picks)
                    }
                }
                val count = system?.count ?: systems.sumOf { it.count }
                Text(
                    modifier = Modifier.padding(top = 10.dp),
                    text = context.resources.getQuantityString(R.plurals.pixel_style_games, count, count),
                    color = PIXEL_GREY,
                    fontFamily = PixelFont,
                    fontSize = 14.sp,
                )
            }
        },
    )
}

@Composable
private fun PixelCount(
    count: Int,
    color: Color,
) {
    Text(
        text = count.toString(),
        color = if (color == PIXEL_BLACK) PIXEL_BLACK else PIXEL_GREY,
        fontFamily = PixelFont,
        fontSize = 15.sp,
    )
}

/** The Pixel search box: white outline, pixel font, block cursor. */
@Composable
fun PixelSearchField(
    modifier: Modifier = Modifier,
    query: String,
    onQueryChange: (String) -> Unit,
) {
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
    androidx.compose.foundation.text.BasicTextField(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .border(2.dp, PIXEL_WHITE, RoundedCornerShape(6.dp))
                .padding(horizontal = 14.dp, vertical = 10.dp),
        value = query,
        onValueChange = onQueryChange,
        singleLine = true,
        // The keyboard's search key closes it and goes down to the results.
        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Search),
        keyboardActions =
            androidx.compose.foundation.text.KeyboardActions(
                onSearch = { focusManager.moveFocus(androidx.compose.ui.focus.FocusDirection.Down) },
            ),
        textStyle = TextStyle(color = PIXEL_WHITE, fontFamily = PixelFont, fontSize = 20.sp),
        cursorBrush = SolidColor(PIXEL_WHITE),
        decorationBox = { inner ->
            Box {
                if (query.isEmpty()) {
                    Text(
                        text = stringResource(R.string.title_search),
                        color = PIXEL_GREY,
                        fontFamily = PixelFont,
                        fontSize = 20.sp,
                    )
                }
                inner()
            }
        },
    )
}

/** A grey line in the middle of an empty Pixel page. */
@Composable
fun PixelMessage(
    modifier: Modifier = Modifier,
    text: String,
) {
    Box(modifier = modifier.fillMaxSize().background(PIXEL_BLACK), contentAlignment = Alignment.Center) {
        Text(text = text, color = PIXEL_GREY, fontFamily = PixelFont, fontSize = 16.sp, textAlign = TextAlign.Center)
    }
}

/*
 * Pixel frontend theme (owner, 2026-12-21): with the Pixel style on, the library (and its
 * Settings, Activity and Apps pages) is black and white in the pixel font, so it reads as its
 * own frontend. Games and their menu keep the normal theme.
 */
private val PixelDarkColors =
    darkColorScheme(
        primary = Color(0xFFF5F5F0),
        onPrimary = Color.Black,
        primaryContainer = Color(0xFF2A2A28),
        onPrimaryContainer = Color(0xFFF5F5F0),
        inversePrimary = Color.Black,
        secondary = Color(0xFFF5F5F0),
        onSecondary = Color.Black,
        secondaryContainer = Color(0xFFF5F5F0),
        onSecondaryContainer = Color.Black,
        tertiary = Color(0xFFF5F5F0),
        onTertiary = Color.Black,
        tertiaryContainer = Color(0xFF2A2A28),
        onTertiaryContainer = Color(0xFFF5F5F0),
        background = Color.Black,
        onBackground = Color(0xFFF5F5F0),
        surface = Color.Black,
        onSurface = Color(0xFFF5F5F0),
        surfaceVariant = Color(0xFF1C1C1A),
        onSurfaceVariant = Color(0xFFB4B4AE),
        surfaceTint = Color.Transparent,
        inverseSurface = Color(0xFFF5F5F0),
        inverseOnSurface = Color.Black,
        outline = Color(0xFF6A6A66),
        outlineVariant = Color(0xFF333331),
        surfaceBright = Color(0xFF2A2A28),
        surfaceDim = Color.Black,
        surfaceContainerLowest = Color.Black,
        surfaceContainerLow = Color(0xFF0E0E0D),
        surfaceContainer = Color(0xFF141413),
        surfaceContainerHigh = Color(0xFF1C1C1A),
        surfaceContainerHighest = Color(0xFF252523),
    )

/** Light Pixel (owner, 2026-12-22): the same, inverted. */
private val PixelLightColors =
    androidx.compose.material3.lightColorScheme(
        primary = Color.Black,
        onPrimary = Color(0xFFF5F5F0),
        primaryContainer = Color(0xFFDCDCD6),
        onPrimaryContainer = Color.Black,
        inversePrimary = Color(0xFFF5F5F0),
        secondary = Color.Black,
        onSecondary = Color(0xFFF5F5F0),
        secondaryContainer = Color.Black,
        onSecondaryContainer = Color(0xFFF5F5F0),
        tertiary = Color.Black,
        onTertiary = Color(0xFFF5F5F0),
        tertiaryContainer = Color(0xFFDCDCD6),
        onTertiaryContainer = Color.Black,
        background = Color(0xFFF5F5F0),
        onBackground = Color.Black,
        surface = Color(0xFFF5F5F0),
        onSurface = Color.Black,
        surfaceVariant = Color(0xFFE4E4DE),
        onSurfaceVariant = Color(0xFF4A4A46),
        surfaceTint = Color.Transparent,
        inverseSurface = Color.Black,
        inverseOnSurface = Color(0xFFF5F5F0),
        outline = Color(0xFF9A9A96),
        outlineVariant = Color(0xFFD0D0CA),
        surfaceBright = Color(0xFFFFFFFA),
        surfaceDim = Color(0xFFDCDCD6),
        surfaceContainerLowest = Color(0xFFFFFFFA),
        surfaceContainerLow = Color(0xFFF0F0EA),
        surfaceContainer = Color(0xFFEAEAE4),
        surfaceContainerHigh = Color(0xFFE4E4DE),
        surfaceContainerHighest = Color(0xFFDEDED8),
    )

private fun pixelTypography(font: FontFamily): Typography {
    val t = Typography()

    fun p(style: TextStyle) = style.copy(fontFamily = font)
    return Typography(
        displayLarge = p(t.displayLarge),
        displayMedium = p(t.displayMedium),
        displaySmall = p(t.displaySmall),
        headlineLarge = p(t.headlineLarge),
        headlineMedium = p(t.headlineMedium),
        headlineSmall = p(t.headlineSmall),
        titleLarge = p(t.titleLarge),
        titleMedium = p(t.titleMedium),
        titleSmall = p(t.titleSmall),
        bodyLarge = p(t.bodyLarge),
        bodyMedium = p(t.bodyMedium),
        bodySmall = p(t.bodySmall),
        labelLarge = p(t.labelLarge),
        labelMedium = p(t.labelMedium),
        labelSmall = p(t.labelSmall),
    )
}

/**
 * Pixel theme outside the library (game cards and pop-ups): [content]'s text in the pixel font,
 * scaled like the theme. Nothing changes when Pixel is off.
 */
@Composable
fun PixelTextScope(content: @Composable () -> Unit) {
    if (!rememberPixelStyle()) {
        content()
        return
    }
    val font = rememberPixelFont()
    val density = androidx.compose.ui.platform.LocalDensity.current
    val scaled =
        remember(density, font) {
            androidx.compose.ui.unit.Density(density.density, density.fontScale * PixelFontSetting.scales[font])
        }
    androidx.compose.runtime.CompositionLocalProvider(
        androidx.compose.material3.LocalTextStyle provides
            androidx.compose.material3.LocalTextStyle.current.copy(fontFamily = PixelFontSetting.families[font]),
        androidx.compose.ui.platform.LocalDensity provides scaled,
        content = content,
    )
}

/** The library's theme: Pixel when that style is on, the normal one otherwise. */
@Composable
fun LibraryTheme(content: @Composable () -> Unit) {
    if (rememberPixelStyle()) {
        val font = rememberPixelFont()
        val typography = remember(font) { pixelTypography(PixelFontSetting.families[font]) }
        val density = androidx.compose.ui.platform.LocalDensity.current
        // Bigger fonts get smaller text, everywhere in the theme.
        val scaled =
            remember(density, font) {
                androidx.compose.ui.unit.Density(density.density, density.fontScale * PixelFontSetting.scales[font])
            }
        androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides scaled) {
            MaterialTheme(
                colorScheme = if (rememberPixelLight()) PixelLightColors else PixelDarkColors,
                typography = typography,
                content = content,
            )
        }
    } else {
        AppTheme(content = content)
    }
}

/** Pixel battery: outline, nub, and four blocks for the charge. */
@Composable
fun PixelBattery(
    level: Int,
    charging: Boolean,
) {
    Canvas(modifier = Modifier.size(width = 26.dp, height = 13.dp)) {
        val u = size.height / 13f
        val w = size.width - 3 * u
        drawRect(PIXEL_WHITE, Offset(0f, 0f), Size(w, 2 * u))
        drawRect(PIXEL_WHITE, Offset(0f, size.height - 2 * u), Size(w, 2 * u))
        drawRect(PIXEL_WHITE, Offset(0f, 0f), Size(2 * u, size.height))
        drawRect(PIXEL_WHITE, Offset(w - 2 * u, 0f), Size(2 * u, size.height))
        drawRect(PIXEL_WHITE, Offset(w, 4 * u), Size(3 * u, 5 * u))
        val blocks = if (charging) 4 else ((level + 12) / 25).coerceIn(0, 4)
        val inner = w - 6 * u
        val block = (inner - 3 * u) / 4f
        repeat(blocks) { i ->
            drawRect(PIXEL_WHITE, Offset(3 * u + i * (block + u), 3 * u), Size(block, size.height - 6 * u))
        }
    }
}

/*
 * Pixel icons (owner, 2026-12-21): the tabs (and Settings) are 14 x 14 pixel drawings; the chosen
 * tab also shows its name.
 */
object PixelIcons {
    val HOME =
        listOf(
            "......##......",
            ".....####.....",
            "....##..##....",
            "...##....##...",
            "..##......##..",
            ".##........##.",
            "##############",
            ".##........##.",
            ".##..####..##.",
            ".##..#..#..##.",
            ".##..#..#..##.",
            ".##..#..#..##.",
            ".#####..#####.",
        )
    val FAVORITES =
        listOf(
            "..............",
            ".####....####.",
            "######..######",
            "##############",
            "##############",
            "##############",
            ".############.",
            "..##########..",
            "...########...",
            "....######....",
            ".....####.....",
            "......##......",
        )
    val SYSTEMS =
        listOf(
            "..............",
            "..............",
            "..##########..",
            ".############.",
            "###.######.###",
            "##...####.#.##",
            "###.######.###",
            "##############",
            "####......####",
            "###........###",
            ".#..........#.",
        )
    val SEARCH =
        listOf(
            "...####.......",
            "..######......",
            ".##....##.....",
            "##......##....",
            "##......##....",
            "##......##....",
            "##......##....",
            ".##....##.....",
            "..########....",
            "...####.###...",
            ".........###..",
            "..........###.",
            "...........###",
        )
    val ACTIVITY =
        listOf(
            "...........##.",
            "...........##.",
            ".......##..##.",
            ".......##..##.",
            "...##..##..##.",
            "...##..##..##.",
            "...##..##..##.",
            "...##..##..##.",
            "..............",
            "##############",
        )
    val APPS =
        listOf(
            "###..###..###.",
            "###..###..###.",
            "###..###..###.",
            "..............",
            "###..###..###.",
            "###..###..###.",
            "###..###..###.",
            "..............",
            "###..###..###.",
            "###..###..###.",
            "###..###..###.",
        )
    /** Help (the "i" in a circle), on Home and Settings like the Lemuroid bar (owner, 2026-12-23). */
    val INFO =
        listOf(
            "....######....",
            "..##########..",
            ".####....####.",
            ".###..##..###.",
            "###...##...###",
            "##..........##",
            "##...###....##",
            "##....##....##",
            "##....##....##",
            "###...##...###",
            ".###.####.###.",
            ".####....####.",
            "..##########..",
            "....######....",
        )

    val BACK =
        listOf(
            "....##........",
            "...##.........",
            "..##..........",
            ".##...........",
            "##############",
            "##############",
            ".##...........",
            "..##..........",
            "...##.........",
            "....##........",
        )
    // The touch controls' Select, Start and arrows (owner, 2026-12-22); other in-game icons: PixelGameIcons.
    val PAD_STOP =
        listOf(
            "..............",
            "..............",
            "..##########..",
            "..##########..",
            "..##########..",
            "..##########..",
            "..##########..",
            "..##########..",
            "..##########..",
            "..##########..",
        )
    val PAD_PLAY =
        listOf(
            "....##........",
            "....####......",
            "....######....",
            "....########..",
            "....##########",
            "....########..",
            "....######....",
            "....####......",
            "....##........",
        )
    val PAD_UP =
        listOf(
            "..............",
            "......##......",
            ".....####.....",
            "....##..##....",
            "...##....##...",
            "..##......##..",
        )
    val PAD_DOWN =
        listOf(
            "..##......##..",
            "...##....##...",
            "....##..##....",
            ".....####.....",
            "......##......",
            "..............",
        )
    val PAD_LEFT =
        listOf(
            "........##....",
            ".......##.....",
            "......##......",
            ".....##.......",
            "....##........",
            ".....##.......",
            "......##......",
            ".......##.....",
            "........##....",
        )
    val PAD_RIGHT =
        listOf(
            "....##........",
            ".....##.......",
            "......##......",
            ".......##.....",
            "........##....",
            ".......##.....",
            "......##......",
            ".....##.......",
            "....##........",
        )
    val GEAR =
        listOf(
            ".....####.....",
            ".##..####..##.",
            ".############.",
            "..##########..",
            "..###....###..",
            "####......####",
            "####......####",
            "####......####",
            "####......####",
            "..###....###..",
            "..##########..",
            ".############.",
            ".##..####..##.",
            ".....####.....",
        )
}

/** Draws one of [PixelIcons] in a 14 x 14 grid, centred vertically. */
@Composable
fun PixelIcon(
    rows: List<String>,
    color: Color,
    size: androidx.compose.ui.unit.Dp = 22.dp,
) {
    Canvas(modifier = Modifier.size(size)) {
        // 14 cells wide, or more for finer icons.
        val cols = maxOf(14, rows.maxOf { it.length })
        val cell = this.size.width / cols
        val top = (cols - rows.size) / 2f * cell
        rows.forEachIndexed { y, row ->
            row.forEachIndexed { x, c ->
                if (c == '#') drawRect(color, Offset(x * cell, top + y * cell), Size(cell + 0.5f, cell + 0.5f))
            }
        }
    }
}

/** The Backup card outside Pixel; [pixelAccent] makes it pink there. Green here, as pink is Library's and violet Home's. */
val BackupAccent = Color(0xFF97C459)

/*
 * Pixel accents (owner, 2026-12-22, option A): one soft retro palette, flat colours only. Any group
 * colour maps to its nearest: soft red, amber, mint, blue or violet (deeper on Light).
 */
fun pixelAccent(color: Color): Color {
    // Every colour of the palette is another settings card's: Backup has its own (owner, 2026-12-30, A).
    if (color == BackupAccent) return Color(if (PixelLightSetting.enabled) 0xFFC04C96 else 0xFFF09AD2)
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(
        android.graphics.Color.rgb((color.red * 255).toInt(), (color.green * 255).toInt(), (color.blue * 255).toInt()),
        hsv,
    )
    // Grey stays neutral, like the grey groups in the regular look (owner, 2026-12-22): otherwise
    // grey and orange both became amber.
    if (hsv[1] < 0.25f) return PixelWhite
    val hues = listOf(0f, 40f, 160f, 220f, 270f)
    val nearest =
        hues.indices.minBy { i ->
            val d = kotlin.math.abs(hsv[0] - hues[i])
            minOf(d, 360f - d)
        }
    return pixelPalette(nearest)
}

/** The soft retro palette: 0 red, 1 amber, 2 mint, 3 blue, 4 violet (deeper on Light). */
fun pixelPalette(index: Int): Color {
    val dark = listOf(0xFFEC8078, 0xFFF0BE5A, 0xFF6EC8AA, 0xFF78A0F0, 0xFFB48CE6)
    val light = listOf(0xFFC8504A, 0xFFB8862A, 0xFF2E9A78, 0xFF3F6CC8, 0xFF7E56B8)
    return Color((if (PixelLightSetting.enabled) light else dark)[index.mod(5)])
}

val PixelWhite get() = PIXEL_WHITE
val PixelBlack get() = PIXEL_BLACK
val PixelGrey get() = PIXEL_GREY

/** "12h 30m", "45m", "<1m"; like the Activity tab. */
private fun formatPlayTime(millis: Long): String {
    val totalMinutes = millis / 60_000
    val hours = totalMinutes / 60
    val minutes = totalMinutes % 60
    return when {
        totalMinutes == 0L -> "<1m"
        hours >= 100 -> "${hours}h"
        hours > 0 -> "${hours}h ${minutes}m"
        else -> "${minutes}m"
    }
}

/**
 * Pixel stand-in for the round spinner: three squares lighting up in turn (owner, 2026-12-23).
 * Fixed light colours: it sits on the black game screen in both Dark and Light.
 */
@Composable
fun PixelLoading(
    modifier: Modifier = Modifier,
    square: androidx.compose.ui.unit.Dp = 10.dp,
) {
    val step by
        androidx.compose.animation.core.rememberInfiniteTransition(label = "pixelLoading").animateFloat(
            initialValue = 0f,
            targetValue = 3f,
            animationSpec =
                androidx.compose.animation.core.infiniteRepeatable(
                    androidx.compose.animation.core.tween(900, easing = androidx.compose.animation.core.LinearEasing),
                ),
            label = "pixelLoadingStep",
        )
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(square / 2)) {
        for (i in 0 until 3) {
            Box(modifier = Modifier.size(square).background(if (step.toInt() == i) Color(0xFFF5F5F0) else Color(0xFF7A7A76)))
        }
    }
}

/** Bitmaps kept up to [mb] MB (or an eighth of the app's memory), oldest dropped first. */
internal class PixelBitmapCache(mb: Int) :
    android.util.LruCache<String, Bitmap>(minOf(Runtime.getRuntime().maxMemory() / 8, mb * 1024L * 1024L).toInt()) {
    override fun sizeOf(
        key: String,
        value: Bitmap,
    ): Int = value.byteCount
}
