package com.swordfish.lemuroid.app.mobile.feature.main

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset
import com.swordfish.lemuroid.R
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.CartridgeFinish
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.CartridgePalette
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.CartridgeStyle
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.CartridgeStyles
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.GameMediaImage
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.MovingArt
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.TetrisGames
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.finishesFor
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.focusHighlight
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.isDiscMedia
import com.swordfish.lemuroid.lib.library.db.entity.Game
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.ceil
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Pick a cartridge's (or disc's) color from 16 predefined colors; cartridges also have a Sparkly on/off switch,
 * discs are colour only (owner, 2026-12-03).
 */
@Composable
fun CartridgeColorDialog(
    game: Game,
    onDismiss: () -> Unit,
    onSaved: () -> Unit,
) {
    val context = LocalContext.current
    val disc = remember(game.id) { isDiscMedia(game) }
    val finishes = remember(game.id) { finishesFor(game) }
    val tetris = remember(game.id) { TetrisGames.isOne(game) }
    val saved = remember(game.id) { CartridgeStyles.get(game) }
    var color by remember { mutableStateOf(saved?.color) }
    var finish by remember { mutableStateOf(saved?.finish?.takeIf { it in finishes } ?: finishes.first()) }
    val choice = color?.let { CartridgeStyle(it, finish) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text =
                    stringResource(
                        id =
                            when {
                                // Pixel: just "Colour" (owner, 2026-12-22).
                                com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelStyleSetting.enabled -> R.string.cartridge_color_colour
                                disc -> R.string.game_context_menu_disc_color
                                else -> R.string.game_context_menu_cartridge_color
                            },
                    ),
            )
        },
        text = {
            com.swordfish.lemuroid.app.mobile.shared.compose.ui.KeepStatusBarHidden()
            // The picture stays in view while the colours scroll under it (2026-12-27: with 88
            // colours it scrolled away and only its bottom edge showed).
            val scroll = rememberScrollState()
            Column {
                if (com.swordfish.lemuroid.app.mobile.shared.compose.ui.rememberPixelStyle()) {
                    com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelGameMedia(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .height(140.dp),
                        game = game,
                        style = choice,
                        animate = true,
                    )
                } else {
                    GameMediaImage(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .height(140.dp),
                        game = game,
                        style = choice,
                    )
                }
                Column(modifier = Modifier.weight(1f, fill = false).scrollFade(scroll).padding(horizontal = SIDE).verticalScroll(scroll)) {
                if (CartridgeFinish.SPARKLY in finishes) {
                    // Centered on/off switch (owner, 2026-12-03).
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(id = R.string.cartridge_color_sparkly),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                        Switch(
                            checked = finish == CartridgeFinish.SPARKLY,
                            onCheckedChange = { on -> finish = if (on) CartridgeFinish.SPARKLY else CartridgeFinish.MATTE },
                        )
                    }
                }
                // Pixel's title already says "Colour": no second heading (owner review, 2026-12-22).
                if (!com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelStyleSetting.enabled) {
                    Text(
                        modifier = Modifier.padding(top = 8.dp, bottom = 6.dp),
                        text = stringResource(id = R.string.cartridge_color_colour),
                        style = MaterialTheme.typography.titleSmall,
                    )
                } else {
                    androidx.compose.foundation.layout.Spacer(modifier = Modifier.height(12.dp))
                }
                // 9 a row. A null title has no heading.
                val sections: List<Pair<Int?, List<Int>>> =
                    // Genres wait (owner, 2026-12-31: "Genres are on hold"); blocks are for Tetris games.
                    CartridgePalette.groups.filter { (group, _) ->
                        group != CartridgePalette.Group.GENRES && (group != CartridgePalette.Group.BLOCKS || tetris)
                    }.map { (group, items) ->
                        when (group) {
                            CartridgePalette.Group.COLOURS -> null
                            CartridgePalette.Group.SHADES -> R.string.cartridge_color_shades
                            CartridgePalette.Group.TWO_TONE -> R.string.cartridge_color_two_tone
                            CartridgePalette.Group.THREE_TONE -> R.string.cartridge_color_three_tone
                            CartridgePalette.Group.TONES -> R.string.cartridge_color_tones
                            CartridgePalette.Group.GRADIENTS -> R.string.cartridge_color_gradients
                            CartridgePalette.Group.SPECIALS -> R.string.cartridge_color_specials
                            CartridgePalette.Group.MOVING -> R.string.cartridge_color_moving
                            CartridgePalette.Group.GENRES -> R.string.cartridge_color_genres
                            CartridgePalette.Group.BLOCKS -> R.string.cartridge_color_blocks
                        } to items
                    }
                sections.flatMap { (title, items) -> listOfNotNull(title?.let { Heading(it) }) + items.chunked(9).map { Swatches(it) } }.forEach { line ->
                    if (line is Heading) {
                        Text(
                            modifier = Modifier.padding(top = 6.dp, bottom = 4.dp),
                            text = stringResource(id = line.title),
                            style = MaterialTheme.typography.titleSmall,
                        )
                        return@forEach
                    }
                    val row = (line as Swatches).items
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        // Short rows keep the same swatch size: empty places fill the rest (2026-12-27).
                        (row + List(9 - row.size) { -1 }).forEach { index ->
                            if (index < 0) {
                                androidx.compose.foundation.layout.Spacer(modifier = Modifier.weight(1f))
                                return@forEach
                            }
                            val shape = RoundedCornerShape(8.dp)
                            Box(
                                modifier =
                                    Modifier
                                        .weight(1f)
                                        .aspectRatio(1f)
                                        .clip(shape)
                                        .background(
                                            CartridgePalette.paints[index].let { paint ->
                                                if (paint.special) paint.swatch() else swatchBrush(swatchColor(index), finish)
                                            },
                                        )
                                        // Only the picked colour gets a ring: a 0 dp border still draws a hairline.
                                        .then(
                                            if (color == index) {
                                                Modifier.border(BorderStroke(3.dp, MaterialTheme.colorScheme.onSurface), shape)
                                            } else if (CartridgePalette.paints[index].art != null) {
                                                // Dark ones got lost on the black window (owner, 2026-12-31).
                                                Modifier.border(BorderStroke(1.dp, Color(0xFF5C5C64)), shape)
                                            } else {
                                                Modifier
                                            },
                                        )
                                        // Shows which swatch a controller is on.
                                        .focusHighlight(shape = shape, zoom = 1.1f)
                                        .clickable { color = index },
                            ) {
                                CartridgePalette.paints[index].art?.let { MovingSwatch(it) }
                            }
                        }
                    }
                }
                }
                // Only where it does scroll; its place stays, so nothing jumps at the end.
                if (scroll.maxValue in 1 until Int.MAX_VALUE) MoreBelow(scroll)
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    CartridgeStyles.set(context, game, choice)
                    onSaved()
                },
            ) {
                Text(text = stringResource(id = R.string.cartridge_color_save))
            }
        },
        dismissButton = {
            Row {
                // Reset: back to the cart's own colours, sparkle off (replaces "Original colors", owner 2026-12-03).
                TextButton(
                    onClick = {
                        color = null
                        finish = CartridgeFinish.MATTE
                    },
                ) {
                    Text(text = stringResource(id = R.string.cartridge_color_reset))
                }
                TextButton(onClick = onDismiss) {
                    Text(text = stringResource(id = R.string.cartridge_color_cancel))
                }
            }
        },
    )
}

