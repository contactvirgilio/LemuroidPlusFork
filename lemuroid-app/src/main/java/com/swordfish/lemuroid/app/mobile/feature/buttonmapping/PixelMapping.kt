package com.swordfish.lemuroid.app.mobile.feature.buttonmapping

import android.view.KeyEvent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.swordfish.lemuroid.R
import com.swordfish.lemuroid.app.mobile.feature.gamemenu.MenuColors
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelBlack
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelGrey
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelGameIcon
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelGameIcons
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelWhite
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.pixelAccent
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.pixelPalette
import com.swordfish.lemuroid.app.shared.input.ButtonMapping
import kotlinx.coroutines.launch

/*
 * Button mapping in the Pixel look (owner, 2026-12-28, from the mock): the in-game menu's tiles,
 * the console's buttons as pixel drawings in the soft palette, your buttons as stepped key caps,
 * the chosen row white. The colours follow Pixel's Dark / Light and the font its setting.
 */

/** Square steps instead of round corners. */
private class SteppedShape(private val cell: Dp, private val steps: Int) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val c = with(density) { cell.toPx() }
        val s = steps * c
        val w = size.width
        val h = size.height
        val path =
            Path().apply {
                moveTo(0f, s)
                for (i in 0 until steps) {
                    lineTo((i + 1) * c, s - i * c)
                    lineTo((i + 1) * c, s - (i + 1) * c)
                }
                lineTo(w - s, 0f)
                for (i in 0 until steps) {
                    lineTo(w - s + i * c, (i + 1) * c)
                    lineTo(w - s + (i + 1) * c, (i + 1) * c)
                }
                lineTo(w, h - s)
                for (i in 0 until steps) {
                    lineTo(w - (i + 1) * c, h - s + i * c)
                    lineTo(w - (i + 1) * c, h - s + (i + 1) * c)
                }
                lineTo(s, h)
                for (i in 0 until steps) {
                    lineTo(s - i * c, h - (i + 1) * c)
                    lineTo(s - (i + 1) * c, h - (i + 1) * c)
                }
                close()
            }
        return Outline.Generic(path)
    }
}

private val PILL_SHAPE = SteppedShape(2.dp, 2)
private val KEY_SHAPE = SteppedShape(2.dp, 1)
private val ROW_SHAPE = RoundedCornerShape(8.dp)

private const val CHIP_CELLS = 14
private val DISC =
    listOf(
        "....######....",
        "..##########..",
        ".############.",
        ".############.",
        "##############",
        "##############",
        "##############",
        "##############",
        "##############",
        "##############",
        ".############.",
        ".############.",
        "..##########..",
        "....######....",
    )

/** PlayStation's symbols by their label in [ControllerSpecs]. */
private val SYMBOLS =
    mapOf(
        "△" to listOf("...#...", "...#...", "..#.#..", "..#.#..", ".#...#.", "#######"),
        "○" to listOf(".####.", "#....#", "#....#", "#....#", "#....#", ".####."),
        "✕" to listOf("#....#", ".#..#.", "..##..", "..##..", ".#..#.", "#....#"),
        "□" to listOf("######", "#....#", "#....#", "#....#", "#....#", "######"),
    )

private val ARROW =
    listOf(
        "......##......",
        ".....####.....",
        "....######....",
        "...########...",
        "..##########..",
        ".############.",
        "....######....",
        "....######....",
        "....######....",
        "....######....",
        "....######....",
    )

private fun DrawScope.drawCells(
    rows: List<String>,
    color: Color,
) {
    val cell = size.width / CHIP_CELLS
    val left = (CHIP_CELLS - rows[0].length) / 2f * cell
    val top = (CHIP_CELLS - rows.size) / 2f * cell
    rows.forEachIndexed { y, row ->
        row.forEachIndexed { x, c ->
            if (c == '#') drawRect(color, Offset(left + x * cell, top + y * cell), Size(cell + 0.5f, cell + 0.5f))
        }
    }
}

