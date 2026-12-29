package com.swordfish.lemuroid.app.mobile.shared.compose.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.swordfish.lemuroid.app.mobile.feature.main.MainNavigationRoutes
import com.swordfish.lemuroid.app.mobile.feature.main.MainRoute
import com.swordfish.lemuroid.app.shared.ui.CenterCards
import kotlinx.coroutines.delay

/*
 * The Pixel theme's movements (owner's mock, 2026-12-28). All short, and none of them holds up a
 * button press: the choice changes at once, only the drawing catches up.
 */

/** The white bar behind the chosen row: one bar for the list, gliding from row to row. */
internal class PixelBar {
    var index by mutableIntStateOf(-1)

    /** What the bar is on, when the list knows. */
    var on: Any? = null

    /** How far (px) the bar still is from its row. */
    val glide = Animatable(0f)
}

@Composable
internal fun rememberPixelBar(
    state: LazyListState,
    selected: Int,
    // The chosen game: when the list is put in another order, the bar goes along with it at once.
    // It glided there from the old row, over other games' names (owner's recording, 2026-12-29).
    on: Any? = null,
): PixelBar {
    val bar = remember { PixelBar() }
    val moved = on != null && on == bar.on && bar.index != selected
    androidx.compose.runtime.SideEffect {
        if (moved) bar.index = selected
        bar.on = on
    }
    LaunchedEffect(selected) {
        if (bar.index == selected) {
            bar.glide.snapTo(0f)
            return@LaunchedEffect
        }
        val rows = state.layoutInfo.visibleItemsInfo
        val from = rows.firstOrNull { it.index == bar.index }
        val to = rows.firstOrNull { it.index == selected }
        // Off screen either way: nothing to glide from.
        bar.glide.snapTo(if (from != null && to != null) from.offset + bar.glide.value - to.offset else 0f)
        bar.index = selected
        bar.glide.animateTo(0f, tween(110, easing = LinearOutSlowInEasing))
    }
    return bar
}

/** Draws [bar] behind the list's rows, following them while the list scrolls. */
internal fun Modifier.pixelBar(
    state: LazyListState,
    bar: PixelBar,
    visible: State<Boolean>,
): Modifier =
    this.clipToBounds().drawBehind {
        if (!visible.value) return@drawBehind
        val layout = state.layoutInfo
        val row = layout.visibleItemsInfo.firstOrNull { it.index == bar.index } ?: return@drawBehind
        val side = 12.dp.toPx()
        val gap = 2.dp.toPx()
        drawRoundRect(
            color = PixelWhite,
            topLeft = Offset(side, row.offset - layout.viewportStartOffset + bar.glide.value + gap),
            size = Size(size.width - side * 2, row.size - gap * 2),
            cornerRadius = CornerRadius(6.dp.toPx()),
        )
    }

/** The favourite heart: pops in when the game becomes a favourite, shrinks away when it stops being one. */
@Composable
internal fun PixelHeartPop(
    gameId: Int,
    favorite: Boolean,
    color: Color,
) {
    val scale = remember(gameId) { Animatable(if (favorite) 1f else 0f) }
    LaunchedEffect(gameId, favorite) {
        if (favorite && scale.value < 1f) {
            scale.animateTo(
                1f,
                keyframes {
                    durationMillis = 300
                    0.5f at 40
                    1.6f at 130
                    1.15f at 220
                },
            )
        } else if (!favorite && scale.value > 0f) {
            scale.animateTo(0f, tween(100))
        }
    }
    val shown by remember(gameId) { androidx.compose.runtime.derivedStateOf { scale.value > 0f } }
    if (!favorite && !shown) return
    Box(
        modifier =
            Modifier.graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
            },
    ) { PixelHeart(color) }
}

/**
 * Small games open so fast that they covered the cartridge halfway through its drop. The start waits
 * for what's left of the animation (owner, 2026-12-29); getting the game ready counts towards it.
 * Hiding the game behind the library while it loaded didn't hold on the phone.
 */
internal object PixelGameStart {
    /** The drop and a disc's spin-up take 500 ms; the game's own fade in covers the last of it. */
    private const val PLAY_MILLIS = 450L

    @Volatile
    private var until = 0L

    /** An animation of [millis] just started. */
    fun played(millis: Long = PLAY_MILLIS) {
        until = android.os.SystemClock.uptimeMillis() + millis
    }

