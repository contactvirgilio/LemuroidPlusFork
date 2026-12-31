package com.swordfish.lemuroid.app.mobile.feature.settings.general

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.swordfish.lemuroid.R
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.KeepStatusBarHidden
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelLightSetting
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelStyleSetting
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.focusHighlight
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.pixelAccent
import com.swordfish.lemuroid.app.shared.backup.BackupAmount
import com.swordfish.lemuroid.app.shared.backup.BackupPart

/**
 * What to put in a backup, or to bring back from one (owner, 2026-12-30). Parts that aren't [available]
 * are greyed. On the handhelds' short screens the rows are tighter, so all five show without scrolling.
 */
@Composable
internal fun BackupPartsDialog(
    title: String,
    subtitle: String?,
    available: Set<BackupPart>,
    amounts: Map<BackupPart, BackupAmount>,
    chosenAtFirst: Set<BackupPart>,
    importing: Boolean,
    accent: Color?,
    onDismiss: () -> Unit,
    onConfirm: (Set<BackupPart>) -> Unit,
) {
    var chosen by remember { mutableStateOf(chosenAtFirst) }
    val pixel = PixelStyleSetting.enabled
    val colors = MaterialTheme.colorScheme
    val color = if (accent == null) colors.primary else if (pixel) pixelAccent(accent) else accent
    val tight = LocalConfiguration.current.screenHeightDp < 480
    val side = if (tight) 16.dp else 20.dp
    val shape = if (pixel) RectangleShape else RoundedCornerShape(20.dp)

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        KeepStatusBarHidden()
        Surface(
            modifier = Modifier.padding(horizontal = if (tight) 12.dp else 20.dp, vertical = 6.dp).widthIn(max = 480.dp).fillMaxWidth(),
            shape = shape,
            color = if (pixel) colors.background else colors.surfaceContainerHigh,
            border = if (pixel) BorderStroke(1.5.dp, colors.onSurfaceVariant) else null,
        ) {
            Column(modifier = Modifier.padding(vertical = if (tight) 8.dp else 16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = side),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = if (pixel) title.uppercase() else title,
                        style = MaterialTheme.typography.titleMedium,
                        color = color,
                        modifier = Modifier.weight(1f),
                    )
                    if (subtitle != null) {
                        Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                    }
                }
                Column(
                    modifier =
                        Modifier
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState())
                            .padding(vertical = if (tight) 4.dp else 8.dp),
                ) {
                    BackupPart.entries.forEach { part ->
                        PartRow(
                            part = part,
                            amount = amounts[part],
                            enabled = part in available,
                            checked = part in chosen,
                            importing = importing,
                            color = color,
                            side = side,
                            tight = tight,
                            onChange = { on -> chosen = if (on) chosen + part else chosen - part },
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = side),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    DialogButton(stringResource(id = R.string.cancel), null, true, tight, onDismiss)
                    DialogButton(title, color, chosen.isNotEmpty(), tight) { onConfirm(chosen) }
                }
            }
        }
    }
}

@Composable
private fun PartRow(
    part: BackupPart,
    amount: BackupAmount?,
    enabled: Boolean,
    checked: Boolean,
    importing: Boolean,
    color: Color,
    side: androidx.compose.ui.unit.Dp,
    tight: Boolean,
    onChange: (Boolean) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val fade = if (enabled) 1f else 0.45f
    val pixel = PixelStyleSetting.enabled
    val boxShape = if (pixel) RectangleShape else RoundedCornerShape(4.dp)
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .focusHighlight(shape = RectangleShape, zoom = 1f)
                .toggleable(value = checked, enabled = enabled, role = Role.Checkbox, onValueChange = onChange)
                .padding(horizontal = side, vertical = if (tight) 5.dp else 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(20.dp).border(2.dp, if (checked) color else colors.onSurfaceVariant.copy(alpha = fade), boxShape),
            contentAlignment = Alignment.Center,
        ) {
            if (checked) Box(modifier = Modifier.size(10.dp).background(color, if (pixel) RectangleShape else RoundedCornerShape(2.dp)))
        }
        Column(modifier = Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Text(
                text = stringResource(id = part.title),
                style = MaterialTheme.typography.bodyLarge,
                color = colors.onSurface.copy(alpha = fade),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text =
                    stringResource(
                        id =
                            when {
                                !enabled -> R.string.backup_part_missing
                                importing && part == BackupPart.SETTINGS -> R.string.backup_part_settings_replaces
                                else -> part.description
                            },
                    ),
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant.copy(alpha = fade),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        val value = amount?.takeIf { enabled }?.let { amountText(it) }
        if (value != null) Text(text = value, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant, maxLines = 1)
    }
}

/** "214 MB", "61 h"; nothing when there is nothing. */
@Composable
private fun amountText(amount: BackupAmount): String? =
    when {
        amount.bytes > 0 -> android.text.format.Formatter.formatShortFileSize(LocalContext.current, amount.bytes)
        amount.millis >= 3_600_000L -> "${amount.millis / 3_600_000L} h"
        amount.millis >= 60_000L -> "${amount.millis / 60_000L} min"
        else -> null
    }

/** Outlined, or filled with [fill]. */
@Composable
internal fun RowScope.DialogButton(
    text: String,
    fill: Color?,
    enabled: Boolean,
    tight: Boolean,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val pixel = PixelStyleSetting.enabled
    val shape = if (pixel) RectangleShape else RoundedCornerShape(22.dp)
    val look =
        when {
            fill == null -> Modifier.border(1.5.dp, colors.onSurfaceVariant, shape)
            else -> Modifier.background(if (enabled) fill else fill.copy(alpha = 0.3f), shape)
        }
    Box(
        modifier =
            Modifier
                .weight(1f)
                .then(look)
                // Over the fill, or it wouldn't show.
                .focusHighlight(shape = shape, zoom = 1f)
                .clickable(enabled = enabled, onClick = onClick)
                .heightIn(min = if (tight) 38.dp else 44.dp)
                .padding(horizontal = 8.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            // Black on the soft accents; white on the deeper ones of Pixel's Light.
            color = if (fill == null) colors.onSurface else if (pixel && PixelLightSetting.enabled) Color.White else Color.Black,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
