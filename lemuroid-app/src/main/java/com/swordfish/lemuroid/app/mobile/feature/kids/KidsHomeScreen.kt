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
import androidx.compose.foundation.gestures.waitForUpOrCancellation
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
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
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.GameCarousel
import com.swordfish.lemuroid.app.shared.KidsMode
import com.swordfish.lemuroid.lib.library.db.RetrogradeDatabase
import com.swordfish.lemuroid.lib.library.db.entity.Game
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val KIDS_ACCENT = Color(0xFFC5E63A)
private val KIDS_BACKGROUND = Color(0xFF131410)
private const val UNLOCK_HOLD_MILLIS = 3_000

/**
 * Kids mode home (owner, 2026-12-20): like opening "All systems", only the carousel (a bit bigger,
 * always cartridges and discs). Nothing else. A grown-up holds the top-right corner for 3 s and answers a question
 * to get the full app back.
 */
@Composable
fun KidsHomeScreen(
    retrogradeDb: RetrogradeDatabase,
    onPlay: (Game) -> Unit,
) {
    val context = LocalContext.current
    var games by remember { mutableStateOf<List<Game>?>(null) }
    LaunchedEffect(Unit) {
        games =
            withContext(Dispatchers.IO) {
                runCatching {
                    retrogradeDb.gameDao().selectAll().filter { it.systemId in KidsMode.SYSTEMS }
                }.getOrDefault(emptyList())
            }
    }
    var asking by remember { mutableStateOf(false) }
    // Back does nothing here: the kids stay in the carousel.
    BackHandler {}

    Box(modifier = Modifier.fillMaxSize().background(KIDS_BACKGROUND)) {
        // Like opening "All systems" (owner, 2026-12-20): only the carousel, no greeting or Play label.
        // Bottom bar: Home, Favorites, and Apps when Lemuroid Plus is the home screen and a grown-up
        // allowed some apps.
        val showApps =
            remember {
                com.swordfish.lemuroid.app.shared.launcher.HomeLauncher.isDefaultHome(context) &&
                    KidsMode.allowedApps(context).isNotEmpty()
            }
        var tab by remember { mutableStateOf(0) }
        Column(modifier = Modifier.fillMaxSize()) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                when (tab) {
                    2 -> com.swordfish.lemuroid.app.mobile.feature.apps.AppsScreen(onlyIds = KidsMode.allowedApps(context))
                    else -> {
                        val list = games?.let { all -> if (tab == 1) all.filter { it.isFavorite } else all }
                        when {
                            list == null -> Unit
                            list.isEmpty() ->
                                Text(
                                    text = stringResource(R.string.kids_empty),
                                    color = Color(0xFF969892),
                                    fontSize = 18.sp,
                                )
                            else ->
                                // Cartridges and discs whatever the game style; titles in light text.
                                androidx.compose.runtime.CompositionLocalProvider(
                                    com.swordfish.lemuroid.app.mobile.shared.compose.ui.LocalForceMediaView provides true,
                                    androidx.compose.material3.LocalContentColor provides Color(0xFFEEEEEA),
                                ) {
                                    androidx.compose.runtime.key(tab) {
                                        GameCarousel(
                                            modifier = Modifier.fillMaxSize().wrapContentHeight(),
                                            count = list.size,
                                            gameAt = { list.getOrNull(it) },
                                            key = { list.getOrNull(it)?.id ?: it },
                                            // The app's carousel, a bit bigger (owner, 2026-12-20).
                                            maxItemSize = 280.dp,
                                            onClick = onPlay,
                                            onLongClick = {},
                                        )
                                    }
                                }
                        }
                    }
                }
            }
            NavigationBar(modifier = Modifier.fillMaxWidth()) {
                val items =
                    buildList {
                        add(Triple(0, R.string.title_home, Icons.Filled.Home))
                        add(Triple(1, R.string.favorites, Icons.Filled.Favorite))
                        if (showApps) add(Triple(2, R.string.title_apps, Icons.Filled.Apps))
                    }
                items.forEach { (index, title, icon) ->
                    NavigationBarItem(
                        icon = { Icon(imageVector = icon, contentDescription = stringResource(title)) },
                        label = { Text(stringResource(title)) },
                        selected = tab == index,
                        onClick = { tab = index },
                    )
                }
            }
        }

        UnlockCorner(modifier = Modifier.align(Alignment.TopEnd), onUnlockAsked = { asking = true })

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

/** Hold for 3 s: a ring fills while held; letting go early resets it. */
@Composable
private fun UnlockCorner(
    modifier: Modifier,
    onUnlockAsked: () -> Unit,
) {
    val progress = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    var job by remember { mutableStateOf<Job?>(null) }
    Box(
        modifier =
            modifier
                .size(110.dp)
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown()
                        job?.cancel()
                        job =
                            scope.launch {
                                progress.snapTo(0f)
                                progress.animateTo(1f, tween(UNLOCK_HOLD_MILLIS, easing = LinearEasing))
                                onUnlockAsked()
                                progress.snapTo(0f)
                            }
                        waitForUpOrCancellation()
                        job?.cancel()
                        scope.launch { progress.snapTo(0f) }
                    }
                },
        contentAlignment = Alignment.Center,
    ) {
        if (progress.value > 0f) {
            Canvas(modifier = Modifier.size(56.dp)) {
                val stroke = 6.dp.toPx()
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
