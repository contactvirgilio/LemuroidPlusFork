package com.swordfish.lemuroid.app.mobile.feature.settings.general

import com.swordfish.lemuroid.app.mobile.shared.compose.ui.focusHighlight
import com.swordfish.lemuroid.app.mobile.feature.games.GamesViewMode
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material.icons.outlined.FastForward
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.BlurOn
import androidx.compose.material.icons.outlined.Crop
import androidx.compose.material.icons.outlined.Tv
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import androidx.compose.foundation.Image
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.swordfish.lemuroid.R
import com.swordfish.lemuroid.app.shared.game.GameShellSkin
import com.swordfish.lemuroid.app.shared.tiles.SystemTileColors
import com.swordfish.lemuroid.lib.library.SystemID

/** The six shell colours as tiny shells, under the Shell skins switch; faded while it is off. */
@Composable
fun ShellSkinsPreview(enabled: Boolean) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, bottom = 12.dp)
                .alpha(if (enabled) 1f else 0.4f),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        GameShellSkin.shells.forEach { shell ->
            Canvas(modifier = Modifier.size(width = 30.dp, height = 46.dp)) {
                val r = CornerRadius(5.dp.toPx())
                drawRoundRect(Color(shell.color), cornerRadius = r)
                drawRoundRect(
                    Color(shell.bezel),
                    topLeft = Offset(size.width * 0.15f, size.height * 0.1f),
                    size = Size(size.width * 0.7f, size.height * 0.36f),
                    cornerRadius = CornerRadius(2.dp.toPx()),
                )
            }
        }
    }
}

/** Two little pads to pick the touch pad skin; the chosen one has a teal outline. */
@Composable
fun PadSkinPicker(
    outline: Boolean,
    onPick: (Boolean) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
        Text(
            text = stringResource(R.string.settings_title_pad_skin),
            style = MaterialTheme.typography.titleMedium,
        )
        Row(
            modifier = Modifier.padding(top = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            PadCard(selected = !outline, label = stringResource(R.string.settings_pad_skin_1), onClick = { onPick(false) }) {
                drawClassicPad()
            }
            PadCard(selected = outline, label = stringResource(R.string.settings_pad_skin_2), onClick = { onPick(true) }) {
                drawOutlinePad()
            }
        }
    }
}

@Composable
private fun PadCard(
    selected: Boolean,
    label: String,
    onClick: () -> Unit,
    draw: DrawScope.() -> Unit,
) {
    ChoiceCard(selected, label, onClick) {
        Canvas(modifier = Modifier.fillMaxSize()) { draw() }
    }
}

