package com.swordfish.lemuroid.common.math

import kotlin.math.sqrt

fun linearInterpolation(
    t: Float,
    a: Float,
    b: Float,
) = (a * (1.0f - t)) + (b * t)

object MathUtils {
    fun distance(
        x1: Float,
        x2: Float,
        y1: Float,
        y2: Float,
    ): Float {
        return sqrt((x1 - x2) * (x1 - x2) + (y1 - y2) * (y1 - y2))
    }

}
