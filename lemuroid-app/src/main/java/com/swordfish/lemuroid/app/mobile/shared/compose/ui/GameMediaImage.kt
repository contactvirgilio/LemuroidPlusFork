package com.swordfish.lemuroid.app.mobile.shared.compose.ui

import android.content.Context
import android.content.SharedPreferences
import androidx.annotation.DrawableRes
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.swordfish.lemuroid.R
import com.swordfish.lemuroid.app.shared.game.CpsSets
import com.swordfish.lemuroid.app.shared.game.NeoGeoSets
import com.swordfish.lemuroid.lib.library.SystemID
import com.swordfish.lemuroid.lib.library.db.entity.Game
import com.swordfish.lemuroid.lib.preferences.SharedPreferencesHelper

/**
 * "Cartridge view": instead of a colored tile, each game is drawn as a picture of its system's
 * media (cartridge, disc, arcade board...). The game's name stays under it, like on any tile.
 */
object MediaViewSetting {
    const val KEY = "pref_key_media_view"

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
        // Kept in a field: preferences only hold listeners weakly.
        listener = created
        preferences.registerOnSharedPreferenceChangeListener(created)
    }

    fun set(
        context: Context,
        value: Boolean,
    ) {
        ensureWatching(context)
        enabled = value
        SharedPreferencesHelper.getSharedPreferences(context.applicationContext)
            .edit().putBoolean(KEY, value).apply()
    }
}

@Composable
fun rememberMediaView(): Boolean {
    val context = LocalContext.current
    remember { MediaViewSetting.ensureWatching(context) }
    return MediaViewSetting.enabled
}

private class Media(
    @DrawableRes val res: Int,
    @DrawableRes val label: Int? = null,
    /** Cartridges with a plastic shell and discs can be painted; boards and see-through shells can't. */
    val recolor: Boolean = false,
    /** A disc in a jewel case: the disc ring is painted (owner, 2026-12-03). */
    val disc: Boolean = false,
    /** Arcade (owner, 2026-12-22): ArcadeAreas.STRIPES (CPS label stripes) or BOARD (JAMMA board). */
    val arcade: Int = ArcadeAreas.NONE,
) {
    /** The finishes this media can take. */
    val finishes: List<CartridgeFinish>
        get() =
            when {
                disc -> CartridgeFinish.forDiscs
                else -> CartridgeFinish.forCartridges
            }
}

private val DEFAULT_MEDIA = Media(R.drawable.media_a2600, R.drawable.media_a2600_label, true)

private fun mediaFor(game: Game): Media {
    val system =
        SystemID.values().firstOrNull { it.dbname == game.systemId }
            ?: return DEFAULT_MEDIA
    return when (system) {
        SystemID.NES -> Media(R.drawable.media_nes, R.drawable.media_nes_label, true)
        SystemID.SNES -> Media(R.drawable.media_snes, R.drawable.media_snes_label, true)
        SystemID.GENESIS -> Media(R.drawable.media_genesis, R.drawable.media_genesis_label, true)
        SystemID.GB -> Media(R.drawable.media_gb, R.drawable.media_gb_label, true)
        SystemID.GBC -> Media(R.drawable.media_gbc, R.drawable.media_gbc_label, true)
        SystemID.GBA -> Media(R.drawable.media_gba, R.drawable.media_gba_label, true)
        SystemID.N64 -> Media(R.drawable.media_n64, R.drawable.media_n64_label, true)
        SystemID.SMS -> Media(R.drawable.media_sms, null, true)
        SystemID.PSP -> Media(R.drawable.media_psp)
        SystemID.NDS -> Media(R.drawable.media_nds, R.drawable.media_nds_label, true)
        SystemID.GG -> Media(R.drawable.media_gg, R.drawable.media_gg_label, true)
        SystemID.ATARI2600 -> DEFAULT_MEDIA
        SystemID.PSX -> Media(R.drawable.media_psx, recolor = true, disc = true)
        // Its own picture with the blue disc already in it, not recoloured each time (owner, 2026-12-27).
        SystemID.PS2 -> Media(R.drawable.media_ps2, recolor = true, disc = true)
        SystemID.GC -> Media(R.drawable.media_gc, recolor = true, disc = true)
        SystemID.PC_ENGINE -> Media(R.drawable.media_pce, R.drawable.media_pce_label, true)
        SystemID.LYNX -> Media(R.drawable.media_lynx, R.drawable.media_lynx_label, true)
        SystemID.ATARI7800 -> Media(R.drawable.media_a7800, R.drawable.media_a7800_label, true)
        SystemID.SEGACD -> Media(R.drawable.media_segacd, recolor = true, disc = true)
        SystemID.NGP -> Media(R.drawable.media_ngp, R.drawable.media_ngp_label, true)
        SystemID.NGC -> Media(R.drawable.media_ngc, R.drawable.media_ngc_label, true)
        SystemID.WS -> Media(R.drawable.media_ws, R.drawable.media_ws_label, true)
        SystemID.WSC -> Media(R.drawable.media_wsc, R.drawable.media_wsc_label, true)
        SystemID.DOS -> Media(R.drawable.media_dos, R.drawable.media_dos_label, true)
        SystemID.NINTENDO_3DS -> Media(R.drawable.media_3ds)
        SystemID.FBNEO, SystemID.MAME2003PLUS ->
            when {
                NeoGeoSets.isNeoGeo(game.fileName) ->
                    Media(R.drawable.media_neogeo, R.drawable.media_neogeo_label, true)
                else ->
                    when (CpsSets.generation(game.fileName)) {
                        1 -> Media(R.drawable.media_cps1, recolor = true, arcade = ArcadeAreas.STRIPES)
                        2 -> Media(R.drawable.media_cps2, recolor = true, arcade = ArcadeAreas.STRIPES)
                        3 -> Media(R.drawable.media_cps3, recolor = true, arcade = ArcadeAreas.STRIPES)
                        else -> Media(R.drawable.media_arcade, recolor = true, arcade = ArcadeAreas.BOARD)
                    }
            }
    }
}