/** A small tappable preview with a label; the chosen one has a teal outline. */
@Composable
private fun ChoiceCard(
    selected: Boolean,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier.size(width = 120.dp, height = 84.dp),
    content: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(10.dp)
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier =
                modifier
                    .clip(shape)
                    .background(Color.Black)
                    .border(if (selected) 2.dp else 0.5.dp, if (selected) TEAL else Color(0xFF444441), shape)
                    .clickable(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            content()
        }
        Text(
            modifier = Modifier.padding(top = 4.dp),
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = if (selected) TEAL else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * How the library looks, all in one place (2026-11-20): game style (tiles or cartridges), layout
 * of a system's games, and colours (original or pastel), with a live preview on top.
 */
/*
 * Library look (owner, 2026-12-21): one Theme choice on top, Lemuroid or Pixel, then only that
 * theme's options, so nothing jumps around. Lemuroid: how games show, layout (greyed out where it
 * doesn't apply), colours (+ [lemuroidExtras]: selection colour, vertical bar) and one Icons choice
 * for systems and apps. Pixel: the font. Lemuroid Pixel ([pixelOnly]) has no Theme row.
 */
@Composable
fun LibraryLookPicker(
    pixel: Boolean,
    onPixel: (Boolean) -> Unit,
    style: Int,
    pastel: Boolean,
    layout: GamesViewMode,
    onStyle: (Int) -> Unit,
    onPastel: (Boolean) -> Unit,
    onLayout: (GamesViewMode) -> Unit,
    letters: Boolean,
    onLetters: (Boolean) -> Unit,
    pixelFont: Int,
    onPixelFont: (Int) -> Unit,
    pixelOnly: Boolean = false,
    lemuroidExtras: @Composable () -> Unit = {},
    pixelExtras: @Composable () -> Unit = {},
) {
    val colors = androidx.compose.runtime.remember(pastel) { SystemTileColors.previewColors(pastel, PREVIEW_SYSTEMS).map { Color(it) } }
    val context = androidx.compose.ui.platform.LocalContext.current
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
        val shownLayout = if (style == 2) GamesViewMode.GRID_LARGE else layout
        LibraryPreview(if (pixel) 4 else style, colors, shownLayout)

        if (!pixelOnly) {
            PickerRow(
                title = stringResource(R.string.settings_title_theme),
                options = listOf("Lemuroid", "Pixel"),
                selected = if (pixel) 1 else 0,
                onPick = { onPixel(it == 1) },
                optionFonts = listOf(null, com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelFontSetting.families[0]),
            )
        }

        if (!pixel) {
            PickerRow(
                title = stringResource(R.string.settings_title_game_style),
                options =
                    listOf(
                        stringResource(R.string.settings_game_style_tiles),
                        stringResource(R.string.settings_game_style_media),
                        stringResource(R.string.settings_game_style_screenshots),
                        stringResource(R.string.settings_game_style_text),
                    ),
                selected = style,
                onPick = onStyle,
                perRow = 2,
            )
            // Screenshots are one big grid and Names a list (owner, 2026-11-25 / 12-18): the row
            // stays, greyed out, so nothing moves.
            val layouts =
                listOf(GamesViewMode.LIST, GamesViewMode.GRID_SMALL, GamesViewMode.GRID_LARGE, GamesViewMode.CAROUSEL)
            val layoutNames =
                mapOf(
                    GamesViewMode.LIST to stringResource(R.string.games_view_list),
                    GamesViewMode.GRID_SMALL to stringResource(R.string.games_view_grid_small),
                    GamesViewMode.GRID_LARGE to stringResource(R.string.games_view_grid_large),
                    GamesViewMode.CAROUSEL to stringResource(R.string.games_view_carousel),
                )
            PickerRow(
                title = stringResource(R.string.settings_title_layout),
                options = layouts.map { layoutNames.getValue(it) },
                selected = layouts.indexOf(shownLayout).coerceAtLeast(0),
                onPick = { onLayout(layouts[it]) },
                perRow = 2,
                enabled = style != 2 && style != 3,
            )
            PickerRow(
                title = stringResource(R.string.settings_title_colours),
                options = listOf(stringResource(R.string.settings_colours_original), stringResource(R.string.settings_colours_pastel)),
                selected = if (pastel) 1 else 0,
                onPick = { onPastel(it == 1) },
            )
            // Pictures or letters for systems and apps alike; Names shows no system icons.
            PickerRow(
                title = stringResource(R.string.settings_title_system_icons),
                options = listOf(stringResource(R.string.settings_icons_pictures), stringResource(R.string.settings_icons_letters)),
                selected = if (letters) 1 else 0,
                onPick = { onLetters(it == 1) },
                enabled = style != 3,
            )
        } else {
            val families = com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelFontSetting.families
            PickerRow(
                title = stringResource(R.string.settings_title_pixel_font),
                options = listOf("Pixelify", "Silkscreen", "Press Start"),
                selected = pixelFont,
                onPick = onPixelFont,
                optionFonts = families,
                // Each name at its own font's size (the theme already scales for the chosen one),
                // so Press Start fits its button.
                optionScales =
                    com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelFontSetting.scales.map {
                        it / com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelFontSetting.scales[pixelFont]
                    },
            )
            // Wide screens: list beside the picture or stacked like the phone (owner, 2026-12-26).
            val configuration = androidx.compose.ui.platform.LocalConfiguration.current
            if (configuration.screenWidthDp > configuration.screenHeightDp) {
                PickerRow(
                    title = stringResource(R.string.settings_title_pixel_layout),
                    options = listOf(stringResource(R.string.pixel_layout_side), stringResource(R.string.pixel_layout_stacked)),
                    selected = if (com.swordfish.lemuroid.app.mobile.shared.compose.ui.rememberPixelStacked()) 1 else 0,
                    onPick = { com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelStackedSetting.set(context, it == 1) },
                )
            }
            // Dark or light Pixel (owner, 2026-12-22).
            PickerRow(
                title = stringResource(R.string.settings_title_colours),
                options = listOf(stringResource(R.string.pixel_colours_dark), stringResource(R.string.pixel_colours_light)),
                selected = if (com.swordfish.lemuroid.app.mobile.shared.compose.ui.rememberPixelLight()) 1 else 0,
                onPick = { com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelLightSetting.set(context, it == 1) },
            )
            // Tab icons: pixel drawings or Lemuroid's normal ones (owner, 2026-12-22).
            PickerRow(
                title = stringResource(R.string.settings_title_pixel_tab_icons),
                options = listOf("Pixel", stringResource(R.string.pixel_carts_normal)),
                selected = if (com.swordfish.lemuroid.app.mobile.shared.compose.ui.rememberPixelRegularTabIcons()) 1 else 0,
                onPick = { com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelTabIconsSetting.set(context, it == 1) },
            )
            // System pictures: white with colour accents, console colours, or white (owner, 2026-12-28).
            PickerRow(
                title = stringResource(R.string.settings_title_pixel_system_icons),
                options = listOf(stringResource(R.string.pixel_icons_accents), "Pixel art", stringResource(R.string.pixel_icons_white)),
                selected = com.swordfish.lemuroid.app.mobile.shared.compose.ui.rememberPixelSystemIcons(),
                onPick = { com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelSystemIconsSetting.set(context, it) },
            )
            // Cartridges: pixel art (owner, 2026-12-28), pixelized (80 px) or normal (owner, 2026-12-22).
            PickerRow(
                title = stringResource(R.string.settings_title_pixel_detail),
                options = listOf("Pixel art", "80 px", stringResource(R.string.pixel_carts_normal)),
                selected = com.swordfish.lemuroid.app.mobile.shared.compose.ui.rememberPixelDetail(),
                onPick = { com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelDetailSetting.set(context, it) },
            )
            // Labels on the 80 px carts: pixel colour or the regular smooth label (owner, 2026-12-22).
            val pixelCarts = com.swordfish.lemuroid.app.mobile.shared.compose.ui.rememberPixelDetail() == com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelDetailSetting.PIXELIZED
            PickerRow(
                title = stringResource(R.string.settings_title_pixel_labels),
                options = listOf("Pixel", stringResource(R.string.pixel_carts_normal)),
                selected = if (com.swordfish.lemuroid.app.mobile.shared.compose.ui.rememberPixelRegularLabels()) 1 else 0,
                onPick = { if (pixelCarts) com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelLabelSetting.set(context, it == 1) },
                enabled = pixelCarts,
            )
        }
    }
    if (!pixel) lemuroidExtras() else pixelExtras()
}

/** Pixel: in-game icons (shortcuts, touch controls, game menu) as pixel drawings or the regular ones. */
@Composable
fun PixelGameIconsPicker() {
    val context = androidx.compose.ui.platform.LocalContext.current
    com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelGameIconsSetting.ensureWatching(context)
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
        PickerRow(
            title = stringResource(R.string.settings_title_pixel_game_icons),
            options = listOf("Pixel", stringResource(R.string.pixel_carts_normal)),
            selected = if (com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelGameIconsSetting.regular) 1 else 0,
            onPick = { com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelGameIconsSetting.set(context, it == 1) },
        )
    }
}

