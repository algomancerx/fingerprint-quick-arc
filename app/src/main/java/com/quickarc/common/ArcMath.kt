package com.quickarc.common

import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

data class ArcPoint(val x: Float, val y: Float)

/**
 * Pure math utilities for the radial top-arc layout and directional sector snapping.
 * Screen coordinate convention: +X is right, +Y is down, so straight up is -90 degrees.
 */
object ArcMath {

    private const val UP_ANGLE_DEG = -90.0

    /**
     * Computes the sweep angle in degrees based on the number of icons (2..5)
     * so 2 icons feel compact and 5 icons have comfortable breathing room.
     */
    fun sweepDegreesForCount(slotCount: Int): Float = when (slotCount.coerceIn(2, 5)) {
        2 -> 84f
        3 -> 124f
        4 -> 148f
        5 -> 164f
        else -> 124f
    }

    /**
     * Computes (x, y) positions for [slotCount] icons arranged in a balanced top arc
     * centered above [center] at distance [radiusPx].
     */
    fun computeSlotPositions(
        center: ArcPoint,
        radiusPx: Float,
        slotCount: Int,
        sweepDegrees: Float = sweepDegreesForCount(slotCount)
    ): List<ArcPoint> {
        val count = slotCount.coerceIn(1, QuickArcConfig.MAX_ICON_COUNT)
        if (count == 1) {
            return listOf(ArcPoint(center.x, center.y - radiusPx))
        }
        val startAngleDeg = UP_ANGLE_DEG - (sweepDegrees / 2.0)
        val stepDeg = sweepDegrees.toDouble() / (count - 1)
        return List(count) { index ->
            val angleRad = (startAngleDeg + index * stepDeg) * PI / 180.0
            ArcPoint(
                x = center.x + (radiusPx * cos(angleRad)).toFloat(),
                y = center.y + (radiusPx * sin(angleRad)).toFloat()
            )
        }
    }

    /**
     * Resolves which slot index (0 until [slotCount]) the user's [touch] coordinate snaps to,
     * or `null` if the thumb is inside the center dead-zone or pulled down into the cancel zone.
     */
    fun resolveSectorIndex(
        origin: ArcPoint,
        touch: ArcPoint,
        deadZoneRadiusPx: Float,
        slotCount: Int,
        sweepDegrees: Float = sweepDegreesForCount(slotCount)
    ): Int? {
        val count = slotCount.coerceIn(1, QuickArcConfig.MAX_ICON_COUNT)
        val dx = touch.x - origin.x
        val dy = touch.y - origin.y
        val distance = hypot(dx.toDouble(), dy.toDouble()).toFloat()

        if (distance <= deadZoneRadiusPx) {
            return null
        }

        // Cancel if user deliberately slides well below the origin
        if (dy > deadZoneRadiusPx * 0.75f) {
            return null
        }

        if (count == 1) return 0

        // Angle in degrees in [-180, 180], where -90 is straight up.
        val angleDeg = atan2(dy.toDouble(), dx.toDouble()) * 180.0 / PI
        // Relative to straight up (-90), so 0 is straight up, negative is left, positive is right.
        var relDeg = angleDeg - UP_ANGLE_DEG
        while (relDeg > 180.0) relDeg -= 360.0
        while (relDeg < -180.0) relDeg += 360.0

        val halfSweep = sweepDegrees / 2.0
        val stepDeg = sweepDegrees.toDouble() / (count - 1)
        val clamped = relDeg.coerceIn(-halfSweep, halfSweep)
        val rawIndex = ((clamped + halfSweep) / stepDeg).roundToInt()
        return rawIndex.coerceIn(0, count - 1)
    }
}
