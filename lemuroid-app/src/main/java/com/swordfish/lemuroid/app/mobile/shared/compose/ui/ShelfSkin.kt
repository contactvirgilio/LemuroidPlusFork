package com.swordfish.lemuroid.app.mobile.shared.compose.ui

import android.text.format.DateUtils
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.swordfish.lemuroid.R
import com.swordfish.lemuroid.lib.library.GameSystem
import com.swordfish.lemuroid.lib.library.db.entity.Game

/*
 * "Shelf" skin, a test the owner can switch on in Settings (2026-12-14). Same app underneath; this
 * file holds the pieces only the skin shows: the Continue card on Home and the button hint bar.
 */

/** The last game played, big, with Resume; hold or the second button opens its options. */
@Composable
fun ShelfContinueCard(
    game: Game,
    onResume: () -> Unit,
    onOptions: () -> Unit,
) {
    val accent = SelectionStyle.color
    val systemRes = runCatching { GameSystem.findById(game.systemId).shortTitleResId }.getOrNull()
    val system = systemRes?.let { stringResource(it) } ?: ""
    val played =
        game.lastPlayedAt?.let {
            DateUtils.getRelativeTimeSpanString(it, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS).toString()
        }
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(MaterialTheme.colorScheme.surfaceContainer)
                .padding(18.dp),
        horizontalArrangement = Arrangement.spacedBy(20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = Modifier.size(148.dp).clip(RoundedCornerShape(18.dp))) {
            LemuroidGameImage(game = game)
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = stringResource(R.string.shelf_continue).uppercase(),
                color = accent,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.2.sp,
            )
            Text(
                text = game.displayName(),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = listOfNotNull(system.ifBlank { null }, played).joinToString(" · "),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(modifier = Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    modifier = Modifier.focusHighlight(shape = RoundedCornerShape(24.dp), zoom = 1f),
                    onClick = onResume,
                    colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color(0xFF1D1F24)),
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(text = stringResource(R.string.shelf_resume), modifier = Modifier.padding(start = 6.dp))
                }
                OutlinedButton(
                    modifier = Modifier.focusHighlight(shape = RoundedCornerShape(24.dp), zoom = 1f),
                    onClick = onOptions,
                ) {
                    Text(text = stringResource(R.string.shelf_options))
                }
            }
        }
    }
}

/** What the controller buttons do on the main pages (landscape). */
@Composable
fun ShelfHintBar() {
    Column(modifier = Modifier.fillMaxWidth()) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(22.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            HintItem("A", stringResource(R.string.shelf_hint_open))
            HintItem("B", stringResource(R.string.shelf_hint_back))
        }
    }
}

@Composable
private fun HintItem(
    key: String,
    action: String,
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        Box(
            modifier = Modifier.size(24.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHighest),
            contentAlignment = Alignment.Center,
        ) {
            Text(text = key, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        }
        Text(text = action, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