/** Apps tab icons: the apps' own icons or letter tiles; no other styles (owner, 2026-12-08). */
@Composable
fun AppIconsPicker(
    letters: Boolean,
    onLetters: (Boolean) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
        PickerRow(
            title = stringResource(R.string.settings_title_app_icons),
            options = listOf(stringResource(R.string.settings_icons_original), stringResource(R.string.settings_icons_letters)),
            selected = if (letters) 1 else 0,
            onPick = { onLetters(it == 1) },
        )
    }
}

@Composable
private fun PickerRow(
    title: String,
    options: List<String>,
    selected: Int,
    onPick: (Int) -> Unit,
    perRow: Int = options.size,
    enabled: Boolean = true,
    optionFonts: List<androidx.compose.ui.text.font.FontFamily?>? = null,
    optionScales: List<Float>? = null,
) {
    Text(
        modifier = Modifier.padding(top = 14.dp, bottom = 6.dp).alpha(if (enabled) 1f else 0.4f),
        text = title,
        style = MaterialTheme.typography.titleMedium,
    )
    options.withIndex().chunked(perRow.coerceAtLeast(1)).forEachIndexed { rowIndex, row ->
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = if (rowIndex > 0) 8.dp else 0.dp).alpha(if (enabled) 1f else 0.4f),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        row.forEach { (index, label) ->
            val on = index == selected
            Box(
                modifier =
                    Modifier
                        .weight(1f)
                        .height(40.dp)
                        .background(
                            if (com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelStyleSetting.enabled) {
                                MaterialTheme.colorScheme.surfaceVariant
                            } else {
                                Color(0xFF1D2126)
                            },
                        )
                        .border(if (on) 2.dp else 0.5.dp, if (on) TEAL else Color(0xFF444441))
                        .focusHighlight(shape = androidx.compose.ui.graphics.RectangleShape, zoom = 1f)
                        .clickable(enabled = enabled) { onPick(index) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = optionFonts?.getOrNull(index),
                    fontSize = MaterialTheme.typography.bodySmall.fontSize * (optionScales?.getOrNull(index) ?: 1f),
                    color = if (on) TEAL else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
    }
    }
}

/** A small live picture of the library with the current choices. */
@Composable
private fun LibraryPreview(
    style: Int,
    colors: List<Color>,
    layout: GamesViewMode,
) {
    // Six cartridges, half size, read once in the background; each spot on the grid read its own
    // full-size one while the page was being drawn.
    val context = androidx.compose.ui.platform.LocalContext.current
    val pictures by
        androidx.compose.runtime.produceState<List<androidx.compose.ui.graphics.ImageBitmap?>?>(null, style == 1) {
            if (style != 1 || value != null) return@produceState
            value =
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    val half = android.graphics.BitmapFactory.Options().apply { inSampleSize = 2 }
                    PREVIEW_MEDIA.map { runCatching { android.graphics.BitmapFactory.decodeResource(context.resources, it, half).asImageBitmap() }.getOrNull() }
                }
        }

    @Composable
    fun Item(
        index: Int,
        size: androidx.compose.ui.unit.Dp,
        alpha: Float = 1f,
    ) {
        if (style == 4) {
            // Pixel style: white text lines on black, the first one as the white bar.
            Box(
                modifier =
                    Modifier
                        .width(size * 1.6f)
                        .alpha(alpha)
                        .height(size * 0.22f)
                        .background(if (index == 0) Color(0xFFF5F5F0) else Color.Black, RoundedCornerShape(2.dp))
                        .padding(horizontal = 4.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                Box(modifier = Modifier.fillMaxWidth(0.7f).height(size * 0.08f).background(if (index == 0) Color.Black else Color(0xFFCCCCC4)))
            }
        } else if (style == 3) {
            // Text style: a thin line of "text" with a colour tag.
            Row(modifier = Modifier.width(size * 1.6f).alpha(alpha), verticalAlignment = Alignment.CenterVertically) {
                Box(modifier = Modifier.weight(1f).height(size * 0.14f).background(Color(0xFFCCCCC4), RoundedCornerShape(2.dp)))
                Box(modifier = Modifier.padding(start = 4.dp).size(width = size * 0.34f, height = size * 0.2f).background(colors[index % colors.size], RoundedCornerShape(3.dp)))
            }
        } else if (style == 2) {
            Box(modifier = Modifier.size(width = size, height = size * 0.75f).alpha(alpha).background(colors[index % colors.size]))
        } else if (style == 1) {
            val picture = pictures?.get(index % PREVIEW_MEDIA.size)
            if (picture == null) {
                Box(modifier = Modifier.size(size))
            } else {
                Image(
                    bitmap = picture,
                    contentDescription = null,
                    modifier = Modifier.size(size).alpha(alpha),
                    contentScale = ContentScale.Fit,
                )
            }
        } else {
            Box(modifier = Modifier.size(size).alpha(alpha).background(colors[index % colors.size], RoundedCornerShape(4.dp)))
        }
    }

    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(140.dp)
                .background(Color.Black)
                .border(0.5.dp, Color(0xFF444441)),
        contentAlignment = Alignment.Center,
    ) {
        when (layout) {
            GamesViewMode.LIST ->
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    repeat(3) { i ->
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Item(i, 30.dp)
                            Box(modifier = Modifier.size(width = 120.dp, height = 8.dp).background(Color(0xFF3A3F45)))
                        }
                    }
                }
            GamesViewMode.GRID_SMALL ->
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    repeat(2) { row -> Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { repeat(6) { Item(row * 6 + it, 38.dp) } } }
                }
            GamesViewMode.GRID_LARGE ->
                if (style == 2) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { repeat(3) { Item(it, 96.dp) } }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { repeat(4) { Item(it, 64.dp) } }
                }
            GamesViewMode.CAROUSEL ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Item(0, 52.dp, 0.4f)
                    Item(1, 100.dp)
                    Item(2, 52.dp, 0.4f)
                }
        }
    }
}

