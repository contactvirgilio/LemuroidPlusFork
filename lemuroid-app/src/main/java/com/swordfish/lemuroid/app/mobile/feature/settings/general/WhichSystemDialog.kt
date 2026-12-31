package com.swordfish.lemuroid.app.mobile.feature.settings.general

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.swordfish.lemuroid.R
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.KeepStatusBarHidden
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelStyleSetting
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.focusHighlight
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.pixelPalette
import com.swordfish.lemuroid.lib.library.GameSystem
import com.swordfish.lemuroid.lib.library.UnsureDiscs

/** Asks for the system of each game in turn. [onDone] says whether any was answered. */
@Composable
internal fun WhichSystemDialog(
    questions: List<UnsureDiscs.Question>,
    onDone: (answered: Boolean) -> Unit,
) {
    val context = LocalContext.current
    var index by remember { mutableIntStateOf(0) }
    val question = questions.getOrNull(index) ?: return
    val pixel = PixelStyleSetting.enabled
    val colors = MaterialTheme.colorScheme
    val tight = LocalConfiguration.current.screenHeightDp < 480

    // Answers already given count, also when leaving halfway.
    val leave = { onDone(index > 0) }
    Dialog(onDismissRequest = leave, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        KeepStatusBarHidden()
        Surface(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp).widthIn(max = 400.dp).fillMaxWidth(),
            shape = if (pixel) RectangleShape else RoundedCornerShape(20.dp),
            color = if (pixel) colors.background else colors.surfaceContainerHigh,
            border = if (pixel) BorderStroke(1.5.dp, colors.onSurfaceVariant) else null,
        ) {
            Column(modifier = Modifier.padding(vertical = if (tight) 12.dp else 18.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    val title = stringResource(id = R.string.which_system_title)
                    Text(
                        text = if (pixel) title.uppercase() else title,
                        style = MaterialTheme.typography.titleMedium,
                        color = if (pixel) pixelPalette(4) else colors.primary,
                        modifier = Modifier.weight(1f),
                    )
                    if (questions.size > 1) {
                        Text(
                            text = stringResource(id = R.string.which_system_count, index + 1, questions.size),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                        )
                    }
                }
                Text(
                    text = question.key,
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 18.dp),
                )
                Text(
                    text = stringResource(id = R.string.which_system_why),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 18.dp),
                )
                Column(
                    modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(vertical = 10.dp),
                ) {
                    question.systems.forEach { system ->
                        Box(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .focusHighlight(shape = RectangleShape, zoom = 1f)
                                    .clickable {
                                        UnsureDiscs.answer(context, question, system)
                                        if (index == questions.lastIndex) onDone(true) else index++
                                    }
                                    .heightIn(min = 48.dp)
                                    .padding(horizontal = 18.dp),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            Text(
                                text = stringResource(id = GameSystem.findById(system.dbname).titleResId),
                                style = MaterialTheme.typography.bodyLarge,
                                color = colors.onSurface,
                            )
                        }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp)) {
                    DialogButton(stringResource(id = R.string.which_system_not_now), null, true, tight, leave)
                }
            }
        }
    }
}
