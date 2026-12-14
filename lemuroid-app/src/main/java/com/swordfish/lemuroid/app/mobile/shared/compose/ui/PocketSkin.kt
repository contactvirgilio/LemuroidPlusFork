package com.swordfish.lemuroid.app.mobile.shared.compose.ui

import android.content.res.Configuration
import android.view.KeyEvent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.swordfish.lemuroid.R
import com.swordfish.lemuroid.app.shared.systems.MetaSystemInfo
import com.swordfish.lemuroid.lib.library.GameSystem
import com.swordfish.lemuroid.lib.library.MetaSystemID
import com.swordfish.lemuroid.lib.library.db.RetrogradeDatabase
import com.swordfish.lemuroid.lib.library.db.entity.Game
import com.swordfish.lemuroid.lib.library.metaSystemID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.util.Date

/*
 * "Pocket" skin, a test the owner can switch on in Settings (2026-12-14). Inspired by the look of
 * Cannoli / MinUI (no code taken): a black screen, a big text list, the selected row a white pill,
 * our tile for it large on the side, and button hints. Same app underneath.
 *
 * Animations (owner, 2026-12-14): pages slide in and out, the pill fades between rows, the tile
 * cross-fades. Comfort: every list remembers its row, L1/R1 jump a page, L2/R2 jump a letter.
 */

private val PocketPill = RoundedCornerShape(50)
private val PocketGrey = Color(0xFF9A9A9A)
private val PocketChip = Color(0xFF1F1F1F)
private val PocketPink = Color(0xFFF2A7CB)
private const val POCKET_ANIM_MILLIS = 220
private const val POCKET_PAGE_JUMP = 8

/** What the list shows: the top level, or the games of one entry. */
private sealed class PocketPage(val key: String) {
    object Top : PocketPage("top")

    object Recent : PocketPage("recent")

    object Favorites : PocketPage("fav")

    data class System(val meta: MetaSystemID) : PocketPage("sys:${meta.name}")
}

private class PocketRow(
    val key: String,
    val title: String,
    val favorite: Boolean = false,
    val subtitle: String,
    val preview: @Composable () -> Unit,
    val open: () -> Unit,
    val options: (() -> Unit)? = null,
)

