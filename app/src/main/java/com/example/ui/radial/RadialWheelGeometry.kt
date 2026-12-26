package com.example.ui.radial

import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

object RadialWheelGeometry {

    /**
     * Converts touch vector (dx, dy) relative to wheel center into a slice index [0, count - 1],
     * or null when inside the inner dead-zone or outside cancel range.
     *
     * Slice 0 sits centered at top (-90° / 12 o'clock) and progresses clockwise.
     */
    fun hitTestSlice(
        dx: Float,
        dy: Float,
        sliceCount: Int,
        innerDeadZonePx: Float,
        maxOuterRadiusPx: Float = Float.POSITIVE_INFINITY
    ): Int? {
        if (sliceCount <= 0) return null
        val distance = hypot(dx.toDouble(), dy.toDouble()).toFloat()
        if (distance < innerDeadZonePx || distance > maxOuterRadiusPx) return null

        val sweepDeg = 360f / sliceCount
        // Raw angle where 0° = +X, 90° = +Y (clockwise on screen)
        val rawDeg = (atan2(dy.toDouble(), dx.toDouble()) * (180.0 / PI)).toFloat()
        // Shift so slice 0 starts at -90° - sweep/2 (centered straight up at 12 o'clock)
        val shifted = ((rawDeg + 90f + sweepDeg / 2f) % 360f + 360f) % 360f
        return (shifted / sweepDeg).toInt().coerceIn(0, sliceCount - 1)
    }

    /**
     * Start angle (in Canvas drawArc degrees) for slice [index], centered at 12 o'clock for index 0.
     */
    fun sliceStartAngleDeg(index: Int, sliceCount: Int): Float {
        if (sliceCount <= 0) return -90f
        val sweep = 360f / sliceCount
        return -90f - sweep / 2f + index * sweep
    }

    /**
     * Center angle (in degrees, Canvas coordinates) for slice [index].
     */
    fun sliceCenterAngleDeg(index: Int, sliceCount: Int): Float {
        if (sliceCount <= 0) return -90f
        val sweep = 360f / sliceCount
        return -90f + index * sweep
    }

    fun pointOnCircle(
        centerX: Float,
        centerY: Float,
        radius: Float,
        angleDeg: Float
    ): Pair<Float, Float> {
        val rad = angleDeg * (PI / 180.0)
        return (centerX + radius * cos(rad).toFloat()) to (centerY + radius * sin(rad).toFloat())
    }
}
