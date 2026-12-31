package com.swordfish.touchinput.radial.ui

import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import com.swordfish.lemuroid.common.compose.textUnit
import com.swordfish.touchinput.radial.LocalLemuroidPadTheme

@Composable
fun LemuroidButtonForeground(
    modifier: Modifier = Modifier,
    pressed: State<Boolean>,
    pressedColor: Color? = null,
    rectangle: Boolean = false,
    label: (@Composable BoxWithConstraintsScope.() -> Unit),
    icon: (@Composable BoxWithConstraintsScope.() -> Unit),
) {
    val theme = LocalLemuroidPadTheme.current

    if (theme.outline) {
        val fill =
            when {
                rectangle -> Color.Transparent
                pressed.value && pressedColor != null -> pressedColor.copy(alpha = 0.9f)
                pressed.value -> theme.outlinePressedFill
                else -> Color.Transparent
            }
        OutlineSurface(
            modifier = modifier.fillMaxSize().padding(theme.foregroundPadding),
            rectangle = rectangle,
            fillColor = fill,
            // d-pad arms draw no outline: the plus-shaped outline comes from the composite
            strokeColor = if (rectangle) Color.Transparent else theme.outlineColor,
            strokeWidth = theme.outlineStroke,
            content = {
                icon()
                label()
            },
        )
        return
    }

    GlassSurface(
        modifier = modifier.fillMaxSize().padding(theme.foregroundPadding),
        fillColor =
            if (pressed.value && pressedColor != null) {
                pressedColor.copy(alpha = 0.9f)
            } else {
                theme.foregroundFill(pressed.value)
            },
        shadowColor = theme.level3Shadow,
        shadowWidth = theme.level3ShadowWidth,
        content = {
            icon()
            label()
        },
    )
}

@Composable
fun LemuroidButtonForeground(
    modifier: Modifier = Modifier,
    pressed: State<Boolean>,
    label: String? = null,
    icon: Int? = null,
    iconScale: Float = 0.5f,
    labelScale: Float = 1.0f,
    pressedColor: Color? = null,
    rectangle: Boolean = false,
) {
    // Light colors (yellow) get dark lettering, the others white.
    val pressedTint = pressedColor?.let { if (it.luminance() > 0.5f) Color(0xFF1E1804) else Color.White }
    LemuroidButtonForeground(
        modifier = modifier,
        pressed = pressed,
        pressedColor = pressedColor,
        rectangle = rectangle,
        label = { LemuroidButtonForegroundLabel(label, labelScale, pressed, pressedTint) },
        icon = { LemuroidButtonForegroundIcon(icon, iconScale, pressed, pressedTint) },
    )
}

@Composable
private fun BoxWithConstraintsScope.LemuroidButtonForegroundIcon(
    icon: Int?,
    scale: Float,
    pressedState: State<Boolean>,
    pressedTint: Color? = null,
) {
    if (icon == null) return

    val tint =
        if (pressedState.value && pressedTint != null) {
            pressedTint
        } else {
            LocalLemuroidPadTheme.current.icons(pressedState.value)
        }
    val pixelRows = com.swordfish.touchinput.radial.LocalLemuroidPadPixelIcons.current?.invoke(icon)
    if (pixelRows != null) {
        PixelGrid(pixelRows, tint, Modifier.size(maxWidth * scale, maxHeight * scale))
        return
    }

    Icon(
        modifier = Modifier.size(maxWidth * scale, maxHeight * scale),
        painter = painterResource(icon),
        contentDescription = "",
        tint =
            if (pressedState.value && pressedTint != null) {
                pressedTint
            } else {
                LocalLemuroidPadTheme.current.icons(pressedState.value)
            },
    )
}

@Composable
internal fun BoxWithConstraintsScope.LemuroidButtonForegroundLabel(
    label: String?,
    scale: Float,
    pressedState: State<Boolean>,
    pressedTint: Color? = null,
) {
    if (label == null) return
    val labelFont = com.swordfish.touchinput.radial.LocalLemuroidPadLabelFont.current
    val fontSize = minOf(maxHeight * 0.5f * scale, maxWidth / label.length * scale) * (labelFont?.scale ?: 1f)
    Text(
        modifier = Modifier.wrapContentSize(),
        textAlign = TextAlign.Center,
        fontWeight = if (labelFont == null) FontWeight.Bold else null,
        fontFamily = labelFont?.family,
        text = label,
        color =
            if (pressedState.value && pressedTint != null) {
                pressedTint
            } else {
                LocalLemuroidPadTheme.current.icons(pressedState.value)
            },
        fontSize = fontSize.textUnit(),
    )
}

/** Pixel theme: an icon as a pixel grid (rows of '#' and '.', 14 cells wide), centred. */
@Composable
internal fun PixelGrid(
    rows: List<String>,
    tint: Color,
    modifier: Modifier,
) {
    androidx.compose.foundation.Canvas(modifier = modifier) {
        val cell = minOf(size.width, size.height) / 14f
        val left = (size.width - cell * 14f) / 2f
        val top = (size.height - cell * rows.size) / 2f
        rows.forEachIndexed { y, row ->
            row.forEachIndexed { x, c ->
                if (c == '#') {
                    drawRect(
                        tint,
                        androidx.compose.ui.geometry.Offset(left + x * cell, top + y * cell),
                        androidx.compose.ui.geometry.Size(cell + 0.5f, cell + 0.5f),
                    )
                }
            }
        }
    }
}