/** Whether this game's cartridge (or disc) can be given a color. */
fun isCartridgeColorable(game: Game): Boolean = mediaFor(game).recolor

/** The finishes this game's cartridge or disc can take. */
fun finishesFor(game: Game): List<CartridgeFinish> = mediaFor(game).finishes

/** Whether this game's media is a disc (its color menu says "Disc color" and offers disc finishes). */
fun isDiscMedia(game: Game): Boolean = mediaFor(game).disc

/** The plain picture of the game's media (the Pixel style pixelizes it). */
@DrawableRes
fun mediaResFor(game: Game): Int =
    mediaFor(game).res.let {
        // Pixel's black-and-white 80 px disc stays as it was: from the silver disc, not the blue
        // one (which would come out darker grey).
        if (it == R.drawable.media_ps2) R.drawable.media_psx else it
    }

/** The game's own media picture, which also names its pixel art one ([PixelArtCarts]). */
@DrawableRes
internal fun mediaArtResFor(game: Game): Int = mediaFor(game).res

/** Which arcade part takes the colour (ArcadeAreas), if any. */
fun mediaArcadeFor(game: Game): Int = mediaFor(game).arcade

/** The label area of the game's cartridge picture, if it has one (Pixel colours it). */
fun mediaLabelResFor(game: Game): Int? = mediaFor(game).label

@Composable
fun GameMediaImage(
    modifier: Modifier = Modifier,
    game: Game,
) {
    GameMediaImage(modifier = modifier, game = game, style = rememberCartridgeStyle(game))
}

/** The disc's own look per system: PS1 pearl black, PS2 blue-purple, others silver (owner, 2026-12-18). */
private fun discLookFor(game: Game): DiscLook =
    when (game.systemId) {
        // PS1 back to the original disc (owner, 2026-12-19); PS2 keeps its blue.
        SystemID.PSX.dbname -> DiscLook.SILVER
        // PS2: media_ps2 already has the blue disc.
        SystemID.PS2.dbname -> DiscLook.SILVER
        else -> DiscLook.SILVER
    }