@Composable
fun PocketScreen(
    retrogradeDb: RetrogradeDatabase,
    onGameClick: (Game) -> Unit,
    onGameLongClick: (Game) -> Unit,
    onOpenApps: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val context = LocalContext.current
    var page by remember { mutableStateOf<PocketPage>(PocketPage.Top) }
    // The row each list was on, so going back (or in again) lands on the same row.
    val positions = remember { mutableStateMapOf<String, Int>() }
    // Games of each system, kept once loaded so going back and in again is instant.
    val systemGames = remember { mutableStateMapOf<MetaSystemID, List<Game>>() }

    val systems by remember {
        retrogradeDb.gameDao().selectSystemsWithCount().map { counts ->
            counts.asSequence()
                .filter { it.count > 0 }
                .map { GameSystem.findById(it.systemId).metaSystemID() to it.count }
                .groupBy { it.first }
                .map { (meta, list) -> MetaSystemInfo(meta, list.sumOf { it.second }) }
                .sortedBy { it.getName(context) }
                .toList()
        }
    }.collectAsState(emptyList())
    val appsVisible = com.swordfish.lemuroid.app.mobile.feature.apps.rememberAppsTabVisible()
    val recents by remember { retrogradeDb.gameDao().selectFirstRecents(50) }.collectAsState(emptyList())
    val favorites by remember { retrogradeDb.gameDao().selectFirstFavorites(1000) }.collectAsState(emptyList())

    BackHandler(enabled = page != PocketPage.Top) { page = PocketPage.Top }

    // Load (or refresh) the games of the system being opened.
    val opened = page
    LaunchedEffect(opened) {
        if (opened is PocketPage.System) {
            val games =
                withContext(Dispatchers.IO) {
                    retrogradeDb.gameDao().selectAll()
                        .filter { GameSystem.findById(it.systemId).metaSystemID() == opened.meta }
                }
            systemGames[opened.meta] = games
        }
    }

    val gamesWord = { n: Int -> context.getString(R.string.system_grid_details, n.toString()) }

    fun gameRows(games: List<Game>): List<PocketRow> =
        games.map { game ->
            PocketRow(
                key = "g${game.id}",
                title = game.displayName(),
                favorite = game.isFavorite,
                subtitle = gameSubtitle(context, game),
                preview = { LemuroidGameImage(game = game) },
                open = { onGameClick(game) },
                options = { onGameLongClick(game) },
            )
        }

    val recentTitle = stringResource(R.string.pocket_recent)
    val favoritesTitle = stringResource(R.string.favorites)
    val appsTitle = stringResource(R.string.title_apps)
    val settingsTitle = stringResource(R.string.title_settings)

    fun topRows(): List<PocketRow> {
        val list = mutableListOf<PocketRow>()
        if (recents.isNotEmpty()) {
            list +=
                PocketRow(
                    key = "recent",
                    title = recentTitle,
                    subtitle = gamesWord(recents.size),
                    preview = { PocketWordTile("REC") },
                    open = { page = PocketPage.Recent },
                )
        }
        if (favorites.isNotEmpty()) {
            list +=
                PocketRow(
                    key = "fav",
                    title = favoritesTitle,
                    subtitle = gamesWord(favorites.size),
                    preview = { PocketWordTile("♥", PocketPink) },
                    open = { page = PocketPage.Favorites },
                )
        }
        systems.forEach { sys ->
            list +=
                PocketRow(
                    key = "s${sys.metaSystem.name}",
                    title = sys.getName(context),
                    subtitle = gamesWord(sys.count),
                    preview = { LemuroidSystemImage(sys) },
                    open = { page = PocketPage.System(sys.metaSystem) },
                )
        }
        // Apps only when the Apps tab is switched on (owner, 2026-12-14).
        if (appsVisible) {
            list +=
                PocketRow(
                    key = "apps",
                    title = appsTitle,
                    subtitle = "",
                    preview = { PocketWordTile("APP") },
                    open = onOpenApps,
                )
        }
        list +=
            PocketRow(
                key = "settings",
                title = settingsTitle,
                subtitle = "",
                preview = { PocketWordTile("SET") },
                open = onOpenSettings,
            )
        return list
    }

    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .background(Color.Black)
                .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        // Going in slides the new list from the right; going back slides it from the left.
        AnimatedContent(
            targetState = page,
            transitionSpec = {
                val dir = if (targetState != PocketPage.Top) 1 else -1
                (
                    slideInHorizontally(tween(POCKET_ANIM_MILLIS)) { it / 6 * dir } +
                        fadeIn(tween(POCKET_ANIM_MILLIS))
                ) togetherWith (
                    slideOutHorizontally(tween(POCKET_ANIM_MILLIS)) { -it / 6 * dir } +
                        fadeOut(tween(POCKET_ANIM_MILLIS / 2))
                )
            },
            label = "pocketPage",
        ) { shown ->
            val header: String?
            val rows: List<PocketRow>
            when (shown) {
                PocketPage.Top -> {
                    header = null
                    rows = topRows()
                }
                PocketPage.Recent -> {
                    header = recentTitle
                    rows = gameRows(recents)
                }
                PocketPage.Favorites -> {
                    header = favoritesTitle
                    rows = gameRows(favorites)
                }
                is PocketPage.System -> {
                    header = stringResource(shown.meta.titleResId)
                    rows = gameRows(systemGames[shown.meta] ?: emptyList())
                }
            }
            PocketPageView(
                pageKey = shown.key,
                isTop = shown == PocketPage.Top,
                header = header,
                rows = rows,
                initial = positions[shown.key] ?: 0,
                onSelect = { positions[shown.key] = it },
                onBack = { page = PocketPage.Top },
            )
        }
    }
}

