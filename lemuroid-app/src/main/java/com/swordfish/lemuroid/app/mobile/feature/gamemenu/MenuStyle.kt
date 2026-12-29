package com.swordfish.lemuroid.app.mobile.feature.gamemenu

import com.swordfish.lemuroid.app.mobile.shared.compose.ui.focusHighlight
import kotlinx.coroutines.launch
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.pulsingSelection
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.swordfish.lemuroid.R

/** Colors and shapes of the in-game menu, the same card style as the Tetris DX and DKC menus. */
object MenuColors {
    /*
     * Pixel style (owner, 2026-12-21, option A): same tiles, but black with grey outlines, a white
     * frame round the card, white for the chosen tile and the pixel font (from LibraryTheme).
     */
    val pixel: Boolean get() = com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelStyleSetting.enabled
    val Card: Color get() = if (pixel) com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelBlack else Color(0xFF0A0C0E).copy(alpha = 0.82f)
    val Tile: Color get() = if (pixel) com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelBlack else Color(0xFF1E2226)
    val TileBorder: Color get() = if (pixel) Color(0xFF5A5A56) else Color(0x26FFFFFF)
    /** The selection colour chosen in Settings (pink by default); named Gold from when it was gold. */
    val Gold: Color get() =
        if (pixel) {
            // Active items (sound off, current slot): the selection colour from the retro palette.
            com.swordfish.lemuroid.app.mobile.shared.compose.ui.SelectionStyle.gameColor
        } else {
            com.swordfish.lemuroid.app.mobile.shared.compose.ui.SelectionStyle.color
        }
    val Title: Color get() = if (pixel) com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelGrey else Color(0xFF9AA4AD)
    val Label: Color get() = if (pixel) com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelWhite else Color(0xFFC8CDD2)
}

/** True when a gamepad is connected, so the menu shows its button hints and starts with focus. */
val LocalMenuHasGamepad = compositionLocalOf { false }

/**
 * The menu card: light dimming behind it, a dark rounded card in the middle with a small spaced
 * title on top. Touching outside closes it.
 */
@Composable
fun MenuCard(
    title: String,
    canGoBack: Boolean,
    onBack: () -> Unit,
    onClose: () -> Unit,
    // Shown at the right of the title.
    trailing: (@Composable () -> Unit)? = null,
    // Off where the page shows its own button hints.
    showHint: Boolean = true,
    content: @Composable () -> Unit,
) {
    val unfold = LocalMenuUnfold.current
    BoxWithConstraints(
        modifier =
            Modifier
                .fillMaxSize()
                .drawBehind { drawRect(Color.Black, alpha = (if (MenuColors.pixel) PIXEL_MENU_DIM else 0.27f) * unfold().coerceIn(0f, 1f)) }
                .pointerInput(Unit) { detectTapGestures { onClose() } }
                .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.Center,
    ) {
        val cardWidth = minOf(maxWidth * 0.94f, 640.dp)
        val cardHeight = minOf(maxHeight * 0.94f, 640.dp)
        Column(
            modifier =
                Modifier
                    .width(cardWidth)
                    .height(cardHeight)
                    .menuUnfold(unfold)
                    .background(MenuColors.Card)
                    .then(
                        if (MenuColors.pixel) {
                            Modifier.border(3.dp, com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelWhite)
                        } else {
                            Modifier
                        },
                    )
                    // Taps on the card itself must not close the menu.
                    .pointerInput(Unit) { detectTapGestures { } },
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, top = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Up from the top tiles lands here: show it like a chosen tile (owner review, 2026-12-22).
                IconButton(
                    modifier = Modifier.focusHighlight(shape = androidx.compose.foundation.shape.CircleShape, zoom = 1f),
                    onClick = if (canGoBack) onBack else onClose,
                ) {
                    if (com.swordfish.lemuroid.app.mobile.shared.compose.ui.rememberPixelGameIcons()) {
                        com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelGameIcon(
                            if (canGoBack) com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelGameIcons.BACK
                            else com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelGameIcons.CLOSE,
                            MenuColors.Title,
                            20.dp,
                            com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelGameIcons.HEADER_CELLS,
                        )
                    } else {
                        Icon(
                            if (canGoBack) Icons.AutoMirrored.Filled.ArrowBack else Icons.Filled.Close,
                            contentDescription = stringResource(if (canGoBack) R.string.back else R.string.close),
                            tint = MenuColors.Title,
                        )
                    }
                }
                Text(
                    text = title.uppercase(),
                    color = MenuColors.Title,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 1.3.sp,
                    modifier = if (trailing != null) Modifier.weight(1f) else Modifier,
                )
                trailing?.invoke()
            }
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) { content() }
            if (showHint && LocalMenuHasGamepad.current) {
                Text(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 10.dp),
                    text = androidx.compose.ui.res.stringResource(com.swordfish.lemuroid.R.string.menu_gamepad_hint),
                    color = MenuColors.Title,
                    fontSize = 12.sp,
                )
            }
        }
    }
}