    /** What's left of the animation, 0 when none was just started. */
    fun remaining(): Long = (until - android.os.SystemClock.uptimeMillis()).coerceIn(0L, 2_000L)
}

/**
 * The cart going in when a game starts: a small lift, then down out of its place (a share of its
 * height, 1 = gone). It's back in place when you return, or at once when the game can't start
 * and a card says why. [launches] counts the starts.
 */
@Composable
internal fun rememberPixelCartDrop(
    launches: Int,
    // Discs spin instead (rememberPixelDiscSpin).
    enabled: Boolean,
): Animatable<Float, androidx.compose.animation.core.AnimationVector1D> {
    val drop = remember { Animatable(0f) }
    val drops by androidx.compose.runtime.rememberUpdatedState(enabled)
    // Starts already played when this screen opens don't replay.
    val seen = remember { intArrayOf(launches) }
    LaunchedEffect(launches) {
        if (launches == seen[0]) {
            drop.snapTo(0f)
            return@LaunchedEffect
        }
        seen[0] = launches
        if (!drops) return@LaunchedEffect
        // 0.5 s in all, as long as a disc takes to spin up (owner, 2026-12-29).
        drop.animateTo(-0.05f, tween(115, easing = LinearOutSlowInEasing))
        drop.animateTo(1.05f, tween(385, easing = FastOutLinearInEasing))
        var waited = 0
        while (waited < 1000 && CenterCards.messages.value == null && CenterCards.choices.value == null) {
            delay(50)
            waited += 50
        }
        drop.animateTo(0f, tween(180, easing = LinearOutSlowInEasing))
    }
    return drop
}

/** Degrees per millisecond at full speed: two turns a second. */
private const val SPIN_SPEED = 0.72f
private const val SPIN_UP_MILLIS = 500f

/**
 * A disc spinning up in its case when its game starts (owner's pick A, 2026-12-29), until the game
 * covers it. If the game can't start, a card says why and the disc runs out to its place.
 */