@Composable
private fun PocketPageView(
    pageKey: String,
    isTop: Boolean,
    header: String?,
    rows: List<PocketRow>,
    initial: Int,
    onSelect: (Int) -> Unit,
    onBack: () -> Unit,
) {
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    var selected by remember(pageKey) { mutableIntStateOf(initial) }
    val sel = rows.getOrNull(selected.coerceIn(0, (rows.size - 1).coerceAtLeast(0)))
    val select = { i: Int ->
        selected = i
        onSelect(i)
    }
    // "SUPER NINTENDO · 41" over a game list.
    val headerText = header?.let { if (rows.isNotEmpty()) "$it · ${rows.size}" else it }
    val playLabel = stringResource(if (sel?.options != null) R.string.pocket_hint_play else R.string.pocket_hint_open)

    Box(modifier = Modifier.fillMaxSize()) {
        if (landscape) {
            Row(modifier = Modifier.fillMaxSize().padding(start = 28.dp, end = 28.dp, top = 24.dp, bottom = 72.dp)) {
                Column(modifier = Modifier.weight(0.56f).fillMaxHeight()) {
                    PocketHeader(headerText)
                    PocketList(pageKey, rows, initial, rowHeight = 44, textSize = 22, onSelect = select)
                }
                Spacer(modifier = Modifier.width(28.dp))
                Column(
                    modifier = Modifier.weight(0.44f).fillMaxHeight(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    PocketPreview(sel, Modifier.fillMaxWidth(0.8f), RoundedCornerShape(20.dp))
                    Text(
                        sel?.subtitle.orEmpty(),
                        color = PocketGrey,
                        fontSize = 15.sp,
                        maxLines = 1,
                        modifier = Modifier.padding(top = 12.dp),
                    )
                }
            }
            Row(
                modifier = Modifier.align(Alignment.BottomStart).padding(start = 28.dp, bottom = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (sel?.options != null) PocketHint("Y", stringResource(R.string.pocket_hint_options))
                if (!isTop && rows.size > POCKET_PAGE_JUMP) PocketHint("L R", stringResource(R.string.pocket_hint_jump))
            }
            Row(
                modifier = Modifier.align(Alignment.BottomEnd).padding(end = 28.dp, bottom = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (!isTop) PocketHint("B", stringResource(R.string.pocket_hint_back))
                if (sel != null) PocketHint("A", playLabel)
            }
        } else {
            Column(modifier = Modifier.fillMaxSize().padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 84.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 6.dp, bottom = 14.dp)) {
                    PocketPreview(sel, Modifier.size(84.dp), RoundedCornerShape(14.dp))
                    Column(modifier = Modifier.padding(start = 14.dp)) {
                        Text(
                            (headerText ?: "Lemuroid Plus").uppercase(),
                            color = PocketGrey,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 1.4.sp,
                            maxLines = 1,
                        )
                        Text(sel?.subtitle.orEmpty(), color = PocketGrey, fontSize = 14.sp, maxLines = 1)
                    }
                }
                PocketList(pageKey, rows, initial, rowHeight = 50, textSize = 21, onSelect = select)
            }
            Row(
                modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = 20.dp, vertical = 20.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                if (!isTop) {
                    PocketButton("‹ " + stringResource(R.string.pocket_hint_back), filled = false, onClick = onBack)
                } else {
                    Spacer(modifier = Modifier.width(1.dp))
                }
                if (sel != null) PocketButton(playLabel, filled = true) { sel.open() }
            }
        }
    }
}

/** The selected row's tile, cross-fading (with a slight grow) when the selection moves. */
@Composable
private fun PocketPreview(
    row: PocketRow?,
    modifier: Modifier,
    shape: RoundedCornerShape,
) {
    AnimatedContent(
        targetState = row,
        contentKey = { it?.key },
        transitionSpec = {
            (fadeIn(tween(POCKET_ANIM_MILLIS)) + scaleIn(tween(POCKET_ANIM_MILLIS), initialScale = 0.94f)) togetherWith
                fadeOut(tween(POCKET_ANIM_MILLIS / 2))
        },
        modifier = modifier,
        label = "pocketPreview",
    ) { shown ->
        Box(modifier = Modifier.fillMaxWidth().aspectRatio(1f).clip(shape)) { shown?.preview?.invoke() }
    }
}

@Composable
private fun PocketHeader(header: String?) {
    if (header == null) return
    Text(
        header.uppercase(),
        color = PocketGrey,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 1.5.sp,
        maxLines = 1,
        modifier = Modifier.padding(start = 20.dp, bottom = 8.dp),
    )
}

/**
 * The list. A row is "selected" when it has focus (controller) or was tapped once (touch); a second
 * tap, or A, opens it. Y or a long press opens the game's options. L1/R1 jump a page, L2/R2 jump
 * to the next or previous first letter.
 */
@Composable
private fun PocketList(
    pageKey: String,
    rows: List<PocketRow>,
    initial: Int,
    rowHeight: Int,
    textSize: Int,
    onSelect: (Int) -> Unit,
) {
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = (initial - 2).coerceAtLeast(0))
    var selected by remember(pageKey) { mutableIntStateOf(initial) }
    val requester = remember(pageKey) { FocusRequester() }
    var focusTick by remember(pageKey) { mutableIntStateOf(0) }

    // Put focus on the selected row: when the page opens, and after a jump.
    LaunchedEffect(pageKey, focusTick, rows.isNotEmpty()) {
        if (rows.isEmpty()) return@LaunchedEffect
        val target = selected.coerceIn(0, rows.size - 1)
        if (target != selected) selected = target
        if (listState.layoutInfo.visibleItemsInfo.none { it.index == target }) {
            listState.animateScrollToItem((target - 2).coerceAtLeast(0))
        }
        delay(30)
        runCatching { requester.requestFocus() }
    }

    fun jump(to: Int) {
        if (rows.isEmpty()) return
        selected = to.coerceIn(0, rows.size - 1)
        onSelect(selected)
        focusTick++
    }

    fun letterOf(i: Int): Char = rows[i].title.firstOrNull()?.uppercaseChar() ?: ' '

    fun nextLetter(): Int {
        val c = letterOf(selected)
        var i = selected + 1
        while (i < rows.size && letterOf(i) == c) i++
        return i
    }

    fun previousLetter(): Int {
        var i = selected
        val c = letterOf(i)
        while (i > 0 && letterOf(i - 1) == c) i--
        if (i == selected && i > 0) {
            i--
            val d = letterOf(i)
            while (i > 0 && letterOf(i - 1) == d) i--
        }
        return i
    }

    if (rows.isEmpty()) {
        Text(
            stringResource(R.string.pocket_empty),
            color = PocketGrey,
            fontSize = textSize.sp,
            modifier = Modifier.padding(start = 20.dp, top = 12.dp),
        )
        return
    }

    LazyColumn(state = listState, modifier = Modifier.fillMaxWidth()) {
        itemsIndexed(rows, key = { _, r -> r.key }) { index, row ->
            val isSelected = index == selected
            // The pill fades from row to row instead of jumping.
            val pill by animateColorAsState(
                if (isSelected) Color.White else Color.Transparent,
                tween(POCKET_ANIM_MILLIS / 2),
                label = "pocketPill",
            )
            val ink by animateColorAsState(
                if (isSelected) Color.Black else Color.White,
                tween(POCKET_ANIM_MILLIS / 2),
                label = "pocketInk",
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier =
                    Modifier
                        .animateItem()
                        .fillMaxWidth()
                        .height(rowHeight.dp)
                        .clip(PocketPill)
                        .background(pill)
                        .then(if (isSelected) Modifier.focusRequester(requester) else Modifier)
                        .onFocusChanged {
                            if (it.isFocused && selected != index) {
                                selected = index
                                onSelect(index)
                            }
                        }
                        .onPreviewKeyEvent { event ->
                            val native = event.nativeKeyEvent
                            val down = native.action == KeyEvent.ACTION_DOWN
                            when (native.keyCode) {
                                KeyEvent.KEYCODE_BUTTON_Y -> {
                                    val options = row.options ?: return@onPreviewKeyEvent false
                                    if (native.action == KeyEvent.ACTION_UP) options()
                                    true
                                }
                                KeyEvent.KEYCODE_BUTTON_L1 -> {
                                    if (down) jump(selected - POCKET_PAGE_JUMP)
                                    true
                                }
                                KeyEvent.KEYCODE_BUTTON_R1 -> {
                                    if (down) jump(selected + POCKET_PAGE_JUMP)
                                    true
                                }
                                KeyEvent.KEYCODE_BUTTON_L2 -> {
                                    if (down) jump(previousLetter())
                                    true
                                }
                                KeyEvent.KEYCODE_BUTTON_R2 -> {
                                    if (down) jump(nextLetter())
                                    true
                                }
                                else -> false
                            }
                        }
                        .combinedClickable(
                            onClick = {
                                if (selected == index) {
                                    row.open()
                                } else {
                                    selected = index
                                    onSelect(index)
                                }
                            },
                            onLongClick = row.options,
                        )
                        .padding(horizontal = 20.dp),
            ) {
                Text(
                    row.title,
                    color = ink,
                    fontSize = textSize.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    // Long names scroll on the selected row (owner, 2026-12-14).
                    overflow = if (isSelected) TextOverflow.Clip else TextOverflow.Ellipsis,
                    modifier =
                        Modifier
                            .weight(1f, fill = false)
                            .then(if (isSelected) Modifier.basicMarquee(iterations = Int.MAX_VALUE) else Modifier),
                )
                if (row.favorite) {
                    Text("♥", color = PocketPink, fontSize = (textSize - 6).sp, modifier = Modifier.padding(start = 8.dp))
                }
            }
        }
    }
}