/** A rounded tile; the one with controller focus gets the thick gold outline. */
@Composable
fun MenuTile(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    // Square corners are the standard for menus (owner, 2026-11-20).
    shape: androidx.compose.ui.graphics.Shape = androidx.compose.ui.graphics.RectangleShape,
    // A thin strip down the left edge in the tile's group colour (game menu home).
    accent: Color? = null,
    // Pixel: the chosen tile's colour is the grid's and glides here, as tile number [index].
    glide: MenuGlide? = null,
    index: Int = 0,
    content: @Composable (focused: Boolean) -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    // Pixel: rounded tiles; the icon takes the tile's group colour from the soft retro palette and the
    // chosen tile fills with it (owner, 2026-12-22, A); no pulsing outline, no group strip.
    if (MenuColors.pixel) {
        val pixelShape = RoundedCornerShape(8.dp)
        val pixelAccent =
            accent?.let { com.swordfish.lemuroid.app.mobile.shared.compose.ui.pixelAccent(it) }
                ?: com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelWhite
        Box(
            modifier =
                modifier
                    .then(if (glide != null) Modifier.menuGlideTile(glide, index, pixelAccent) else Modifier)
                    .clip(pixelShape)
                    .background(if (glide != null) Color.Transparent else if (focused) pixelAccent else MenuColors.Tile)
                    .border(BorderStroke(2.dp, if (focused) Color.Transparent else MenuColors.TileBorder), pixelShape)
                    .clickable(enabled = enabled, interactionSource = interaction, indication = null, onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            androidx.compose.runtime.CompositionLocalProvider(LocalPixelTileAccent provides pixelAccent) {
                content(focused)
            }
        }
        return
    }
    Box(
        modifier =
            modifier
                .clip(shape)
                .background(MenuColors.Tile)
                .then(
                    if (accent != null) {
                        Modifier.drawBehind {
                            // Full-height bar on the left edge (used with square tiles).
                            drawRect(accent, size = androidx.compose.ui.geometry.Size(5.dp.toPx(), size.height))
                        }
                    } else {
                        Modifier
                    },
                )
                .border(BorderStroke(1.dp, MenuColors.TileBorder), shape)
                .then(if (focused) Modifier.pulsingSelection(shape) else Modifier)
                .clickable(enabled = enabled, interactionSource = interaction, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        content(focused)
    }
}

/** Pixel: the colour of the current tile's icon. */
private val LocalPixelTileAccent = androidx.compose.runtime.staticCompositionLocalOf<Color?> { null }

/** Pixel: as dark as Android's 75% and the menu's own 27% were together. */
private const val PIXEL_MENU_DIM = 0.82f

/** How far the menu is unfolded, 0 to 1. Read only while drawing. */
internal val LocalMenuUnfold = androidx.compose.runtime.staticCompositionLocalOf<() -> Float> { { 1f } }

/** The part of a card [height] high that shows at [t], from the middle out, in steps of [step]. */
private fun unfolded(
    t: Float,
    height: Float,
    step: Float,
): ClosedFloatingPointRange<Float> {
    val eased = 1f - (1f - t) * (1f - t)
    val half = (kotlin.math.round(height / 2f * eased / step) * step).coerceIn(step, maxOf(step, height / 2f))
    return (height / 2f - half)..(height / 2f + half)
}

/**
 * Pixel: the card opens up and down from a line in its middle (owner's pick B, 2026-12-28). Only the
 * edge of its layer moves, so the menu itself isn't drawn again on each frame.
 */
private fun Modifier.menuUnfold(progress: () -> Float): Modifier =
    this
        .drawWithContent {
            drawContent()
            val t = progress()
            if (t >= 1f) return@drawWithContent
            val line = 3.dp.toPx()
            val part = unfolded(t, size.height, line)
            drawRect(
                color = com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelWhite,
                topLeft = androidx.compose.ui.geometry.Offset(line / 2f, part.start + line / 2f),
                size = androidx.compose.ui.geometry.Size(size.width - line, part.endInclusive - part.start - line),
                style = androidx.compose.ui.graphics.drawscope.Stroke(line),
            )
        }
        .graphicsLayer {
            val t = progress()
            clip = t < 1f
            shape = if (t < 1f) UnfoldShape(t) else androidx.compose.ui.graphics.RectangleShape
        }

private data class UnfoldShape(val t: Float) : androidx.compose.ui.graphics.Shape {
    override fun createOutline(
        size: androidx.compose.ui.geometry.Size,
        layoutDirection: androidx.compose.ui.unit.LayoutDirection,
        density: androidx.compose.ui.unit.Density,
    ): androidx.compose.ui.graphics.Outline {
        val part = unfolded(t, size.height, 3f * density.density)
        return androidx.compose.ui.graphics.Outline.Rectangle(
            androidx.compose.ui.geometry.Rect(0f, part.start, size.width, part.endInclusive),
        )
    }
}

/** Pixel: whether the tile around an icon is the chosen one (its icon then makes its small move). */
internal val LocalMenuTileChosen = compositionLocalOf { false }

/**
 * Pixel: the chosen tile's colour, one shape for the whole grid that glides from tile to tile and
 * blends into the next tile's colour (owner, 2026-12-28). The choice itself changes at once.
 */
class MenuGlide(private val scope: kotlinx.coroutines.CoroutineScope) {
    internal val tiles = HashMap<Int, androidx.compose.ui.layout.LayoutCoordinates>()
    internal var grid: androidx.compose.ui.layout.LayoutCoordinates? = null

    private var chosen by androidx.compose.runtime.mutableIntStateOf(-1)
    private var progress by androidx.compose.runtime.mutableFloatStateOf(1f)
    private var from: androidx.compose.ui.geometry.Rect? = null
    private var fromColor = Color.Transparent
    private var toColor = Color.Transparent
    private var leftAt = 0L
    private var job: kotlinx.coroutines.Job? = null

    /** Where it is now, or null with no tile chosen. */
    internal fun place(): androidx.compose.ui.geometry.Rect? {
        val on = grid?.takeIf { it.isAttached } ?: return null
        val tile = tiles[chosen]?.takeIf { it.isAttached } ?: return null
        val to = on.localBoundingBoxOf(tile, clipBounds = false)
        val start = from ?: return to
        return androidx.compose.ui.geometry.lerp(start, to, progress)
    }

    internal fun color(): Color = if (from == null) toColor else androidx.compose.ui.graphics.lerp(fromColor, toColor, progress)

    internal fun choose(
        index: Int,
        color: Color,
    ) {
        if (index == chosen) {
            toColor = color
            return
        }
        // One tile lets go just before the next takes over; coming back from elsewhere it just appears.
        if (chosen >= 0) keepPlace()
        val glides = from != null && android.os.SystemClock.uptimeMillis() - leftAt < 100
        if (!glides) from = null
        toColor = color
        chosen = index
        job?.cancel()
        if (glides) {
            progress = 0f
            job =
                scope.launch {
                    androidx.compose.animation.core.animate(
                        0f,
                        1f,
                        animationSpec = androidx.compose.animation.core.tween(150, easing = androidx.compose.animation.core.LinearOutSlowInEasing),
                    ) { value, _ -> progress = value }
                }
        } else {
            progress = 1f
        }
    }

    internal fun leave(index: Int) {
        if (index != chosen) return
        keepPlace()
        chosen = -1
    }

    private fun keepPlace() {
        val now = place()
        fromColor = color()
        from = now
        leftAt = android.os.SystemClock.uptimeMillis()
    }
}

/** On the grid: draws the chosen tile's colour behind the tiles, following them while they scroll. */
internal fun Modifier.menuGlide(
    glide: MenuGlide,
    state: androidx.compose.foundation.lazy.grid.LazyGridState,
): Modifier =
    this
        .onGloballyPositioned { glide.grid = it }
        .clipToBounds()
        .drawBehind {
            // Read so that scrolling draws it again.
            state.firstVisibleItemIndex
            state.firstVisibleItemScrollOffset
            val place = glide.place() ?: return@drawBehind
            drawRoundRect(
                color = glide.color(),
                topLeft = place.topLeft,
                size = place.size,
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(8.dp.toPx()),
            )
        }

private fun Modifier.menuGlideTile(
    glide: MenuGlide,
    index: Int,
    color: Color,
): Modifier =
    this
        .onGloballyPositioned { glide.tiles[index] = it }
        .onFocusChanged { if (it.hasFocus) glide.choose(index, color) else glide.leave(index) }

/** Icon over a label (and an optional small line), used by the tiles of the menu home. */
@Composable
fun MenuTileLabel(
    icon: @Composable (tint: Color) -> Unit,
    label: String,
    focused: Boolean,
    sublabel: String? = null,
    active: Boolean = false,
) {
    val tint =
        when {
            // Pixel: black on the white chosen tile.
            MenuColors.pixel && focused -> com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelBlack
            active -> MenuColors.Gold
            focused -> Color.White
            else -> MenuColors.Label
        }
    // Pixel: the text and icon turn with the gliding colour, like the game list's (2026-12-28).
    val pixelTurn: androidx.compose.animation.core.AnimationSpec<Color> =
        if (MenuColors.pixel) androidx.compose.animation.core.tween(90) else androidx.compose.animation.core.snap()
    val textColor by androidx.compose.animation.animateColorAsState(tint, pixelTurn, label = "tileText")
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.padding(horizontal = 8.dp),
    ) {
        // Pixel: the icon in the tile's colour (the label stays white).
        val pixelIcon = LocalPixelTileAccent.current
        val iconTint = if (MenuColors.pixel && !focused && !active && pixelIcon != null) pixelIcon else tint
        val iconColor by androidx.compose.animation.animateColorAsState(iconTint, pixelTurn, label = "tileIcon")
        androidx.compose.runtime.CompositionLocalProvider(LocalMenuTileChosen provides focused) { icon(iconColor) }
        FitText(text = label, color = textColor, fontSize = 15.sp, fontWeight = FontWeight.Medium)
        if (sublabel != null) {
            Text(
                text = sublabel,
                color = MenuColors.Title,
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
                maxLines = 1,
            )
        }
    }
}

/**
 * One line that shrinks (down to 10 sp) instead of being cut at the tile's edge: the Pixel font
 * is wide, and "TAKE SCREENSHOT", "COLOR CORRECTION" or longer Portuguese and Spanish names didn't
 * fit a phone's two-column tiles (check code, 2026-12-26).
 */
@Composable
private fun FitText(
    text: String,
    color: Color,
    fontSize: androidx.compose.ui.unit.TextUnit,
    fontWeight: FontWeight,
) {
    androidx.compose.foundation.layout.BoxWithConstraints {
        val measurer = androidx.compose.ui.text.rememberTextMeasurer()
        val base = androidx.compose.material3.LocalTextStyle.current.copy(fontWeight = fontWeight)
        val width = constraints.maxWidth
        val size =
            androidx.compose.runtime.remember(text, width, base) {
                var sp = fontSize.value
                while (sp > 10f &&
                    measurer.measure(text, base.copy(fontSize = sp.sp), maxLines = 1, softWrap = false).size.width > width
                ) {
                    sp -= 0.5f
                }
                sp.sp
            }
        Text(
            text = text,
            color = color,
            fontSize = size,
            fontWeight = fontWeight,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            modifier = Modifier.align(Alignment.Center),
        )
    }
}

/**
 * Makes the screens inside the menu (the core settings) sit on the dark card: no opaque
 * surfaces, light text and the gold accent.
 */
@Composable
fun MenuTheme(content: @Composable () -> Unit) {
    val base = MaterialTheme.colorScheme
    androidx.compose.runtime.CompositionLocalProvider(
        com.swordfish.lemuroid.app.mobile.shared.compose.ui.LocalFocusHighlightColor provides MenuColors.Gold,
    ) {
        MaterialTheme(
            colorScheme =
                base.copy(
                    surface = Color.Transparent,
                    background = Color.Transparent,
                    surfaceVariant = MenuColors.Tile,
                    surfaceContainer = Color.Transparent,
                    surfaceContainerHigh = MenuColors.Tile,
                    surfaceContainerHighest = MenuColors.Tile,
                    onSurface = MenuColors.Label,
                    onBackground = MenuColors.Label,
                    onSurfaceVariant = MenuColors.Title,
                    primary = MenuColors.Gold,
                    onPrimary = Color(0xFF1E1804),
                ),
            typography = MaterialTheme.typography,
            shapes = MaterialTheme.shapes,
            content = content,
        )
    }
}

/**
 * D-pad moves on a tile grid by row and column (owner, 2026-12-22): left / right stay in the row,
 * down from a tile with nothing under it goes to the last tile when that one is on a lower row, and
 * nothing jumps diagonally. Up from the top row is left to the normal search (the close button).
 */
fun Modifier.menuGridNavigation(
    index: Int,
    count: Int,
    state: androidx.compose.foundation.lazy.grid.LazyGridState,
    requesters: List<androidx.compose.ui.focus.FocusRequester>,
    scope: kotlinx.coroutines.CoroutineScope,
): Modifier =
    this.onPreviewKeyEvent { event ->
        if (event.type != androidx.compose.ui.input.key.KeyEventType.KeyDown) return@onPreviewKeyEvent false
        val columns = (state.layoutInfo.visibleItemsInfo.maxOfOrNull { it.column } ?: 0) + 1
        val column = index % columns
        val target: Int? =
            when (event.key) {
                androidx.compose.ui.input.key.Key.DirectionLeft -> if (column > 0) index - 1 else null
                androidx.compose.ui.input.key.Key.DirectionRight -> if (column < columns - 1 && index + 1 < count) index + 1 else null
                androidx.compose.ui.input.key.Key.DirectionDown ->
                    when {
                        index + columns < count -> index + columns
                        (count - 1) / columns > index / columns -> count - 1
                        else -> null
                    }
                androidx.compose.ui.input.key.Key.DirectionUp -> if (index - columns >= 0) index - columns else return@onPreviewKeyEvent false
                else -> return@onPreviewKeyEvent false
            }
        if (target != null) {
            if (state.layoutInfo.visibleItemsInfo.any { it.index == target }) {
                runCatching { requesters[target].requestFocus() }
            } else {
                scope.launch {
                    state.scrollToItem(target)
                    runCatching { requesters[target].requestFocus() }
                }
            }
        }
        // Nothing there: stay put instead of jumping somewhere else.
        true
    }
