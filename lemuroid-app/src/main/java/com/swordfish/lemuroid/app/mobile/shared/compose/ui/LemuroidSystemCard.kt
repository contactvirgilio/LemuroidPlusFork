package com.swordfish.lemuroid.app.mobile.shared.compose.ui

import androidx.compose.ui.unit.dp
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.ElevatedCard
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.swordfish.lemuroid.R
import com.swordfish.lemuroid.app.shared.systems.MetaSystemInfo

@Composable
fun LemuroidSystemCard(
    modifier: Modifier = Modifier,
    system: MetaSystemInfo,
    onClick: () -> Unit,
) {
    val context = LocalContext.current

    val title =
        remember(system.metaSystem.titleResId) {
            system.getName(context)
        }

    val subtitle =
        remember(system.metaSystem.titleResId) {
            context.getString(
                R.string.system_grid_details,
                system.count.toString(),
            )
        }

    // Tiles style: a rounded square with the name below, no card, like the game tiles (owner, 2026-12-11).
    if (isTileStyle()) {
        RoundedTile(modifier = modifier, onClick = onClick, tile = { LemuroidSystemImage(system) }) {
            LemuroidTexts(title = title, subtitle = subtitle)
        }
        return
    }

    ElevatedCard(
        modifier = modifier.focusHighlight(),
        onClick = onClick,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth(),
        ) {
            LemuroidSystemImage(system)
            LemuroidTexts(title = title, subtitle = subtitle)
        }
    }
}

/** Tiles style (not Cartridges, not Screenshots). */
@Composable
fun isTileStyle(): Boolean =
    !com.swordfish.lemuroid.app.shared.screenshots.rememberScreenshotStyle() && !rememberMediaView()

/** A rounded-square tile with its texts underneath on the background, no card (owner, 2026-12-11). */
@Composable
fun RoundedTile(
    modifier: Modifier,
    onClick: () -> Unit,
    tile: @Composable () -> Unit,
    texts: @Composable () -> Unit,
) {
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp)
    Column(
        modifier =
            modifier
                .focusHighlight(shape = shape)
                .fillMaxWidth()
                .clickable(onClick = onClick),
    ) {
        androidx.compose.foundation.layout.Box(modifier = Modifier.fillMaxWidth().clip(shape)) { tile() }
        texts()
    }
}