/**
 * The colour shown on a swatch. Black is drawn a touch lighter so it shows on the dark dialog; the cart
 * itself still turns true black (owner, 2026-12-07).
 */
private fun swatchColor(index: Int): Color {
    val color = CartridgePalette.colors[index]
    return if (color == Color(0xFF2B2B2E)) Color(0xFF45454A) else color
}

private fun swatchBrush(
    color: Color,
    finish: CartridgeFinish,
): Brush =
    when (finish) {
        CartridgeFinish.SPARKLY, CartridgeFinish.METALLIC ->
            Brush.linearGradient(listOf(lerp(color, Color.Black, 0.45f), color, lerp(color, Color.White, 0.5f)))
        CartridgeFinish.PEARL -> Brush.linearGradient(listOf(color, lerp(color, Color.White, 0.55f), color))
        CartridgeFinish.CLEAR -> Brush.linearGradient(listOf(color.copy(alpha = 0.55f), color.copy(alpha = 0.55f)))
        CartridgeFinish.GLOW -> Brush.radialGradient(listOf(lerp(color, Color.White, 0.45f), color))
        CartridgeFinish.RAINBOW ->
            Brush.linearGradient(listOf(color, lerp(color, Color(0xFF6BC8FF), 0.35f), lerp(color, Color(0xFFFF6B6B), 0.35f)))
        CartridgeFinish.MATTE -> Brush.linearGradient(listOf(color, color))
    }