private fun DrawScope.drawClassicPad() {
    val fill = Color.White.copy(alpha = 0.35f)
    drawRoundRect(Color(0xFF5F5E5A).copy(alpha = 0.4f), Offset(6.dp.toPx(), 6.dp.toPx()), Size(size.width - 12.dp.toPx(), size.height - 12.dp.toPx()), CornerRadius(8.dp.toPx()))
    val cx = size.width * 0.27f
    val cy = size.height * 0.52f
    drawCircle(fill, radius = size.height * 0.24f, center = Offset(cx, cy))
    val arm = size.height * 0.2f
    val thick = size.height * 0.1f
    drawRect(Color.White.copy(alpha = 0.6f), Offset(cx - thick / 2, cy - arm), Size(thick, arm * 2))
    drawRect(Color.White.copy(alpha = 0.6f), Offset(cx - arm, cy - thick / 2), Size(arm * 2, thick))
    drawCircle(Color.White.copy(alpha = 0.5f), radius = size.height * 0.12f, center = Offset(size.width * 0.68f, size.height * 0.62f))
    drawCircle(Color.White.copy(alpha = 0.5f), radius = size.height * 0.12f, center = Offset(size.width * 0.84f, size.height * 0.42f))
}

private fun DrawScope.drawOutlinePad() {
    val line = Color(0xFF9A9A96)
    val stroke = Stroke(width = 2.dp.toPx())
    val cx = size.width * 0.27f
    val cy = size.height * 0.52f
    val a = size.height * 0.1f
    val b = size.height * 0.3f
    val plus =
        Path().apply {
            moveTo(cx - a, cy - b)
            lineTo(cx + a, cy - b)
            lineTo(cx + a, cy - a)
            lineTo(cx + b, cy - a)
            lineTo(cx + b, cy + a)
            lineTo(cx + a, cy + a)
            lineTo(cx + a, cy + b)
            lineTo(cx - a, cy + b)
            lineTo(cx - a, cy + a)
            lineTo(cx - b, cy + a)
            lineTo(cx - b, cy - a)
            lineTo(cx - a, cy - a)
            close()
        }
    drawPath(plus, line, style = stroke)
    drawCircle(line, radius = size.height * 0.12f, center = Offset(size.width * 0.68f, size.height * 0.62f), style = stroke)
    drawCircle(line, radius = size.height * 0.12f, center = Offset(size.width * 0.84f, size.height * 0.42f), style = stroke)
}

