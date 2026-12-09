package com.quickarc.app.ui.components

import android.os.SystemClock
import android.view.HapticFeedbackConstants
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.quickarc.R
import com.quickarc.common.ArcPoint
import com.quickarc.common.GestureCallbacks
import com.quickarc.common.GestureEngine
import com.quickarc.common.GestureState
import com.quickarc.common.QuickArcConfig
import com.quickarc.common.ShortcutAction
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun LivePracticePad(
    config: QuickArcConfig,
    onActionTriggered: (ShortcutAction) -> Unit,
    modifier: Modifier = Modifier
) {
    val view = LocalView.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    val latestConfig by rememberUpdatedState(config)
    val latestOnActionTriggered by rememberUpdatedState(onActionTriggered)

    val deadZonePx = with(density) { config.deadZoneRadiusDp.dp.toPx() }
    var isExpanded by remember { mutableStateOf(false) }
    var gestureState by remember { mutableStateOf<GestureState>(GestureState.Idle) }
    var lastResult by remember { mutableStateOf<String?>(null) }
    var holdTimerJob by remember { mutableStateOf<Job?>(null) }

    val callbacks = remember(view) {
        object : GestureCallbacks {
            override fun onArcOpened() {
                if (latestConfig.hapticsEnabled) {
                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                }
            }

            override fun onSlotSnapped(slotIndex: Int) {
                if (latestConfig.hapticsEnabled) {
                    view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
                }
            }

            override fun onExecuteSlot(slotIndex: Int) {
                val action = latestConfig.activeSlots().getOrNull(slotIndex)?.action
                if (action != null) {
                    lastResult = "Launched: ${action.label}"
                    latestOnActionTriggered(action)
                } else {
                    lastResult = "Empty slot ${slotIndex + 1}"
                }
            }

            override fun onCancelled() {
                lastResult = null
            }
        }
    }

    val engine = remember {
        GestureEngine(config = latestConfig, deadZoneRadiusPx = deadZonePx, callbacks = callbacks)
    }
    engine.updateConfig(latestConfig, deadZonePx)

    val isHolding = gestureState is GestureState.Holding
    val isArcOpen = gestureState is GestureState.ArcOpen

    val padHeight by animateDpAsState(
        targetValue = if (isExpanded) 296.dp else 80.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "padHeight"
    )
    val padBg by animateColorAsState(
        targetValue = if (isArcOpen) {
            MaterialTheme.colorScheme.surfaceContainerHighest
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        label = "padBg"
    )
    val scannerScale by animateFloatAsState(
        targetValue = when {
            isArcOpen -> 0.9f
            isHolding -> 1.12f
            else -> 1.0f
        },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "scannerScale"
    )

    Surface(
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        color = padBg,
        tonalElevation = 6.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .height(padHeight)
                .then(
                    if (isExpanded) {
                        Modifier.pointerInput(Unit) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                val origin = ArcPoint(down.position.x, down.position.y)
                                val startMs = SystemClock.uptimeMillis()
                                lastResult = null
                                engine.onDown(origin, startMs)
                                gestureState = engine.state

                                holdTimerJob?.cancel()
                                holdTimerJob = scope.launch {
                                    delay(latestConfig.holdDelayMs.toLong())
                                    engine.onTick(SystemClock.uptimeMillis())
                                    gestureState = engine.state
                                }

                                var currentPos = origin
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id }
                                        ?: event.changes.firstOrNull()
                                    if (change == null || !change.pressed) {
                                        holdTimerJob?.cancel()
                                        val upPos = change?.let { ArcPoint(it.position.x, it.position.y) }
                                            ?: currentPos
                                        engine.onUp(upPos, SystemClock.uptimeMillis())
                                        gestureState = GestureState.Idle
                                        engine.reset()
                                        break
                                    } else {
                                        currentPos = ArcPoint(change.position.x, change.position.y)
                                        engine.onMove(currentPos, SystemClock.uptimeMillis())
                                        gestureState = engine.state
                                    }
                                }
                            }
                        }
                    } else {
                        Modifier.clickable { isExpanded = true }
                    }
                )
        ) {
            if (!isExpanded) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 20.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer)
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_fingerprint_arc),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column {
                            Text(
                                text = "Practice Pad",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = lastResult ?: "Tap to test gesture",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Icon(
                        painter = painterResource(R.drawable.ic_touch_app),
                        contentDescription = "Expand Practice Pad",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            } else {
                // Header & collapse button
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .padding(horizontal = 20.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = lastResult ?: "Hold and slide",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    IconButton(
                        onClick = { isExpanded = false },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_close),
                            contentDescription = "Collapse Practice Pad",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                // Fingerprint target at bottom center
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 24.dp)
                        .size(64.dp)
                        .graphicsLayer {
                            scaleX = scannerScale
                            scaleY = scannerScale
                        }
                        .clip(CircleShape)
                        .background(
                            if (isHolding || isArcOpen) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHighest
                            }
                        )
                        .border(
                            width = 1.5.dp,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
                            shape = CircleShape
                        )
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_fingerprint_arc),
                        contentDescription = "Practice Fingerprint Scanner",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(32.dp)
                    )
                }

                // Shared Radial Arc Renderer
                ArcOverlayCanvas(
                    config = config,
                    gestureState = gestureState,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}