/** The list fades out where more of it follows (owner's pick A, 2026-12-31: the edge looked like the end). */
private fun Modifier.scrollFade(scroll: ScrollState): Modifier =
    // A layer of its own is cut off at its sides: a bit wider, so that the chosen colour of a controller,
    // which grows, stays whole.
    layout { measurable, constraints ->
        val side = SIDE.roundToPx()
        val placeable = measurable.measure(constraints.offset(horizontal = side * 2))
        layout((placeable.width - side * 2).coerceAtLeast(0), placeable.height) { placeable.place(-side, 0) }
    }.graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen).drawWithContent {
        drawContent()
        if (scroll.maxValue == Int.MAX_VALUE) return@drawWithContent
        val soft = 24.dp.toPx()
        val above = (scroll.value / soft).coerceIn(0f, 1f)
        val below = ((scroll.maxValue - scroll.value) / soft).coerceIn(0f, 1f)
        if (above > 0f) {
            val high = 24.dp.toPx()
            drawRect(
                brush = Brush.verticalGradient(listOf(Color.Black.copy(alpha = 1f - above), Color.Black), startY = 0f, endY = high),
                size = Size(size.width, high),
                blendMode = BlendMode.DstIn,
            )
        }
        if (below > 0f) {
            // Less on a low screen, or it would dim half of what shows.
            val high = min(48.dp.toPx(), size.height * 0.3f)
            drawRect(
                brush =
                    Brush.verticalGradient(
                        listOf(Color.Black, Color.Black.copy(alpha = 1f - below)),
                        startY = size.height - high,
                        endY = size.height,
                    ),
                topLeft = Offset(0f, size.height - high),
                size = Size(size.width, high),
                blendMode = BlendMode.DstIn,
            )
        }
    }

private val SIDE = 8.dp

private val ARROW = listOf("#.......#", "##.....##", ".##...##.", "..##.##..", "...###...", "....#....")

/** An arrow that bobs under the list until its end; a tap goes on by most of a screen. */
@Composable
private fun MoreBelow(scroll: ScrollState) {
    val scope = rememberCoroutineScope()
    val pixel = com.swordfish.lemuroid.app.mobile.shared.compose.ui.rememberPixelStyle()
    val more by remember(scroll) { derivedStateOf { scroll.value < scroll.maxValue } }
    Box(modifier = Modifier.fillMaxWidth().height(24.dp), contentAlignment = Alignment.TopCenter) {
        if (more) {
            val color = if (pixel) com.swordfish.lemuroid.app.mobile.shared.compose.ui.pixelPalette(1) else MaterialTheme.colorScheme.onSurfaceVariant
            val tick = com.swordfish.lemuroid.app.mobile.shared.compose.ui.rememberPixelFlow()
            androidx.compose.foundation.Canvas(
                modifier =
                    Modifier
                        .width(96.dp)
                        .height(24.dp)
                        // Touch only: a controller moves through the colours, and the list follows.
                        .pointerInput(scroll) {
                            detectTapGestures { scope.launch { scroll.animateScrollBy(scroll.viewportSize * 0.8f) } }
                        },
            ) {
                val dot = 2.dp.toPx().roundToInt().coerceAtLeast(1).toFloat()
                // 60 ticks a round, so steps of 10 end where they began.
                val down = BOB[tick.value % BOB.size] * dot
                val left = ((size.width - ARROW[0].length * dot) / 2).roundToInt().toFloat()
                val top = dot + down
                if (pixel) {
                    ARROW.forEachIndexed { y, row ->
                        row.forEachIndexed { x, c -> if (c == '#') drawRect(color, Offset(left + x * dot, top + y * dot), Size(dot, dot)) }
                    }
                } else {
                    val tip = Offset(size.width / 2, top + 5 * dot)
                    drawLine(color, Offset(left, top), tip, strokeWidth = dot, cap = StrokeCap.Round)
                    drawLine(color, Offset(size.width - left, top), tip, strokeWidth = dot, cap = StrokeCap.Round)
                }
            }
        }
    }
}

private val BOB = intArrayOf(0, 0, 0, 1, 1, 2, 2, 2, 1, 1)

/** A small still of a moving label, in whole drawn pixels; the picture above shows it move once it's chosen. */
@Composable
private fun MovingSwatch(art: MovingArt) {
    var width by remember { mutableIntStateOf(0) }
    val step = (width / 24f).roundToInt().coerceAtLeast(1)
    // Some forty of them when the window opens: not on the main thread.
    val still by
        produceState<ImageBitmap?>(null, art, width) {
            if (width == 0) return@produceState
            val side = ceil(width / step.toFloat()).toInt()
            value =
                withContext(Dispatchers.Default) {
                    val pixels = art.frame(side, side, MovingArt.STILL)
                    android.graphics.Bitmap.createBitmap(pixels, side, side, android.graphics.Bitmap.Config.ARGB_8888).asImageBitmap()
                }
        }
    androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxWidth().aspectRatio(1f).onSizeChanged { width = it.width }) {
        still?.let {
            drawImage(
                image = it,
                dstSize = androidx.compose.ui.unit.IntSize(it.width * step, it.height * step),
                filterQuality = androidx.compose.ui.graphics.FilterQuality.None,
            )
        }
    }
}

/** Picker lines: a group heading or a row of up to 9 swatches. */
private sealed interface PickerLine

private data class Heading(val title: Int) : PickerLine

private data class Swatches(val items: List<Int>) : PickerLine