/** In-game shortcuts: always in a row, or behind one grid button. Each card is a tiny game screen. */
@Composable
fun ShortcutsPicker(
    // 0 row, 1 nested, 2 pill dock (owner, 2026-12-17)
    style: Int,
    onPick: (Int) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
        Text(
            text = stringResource(R.string.settings_title_nested_shortcuts),
            style = MaterialTheme.typography.titleMedium,
        )
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            val card = Modifier.fillMaxWidth().height(84.dp)
            Box(modifier = Modifier.weight(1f)) {
                ChoiceCard(style == 0, stringResource(R.string.settings_shortcuts_row), { onPick(0) }, card) {
                    MiniGameScreen {
                        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            ROW_ICONS.forEach { MiniShortcut(it) }
                        }
                    }
                }
            }
            Box(modifier = Modifier.weight(1f)) {
                ChoiceCard(style == 1, stringResource(R.string.settings_shortcuts_nested), { onPick(1) }, card) {
                    MiniGameScreen { MiniShortcut(Icons.Filled.Apps) }
                }
            }
            Box(modifier = Modifier.weight(1f)) {
                ChoiceCard(style == 2, stringResource(R.string.settings_shortcuts_pill), { onPick(2) }, card) {
                    MiniGameScreen(Alignment.TopCenter) {
                        Row(
                            modifier = Modifier.background(Color(0x73000000), RoundedCornerShape(50)).padding(horizontal = 3.dp, vertical = 1.dp),
                            horizontalArrangement = Arrangement.spacedBy(1.dp),
                        ) {
                            ROW_ICONS.take(5).forEach { MiniShortcut(it) }
                        }
                    }
                }
            }
        }
    }
}

