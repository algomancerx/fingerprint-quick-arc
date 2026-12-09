package com.quickarc.common

sealed interface GestureState {
    data object Idle : GestureState
    data class Holding(val origin: ArcPoint, val startTimeMs: Long) : GestureState
    data class ArcOpen(
        val origin: ArcPoint,
        val touch: ArcPoint,
        val highlightedIndex: Int?
    ) : GestureState
    data class Completed(val executedSlotIndex: Int) : GestureState
    data object Cancelled : GestureState
}

interface GestureCallbacks {
    fun onArcOpened()
    fun onSlotSnapped(slotIndex: Int)
    fun onExecuteSlot(slotIndex: Int)
    fun onCancelled()
}

/**
 * Shared state machine for both SystemUI overlay and Live Practice Pad.
 */
class GestureEngine(
    private var config: QuickArcConfig,
    private var deadZoneRadiusPx: Float,
    private val callbacks: GestureCallbacks
) {
    var state: GestureState = GestureState.Idle
        private set

    fun updateConfig(newConfig: QuickArcConfig, deadZonePx: Float) {
        config = newConfig
        deadZoneRadiusPx = deadZonePx
    }

    fun onDown(origin: ArcPoint, nowMs: Long) {
        state = GestureState.Holding(origin = origin, startTimeMs = nowMs)
    }

    /**
     * Called periodically or on move to promote Holding -> ArcOpen once holdDelayMs elapses.
     */
    fun onTick(nowMs: Long, currentTouch: ArcPoint? = null) {
        val current = state
        if (current is GestureState.Holding) {
            if (nowMs - current.startTimeMs >= config.holdDelayMs) {
                val touch = currentTouch ?: current.origin
                val highlighted = ArcMath.resolveSectorIndex(
                    origin = current.origin,
                    touch = touch,
                    deadZoneRadiusPx = deadZoneRadiusPx,
                    slotCount = config.iconCount
                )
                state = GestureState.ArcOpen(
                    origin = current.origin,
                    touch = touch,
                    highlightedIndex = highlighted
                )
                callbacks.onArcOpened()
                if (highlighted != null) {
                    callbacks.onSlotSnapped(highlighted)
                }
            }
        }
    }

    fun onMove(touch: ArcPoint, nowMs: Long) {
        when (val current = state) {
            is GestureState.Holding -> {
                onTick(nowMs, touch)
            }
            is GestureState.ArcOpen -> {
                val nextIndex = ArcMath.resolveSectorIndex(
                    origin = current.origin,
                    touch = touch,
                    deadZoneRadiusPx = deadZoneRadiusPx,
                    slotCount = config.iconCount
                )
                if (nextIndex != current.highlightedIndex && nextIndex != null) {
                    callbacks.onSlotSnapped(nextIndex)
                }
                state = current.copy(touch = touch, highlightedIndex = nextIndex)
            }
            else -> Unit
        }
    }

    fun onUp(touch: ArcPoint, nowMs: Long) {
        when (val current = state) {
            is GestureState.Holding -> {
                // Released before hold delay completed -> normal uninterrupted unlock
                state = GestureState.Cancelled
                callbacks.onCancelled()
            }
            is GestureState.ArcOpen -> {
                val finalIndex = ArcMath.resolveSectorIndex(
                    origin = current.origin,
                    touch = touch,
                    deadZoneRadiusPx = deadZoneRadiusPx,
                    slotCount = config.iconCount
                )
                if (finalIndex != null) {
                    state = GestureState.Completed(finalIndex)
                    callbacks.onExecuteSlot(finalIndex)
                } else {
                    state = GestureState.Cancelled
                    callbacks.onCancelled()
                }
            }
            else -> {
                state = GestureState.Idle
            }
        }
    }

    fun cancel() {
        if (state !is GestureState.Idle && state !is GestureState.Cancelled) {
            state = GestureState.Cancelled
            callbacks.onCancelled()
        }
    }

    fun reset() {
        state = GestureState.Idle
    }
}
