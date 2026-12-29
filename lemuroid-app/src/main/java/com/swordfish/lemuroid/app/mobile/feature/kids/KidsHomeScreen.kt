package com.swordfish.lemuroid.app.mobile.feature.kids

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.swordfish.lemuroid.R
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.composed
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.nativeKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.text.style.TextOverflow
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelBlack
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelFont
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelGrey
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelIcon
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelIcons
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelKidsCart
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelWhite
import kotlinx.coroutines.delay
import com.swordfish.lemuroid.app.shared.KidsMode
import com.swordfish.lemuroid.lib.library.db.RetrogradeDatabase
import com.swordfish.lemuroid.lib.library.db.entity.Game
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val KIDS_ACCENT = Color(0xFFC5E63A)
private const val UNLOCK_HOLD_MILLIS = 3_000

/**
 * Kids mode home (owner, 2026-12-20): only the games, in big tiles since 2026-12-29 (a carousel
 * before), always in Pixel, every game in a colour of its own ([KidsColors]). Nothing else. A
 * grown-up holds the top-right corner for 3 s and answers a question to get the full app back.
 */
@Composable
fun KidsHomeScreen(
    retrogradeDb: RetrogradeDatabase,
    onPlay: (Game) -> Unit,
) {
    val context = LocalContext.current
    var games by remember { mutableStateOf<List<Game>?>(null) }
    var colors by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }
    LaunchedEffect(Unit) {
        val (found, painted) =
            withContext(Dispatchers.IO) {
                val all =
                    runCatching {
                        retrogradeDb.gameDao().selectAll().filter { it.systemId in KidsMode.SYSTEMS }
                    }.getOrDefault(emptyList())
                all to runCatching { KidsColors.forGames(context, all) }.getOrDefault(emptyMap())
            }
        colors = painted
        games = found
    }
    var asking by remember { mutableStateOf(false) }
    val hold = remember { Animatable(0f) }
    // Back does nothing here: the kids stay with their games.
    BackHandler {}

    Box(modifier = Modifier.fillMaxSize().background(PixelBlack).unlockCorner(hold) { asking = true }) {
        // Tabs: Home, Favorites, and Apps when Lemuroid Plus is the home screen and a grown-up
        // allowed some apps.
        val showApps =
            remember {
                com.swordfish.lemuroid.app.shared.launcher.HomeLauncher.isDefaultHome(context) &&
                    KidsMode.allowedApps(context).isNotEmpty()
            }
        var tab by remember { mutableIntStateOf(0) }
        Column(modifier = Modifier.fillMaxSize()) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                when (tab) {
                    2 -> com.swordfish.lemuroid.app.mobile.feature.apps.AppsScreen(onlyIds = KidsMode.allowedApps(context))
                    else -> {
                        val list = remember(games, tab) { games?.let { all -> if (tab == 1) all.filter { it.isFavorite } else all } }
                        when {
                            list == null -> Unit
                            list.isEmpty() ->
                                Text(
                                    text = stringResource(R.string.kids_empty),
                                    color = PixelGrey,
                                    fontFamily = PixelFont,
                                    fontSize = 18.sp,
                                )
                            else -> androidx.compose.runtime.key(tab) { KidsTiles(list, colors, onPlay) }
                        }
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterHorizontally),
            ) {
                KidsTab(PixelIcons.HOME, R.string.title_home, tab == 0) { tab = 0 }
                KidsTab(PixelIcons.FAVORITES, R.string.favorites, tab == 1) { tab = 1 }
                if (showApps) KidsTab(PixelIcons.APPS, R.string.title_apps, tab == 2) { tab = 2 }
            }
        }

        UnlockRing(modifier = Modifier.align(Alignment.TopEnd), progress = hold)

        if (asking) {
            GrownUpQuestion(
                onRight = {
                    asking = false
                    KidsMode.set(context, false)
                },
                onClose = { asking = false },
            )
        }
    }
}

/** Four across on wide screens (RP5), three on squarer ones, two on a phone held upright; two whole rows where they fit. */
@Composable
private fun KidsTiles(
    games: List<Game>,
    colors: Map<String, Int>,
    onPlay: (Game) -> Unit,
) {
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        delay(120)
        runCatching { first.requestFocus() }
    }
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val shape = maxWidth / maxHeight
        val columns = if (shape >= 1.5f) 4 else if (shape >= 1f) 3 else 2
        val width = (maxWidth - 32.dp - 10.dp * (columns - 1)) / columns
        val height = if (columns == 2) width * 1.15f else ((maxHeight - 30.dp) / 2).coerceAtLeast(width * 0.85f)
        LazyVerticalGrid(
            modifier = Modifier.fillMaxSize(),
            columns = GridCells.Fixed(columns),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(games.size, key = { games[it].id }) { index ->
                val game = games[index]
                KidsTile(
                    modifier = Modifier.height(height).then(if (index == 0) Modifier.focusRequester(first) else Modifier),
                    game = game,
                    color = colors[KidsColors.key(game)],
                    onPlay = { onPlay(game) },
                )
            }
        }
    }
}

