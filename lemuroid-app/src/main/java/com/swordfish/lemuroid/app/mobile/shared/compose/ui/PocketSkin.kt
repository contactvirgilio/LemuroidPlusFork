package com.swordfish.lemuroid.app.mobile.shared.compose.ui

import android.content.res.Configuration
import android.view.KeyEvent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.SideEffect
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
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
 */

private val PocketPill = RoundedCornerShape(50)
private val PocketGrey = Color(0xFF9A9A9A)
private val PocketChip = Color(0xFF1F1F1F)
private val PocketPink = Color(0xFFF2A7CB)

/** What the list shows: the top level, or the games of one entry. */
private sealed class PocketPage {
    object Top : PocketPage()

    object Recent : PocketPage()

    object Favorites : PocketPage()

    data class System(val meta: MetaSystemID) : PocketPage()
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
    // Where the top list was, so Back lands on the same row.
    var topIndex by rememberSaveable { mutableIntStateOf(0) }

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

    val current = page
    BackHandler(enabled = current != PocketPage.Top) { page = PocketPage.Top }

    val systemGames by produceState(emptyList<Game>(), current) {
        value =
            if (current is PocketPage.System) {
                withContext(Dispatchers.IO) {
                    retrogradeDb.gameDao().selectAll()
                        .filter { GameSystem.findById(it.systemId).metaSystemID() == current.meta }
                }
            } else {
                emptyList()
            }
    }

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

