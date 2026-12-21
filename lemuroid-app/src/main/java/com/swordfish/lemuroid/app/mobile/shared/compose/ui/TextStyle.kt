package com.swordfish.lemuroid.app.mobile.shared.compose.ui

import android.content.Context
import android.content.SharedPreferences
import android.text.format.DateUtils
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.swordfish.lemuroid.R
import com.swordfish.lemuroid.app.shared.systems.MetaSystemInfo
import com.swordfish.lemuroid.app.shared.tiles.SystemTileColors
import com.swordfish.lemuroid.lib.preferences.SharedPreferencesHelper
import com.swordfish.lemuroid.lib.library.GameSystem
import com.swordfish.lemuroid.lib.library.db.entity.Game
import com.swordfish.lemuroid.lib.library.metaSystemID

/*
 * "Text" library style (owner, 2026-12-18): no pictures at all.
 * - Games: one per row, name and when it was last played. Where systems mix (Home, Favorites) a
 *   small tag in the system colour says which system (SNES, GBA...).
 * - Systems: the full system name inside a pill of its colour, the game count on the right.
 */
object TextStyleSetting {
    const val KEY = "pref_key_text_style"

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
        SharedPreferencesHelper.getSharedPreferences(context.applicationContext).edit().putBoolean(KEY, value).apply()
        enabled = value
    }
}

@Composable
fun rememberTextStyle(): Boolean {
    val context = LocalContext.current
    remember { TextStyleSetting.ensureWatching(context) }
    // The Pixel style uses the Text style's lists where it has none of its own (Home), and its
    // top bars (no layout buttons).
    return TextStyleSetting.enabled || rememberPixelStyle()
}

private val ROW_DIVIDER = Color(0x1FFFFFFF)
private val SUBTITLE = Color(0xFF9A9A90)
private val FAVOURITE = Color(0xFFF2A7CB)

/** One game as a text row; [showTag] adds the system tag (Home, Favorites). */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TextGameRow(
    modifier: Modifier = Modifier,
    game: Game,
    showTag: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val context = LocalContext.current
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .focusHighlight(shape = RectangleShape, zoom = 1f, color = gameFocusColor(game))
                .combinedClickable(onClick = onClick, onLongClick = onLongClick),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = game.displayName(),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (game.isFavorite) {
                        Text(" ♥", color = FAVOURITE, fontSize = 12.sp)
                    }
                }
                Text(
                    text = lastPlayed(context, game),
                    style = MaterialTheme.typography.bodySmall,
                    color = SUBTITLE,
                    maxLines = 1,
                )
            }
            if (showTag) SystemTag(game)
        }
        Box(modifier = Modifier.fillMaxWidth().height(0.5.dp).background(ROW_DIVIDER))
    }
}

/** The short system name (SNES, GBA...) on the system's tile colour. */
@Composable
private fun SystemTag(game: Game) {
    val meta = GameSystem.findById(game.systemId).metaSystemID()
    val colors = SystemTileColors.forMetaSystem(meta)
    Box(
        modifier =
            Modifier
                .background(Color(colors.base), RoundedCornerShape(6.dp))
                .padding(horizontal = 6.dp, vertical = 2.dp),
    ) {
        Text(
            text = systemLetters(meta),
            color = Color(colors.text),
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp,
            maxLines = 1,
        )
    }
}

/** A system as a row: its full name inside a pill of its colour, the game count on the right. */
@Composable
fun TextSystemRow(
    modifier: Modifier = Modifier,
    name: String,
    count: Int,
    pillColor: Color,
    textColor: Color,
    monospace: Boolean = false,
    onClick: () -> Unit,
) {
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .focusHighlight(shape = RectangleShape, zoom = 1f, color = pillColor)
                .combinedClickableCompat(onClick),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Box(
                modifier =
                    Modifier
                        .weight(1f, fill = false)
                        .background(pillColor, RoundedCornerShape(50))
                        .padding(horizontal = 14.dp, vertical = 6.dp),
            ) {
                Text(
                    text = name,
                    color = textColor,
                    fontWeight = if (monospace) FontWeight.Bold else FontWeight.Medium,
                    fontFamily = if (monospace) FontFamily.Monospace else null,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = LocalContext.current.getString(R.string.system_grid_details, count.toString()),
                style = MaterialTheme.typography.bodySmall,
                color = SUBTITLE,
                modifier = Modifier.padding(start = 12.dp),
                maxLines = 1,
            )
        }
        Box(modifier = Modifier.fillMaxWidth().height(0.5.dp).background(ROW_DIVIDER))
    }
}

@Composable
fun TextMetaSystemRow(
    modifier: Modifier = Modifier,
    system: MetaSystemInfo,
    onClick: () -> Unit,
) {
    val colors = SystemTileColors.forMetaSystem(system.metaSystem)
    TextSystemRow(
        modifier = modifier,
        name = system.getName(LocalContext.current),
        count = system.count,
        pillColor = Color(colors.base),
        textColor = Color(colors.text),
        onClick = onClick,
    )
}

@OptIn(ExperimentalFoundationApi::class)
private fun Modifier.combinedClickableCompat(onClick: () -> Unit): Modifier = this.combinedClickable(onClick = onClick)

private fun lastPlayed(
    context: Context,
    game: Game,
): String {
    val last = game.lastPlayedAt ?: return context.getString(R.string.text_style_never_played)
    return DateUtils.getRelativeTimeSpanString(last, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS).toString()
}