/** One game: its cartridge or disc and its name; white while the cursor is on it. */
@Composable
private fun KidsTile(
    modifier: Modifier,
    game: Game,
    color: Int?,
    onPlay: () -> Unit,
) {
    var chosen by remember { mutableStateOf(false) }
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(if (chosen) PixelWhite else PixelWhite.copy(alpha = 0.09f))
                .onFocusChanged { chosen = it.isFocused }
                .onPreviewKeyEvent { event ->
                    val key = event.nativeKeyEvent
                    val play = key.keyCode == android.view.KeyEvent.KEYCODE_BUTTON_A
                    if (play && key.action == android.view.KeyEvent.ACTION_DOWN && key.repeatCount == 0) onPlay()
                    play
                }
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onPlay)
                .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        PixelKidsCart(modifier = Modifier.weight(1f).fillMaxWidth(), game = game, color = color, animate = chosen)
        Box(modifier = Modifier.fillMaxWidth().height(42.dp), contentAlignment = Alignment.Center) {
            Text(
                text = game.displayName(),
                color = if (chosen) PixelBlack else PixelWhite,
                fontFamily = PixelFont,
                fontSize = 15.sp,
                lineHeight = 19.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/**
 * A big tab, like the library's: white when chosen; with a controller only while the cursor is on
 * it, else an outline, so there's never a second white spot next to the chosen game.
 */
@Composable
private fun KidsTab(
    icon: List<String>,
    title: Int,
    selected: Boolean,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val gamepad = com.swordfish.lemuroid.app.mobile.feature.buttonmapping.rememberHasGamepad()
    val solid = if (gamepad) focused else selected
    val color = if (solid) PixelBlack else if (selected) PixelWhite else PixelGrey
    Row(
        modifier =
            Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(if (solid) PixelWhite else Color.Transparent)
                .border(2.dp, if (selected && !solid) PixelGrey else Color.Transparent, RoundedCornerShape(8.dp))
                .onFocusChanged { focused = it.isFocused }
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
                .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PixelIcon(icon, color, 26.dp)
        if (selected) {
            Text(
                modifier = Modifier.padding(start = 10.dp),
                text = stringResource(title),
                color = color,
                fontFamily = PixelFont,
                fontSize = 18.sp,
                maxLines = 1,
            )
        }
    }
}

/**
 * Holding the top-right corner for 3 s asks the grown-ups' question; letting go early or moving
 * away starts over. It only watches: a short tap there still reaches the game under it, and a full
 * hold doesn't start that game when the finger comes up.
 */
private fun Modifier.unlockCorner(
    progress: Animatable<Float, androidx.compose.animation.core.AnimationVector1D>,
    onUnlockAsked: () -> Unit,
): Modifier =
    composed {
        val scope = rememberCoroutineScope()
        pointerInput(Unit) {
            val corner = 110.dp.toPx()

            fun inside(position: Offset) = position.x >= size.width - corner && position.y <= corner
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                if (!inside(down.position)) return@awaitEachGesture
                var held = false
                val job =
                    scope.launch {
                        progress.snapTo(0f)
                        progress.animateTo(1f, tween(UNLOCK_HOLD_MILLIS, easing = LinearEasing))
                        held = true
                        onUnlockAsked()
                        progress.snapTo(0f)
                    }
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    if (held) event.changes.forEach { it.consume() }
                    if (event.changes.none { it.pressed }) break
                    if (!held && event.changes.any { !inside(it.position) }) break
                }
                job.cancel()
                scope.launch { progress.snapTo(0f) }
            }
        }
    }

/** The ring that fills while the corner is held. */
@Composable
private fun UnlockRing(
    modifier: Modifier,
    progress: Animatable<Float, androidx.compose.animation.core.AnimationVector1D>,
) {
    if (progress.value <= 0f) return
    Box(modifier = modifier.size(110.dp), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.size(56.dp)) {
            val stroke = 6.dp.toPx()
            drawCircle(Color.Black.copy(alpha = 0.6f))
            drawArc(
                color = KIDS_ACCENT,
                startAngle = -90f,
                sweepAngle = 360f * progress.value,
                useCenter = false,
                topLeft = Offset(stroke / 2, stroke / 2),
                size = Size(size.width - stroke, size.height - stroke),
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
        }
    }
}

/** A multiplication only a grown-up answers quickly; three choices, a wrong one closes the card. */
@Composable
private fun GrownUpQuestion(
    onRight: () -> Unit,
    onClose: () -> Unit,
) {
    val question =
        remember {
            val a = (6..9).random()
            val b = (6..9).random()
            val right = a * b
            val choices = listOf(right, right - a, right + b).shuffled()
            Triple(a, b, choices to right)
        }
    val (a, b, pair) = question
    val (choices, right) = pair
    BackHandler { onClose() }
    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.7f))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onClose() },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier =
                Modifier
                    .widthIn(max = 420.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFF0A0C0E))
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                    .padding(horizontal = 24.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = stringResource(R.string.kids_grownups).uppercase(),
                color = Color(0xFF9AA4AD),
                fontSize = 11.sp,
                letterSpacing = 1.2.sp,
            )
            Text(
                modifier = Modifier.padding(top = 6.dp),
                text = stringResource(R.string.kids_question, a, b),
                color = Color.White,
                fontSize = 24.sp,
                fontWeight = FontWeight.ExtraBold,
            )
            Row(
                modifier = Modifier.padding(top = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                choices.forEach { value ->
                    Box(
                        modifier =
                            Modifier
                                .size(width = 96.dp, height = 58.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .border(1.5.dp, Color.White.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                                .clickable { if (value == right) onRight() else onClose() },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(value.toString(), color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Text(
                modifier = Modifier.padding(top = 14.dp),
                text = stringResource(R.string.kids_unlock_hint),
                color = Color.White.copy(alpha = 0.7f),
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
            )
            Text(
                modifier = Modifier.padding(top = 10.dp).clickable { onClose() }.padding(6.dp),
                text = stringResource(R.string.kids_cancel),
                color = KIDS_ACCENT,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}
