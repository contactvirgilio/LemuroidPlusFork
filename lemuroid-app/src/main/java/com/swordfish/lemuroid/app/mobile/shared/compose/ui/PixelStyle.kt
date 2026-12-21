package com.swordfish.lemuroid.app.mobile.shared.compose.ui

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.text.format.DateUtils
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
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
fun rememberPixelStyle(): Boolean {
    val context = LocalContext.current
    remember { PixelStyleSetting.ensureWatching(context) }
    return PixelStyleSetting.enabled
}

val PixelFont = FontFamily(Font(R.font.pixelify_sans))

private val PIXEL_BLACK = Color(0xFF000000)
private val PIXEL_WHITE = Color(0xFFF5F5F0)
private val PIXEL_GREY = Color(0xFF7A7A76)

/** A cartridge or disc picture pixelized in black and white: 48 pixels wide, 6 greys, hard edges. */
private object PixelCarts {
    private val cache = HashMap<Int, Bitmap>()

    fun get(
        context: Context,
        res: Int,
    ): Bitmap? =
        synchronized(cache) {
            cache[res] ?: runCatching { pixelize(BitmapFactory.decodeResource(context.resources, res)) }.getOrNull()
                ?.also { cache[res] = it }
        }

    private fun pixelize(source: Bitmap): Bitmap {
        val width = 48
        val height = (source.height * width / source.width.toFloat()).toInt().coerceAtLeast(1)
        val small = Bitmap.createScaledBitmap(source, width, height, true)
        val pixels = IntArray(width * height)
        small.getPixels(pixels, 0, width, 0, 0, width, height)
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
            val level = (Math.round(luma * 5f) * 51).coerceIn(0, 255)
            pixels[i] = (0xFF shl 24) or (level shl 16) or (level shl 8) or level
        }
        return Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888)
    }
}

@Composable
private fun PixelCart(
    modifier: Modifier,
    game: Game,
) {
    val context = LocalContext.current
    val res = remember(game.systemId, game.fileName) { mediaResFor(game) }
    val bitmap = remember(res) { PixelCarts.get(context, res)?.asImageBitmap() } ?: return
    Image(
        bitmap = bitmap,
        contentDescription = game.displayName(),
        modifier = modifier,
        contentScale = ContentScale.Fit,
        filterQuality = FilterQuality.None,
    )
}

/** A small pixel heart for favourites. */
@Composable
private fun PixelHeart(color: Color) {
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PixelRow(
    text: String,
    selected: Boolean,
    onFocused: () -> Unit,
    onClick: () -> Unit,
    onLongClick: () -> Unit = {},
    trailing: @Composable (Color) -> Unit = {},
) {
    val color = if (selected) PIXEL_BLACK else PIXEL_WHITE
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 2.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(if (selected) PIXEL_WHITE else Color.Transparent)
                .onFocusChanged { if (it.isFocused) onFocused() }
                .combinedClickable(onClick = onClick, onLongClick = onLongClick)
                .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            modifier = Modifier.weight(1f),
            text = text,
            color = color,
            fontFamily = PixelFont,
            fontSize = 18.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        trailing(color)
    }
}

/** List on one side, the chosen item's picture on the other (on top when the screen is tall). */
@Composable
private fun PixelPane(
    modifier: Modifier,
    list: @Composable (Modifier) -> Unit,
    preview: @Composable (Modifier) -> Unit,
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize().background(PIXEL_BLACK)) {
        val tall = maxHeight
        if (maxWidth > maxHeight) {
            Row(modifier = Modifier.fillMaxSize()) {
                list(Modifier.weight(0.55f).fillMaxHeight())
                preview(Modifier.weight(0.45f).fillMaxHeight().padding(16.dp))
            }
        } else {
            Column(modifier = Modifier.fillMaxSize()) {
                preview(Modifier.fillMaxWidth().height(tall * 0.36f).padding(12.dp))
                list(Modifier.fillMaxWidth().weight(1f))
            }
        }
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
) {
    var selected by remember { mutableIntStateOf(0) }
    val state = rememberLazyListState()
    PixelPane(
        modifier = modifier,
        list = { listModifier ->
            LazyColumn(modifier = listModifier, state = state) {
                items(count) { index ->
                    val game = gameAt(index) ?: return@items
                    PixelRow(
                        text = game.displayName(),
                        selected = index == selected,
                        onFocused = { selected = index },
                        onClick = { if (index == selected) onGameClick(game) else selected = index },
                        onLongClick = { onGameLongClick(game) },
                        trailing = { color -> if (game.isFavorite) PixelHeart(color) },
                    )
                }
            }
        },
        preview = { previewModifier ->
            val game = if (selected < count) gameAt(selected) else null
            Column(modifier = previewModifier, horizontalAlignment = Alignment.CenterHorizontally) {
                if (game != null) {
                    PixelCart(modifier = Modifier.weight(1f).fillMaxWidth(), game = game)
                    Text(
                        modifier = Modifier.padding(top = 10.dp),
                        text = game.displayName(),
                        color = PIXEL_WHITE,
                        fontFamily = PixelFont,
                        fontSize = 20.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val context = LocalContext.current
                    val played =
                        game.lastPlayedAt?.let {
                            DateUtils.getRelativeTimeSpanString(it, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS).toString()
                        } ?: context.getString(R.string.text_style_never_played)
                    Text(
                        modifier = Modifier.padding(top = 4.dp),
                        text = played,
                        color = PIXEL_GREY,
                        fontFamily = PixelFont,
                        fontSize = 14.sp,
                    )
                }
            }
        },
    )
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
    PixelPane(
        modifier = modifier,
        list = { listModifier ->
            LazyColumn(modifier = listModifier) {
                if (allSystemsName != null) {
                    item {
                        PixelRow(
                            text = allSystemsName,
                            selected = selected == 0,
                            onFocused = { selected = 0 },
                            onClick = { if (selected == 0) onAllSystemsClick() else selected = 0 },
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
                        trailing = { color -> PixelCount(system.count, color) },
                    )
                }
            }
        },
        preview = { previewModifier ->
            val system = systems.getOrNull(selected - offset)
            Column(
                modifier = previewModifier,
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
            ) {
                if (system != null) {
                    Image(
                        modifier = Modifier.weight(1f, fill = false).fillMaxWidth(0.6f),
                        painter = painterResource(system.metaSystem.imageResId),
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                    )
                }
                Text(
                    modifier = Modifier.padding(top = 10.dp),
                    text = system?.getName(context) ?: allSystemsName.orEmpty(),
                    color = PIXEL_WHITE,
                    fontFamily = PixelFont,
                    fontSize = 24.sp,
                )
                val count = system?.count ?: systems.sumOf { it.count }
                Text(
                    modifier = Modifier.padding(top = 4.dp),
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