/** The game's media drawn in [style] (null = the original picture). */
@Composable
fun GameMediaImage(
    modifier: Modifier = Modifier,
    game: Game,
    style: CartridgeStyle?,
) {
    val media = remember(game.systemId, game.fileName) { mediaFor(game) }
    // Arcade (owner, 2026-12-22): CPS stripes filled with the colour like a paint bucket (bone white
    // when none is picked, a test), the JAMMA board tinted.
    if (media.arcade != ArcadeAreas.NONE) {
        val context = LocalContext.current
        val image =
            rememberPainted(media.res, style, peek = { CartridgeRecolor.peekArcade(media.res, media.arcade, style) }) {
                CartridgeRecolor.arcade(context, media.res, media.arcade, style)
            } ?: return PlainMedia(modifier, media.res, game)
        Image(bitmap = image, contentDescription = game.displayName(), modifier = modifier, contentScale = ContentScale.Fit)
        return
    }
    // Discs: the disc keeps its system's look, a chosen colour tints only the case.
    if (media.disc) {
        val look = discLookFor(game)
        if (look != DiscLook.SILVER || style != null) {
            val context = LocalContext.current
            val image =
                rememberPainted(media.res, look, style, peek = { CartridgeRecolor.peekDisc(media.res, look, style) }) {
                    CartridgeRecolor.disc(context, media.res, look, style)
                } ?: return PlainMedia(modifier, media.res, game)
            if (style?.finish == CartridgeFinish.SPARKLY) {
                // The sparkly sweep crosses the spine card too, like a cart label (owner, 2026-12-22).
                DiscSpineSweep(modifier, image, media.res, game.displayName())
            } else {
                Image(bitmap = image, contentDescription = game.displayName(), modifier = modifier, contentScale = ContentScale.Fit)
            }
            return
        }
    }
    if (style == null || !media.recolor) {
        Image(
            painter = painterResource(media.res),
            contentDescription = game.displayName(),
            modifier = modifier,
            contentScale = ContentScale.Fit,
        )
        return
    }

    val context = LocalContext.current
    // Test (2026-11-20): no blank label; the whole cart, label area included, takes the colour.
    // A finish this media can't take (discs: colour only; carts: plain or sparkly) is drawn plain (owner, 2026-12-03).
    val shown = if (style.finish in media.finishes) style else style.copy(finish = media.finishes.first())
    // Owner, 2026-12-22 (final): only the label takes the colour (media without a label: whole shell).
    val painted =
        rememberPainted(media.res, shown, peek = { CartridgeRecolor.peekShell(media.res, media.label, shown, media.disc) }) {
            CartridgeRecolor.shell(context, media.res, media.label, shown, media.disc)
        } ?: return PlainMedia(modifier, media.res, game)
    val finish = shown.finish
    val color = CartridgePalette.colors[shown.color]
    // Moving finishes: one looping phase 0..1, its length set by the finish.
    val cycle =
        when (finish) {
            CartridgeFinish.SPARKLY -> 7000
            CartridgeFinish.METALLIC -> 3200
            CartridgeFinish.PEARL -> 8000
            CartridgeFinish.GLOW -> 2600
            CartridgeFinish.RAINBOW -> 9000
            else -> 0
        }
    val phase: State<Float>? =
        if (cycle > 0) {
            rememberMotionPhase(cycle, "finish")
        } else {
            null
        }

    Canvas(modifier = modifier.graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)) {
        val image = painted.image
        // Glowing media is drawn a little smaller so the glow fits around it.
        val fit = if (finish == CartridgeFinish.GLOW) 0.86f else 1f
        val scale = minOf(size.width / image.width, size.height / image.height) * fit
        val dw = (image.width * scale).toInt()
        val dh = (image.height * scale).toInt()
        val dx = ((size.width - dw) / 2f).toInt()
        val dy = ((size.height - dh) / 2f).toInt()
        val offset = IntOffset(dx, dy)
        val dst = IntSize(dw, dh)
        val left = dx.toFloat()
        val top = dy.toFloat()
        val p = phase?.value ?: 0f

        if (finish == CartridgeFinish.GLOW) {
            // Soft halo in the colour behind the painted part, breathing in and out.
            val breathe = 0.55f + 0.45f * (0.5f - 0.5f * kotlin.math.cos(p * 2f * Math.PI.toFloat()))
            listOf(1.10f to 0.10f, 1.06f to 0.18f, 1.03f to 0.28f).forEach { (grow, alpha) ->
                val gw = (dw * grow).toInt()
                val gh = (dh * grow).toInt()
                drawImage(
                    painted.mask,
                    dstOffset = IntOffset(dx - (gw - dw) / 2, dy - (gh - dh) / 2),
                    dstSize = IntSize(gw, gh),
                    alpha = alpha * breathe,
                    colorFilter = ColorFilter.tint(lerp(color, Color.White, 0.25f), BlendMode.SrcIn),
                    filterQuality = FilterQuality.High,
                )
            }
        }

        drawImage(image, dstOffset = offset, dstSize = dst, filterQuality = FilterQuality.High)

        // Light effects are drawn only on the painted part, through its mask.
        fun onPainted(effect: androidx.compose.ui.graphics.drawscope.DrawScope.() -> Unit) {
            drawIntoCanvas { it.saveLayer(Rect(left, top, left + dw, top + dh), Paint()) }
            drawImage(painted.mask, dstOffset = offset, dstSize = dst, filterQuality = FilterQuality.High)
            effect()
            drawIntoCanvas { it.restore() }
        }

        when (finish) {
            CartridgeFinish.SPARKLY -> {
                // A soft band of light drifts slowly across the shell.
                val band = dw * 0.55f
                val x = left + (-band + (dw + band * 2f) * p)
                onPainted {
                    drawRect(
                        brush =
                            Brush.linearGradient(
                                colors = listOf(Color.Transparent, Color.White.copy(alpha = 0.35f), Color.Transparent),
                                start = Offset(x, top),
                                end = Offset(x + band, top + band * 0.6f),
                            ),
                        topLeft = Offset(left, top),
                        size = Size(dw.toFloat(), dh.toFloat()),
                        blendMode = BlendMode.SrcIn,
                    )
                }
            }
            CartridgeFinish.METALLIC -> {
                // A narrow bright streak sweeps across, then a pause.
                val sweep = (p / 0.6f).coerceAtMost(1f)
                val band = dw * 0.22f
                val x = left + (-band * 2f + (dw + band * 3f) * sweep)
                onPainted {
                    drawRect(
                        brush =
                            Brush.linearGradient(
                                colors = listOf(Color.Transparent, Color.White.copy(alpha = 0.55f), Color.Transparent),
                                start = Offset(x, top),
                                end = Offset(x + band, top + band * 0.5f),
                            ),
                        topLeft = Offset(left, top),
                        size = Size(dw.toFloat(), dh.toFloat()),
                        blendMode = BlendMode.SrcIn,
                    )
                }
            }
            CartridgeFinish.PEARL -> {
                // A wide pastel sheen (pink, white, light blue) drifts slowly back and forth.
                val swing = 0.5f - 0.5f * kotlin.math.cos(p * 2f * Math.PI.toFloat())
                val band = dw * 1.2f
                val x = left - band * 0.6f + dw * 0.6f * swing
                onPainted {
                    drawRect(
                        brush =
                            Brush.linearGradient(
                                colors =
                                    listOf(
                                        Color.Transparent,
                                        Color(0xFFFFC8E6).copy(alpha = 0.30f),
                                        Color.White.copy(alpha = 0.32f),
                                        Color(0xFFC8E6FF).copy(alpha = 0.30f),
                                        Color.Transparent,
                                    ),
                                start = Offset(x, top),
                                end = Offset(x + band, top + band * 0.7f),
                            ),
                        topLeft = Offset(left, top),
                        size = Size(dw.toFloat(), dh.toFloat()),
                        blendMode = BlendMode.SrcIn,
                    )
                }
            }
            CartridgeFinish.RAINBOW -> {
                // The CD rainbow: two soft colour fans turning slowly around the centre.
                val center =
                    if (media.disc) {
                        Offset(left + dw * (398f / 720f), top + dw * (315f / 720f))
                    } else {
                        Offset(left + dw / 2f, top + dh / 2f)
                    }
                val clear = Color.Transparent
                val fan = listOf(0xFFFF6B6B, 0xFFFFE066, 0xFF6BFF9A, 0xFF6BC8FF, 0xFFC86BFF).map { Color(it).copy(alpha = 0.38f) }
                onPainted {
                    rotate(degrees = p * 360f, pivot = center) {
                        drawRect(
                            brush = Brush.sweepGradient(listOf(clear) + fan + listOf(clear, clear) + fan + listOf(clear, clear), center),
                            topLeft = Offset(center.x - dw, center.y - dw),
                            size = Size(dw * 2f, dw * 2f),
                            blendMode = BlendMode.SrcIn,
                        )
                    }
                }
            }
            else -> Unit
        }
    }
}

