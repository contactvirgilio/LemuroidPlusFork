package com.swordfish.lemuroid.app.mobile.feature.settings.general

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.swordfish.lemuroid.app.mobile.feature.main.MainNavigationRoutes
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.CartridgeFinish
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.CartridgeStyle
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelBlack
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelFont
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelGameMedia
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelGrey
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelHeart
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelIcon
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelIcons
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelSystemPicture
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelWhite
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.rememberPixelRegularTabIcons
import com.swordfish.lemuroid.lib.library.MetaSystemID
import com.swordfish.lemuroid.lib.library.db.entity.Game

/**
 * Settings > Library look in Pixel: a small Pixel library, side by side (owner, 2026-12-29, option
 * A), made of the library's own parts, so it follows the font, colours, tab icons, system icons,
 * cartridges and labels as they're chosen. Nothing in it can be tapped.
 */
@Composable
internal fun PixelLookPreview() {
    val regularIcons = rememberPixelRegularTabIcons()
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(152.dp)
                .background(PixelBlack)
                .border(0.5.dp, PixelGrey.copy(alpha = 0.6f))
                .padding(start = 8.dp, end = 8.dp, top = 7.dp, bottom = 4.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().height(22.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxHeight().background(PixelWhite, RoundedCornerShape(4.dp)).padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                TabIcon(PixelIcons.HOME, MainNavigationRoutes.HOME.selectedIcon, regularIcons, PixelBlack)
                PreviewText(stringResource(MainNavigationRoutes.HOME.titleId), PixelBlack, 11)
            }
            TabIcon(PixelIcons.FAVORITES, MainNavigationRoutes.FAVORITES.selectedIcon, regularIcons, PixelGrey)
            TabIcon(PixelIcons.SYSTEMS, MainNavigationRoutes.SYSTEMS.selectedIcon, regularIcons, PixelGrey)
            TabIcon(PixelIcons.SEARCH, MainNavigationRoutes.SEARCH.selectedIcon, regularIcons, PixelGrey)
            TabIcon(PixelIcons.ACTIVITY, MainNavigationRoutes.ACTIVITY.selectedIcon, regularIcons, PixelGrey)
            Spacer(modifier = Modifier.weight(1f))
            TabIcon(PixelIcons.GEAR, Icons.Filled.Settings, regularIcons, PixelWhite)
        }
        Row(modifier = Modifier.fillMaxWidth().weight(1f).padding(top = 5.dp)) {
            PixelGameMedia(
                modifier = Modifier.weight(0.42f).fillMaxHeight().padding(vertical = 5.dp),
                game = PREVIEW_GAME,
                style = PREVIEW_STYLE,
            )
            Column(modifier = Modifier.weight(0.58f).fillMaxHeight()) {
                PREVIEW_NAMES.forEachIndexed { index, name ->
                    val chosen = index == 0
                    Row(
                        modifier =
                            Modifier
                                .padding(bottom = 2.dp)
                                .fillMaxWidth()
                                .height(26.dp)
                                .background(if (chosen) PixelWhite else Color.Transparent, RoundedCornerShape(4.dp))
                                .padding(horizontal = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(modifier = Modifier.weight(1f)) { PreviewText(name, if (chosen) PixelBlack else PixelWhite, 13) }
                        if (index == 1) PixelHeart(Color(0xFFEC8078))
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                ) {
                    PREVIEW_SYSTEM_PICTURES.forEach { PixelSystemPicture(modifier = Modifier.size(24.dp), system = it) }
                }
            }
        }
    }
}

@Composable
private fun TabIcon(
    drawing: List<String>,
    regular: ImageVector,
    showRegular: Boolean,
    color: Color,
) {
    if (showRegular) {
        Icon(imageVector = regular, contentDescription = null, tint = color, modifier = Modifier.size(15.dp))
    } else {
        PixelIcon(drawing, color, 14.dp)
    }
}

@Composable
private fun PreviewText(
    text: String,
    color: Color,
    size: Int,
) {
    Text(text = text, color = color, fontFamily = PixelFont, fontSize = size.sp, lineHeight = (size + 4).sp, maxLines = 1, softWrap = false)
}

// Made-up games, the same in every language.
private val PREVIEW_NAMES = listOf("Star Garden", "Space Frogs", "Robot Island")

private val PREVIEW_GAME =
    Game(
        fileName = "Star Garden.sfc",
        fileUri = "preview",
        title = "Star Garden",
        systemId = "snes",
        developer = null,
        lastIndexedAt = 0L,
    )

/** Blue into violet, one of the two-colour labels. */
private val PREVIEW_STYLE = CartridgeStyle(89, CartridgeFinish.SPARKLY)

private val PREVIEW_SYSTEM_PICTURES = listOf(MetaSystemID.SNES, MetaSystemID.GB, MetaSystemID.N64, MetaSystemID.GENESIS)
