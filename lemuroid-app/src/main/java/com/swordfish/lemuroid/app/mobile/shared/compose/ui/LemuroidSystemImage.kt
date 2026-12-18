package com.swordfish.lemuroid.app.mobile.shared.compose.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.swordfish.lemuroid.app.shared.systems.MetaSystemInfo
import com.swordfish.lemuroid.app.shared.tiles.SystemTileColors
import com.swordfish.lemuroid.lib.library.MetaSystemID

@Composable
fun LemuroidSystemImage(system: MetaSystemInfo) {
    val tileColors = SystemTileColors.forMetaSystem(system.metaSystem)
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .aspectRatio(1.0f)
                .background(Color(tileColors.base)),
        contentAlignment = Alignment.Center,
    ) {
        if (SystemTileColors.letterSystems) {
            LetterTileText(systemLetters(system.metaSystem), Color(tileColors.text))
        } else {
            Image(
                modifier = Modifier.fillMaxSize(0.75f),
                painter = painterResource(id = system.metaSystem.imageResId),
                contentDescription = stringResource(id = system.metaSystem.titleResId),
                contentScale = ContentScale.FillBounds,
                // The logos are white, so on the soft colors they are drawn dark instead.
                colorFilter = if (SystemTileColors.pastelEnabled) ColorFilter.tint(Color(tileColors.text)) else null,
            )
        }
    }
}

/** Short letters for each system's letter tile (owner, 2026-12-08; arcade is "ARC"). */
fun systemLetters(meta: MetaSystemID): String =
    when (meta) {
        MetaSystemID.NES -> "NES"
        MetaSystemID.SNES -> "SNES"
        MetaSystemID.GENESIS -> "MD"
        MetaSystemID.GB -> "GB"
        MetaSystemID.GBC -> "GBC"
        MetaSystemID.GBA -> "GBA"
        MetaSystemID.N64 -> "N64"
        MetaSystemID.SMS -> "SMS"
        MetaSystemID.PSP -> "PSP"
        MetaSystemID.NDS -> "NDS"
        MetaSystemID.GG -> "GG"
        MetaSystemID.ATARI2600 -> "2600"
        MetaSystemID.PSX -> "PS1"
        MetaSystemID.PS2 -> "PS2"
        MetaSystemID.GC -> "GC"
        MetaSystemID.ARCADE -> "ARC"
        MetaSystemID.ATARI7800 -> "7800"
        MetaSystemID.LYNX -> "LYNX"
        MetaSystemID.PC_ENGINE -> "PCE"
        MetaSystemID.NGP -> "NGP"
        MetaSystemID.WS -> "WS"
        MetaSystemID.DOS -> "DOS"
        MetaSystemID.NINTENDO_3DS -> "3DS"
    }

/** Letters for an app's letter tile: same rule as game tiles (up to 3 capitals and digits). */
fun appLetters(label: String): String =
    label.filter { it.isDigit() || it.isUpperCase() || it == '&' }.take(3).ifBlank { label.take(1) }.uppercase()

/** Bold monospace letters, as on game tiles, sized to the tile (smaller for 4 letters). */
@Composable
fun LetterTileText(
    letters: String,
    color: Color,
) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val factor = if (letters.length > 3) 0.24f else 0.3f
        val size = with(LocalDensity.current) { (maxWidth * factor).toSp() }
        Text(
            text = letters,
            color = color,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = size,
            maxLines = 1,
        )
    }
}
