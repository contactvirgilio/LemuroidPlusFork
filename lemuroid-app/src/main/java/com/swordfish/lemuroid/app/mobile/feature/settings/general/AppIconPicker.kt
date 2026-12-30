package com.swordfish.lemuroid.app.mobile.feature.settings.general

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.swordfish.lemuroid.R
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.focusHighlight
import kotlin.math.roundToInt

/**
 * The app icon's colour (2026-11-21): one launcher entry per colour in the manifest; the chosen
 * one is turned on and the others off. Orange is on by default. After the lemurs, the pixel systems
 * on the same colours (owner's pick A, 2026-12-30): their files are written by mocks/app_icons_export.py.
 */
object AppIcon {
    /** Where a system is in the sheet of pixel systems ([cell], [width] x [height]), and how large it is drawn. */
    class SystemPicture(val cell: Int, val width: Int, val height: Int, val step: Int)

    /** [background] is a picture for the lemurs and a colour for the systems. */
    enum class Choice(val alias: String, val background: Int, val system: SystemPicture? = null) {
        ORANGE("AppIconOrange", R.drawable.app_icon_bg_orange),
        GREEN("AppIconGreen", R.drawable.app_icon_bg_green),
        RED("AppIconRed", R.drawable.app_icon_bg_red),
        YELLOW("AppIconYellow", R.drawable.app_icon_bg_yellow),
        BLUE("AppIconBlue", R.drawable.app_icon_bg_blue),
        PURPLE("AppIconPurple", R.drawable.app_icon_bg_purple),
        PINK("AppIconPink", R.drawable.app_icon_bg_pink),
        GREY("AppIconGrey", R.drawable.app_icon_bg_grey),
        NES("AppIconNes", R.color.app_icon_red, SystemPicture(0, 48, 20, 5)),
        SNES("AppIconSnes", R.color.app_icon_purple, SystemPicture(1, 48, 20, 5)),
        GENESIS("AppIconGenesis", R.color.app_icon_blue, SystemPicture(2, 48, 28, 5)),
        GB("AppIconGb", R.color.app_icon_green, SystemPicture(3, 30, 49, 4)),
        GBC("AppIconGbc", R.color.app_icon_yellow, SystemPicture(4, 30, 49, 4)),
        GBA("AppIconGba", R.color.app_icon_orange, SystemPicture(5, 48, 28, 5)),
        N64("AppIconN64", R.color.app_icon_green, SystemPicture(6, 48, 46, 5)),
        PS1("AppIconPs1", R.color.app_icon_blue, SystemPicture(12, 48, 30, 5)),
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
    val systems = ImageBitmap.imageResource(R.drawable.pixel_systems_colour)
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
                        if (choice.system != null) {
                            SystemAppIcon(choice.system, colorResource(choice.background), systems, choice.name.lowercase())
                        } else {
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
}

/** The icon as home screens show it (the middle 288 of its 432 pixels), drawn in whole pixels from the sheet. */
@Composable
private fun SystemAppIcon(
    system: AppIcon.SystemPicture,
    background: Color,
    sheet: ImageBitmap,
    name: String,
) {
    Canvas(modifier = Modifier.fillMaxSize().semantics { contentDescription = name }) {
        drawRect(background)
        val step = (size.width / 288f * system.step).roundToInt().coerceAtLeast(1)
        val left = ((size.width - system.width * step) / 2).roundToInt()
        val top = ((size.height - system.height * step) / 2).roundToInt()

        fun picture(
            down: Int,
            filter: ColorFilter?,
        ) = drawImage(
            image = sheet,
            srcOffset = IntOffset(system.cell * 48, 0),
            srcSize = IntSize(system.width, system.height),
            dstOffset = IntOffset(left, top + down),
            dstSize = IntSize(system.width * step, system.height * step),
            colorFilter = filter,
            filterQuality = FilterQuality.None,
        )
        picture(2 * step, ColorFilter.tint(Color(background.red * 0.72f, background.green * 0.72f, background.blue * 0.72f)))
        picture(0, null)
    }
}
