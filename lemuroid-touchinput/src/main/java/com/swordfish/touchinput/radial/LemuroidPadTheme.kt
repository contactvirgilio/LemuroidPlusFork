package com.swordfish.touchinput.radial

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.DefaultShadowColor
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

class LemuroidPadTheme(val outline: Boolean = false) {
    private fun gray(
        luminosity: Float,
        opacity: Float,
    ): Color {
        return Color(luminosity, luminosity, luminosity, opacity)
    }

    val foregroundPadding: Dp = 8.dp
    val padding: Dp = 4.dp

    private val icons = gray(0.0f, 0.50f)
    private val iconsPressed = gray(1.0f, 0.50f)

    // Outline skin: black background, thin light outlines, coloured buttons when pressed.
    val outlineStroke: Dp = 3.dp
    val outlineColor = gray(1.0f, 0.60f)
    val outlinePressedFill = gray(1.0f, 0.20f)
    private val outlineIcons = gray(1.0f, 0.80f)

    private val level3Fill = gray(1.0f, 0.50f)
    private val level3FillPressed = gray(0.0f, 0.50f)
    val level3Shadow = DefaultShadowColor.copy(0.05f)
    val level3ShadowWidth = 4.dp

    private val level2Fill = gray(1.0f, 0.125f)
    private val level2FillPressed = gray(0.0f, 0.125f)
    val level2Shadow = DefaultShadowColor.copy(0.05f)
    val level2ShadowWidth = 4.dp

    val level1Fill = gray(1.0f, 0.10f)
    val level1Shadow = DefaultShadowColor.copy(0.10f)
    val level1ShadowWidth = 4.dp

    val level0CornerRadius = 0.dp
    val level0Fill = gray(1.0f, 0.05f)
    val level0Shadow = DefaultShadowColor.copy(0.10f)
    val level0ShadowWidth = 2.dp

    fun compositeFill(pressed: Boolean): Color {
        return if (pressed) {
            level2FillPressed
        } else {
            level2Fill
        }
    }

    fun foregroundFill(pressed: Boolean): Color {
        return if (pressed) {
            level3FillPressed
        } else {
            level3Fill
        }
    }

    fun icons(pressed: Boolean): Color {
        return when {
            outline && pressed -> Color.White
            outline -> outlineIcons
            pressed -> iconsPressed
            else -> icons
        }
    }
}

val LocalLemuroidPadTheme =
    compositionLocalOf<LemuroidPadTheme> {
        error("LemuroidPadTheme is missing")
    }

/**
 * Lemuroid Plus (owner, 2026-12-22): the font of the button labels (A, B, START...). Null keeps the
 * normal bold font; the Pixel theme gives its pixel font, with [scale] so wide fonts still fit.
 */
data class LemuroidPadLabelFont(
    val family: androidx.compose.ui.text.font.FontFamily,
    val scale: Float = 1f,
)

val LocalLemuroidPadLabelFont = androidx.compose.runtime.staticCompositionLocalOf<LemuroidPadLabelFont?> { null }

/**
 * Lemuroid Plus (owner, 2026-12-22): icons drawn as pixel grids instead of their pictures (Pixel
 * theme: Select, Start, the D-pad arrows). Maps an icon's drawable to rows of '#' and '.', or null.
 */
val LocalLemuroidPadPixelIcons = androidx.compose.runtime.staticCompositionLocalOf<((Int) -> List<String>?)?> { null }