private val ROW_ICONS =
    listOf(
        Icons.Outlined.Tv,
        Icons.Outlined.Crop,
        Icons.Outlined.BlurOn,
        Icons.Outlined.Save,
        Icons.Outlined.FastForward,
        Icons.Outlined.VolumeUp,
        Icons.Filled.Settings,
    )

/** A tiny game screen: dark grey picture with the shortcuts at the top right. */
@Composable
private fun MiniGameScreen(
    alignment: Alignment = Alignment.TopEnd,
    shortcuts: @Composable () -> Unit,
) {
    Box(modifier = Modifier.fillMaxSize().padding(6.dp)) {
        Box(
            modifier =
                Modifier
                    .align(Alignment.Center)
                    .padding(top = 12.dp)
                    .fillMaxWidth(0.62f)
                    .fillMaxHeight(0.7f)
                    .background(Color(0xFF5F5E5A), RoundedCornerShape(2.dp)),
        )
        Box(modifier = Modifier.align(alignment)) { shortcuts() }
    }
}

@Composable
private fun MiniShortcut(icon: androidx.compose.ui.graphics.vector.ImageVector) {
    Box(
        modifier = Modifier.size(12.dp).background(Color(0xFF2C2C2A), androidx.compose.foundation.shape.CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        androidx.compose.material3.Icon(
            imageVector = icon,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(8.dp),
        )
    }
}

private val PREVIEW_MEDIA =
    listOf(R.drawable.media_snes, R.drawable.media_gba, R.drawable.media_genesis, R.drawable.media_psx, R.drawable.media_gb, R.drawable.media_n64)

private val PREVIEW_SYSTEMS = listOf(SystemID.SNES, SystemID.GBA, SystemID.GENESIS, SystemID.PSX, SystemID.GB, SystemID.N64)

// Chosen option: teal, white in the Pixel theme.
private val TEAL: Color get() =
    if (com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelStyleSetting.enabled) {
        com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelWhite
    } else {
        Color(0xFF5DCAA5)
    }