@Composable
internal fun rememberPixelDiscSpin(
    launches: Int,
    enabled: Boolean,
    game: Int?,
): State<Float> {
    val degrees = remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    val spins by androidx.compose.runtime.rememberUpdatedState(enabled)
    val shown by androidx.compose.runtime.rememberUpdatedState(game)
    val seen = remember { intArrayOf(launches) }
    val covered = remember { booleanArrayOf(false) }
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    androidx.compose.runtime.DisposableEffect(lifecycle) {
        val observer =
            androidx.lifecycle.LifecycleEventObserver { _, event ->
                if (event == androidx.lifecycle.Lifecycle.Event.ON_STOP) covered[0] = true
            }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(launches) {
        degrees.floatValue = 0f
        if (launches == seen[0]) return@LaunchedEffect
        seen[0] = launches
        if (!spins || coroutineContext[androidx.compose.ui.MotionDurationScale]?.scaleFactor == 0f) return@LaunchedEffect
        covered[0] = false
        val started = shown
        var last = androidx.compose.runtime.withFrameNanos { it }
        var time = 0f
        // The limit is only for a start that neither opens nor says why.
        while (!covered[0] && shown == started && time < 15_000f) {
            if (CenterCards.messages.value != null || CenterCards.choices.value != null) break
            val now = androidx.compose.runtime.withFrameNanos { it }
            val passed = ((now - last) / 1_000_000f).coerceIn(0f, 50f)
            last = now
            time += passed
            degrees.floatValue = (degrees.floatValue + SPIN_SPEED * minOf(1f, time / SPIN_UP_MILLIS) * passed) % 360f
        }
        if (!covered[0] && shown == started) {
            androidx.compose.animation.core.animate(degrees.floatValue, 360f, animationSpec = tween(400, easing = LinearOutSlowInEasing)) { value, _ ->
                degrees.floatValue = value
            }
        }
        degrees.floatValue = 0f
    }
    return degrees
}

/** Screen changes: Pixel slides the new page a little from the side its tab is on; Lemuroid as before. */
object PixelPages {
    fun enter(
        pixel: Boolean,
        from: String?,
        to: String?,
    ): EnterTransition {
        if (!pixel) return fadeIn(tween(700))
        val step = if (place(to) >= place(from)) 1 else -1
        return fadeIn(tween(140)) + slideInHorizontally(tween(160, easing = LinearOutSlowInEasing)) { step * it / 10 }
    }

    fun exit(pixel: Boolean): ExitTransition = fadeOut(tween(if (pixel) 70 else 700))

    /** Tabs left to right, Settings last; inner pages just after their tab. */
    private fun place(route: String?): Int {
        val page = MainRoute.values().firstOrNull { it.route == route } ?: return 0
        val tab = MainNavigationRoutes.values().indexOfFirst { it.route == page.root }
        return (if (tab < 0) MainNavigationRoutes.values().size else tab) * 2 + (if (page.parent != null) 1 else 0)
    }
}

/**
 * Pixel dissolve: shows the content in square blocks that switch on in a fixed scattered order as
 * [progress] goes 0..1 ([appearing]), or the blocks not switched on yet (the picture it replaces).
 */
internal fun Modifier.pixelDissolve(
    appearing: Boolean,
    // How much wider than high the picture can be: no blocks beyond that.
    aspect: Float = CART_ASPECT,
    progress: () -> Float,
): Modifier =
    drawWithContent {
        val t = progress()
        if (t >= 1f) {
            if (appearing) drawContent()
            return@drawWithContent
        }
        val (block, left, columns, rows) = dissolveGrid(size, aspect)
        val path = androidx.compose.ui.graphics.Path()
        for (y in 0 until rows) {
            var x = 0
            while (x < columns) {
                if (dissolveOrder(x, y) >= t) {
                    x++
                    continue
                }
                val first = x
                while (x < columns && dissolveOrder(x, y) < t) x++
                path.addRect(
                    androidx.compose.ui.geometry.Rect(
                        (left + first * block).toFloat(),
                        (y * block).toFloat(),
                        (left + x * block).toFloat(),
                        ((y + 1) * block).toFloat(),
                    ),
                )
            }
        }
        val op = if (appearing) ClipOp.Intersect else ClipOp.Difference
        clipPath(path, op) { this@drawWithContent.drawContent() }
    }

/**
 * [pixelDissolve] for a whole page: same blocks, but the page is drawn once and the missing blocks
 * are wiped out of it. Cutting the page to hundreds of blocks on every frame was too slow at this
 * size (owner, 2026-12-28: choppy).
 */
internal fun Modifier.pixelPageBlocks(
    appearing: Boolean,
    progress: () -> Float,
): Modifier =
    this
        .graphicsLayer {
            compositingStrategy =
                if (progress() < 1f) {
                    androidx.compose.ui.graphics.CompositingStrategy.Offscreen
                } else {
                    androidx.compose.ui.graphics.CompositingStrategy.Auto
                }
        }
        .drawWithContent {
            val t = progress()
            if (t >= 1f) {
                if (appearing) drawContent()
                return@drawWithContent
            }
            drawContent()
            val (block, left, columns, rows) = dissolveGrid(size, Float.MAX_VALUE)
            fun missing(
                x: Int,
                y: Int,
            ) = (dissolveOrder(x, y) < t) != appearing
            for (y in 0 until rows) {
                var x = 0
                while (x < columns) {
                    if (!missing(x, y)) {
                        x++
                        continue
                    }
                    val first = x
                    while (x < columns && missing(x, y)) x++
                    drawRect(
                        color = Color.Black,
                        topLeft = Offset((left + first * block).toFloat(), (y * block).toFloat()),
                        size = Size(((x - first) * block).toFloat(), block.toFloat()),
                        blendMode = BlendMode.Clear,
                    )
                }
            }
        }
        // Its own layer, so the page isn't recorded again on each frame.
        .graphicsLayer { }

/** Carts and discs are at most about this much wider than high. */
private const val CART_ASPECT = 1.6f

/** Time for every block to switch on. */
internal const val DISSOLVE_MILLIS = 200

/** Where the progress ends: 1 is the last block switched, the rest is its light fading. */
internal const val DISSOLVE_END = 1.7f

private data class DissolveGrid(val block: Int, val left: Int, val columns: Int, val rows: Int)

/**
 * Whole screen pixels, so no seams between blocks. The picture sits in the middle, at most [aspect]
 * times as wide as high: no blocks beyond that.
 */
private fun dissolveGrid(
    size: Size,
    aspect: Float,
): DissolveGrid {
    val block = (minOf(size.width, size.height) / 22f).toInt().coerceAtLeast(4)
    val width = minOf(size.width, size.height * aspect)
    return DissolveGrid(
        block = block,
        left = ((size.width - width) / 2f).toInt(),
        columns = (width / block).toInt() + 1,
        rows = (size.height / block).toInt() + 1,
    )
}

/**
 * The light on each block just switched on by [pixelDissolve], fading again, only inside [mask]
 * (drawn like the picture: fitted and centred). Needs its own offscreen layer.
 */
internal fun DrawScope.drawDissolveLight(
    mask: ImageBitmap,
    progress: Float,
    // Screen pixels per mask pixel: fitted, or the pixel art's whole step.
    scale: Float = minOf(size.width / mask.width, size.height / mask.height),
) {
    if (progress <= 0f || progress >= DISSOLVE_END) return
    val area = IntSize((mask.width * scale).toInt(), (mask.height * scale).toInt())
    val at = IntOffset(((size.width - area.width) / 2f).toInt(), ((size.height - area.height) / 2f).toInt())
    val (block, left, columns, rows) = dissolveGrid(size, CART_ASPECT)
    for (y in 0 until rows) {
        for (x in 0 until columns) {
            val age = progress - dissolveOrder(x, y)
            if (age <= 0f) continue
            val alpha = 0.6f * (1f - age / (DISSOLVE_END - 1f))
            if (alpha <= 0f) continue
            drawRect(
                Color(0xFFFFFFFA).copy(alpha = alpha),
                Offset((left + x * block).toFloat(), (y * block).toFloat()),
                Size(block.toFloat(), block.toFloat()),
            )
        }
    }
    // DstIn clears only where it draws: the blocks outside the picture's own box go first.
    clipRect(
        left = at.x.toFloat(),
        top = at.y.toFloat(),
        right = (at.x + area.width).toFloat(),
        bottom = (at.y + area.height).toFloat(),
        clipOp = ClipOp.Difference,
    ) { drawRect(Color.Black, blendMode = BlendMode.Clear) }
    drawImage(
        mask,
        dstOffset = at,
        dstSize = area,
        blendMode = BlendMode.DstIn,
        filterQuality = if (scale >= 2f) androidx.compose.ui.graphics.FilterQuality.None else androidx.compose.ui.graphics.FilterQuality.Low,
    )
}

/** When a block switches on, 0..1: scattered, but always the same. */
private fun dissolveOrder(
    x: Int,
    y: Int,
): Float {
    var h = x * 374761393 + y * 668265263
    h = (h xor (h ushr 13)) * 1274126177
    return ((h xor (h ushr 16)) and 0xFFFF) / 65536f
}

/**
 * Shows [target], dissolving block by block from the one before it. [prepare] runs first, off the
 * main thread (painting the picture); the old one stays until it's done. The two may have any
 * outline, so the old one leaves block by block too.
 */
@Composable
internal fun <T> PixelDissolveBox(
    target: T,
    modifier: Modifier,
    prepare: (T) -> Unit,
    content: @Composable (shown: T, isFront: Boolean) -> Unit,
) {
    var front by remember { mutableStateOf(target) }
    // A list, as [T] itself may be null ("All systems").
    var back by remember { mutableStateOf<List<T>>(emptyList()) }
    val reveal = remember { Animatable(1f) }
    LaunchedEffect(target) {
        if (front != target) {
            withContext(Dispatchers.Default) { runCatching { prepare(target) } }
            reveal.snapTo(0f)
            back = listOf(front)
            front = target
        }
        reveal.animateTo(1f, tween(DISSOLVE_MILLIS, easing = LinearEasing))
        back = emptyList()
    }
    Box(modifier = modifier) {
        (back + listOf(front)).distinct().forEach { shown ->
            val isFront = shown == front
            // By what it shows, so its picture stays when it moves from front to back.
            key(shown) {
                Box(
                    modifier =
                        Modifier.fillMaxSize().pixelDissolve(appearing = isFront, aspect = Float.MAX_VALUE) { reveal.value },
                    contentAlignment = Alignment.Center,
                ) { content(shown, isFront) }
            }
        }
    }
}

/** How a tab's icon moves when its tab is chosen (owner's pick T2, 2026-12-28), or an in-game menu tile's. */
enum class PixelTabMove { HOP, BEAT, WIGGLE, CIRCLE, GROW, TURN, DROP, RISE, SPIN, LEAVE, FLASH }

private const val TAB_MOVE_MILLIS = 400

/** Plays [move] once each time [chosen] turns true (not when the bar first shows). */
@Composable
fun Modifier.pixelTabMove(
    move: PixelTabMove,
    chosen: Boolean,
    // FLASH only: what the camera fills with.
    color: Color = Color.White,
): Modifier {
    val time = remember { Animatable(1f) }
    val before = remember { booleanArrayOf(chosen) }
    LaunchedEffect(chosen) {
        val play = chosen && !before[0]
        before[0] = chosen
        if (play) {
            time.snapTo(0f)
            time.animateTo(1f, tween(TAB_MOVE_MILLIS, easing = LinearEasing))
        } else {
            time.snapTo(1f)
        }
    }
    if (move == PixelTabMove.FLASH) {
        return this.drawWithContent {
            drawContent()
            val t = time.value
            if ((t > 0.1f && t < 0.3f) || (t > 0.45f && t < 0.55f)) {
                // The camera's body, inside its outline: rows 7 to 19 of its 24-cell drawing.
                val cell = (size.width / PixelGameIcons.MENU_CELLS).roundToInt().coerceAtLeast(1)
                val left = ((size.width - cell * PixelGameIcons.MENU_CELLS) / 2f).roundToInt()
                drawRect(color, Offset((left + cell * 2).toFloat(), (left + cell * 7).toFloat()), Size(cell * 20f, cell * 13f))
            }
        }
    }
    if (move == PixelTabMove.GROW) {
        // Columns rise from the bottom, left to right.
        return this.drawWithContent {
            val t = time.value
            if (t >= 1f) {
                drawContent()
                return@drawWithContent
            }
            val cell = size.width / TAB_CELLS
            val path = androidx.compose.ui.graphics.Path()
            for (x in 0 until TAB_CELLS) {
                val shown = (t * 1.8f - x / TAB_CELLS.toFloat() * 0.6f).coerceIn(0f, 1f)
                val height = (TAB_CELLS * shown).roundToInt() * cell
                path.addRect(androidx.compose.ui.geometry.Rect(x * cell, size.height - height, (x + 1) * cell + 0.5f, size.height))
            }
            clipPath(path) { this@drawWithContent.drawContent() }
        }
    }
    return this.graphicsLayer {
        val t = time.value
        if (t >= 1f) return@graphicsLayer
        val cell = size.width / TAB_CELLS

        // Whole icon pixels at a time.
        fun cells(value: Float) = value.roundToInt() * cell
        val pi = PI.toFloat()
        when (move) {
            PixelTabMove.HOP ->
                translationY =
                    if (t < 0.5f) cells(-3f * sin(pi * t / 0.5f)) else if (t < 0.75f) cells(-1.2f * sin(pi * (t - 0.5f) / 0.25f)) else 0f
            PixelTabMove.BEAT -> {
                val scale = 1f + 0.28f * abs(sin(2f * pi * t)) * (1f - t * 0.4f)
                scaleX = scale
                scaleY = scale
            }
            PixelTabMove.WIGGLE -> translationX = cells(2f * sin(4f * pi * t) * (1f - t * 0.5f))
            PixelTabMove.CIRCLE -> {
                translationX = cells(2f * sin(2f * pi * t))
                translationY = cells(cos(2f * pi * t) * 2f - 2f)
            }
            // A quarter turn looks the same as none, so it ends where it began.
            PixelTabMove.TURN -> rotationZ = 90f * (1f - (1f - t) * (1f - t))
            PixelTabMove.SPIN -> rotationZ = 360f * (1f - (1f - t) * (1f - t))
            PixelTabMove.DROP -> translationY = cells(2f * sin(pi * minOf(1f, t / 0.6f)))
            PixelTabMove.RISE -> translationY = cells(-2f * sin(pi * minOf(1f, t / 0.6f)))
            PixelTabMove.LEAVE -> translationX = cells(2f * sin(pi * minOf(1f, t / 0.6f)))
            PixelTabMove.GROW, PixelTabMove.FLASH -> Unit
        }
    }
}

private const val TAB_CELLS = 14