/** A plain dark tile with a word, for the list's own rows (Recent, Favorites, Apps, Settings). */
@Composable
private fun PocketWordTile(
    word: String,
    color: Color = Color.White,
) {
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .background(Color(0xFF2A2A2A)),
    ) {
        LetterTileText(word, color)
    }
}

@Composable
private fun PocketHint(
    button: String,
    label: String,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.clip(PocketPill).background(PocketChip).padding(start = 5.dp, end = 12.dp, top = 5.dp, bottom = 5.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.height(22.dp).clip(PocketPill).background(Color.White).padding(horizontal = 7.dp),
        ) {
            Text(button, color = Color.Black, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
        Text(
            label.uppercase(),
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(start = 8.dp),
        )
    }
}

@Composable
private fun PocketButton(
    label: String,
    filled: Boolean,
    onClick: () -> Unit,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier =
            Modifier
                .clip(PocketPill)
                .background(if (filled) Color.White else PocketChip)
                .clickable(onClick = onClick)
                .padding(horizontal = 22.dp, vertical = 12.dp),
    ) {
        Text(label, color = if (filled) Color.Black else Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
    }
}

private fun gameSubtitle(
    context: android.content.Context,
    game: Game,
): String {
    val last = game.lastPlayedAt ?: return context.getString(R.string.pocket_never_played)
    val date = DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(last))
    return context.getString(R.string.pocket_last_played, date)
}