/** The console's button. [chosen]: on the white row, where grey pills turn dark. */
@Composable
private fun PixelChip(
    button: ButtonSpec,
    chosen: Boolean,
) {
    val grey = if (chosen) PixelBlack else PixelGreyChip
    val greyInk = if (chosen) PixelWhite else PixelBlack
    // The palette's nearest to PlayStation's pink is red, taken by the circle: violet instead.
    val fill = if (button.label == "□" && button.color != null) pixelPalette(4) else button.color?.let { pixelAccent(Color(it)) }
    when (button.kind) {
        Kind.DPAD -> {
            val turn =
                when (button.key) {
                    KeyEvent.KEYCODE_DPAD_RIGHT -> 90f
                    KeyEvent.KEYCODE_DPAD_DOWN -> 180f
                    KeyEvent.KEYCODE_DPAD_LEFT -> 270f
                    else -> 0f
                }
            val color = if (chosen) PixelBlack else PixelWhite
            Canvas(modifier = Modifier.size(24.dp).rotate(turn)) { drawCells(ARROW, color) }
        }
        Kind.ROUND ->
            Box(modifier = Modifier.size(28.dp), contentAlignment = Alignment.Center) {
                val symbol = SYMBOLS[button.label]
                val ink = if (fill == null) greyInk else PixelBlack
                Canvas(modifier = Modifier.size(28.dp)) {
                    drawCells(DISC, fill ?: grey)
                    symbol?.let { drawCells(it, ink) }
                }
                if (symbol == null) {
                    Text(text = button.label, color = ink, maxLines = 1, softWrap = false, style = centredText(if (button.label.length > 2) 8.sp else 14.sp))
                }
            }
        Kind.PILL ->
            Box(
                modifier =
                    Modifier
                        .height(24.dp)
                        .widthIn(min = 56.dp)
                        .background(fill ?: grey, PILL_SHAPE)
                        .padding(horizontal = 9.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(text = button.label.uppercase(), color = if (fill == null) greyInk else PixelBlack, maxLines = 1, style = centredText(13.sp))
            }
    }
}

private val PixelGreyChip: Color
    @Composable get() = if (com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelLightSetting.enabled) Color(0xFF6A6A66) else Color(0xFFB4B4AE)

/** Your controller's button: a dark key on every background. */
@Composable
private fun PixelKey(label: String) {
    Box(modifier = Modifier.background(Color(0xFF5A5A56), KEY_SHAPE).padding(start = 2.dp, top = 2.dp, end = 2.dp, bottom = 5.dp)) {
        Box(
            modifier = Modifier.height(22.dp).widthIn(min = 28.dp).background(Color(0xFF1C1C1A)).padding(horizontal = 7.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(text = label, color = Color(0xFFF5F5F0), maxLines = 1, style = centredText(13.sp))
        }
    }
}

/** Seconds left to press something, as five blocks. */
@Composable
private fun PixelCountdown(secondsLeft: Int) {
    Row(modifier = Modifier.padding(start = 10.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        repeat(5) { i ->
            Box(modifier = Modifier.size(8.dp, 14.dp).background(if (i < secondsLeft) MenuColors.Gold else PixelGrey.copy(alpha = 0.35f)))
        }
    }
}

/** A tile like the in-game menu's: white with dark content while chosen, outlined while listening. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PixelTile(
    listening: Boolean,
    onFocus: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.(chosen: Boolean) -> Unit,
) {
    var hasFocus by remember { mutableStateOf(false) }
    // Keeps some room around the chosen row, so the heading above or the next row shows too.
    val requester = remember { BringIntoViewRequester() }
    val scope = rememberCoroutineScope()
    var rowSize by remember { mutableStateOf(IntSize.Zero) }
    val margin = with(LocalDensity.current) { 26.dp.toPx() }
    val chosen = hasFocus && !listening
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .height(44.dp)
                .clip(ROW_SHAPE)
                .background(if (chosen) PixelWhite else PixelBlack)
                .border(
                    if (listening) 3.dp else 2.dp,
                    when {
                        listening -> MenuColors.Gold
                        chosen -> PixelWhite
                        else -> MenuColors.TileBorder
                    },
                    ROW_SHAPE,
                )
                .bringIntoViewRequester(requester)
                .onSizeChanged { rowSize = it }
                .onFocusChanged {
                    hasFocus = it.isFocused
                    if (it.isFocused) {
                        onFocus()
                        scope.launch { requester.bringIntoView(Rect(0f, -margin, rowSize.width.toFloat(), rowSize.height + margin)) }
                    }
                }
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
                .padding(horizontal = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        content(chosen)
    }
}

@Composable
internal fun PixelMappingHeading(
    text: String,
    first: Boolean,
) {
    Text(
        text = text.uppercase(),
        fontSize = 11.sp,
        color = PixelGrey,
        modifier = Modifier.padding(start = 4.dp, top = if (first) 2.dp else 6.dp),
    )
}

@Composable
internal fun PixelMappingRow(
    button: ButtonSpec,
    name: String?,
    sources: List<Int>,
    listening: Boolean,
    secondsLeft: Int,
    changed: Boolean,
    onFocus: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    PixelTile(listening = listening, onFocus = onFocus, onClick = onClick, modifier = modifier) { chosen ->
        PixelChip(button, chosen)
        Text(
            text = if (listening) "" else name.orEmpty(),
            fontSize = 13.sp,
            color = if (chosen) PixelBlack else PixelWhite,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(horizontal = 10.dp),
        )
        if (listening) {
            Text(text = stringResource(R.string.bm_press_pixel), fontSize = 14.sp, color = MenuColors.Gold, maxLines = 1)
            PixelCountdown(secondsLeft)
        } else {
            // Changed from the default.
            if (changed) Box(modifier = Modifier.size(8.dp).background(if (chosen) PixelBlack else MenuColors.Gold))
            Text(text = ">", fontSize = 14.sp, color = PixelGrey, modifier = Modifier.padding(horizontal = 12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (sources.isEmpty()) PixelKey("-") else sources.forEach { PixelKey(ButtonMapping.keyName(it)) }
            }
        }
    }
}

@Composable
internal fun PixelShortcutRow(
    type: ButtonMapping.Shortcut,
    name: String,
    keys: Set<Int>,
    listening: Boolean,
    captured: List<Int>,
    secondsLeft: Int,
    changed: Boolean,
    onFocus: () -> Unit,
    onClick: () -> Unit,
) {
    PixelTile(listening = listening, onFocus = onFocus, onClick = onClick) { chosen ->
        val icon =
            when (type) {
                ButtonMapping.Shortcut.MENU -> PixelGameIcons.GEAR
                ButtonMapping.Shortcut.FAST_FORWARD -> PixelGameIcons.FAST_FORWARD
                ButtonMapping.Shortcut.SAVE_STATE -> PixelGameIcons.SAVE
                ButtonMapping.Shortcut.LOAD_MENU -> PixelGameIcons.MENU_LOAD
                ButtonMapping.Shortcut.SCREENSHOT -> PixelGameIcons.CAMERA
                ButtonMapping.Shortcut.SWAP_SCREENS -> PixelGameIcons.SPLIT
            }
        PixelGameIcon(icon, if (chosen) PixelBlack else pixelPalette(1), 26.dp, PixelGameIcons.MENU_CELLS)
        Text(
            text = if (listening) "" else name,
            fontSize = 14.sp,
            color = if (chosen) PixelBlack else PixelWhite,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(horizontal = 10.dp),
        )
        if (listening && captured.isEmpty()) {
            Text(text = stringResource(R.string.sc_hold_two_pixel), fontSize = 14.sp, color = MenuColors.Gold, maxLines = 1)
            PixelCountdown(secondsLeft)
        } else {
            if (changed && !listening) {
                Box(modifier = Modifier.padding(end = 10.dp).size(8.dp).background(if (chosen) PixelBlack else MenuColors.Gold))
            }
            val shown = if (listening) captured.toList() else keys.sortedBy { if (it == KeyEvent.KEYCODE_BUTTON_SELECT) 0 else 1 }
            if (shown.isEmpty()) PixelKey("-")
            shown.forEachIndexed { i, key ->
                if (i > 0) Text(text = "+", fontSize = 13.sp, color = PixelGrey, modifier = Modifier.padding(horizontal = 5.dp))
                PixelKey(ButtonMapping.keyName(key))
            }
        }
    }
}

/** What A, Y, X and B do here. Wraps to a second line where the names don't fit. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PixelMappingKeysBar(keys: List<Pair<String, String>>) {
    Box(modifier = Modifier.fillMaxWidth().height(2.dp).background(PixelGrey.copy(alpha = 0.35f)))
    FlowRow(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        keys.forEach { (key, label) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(modifier = Modifier.size(22.dp).background(PixelWhite, PILL_SHAPE), contentAlignment = Alignment.Center) {
                    Text(text = key, color = PixelBlack, style = centredText(13.sp))
                }
                Text(text = label, fontSize = 12.sp, color = PixelWhite, maxLines = 1, modifier = Modifier.padding(start = 7.dp))
            }
        }
    }
}

/** The square and "changed", at the right of the card's title. */
@Composable
fun PixelMappingLegend() {
    Row(modifier = Modifier.padding(end = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = Modifier.size(8.dp).background(MenuColors.Gold))
        Text(text = stringResource(R.string.bm_edited).uppercase(), fontSize = 11.sp, color = PixelGrey, maxLines = 1, modifier = Modifier.padding(start = 7.dp))
    }
}

/** "Save changes?" and its answers, for this screen and Settings > Shortcuts. */
@Composable
internal fun PixelMappingPrompt(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth(0.84f).background(PixelBlack).border(3.dp, PixelWhite).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Text(text = stringResource(R.string.bm_save_prompt), fontSize = 17.sp, color = PixelWhite, modifier = Modifier.padding(start = 2.dp, bottom = 5.dp))
        content()
    }
}

@Composable
internal fun PixelMappingAnswer(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    PixelTile(listening = false, onFocus = {}, onClick = onClick, modifier = modifier) { chosen ->
        Text(text = label, fontSize = 13.sp, color = if (chosen) PixelBlack else PixelWhite, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}
