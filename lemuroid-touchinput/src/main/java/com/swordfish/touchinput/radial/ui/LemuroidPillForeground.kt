package com.swordfish.touchinput.radial.ui

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.luminance
import com.swordfish.touchinput.radial.LocalLemuroidPadTheme

/**
 * A long button (GameCube, owner's pick B, 2026-12-31). It takes [widthShare] by [heightShare] of its
 * place and is turned by [turn] degrees; its letter stays upright.
 */
@Composable
fun LemuroidPillForeground(
    modifier: Modifier = Modifier,
    pressed: State<Boolean>,
    label: String,
    labelScale: Float = 1f,
    widthShare: Float = 1f,
    heightShare: Float = 1f,
    turn: Float = 0f,
    pressedColor: Color? = null,
) {
    val theme = LocalLemuroidPadTheme.current
    val pressedTint = pressedColor?.let { if (it.luminance() > 0.5f) Color(0xFF1E1804) else Color.White }
    val fill =
        when {
            pressed.value && pressedColor != null -> pressedColor.copy(alpha = 0.9f)
            theme.outline -> if (pressed.value) theme.outlinePressedFill else Color.Transparent
            else -> theme.foregroundFill(pressed.value)
        }
    BoxWithConstraints(
        contentAlignment = Alignment.Center,
        modifier =
            modifier.fillMaxSize().padding(theme.foregroundPadding).drawBehind {
                val long = Size(size.width * widthShare, size.height * heightShare)
                val corner = Offset((size.width - long.width) / 2f, (size.height - long.height) / 2f)
                rotate(turn) {
                    drawRoundRect(fill, corner, long, CornerRadius(long.minDimension / 2f))
                    if (theme.outline) {
                        val line = theme.outlineStroke.toPx()
                        val inner = Size(long.width - line, long.height - line)
                        drawRoundRect(
                            color = theme.outlineColor,
                            topLeft = corner + Offset(line / 2f, line / 2f),
                            size = inner,
                            cornerRadius = CornerRadius(inner.minDimension / 2f),
                            style = Stroke(width = line),
                        )
                    }
                }
            },
    ) {
        LemuroidButtonForegroundLabel(label, labelScale, pressed, pressedTint)
    }
}