/** True where a cart takes the place of another (Pixel's preview): their moving finishes run on one clock. */
internal val LocalSharedMotion = androidx.compose.runtime.staticCompositionLocalOf { false }

/** A looping 0..1 for a moving finish: from its own start, or by the clock with [LocalSharedMotion]. */
@Composable
internal fun rememberMotionPhase(
    cycleMillis: Int,
    label: String,
): State<Float> {
    if (LocalSharedMotion.current) {
        fun at(millis: Long) = (millis % cycleMillis) / cycleMillis.toFloat()
        return androidx.compose.runtime.produceState(at(android.os.SystemClock.uptimeMillis()), cycleMillis) {
            while (true) {
                androidx.compose.animation.core.withInfiniteAnimationFrameMillis { value = at(it) }
            }
        }
    }
    return rememberInfiniteTransition(label = label).animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(durationMillis = cycleMillis, easing = LinearEasing), RepeatMode.Restart),
        label = label + "Phase",
    )
}

/** A disc case with the Sparkly light band drifting across its spine card (same band and pace as on carts). */
@Composable
private fun DiscSpineSweep(
    modifier: Modifier,
    image: ImageBitmap,
    res: Int,
    description: String,
) {
    val context = LocalContext.current
    val mask =
        remember(res) {
            PixelCarts.regularMask(context, res, null, true)?.asImageBitmap()
        }
    val phase = rememberMotionPhase(7000, "spine")
    Canvas(modifier = modifier.graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)) {
        val scale = minOf(size.width / image.width, size.height / image.height)
        val dw = (image.width * scale).toInt()
        val dh = (image.height * scale).toInt()
        val dx = ((size.width - dw) / 2f).toInt()
        val dy = ((size.height - dh) / 2f).toInt()
        val offset = IntOffset(dx, dy)
        val dst = IntSize(dw, dh)
        drawImage(image, dstOffset = offset, dstSize = dst, filterQuality = FilterQuality.High)
        if (mask == null) return@Canvas
        val left = dx.toFloat()
        val top = dy.toFloat()
        val band = dw * 0.55f
        val x = left + (-band + (dw + band * 2f) * phase.value)
        drawIntoCanvas { it.saveLayer(Rect(left, top, left + dw, top + dh), Paint()) }
        drawImage(mask, dstOffset = offset, dstSize = dst, filterQuality = FilterQuality.High)
        drawRect(
            brush =
                Brush.linearGradient(
                    colors = listOf(Color.Transparent, Color.White.copy(alpha = 0.35f), Color.Transparent),
                    start = Offset(x, top),
                    end = Offset(x + band, top + band * 0.6f),
                ),
            topLeft = Offset(left, top),
            size = Size(dw.toFloat(), dh.toFloat()),
            blendMode = BlendMode.SrcIn,
        )
        drawIntoCanvas { it.restore() }
    }
}