    val gamesWord = { n: Int -> context.getString(R.string.system_grid_details, n.toString()) }
    val (header, rows) =
        when (current) {
            PocketPage.Top -> {
                val list = mutableListOf<PocketRow>()
                if (recents.isNotEmpty()) {
                    list +=
                        PocketRow(
                            key = "recent",
                            title = stringResource(R.string.pocket_recent),
                            subtitle = gamesWord(recents.size),
                            preview = { PocketWordTile("REC") },
                            open = { page = PocketPage.Recent },
                        )
                }
                if (favorites.isNotEmpty()) {
                    list +=
                        PocketRow(
                            key = "fav",
                            title = stringResource(R.string.favorites),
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
                if (appsVisible) list +=
                    PocketRow(
                        key = "apps",
                        title = stringResource(R.string.title_apps),
                        subtitle = "",
                        preview = { PocketWordTile("APP") },
                        open = onOpenApps,
                    )
                list +=
                    PocketRow(
                        key = "settings",
                        title = stringResource(R.string.title_settings),
                        subtitle = "",
                        preview = { PocketWordTile("SET") },
                        open = onOpenSettings,
                    )
                null to list
            }
            PocketPage.Recent -> stringResource(R.string.pocket_recent) to gameRows(recents)
            PocketPage.Favorites -> stringResource(R.string.favorites) to gameRows(favorites)
            is PocketPage.System -> stringResource(current.meta.titleResId) to gameRows(systemGames)
        }

    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val startIndex = if (current == PocketPage.Top) topIndex.coerceAtMost((rows.size - 1).coerceAtLeast(0)) else 0
    var selected by remember(current) { mutableIntStateOf(startIndex) }
    val sel = rows.getOrNull(selected.coerceAtMost(rows.size - 1))
    SideEffect { if (current == PocketPage.Top) topIndex = selected }

    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .background(Color.Black)
                .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        if (landscape) {
            Row(modifier = Modifier.fillMaxSize().padding(start = 28.dp, end = 28.dp, top = 24.dp, bottom = 72.dp)) {
                Column(modifier = Modifier.weight(0.56f).fillMaxHeight()) {
                    PocketHeader(header)
                    PocketList(current, rows, startIndex, rowHeight = 44, textSize = 22) { selected = it }
                }
                Spacer(modifier = Modifier.width(28.dp))
                Column(
                    modifier = Modifier.weight(0.44f).fillMaxHeight(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    if (sel != null) {
                        Box(modifier = Modifier.fillMaxWidth(0.8f).clip(RoundedCornerShape(20.dp))) { sel.preview() }
                        if (sel.subtitle.isNotEmpty()) {
                            Text(sel.subtitle, color = PocketGrey, fontSize = 15.sp, modifier = Modifier.padding(top = 12.dp))
                        }
                    }
                }
            }
            Row(
                modifier = Modifier.align(Alignment.BottomStart).padding(start = 28.dp, bottom = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (sel?.options != null) PocketHint("Y", stringResource(R.string.pocket_hint_options))
            }
            Row(
                modifier = Modifier.align(Alignment.BottomEnd).padding(end = 28.dp, bottom = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (current != PocketPage.Top) PocketHint("B", stringResource(R.string.pocket_hint_back))
                PocketHint("A", stringResource(if (sel?.options != null) R.string.pocket_hint_play else R.string.pocket_hint_open))
            }
        } else {
            Column(modifier = Modifier.fillMaxSize().padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 84.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 6.dp, bottom = 14.dp)) {
                    Box(modifier = Modifier.size(84.dp).clip(RoundedCornerShape(14.dp))) { sel?.preview?.invoke() }
                    Column(modifier = Modifier.padding(start = 14.dp)) {
                        Text(
                            (header ?: "Lemuroid Plus").uppercase(),
                            color = PocketGrey,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 1.4.sp,
                        )
                        if (sel != null && sel.subtitle.isNotEmpty()) {
                            Text(sel.subtitle, color = PocketGrey, fontSize = 14.sp)
                        }
                    }
                }
                PocketList(current, rows, startIndex, rowHeight = 50, textSize = 21) { selected = it }
            }
            Row(
                modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = 20.dp, vertical = 20.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                if (current != PocketPage.Top) {
                    PocketButton("‹ " + stringResource(R.string.pocket_hint_back), filled = false) { page = PocketPage.Top }
                } else {
                    Spacer(modifier = Modifier.width(1.dp))
                }
                if (sel != null) {
                    PocketButton(stringResource(if (sel.options != null) R.string.pocket_hint_play else R.string.pocket_hint_open), filled = true) {
                        sel.open()
                    }
                }
            }
        }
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
        modifier = Modifier.padding(start = 20.dp, bottom = 8.dp),
    )
}

/**
 * The list. A row is "selected" when it has focus (controller) or was tapped once (touch); a second
 * tap, or A, opens it. Y or a long press opens the game's options.
 */
@Composable
private fun PocketList(
    page: PocketPage,
    rows: List<PocketRow>,
    startIndex: Int,
    rowHeight: Int,
    textSize: Int,
    onSelect: (Int) -> Unit,
) {
    val listState = rememberLazyListState()
    var selected by remember(page) { mutableIntStateOf(startIndex) }
    val requester = remember(page) { FocusRequester() }

    LaunchedEffect(page, rows.isNotEmpty()) {
        if (rows.isEmpty()) return@LaunchedEffect
        val target = selected.coerceIn(0, rows.size - 1)
        listState.scrollToItem((target - 2).coerceAtLeast(0))
        delay(60)
        runCatching { requester.requestFocus() }
    }

    LazyColumn(state = listState, modifier = Modifier.fillMaxWidth()) {
        itemsIndexed(rows, key = { _, r -> r.key }) { index, row ->
            val isSelected = index == selected
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .height(rowHeight.dp)
                        .clip(PocketPill)
                        .background(if (isSelected) Color.White else Color.Transparent)
                        .then(if (index == selected) Modifier.focusRequester(requester) else Modifier)
                        .onFocusChanged {
                            if (it.isFocused) {
                                selected = index
                                onSelect(index)
                            }
                        }
                        .onPreviewKeyEvent { event ->
                            val y = event.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_BUTTON_Y
                            if (y && row.options != null) {
                                if (event.nativeKeyEvent.action == KeyEvent.ACTION_UP) row.options.invoke()
                                true
                            } else {
                                false
                            }
                        }
                        .pocketClickable(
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
                    color = if (isSelected) Color.Black else Color.White,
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

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
private fun Modifier.pocketClickable(
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
): Modifier = this.combinedClickable(onClick = onClick, onLongClick = onLongClick)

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
            modifier = Modifier.size(22.dp).clip(PocketPill).background(Color.White),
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
