package com.quickarc.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ArcMathTest {

    @Test
    fun `computeSlotPositions places 3 icons symmetrically above center`() {
        val center = ArcPoint(500f, 1800f)
        val positions = ArcMath.computeSlotPositions(center, radiusPx = 300f, slotCount = 3)

        assertEquals(3, positions.size)
        // Middle icon should be directly above center
        assertEquals(500f, positions[1].x, 0.5f)
        assertEquals(1500f, positions[1].y, 0.5f)
        // Left and right icons should be symmetric
        assertTrue(positions[0].x < center.x)
        assertTrue(positions[2].x > center.x)
        assertEquals(positions[0].y, positions[2].y, 0.5f)
    }

    @Test
    fun `resolveSectorIndex returns null inside dead zone`() {
        val origin = ArcPoint(500f, 1800f)
        val inside = ArcPoint(510f, 1790f)
        assertNull(
            ArcMath.resolveSectorIndex(
                origin = origin,
                touch = inside,
                deadZoneRadiusPx = 80f,
                slotCount = 3
            )
        )
    }

    @Test
    fun `resolveSectorIndex snaps to left, center, and right sectors for 3 slots`() {
        val origin = ArcPoint(500f, 1800f)
        val deadZone = 60f

        // Straight up -> slot 1
        assertEquals(1, ArcMath.resolveSectorIndex(origin, ArcPoint(500f, 1500f), deadZone, 3))
        // Up-left -> slot 0
        assertEquals(0, ArcMath.resolveSectorIndex(origin, ArcPoint(300f, 1620f), deadZone, 3))
        // Up-right -> slot 2
        assertEquals(2, ArcMath.resolveSectorIndex(origin, ArcPoint(700f, 1620f), deadZone, 3))
    }

    @Test
    fun `resolveSectorIndex returns null when pulled down into cancel zone`() {
        val origin = ArcPoint(500f, 1800f)
        assertNull(ArcMath.resolveSectorIndex(origin, ArcPoint(500f, 1920f), 60f, 3))
    }
}