/**
 * A painted picture, painted off the main thread (owner, 2026-12-26: scrolling stuttered while
 * each new colour was painted). One already painted shows at once. Otherwise the previous picture
 * stays until the new one is ready (owner, 2026-12-27: PS2 discs flashed their plain colour on
 * every change); null only the very first time.
 */
@Composable
internal fun <T : Any> rememberPainted(
    vararg keys: Any?,
    peek: () -> T?,
    paint: () -> T,
): T? {
    // Kept only while the picture itself (the first key, its drawable) stays the same: a colour
    // change keeps the old colour until the new one is ready, but moving to another game's picture
    // (the Pixel preview) never shows the previous game's cart (check code, 2026-12-27).
    val last = remember(keys.firstOrNull()) { androidx.compose.runtime.mutableStateOf<T?>(null) }
    val ready = remember(*keys) { peek() }
    androidx.compose.runtime.LaunchedEffect(*keys) {
        if (ready != null) {
            last.value = ready
        } else {
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { runCatching { paint() }.getOrNull() }
                ?.let { last.value = it }
        }
    }
    return ready ?: last.value
}

/** Keeps the picture's place, invisible, the first time its colour is being painted. */
@Composable
private fun PlainMedia(
    modifier: Modifier,
    res: Int,
    game: Game,
) {
    Image(
        painter = painterResource(res),
        contentDescription = game.displayName(),
        modifier = modifier,
        contentScale = ContentScale.Fit,
        alpha = 0f,
    )
}

/**
 * Paints [game]'s media in [style] ahead, off the main thread, exactly as [GameMediaImage] would
 * draw it, so it shows at once when it comes on screen (Pixel, owner 2026-12-28: more fluid).
 */
internal fun prefetchMedia(
    context: android.content.Context,
    game: Game,
    style: CartridgeStyle?,
) {
    val media = mediaFor(game)
    when {
        media.arcade != ArcadeAreas.NONE -> CartridgeRecolor.arcade(context, media.res, media.arcade, style)
        media.disc && (discLookFor(game) != DiscLook.SILVER || style != null) -> CartridgeRecolor.disc(context, media.res, discLookFor(game), style)
        style != null && media.recolor -> {
            val shown = if (style.finish in media.finishes) style else style.copy(finish = media.finishes.first())
            CartridgeRecolor.shell(context, media.res, media.label, shown, media.disc)
        }
    }
}
