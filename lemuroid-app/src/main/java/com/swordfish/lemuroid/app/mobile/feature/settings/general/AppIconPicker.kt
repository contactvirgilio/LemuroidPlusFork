package com.swordfish.lemuroid.app.mobile.feature.settings.general

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.swordfish.lemuroid.R
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.focusHighlight

/**
 * The app icon's colour (2026-11-21): one launcher entry per colour in the manifest; the chosen
 * one is turned on and the others off. Orange is on by default.
 */
object AppIcon {
    enum class Choice(val alias: String, val background: Int) {
        ORANGE("AppIconOrange", R.drawable.app_icon_bg_orange),
        GREEN("AppIconGreen", R.drawable.app_icon_bg_green),
        RED("AppIconRed", R.drawable.app_icon_bg_red),
        YELLOW("AppIconYellow", R.drawable.app_icon_bg_yellow),
        BLUE("AppIconBlue", R.drawable.app_icon_bg_blue),
        PURPLE("AppIconPurple", R.drawable.app_icon_bg_purple),
        PINK("AppIconPink", R.drawable.app_icon_bg_pink),
        GREY("AppIconGrey", R.drawable.app_icon_bg_grey),
    }

    private fun component(
        context: Context,
        choice: Choice,
    ) = ComponentName(context.packageName, "com.swordfish.lemuroid.app.mobile.feature.main.${choice.alias}")

    /** The one found or set last, so the picker shows it at once. */
    @Volatile
    var known: Choice? = null
        private set

    /** Asks Android about each icon, one by one: not on the screen's thread. */
    fun current(context: Context): Choice {
        val pm = context.packageManager
        val found = Choice.values().firstOrNull {
            pm.getComponentEnabledSetting(component(context, it)) == PackageManager.COMPONENT_ENABLED_STATE_ENABLED
        } ?: Choice.ORANGE
        known = found
        return found
    }

    fun set(
        context: Context,
        choice: Choice,
    ) {
        known = choice
        val pm = context.packageManager
        // Turn the new one on first, so there is never a moment with no icon at all.
        pm.setComponentEnabledSetting(component(context, choice), PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP)
        Choice.values().filter { it != choice }.forEach {
            pm.setComponentEnabledSetting(component(context, it), PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP)
        }
    }
}

@Composable
fun AppIconPicker() {
    val context = LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var current by remember { mutableStateOf(AppIcon.known) }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        if (current == null) current = withContext(Dispatchers.IO) { AppIcon.current(context) }
    }
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
        Text(text = stringResource(R.string.settings_title_app_icon), style = MaterialTheme.typography.titleMedium)
        Text(
            modifier = Modifier.padding(top = 2.dp, bottom = 10.dp),
            text = stringResource(R.string.settings_description_app_icon),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        AppIcon.Choice.values().toList().chunked(4).forEach { row ->
            Row(modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { choice ->
                    val shape = RoundedCornerShape(22)
                    Box(
                        modifier =
                            Modifier
                                .weight(1f)
                                .aspectRatio(1f)
                                .border(3.dp, if (choice == current) Color(0xFF5DCAA5) else Color.Transparent, shape)
                                .padding(4.dp)
                                .clip(shape)
                                                                .focusHighlight(shape = shape, zoom = 1f)
                                .clickable {
                                    if (choice != current) {
                                        current = choice
                                        scope.launch(Dispatchers.IO) { AppIcon.set(context, choice) }
                                    }
                                },
                    ) {
                        Image(
                            painter = painterResource(choice.background),
                            contentDescription = null,
                            modifier = Modifier.fillMaxSize(),
                        )
                        Image(
                            painter = painterResource(R.drawable.app_icon_face),
                            contentDescription = choice.name.lowercase(),
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }
        }
    }
}
