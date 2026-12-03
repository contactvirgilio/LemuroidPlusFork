package com.swordfish.lemuroid.app.mobile.feature.systems

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import com.swordfish.lemuroid.R
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.LemuroidTexts
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.focusHighlight
import com.swordfish.lemuroid.app.shared.systems.MetaSystemInfo

/** Route argument for "All systems" (every game). */
const val ALL_SYSTEMS_ID = "ALL"

/** Charcoal: no system uses a dark neutral, so this card stands apart (owner, 2026-11-27). */
private val ALL_SYSTEMS_TILE = Color(0xFF2A2D34)

/**
 * "All systems": "All Games" lettering on a charcoal tile (the boss key picture was replaced, owner 2026-12-03).
 * Opens every game in one list.
 */
@Composable
fun AllSystemsCard(
    modifier: Modifier = Modifier,
    systems: List<MetaSystemInfo>,
    onClick: () -> Unit,
) {
    val context = LocalContext.current
    val total = systems.sumOf { it.count }
    val subtitle = remember(total) { context.getString(R.string.system_grid_details, total.toString()) }

    ElevatedCard(modifier = modifier.focusHighlight(), onClick = onClick) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(1.0f)
                        .background(ALL_SYSTEMS_TILE),
                contentAlignment = Alignment.Center,
            ) {
                // "All / Games" in the game tiles' bold monospace, on two lines so it stays big (owner, 2026-12-03).
                BoxWithConstraints(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    val size = with(LocalDensity.current) { (maxWidth * 0.26f).toSp() }
                    Text(
                        text = "All\nGames",
                        color = Color.White,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = size,
                        lineHeight = size * 1.05f,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            LemuroidTexts(title = stringResource(R.string.title_all_systems), subtitle = subtitle)
        }
    }
}
