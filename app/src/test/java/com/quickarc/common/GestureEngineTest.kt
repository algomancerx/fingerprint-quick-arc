package com.quickarc.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GestureEngineTest {

    private class RecordingCallbacks : GestureCallbacks {
        var arcOpenedCount = 0
        val snappedSlots = mutableListOf<Int>()
        val executedSlots = mutableListOf<Int>()
        var cancelledCount = 0

        override fun onArcOpened() { arcOpenedCount++ }
        override fun onSlotSnapped(slotIndex: Int) { snappedSlots.add(slotIndex) }
        override fun onExecuteSlot(slotIndex: Int) { executedSlots.add(slotIndex) }
        override fun onCancelled() { cancelledCount++ }
    }

    @Test
    fun `releasing before holdDelayMs cancels cleanly without opening arc`() {
        val callbacks = RecordingCallbacks()
        val engine = GestureEngine(QuickArcConfig(holdDelayMs = 350), deadZoneRadiusPx = 60f, callbacks)
        val origin = ArcPoint(500f, 1800f)

        engine.onDown(origin, nowMs = 1000L)
        engine.onUp(origin, nowMs = 1200L)

        assertEquals(0, callbacks.arcOpenedCount)
        assertEquals(1, callbacks.cancelledCount)
        assertTrue(engine.state is GestureState.Cancelled)
    }

    @Test
    fun `holding past holdDelayMs opens arc, snaps on move, and executes on up`() {
        val callbacks = RecordingCallbacks()
        val engine = GestureEngine(QuickArcConfig(holdDelayMs = 350, iconCount = 3), deadZoneRadiusPx = 60f, callbacks)
        val origin = ArcPoint(500f, 1800f)

        engine.onDown(origin, nowMs = 1000L)
        engine.onTick(nowMs = 1350L)
        assertEquals(1, callbacks.arcOpenedCount)
        assertTrue(engine.state is GestureState.ArcOpen)

        // Move straight up -> snaps to slot 1
        engine.onMove(ArcPoint(500f, 1550f), nowMs = 1400L)
        assertEquals(listOf(1), callbacks.snappedSlots)

        // Move further up in same sector -> should NOT re-trigger snap haptic
        engine.onMove(ArcPoint(500f, 1450f), nowMs = 1420L)
        assertEquals(listOf(1), callbacks.snappedSlots)

        // Release -> executes slot 1
        engine.onUp(ArcPoint(500f, 1450f), nowMs = 1450L)
        assertEquals(listOf(1), callbacks.executedSlots)
        assertTrue(engine.state is GestureState.Completed)
    }
}
