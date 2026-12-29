package com.swordfish.lemuroid.common.graphics

import androidx.core.graphics.ColorUtils

object ColorUtils {
    fun color(
        hue: Float,
        saturation: Float = 0.5f,
        lightness: Float = 0.5f,
    ): Int {
        return ColorUtils.HSLToColor(floatArrayOf(hue * 360f, saturation, lightness))
    }
}
