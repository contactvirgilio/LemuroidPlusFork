package com.swordfish.lemuroid.app.mobile.feature.main

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.swordfish.lemuroid.R
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.CartridgeFinish
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.CartridgePalette
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.CartridgeStyle
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.CartridgeStyles
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.GameMediaImage
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.finishesFor
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.isDiscMedia
import com.swordfish.lemuroid.lib.library.db.entity.Game

/**
 * Pick a cartridge's (or disc's) color: a finish, then one of the predefined colors (owner, 2026-12-03:
 * 16 colors; cartridges: sparkly, metallic, pearl (matte, clear and glow removed); discs: colour only, no finish row).
 */
@Composable
fun CartridgeColorDialog(
    game: Game,
    onDismiss: () -> Unit,
    onSaved: () -> Unit,
) {
    val context = LocalContext.current
    val disc = remember(game.id) { isDiscMedia(game) }
    val finishes = remember(game.id) { finishesFor(game) }
    val saved = remember(game.id) { CartridgeStyles.get(game) }
    var color by remember { mutableStateOf(saved?.color) }
    var finish by remember { mutableStateOf(saved?.finish?.takeIf { it in finishes } ?: finishes.first()) }
    val choice = color?.let { CartridgeStyle(it, finish) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text =
                    stringResource(
                        id = if (disc) R.string.game_context_menu_disc_color else R.string.game_context_menu_cartridge_color,
                    ),
            )
        },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                GameMediaImage(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .height(140.dp),
                    game = game,
                    style = choice,
                )
                if (finishes.size > 1) {
                    Text(
                        modifier = Modifier.padding(top = 12.dp, bottom = 6.dp),
                        text = stringResource(id = R.string.cartridge_color_finish),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    finishes.chunked(3).forEach { row ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            row.forEach { option ->
                                FinishChip(
                                    modifier = Modifier.weight(1f),
                                    label = stringResource(id = finishName(option)),
                                    selected = option == finish,
                                    onClick = { finish = option },
                                )
                            }
                            // Short last row: keep chips the same width.
                            repeat(3 - row.size) { androidx.compose.foundation.layout.Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
                Text(
                    modifier = Modifier.padding(top = 8.dp, bottom = 6.dp),
                    text = stringResource(id = R.string.cartridge_color_colour),
                    style = MaterialTheme.typography.titleSmall,
                )
                CartridgePalette.colors.indices.chunked(8).forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        row.forEach { index ->
                            val shape = RoundedCornerShape(8.dp)
                            Box(
                                modifier =
                                    Modifier
                                        .weight(1f)
                                        .aspectRatio(1f)
                                        .clip(shape)
                                        .background(swatchBrush(CartridgePalette.colors[index], finish))
                                        // Only the picked colour gets a ring: a 0 dp border still draws a hairline.
                                        .then(
                                            if (color == index) {
                                                Modifier.border(BorderStroke(3.dp, MaterialTheme.colorScheme.onSurface), shape)
                                            } else {
                                                Modifier
                                            },
                                        )
                                        .clickable { color = index },
                            )
                        }
                    }
                }
                TextButton(
                    modifier = Modifier.padding(top = 8.dp),
                    onClick = { color = null },
                ) {
                    Text(text = stringResource(id = R.string.cartridge_color_original))
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    CartridgeStyles.set(context, game, choice)
                    onSaved()
                },
            ) {
                Text(text = stringResource(id = R.string.cartridge_color_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(id = R.string.cartridge_color_cancel))
            }
        },
    )
}

@Composable
private fun FinishChip(
    modifier: Modifier,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(50)
    Box(
        modifier =
            modifier
                .height(34.dp)
                .clip(shape)
                .background(
                    if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.surfaceVariant,
                )
                .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

private fun finishName(finish: CartridgeFinish): Int =
    when (finish) {
        CartridgeFinish.MATTE -> R.string.cartridge_color_matte
        CartridgeFinish.SPARKLY -> R.string.cartridge_color_sparkly
        CartridgeFinish.CLEAR -> R.string.cartridge_color_clear
        CartridgeFinish.METALLIC -> R.string.cartridge_color_metallic
        CartridgeFinish.PEARL -> R.string.cartridge_color_pearl
        CartridgeFinish.GLOW -> R.string.cartridge_color_glow
        CartridgeFinish.RAINBOW -> R.string.cartridge_color_rainbow
    }

private fun swatchBrush(
    color: Color,
    finish: CartridgeFinish,
): Brush =
    when (finish) {
        CartridgeFinish.SPARKLY, CartridgeFinish.METALLIC ->
            Brush.linearGradient(listOf(lerp(color, Color.Black, 0.45f), color, lerp(color, Color.White, 0.5f)))
        CartridgeFinish.PEARL -> Brush.linearGradient(listOf(color, lerp(color, Color.White, 0.55f), color))
        CartridgeFinish.CLEAR -> Brush.linearGradient(listOf(color.copy(alpha = 0.55f), color.copy(alpha = 0.55f)))
        CartridgeFinish.GLOW -> Brush.radialGradient(listOf(lerp(color, Color.White, 0.45f), color))
        CartridgeFinish.RAINBOW ->
            Brush.linearGradient(listOf(color, lerp(color, Color(0xFF6BC8FF), 0.35f), lerp(color, Color(0xFFFF6B6B), 0.35f)))
        CartridgeFinish.MATTE -> Brush.linearGradient(listOf(color, color))
    }
