package com.quickarc.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.quickarc.common.ArcMath
import com.quickarc.common.GestureState
import com.quickarc.common.QuickArcConfig
import kotlin.math.roundToInt

/**
 * Shared Material 3 Expressive radial arc renderer used by both the Live Practice Pad
 * and the SystemUI overlay.
 */
@Composable
fun ArcOverlayCanvas(
    config: QuickArcConfig,
    gestureState: GestureState,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val radiusPx = with(density) { config.arcRadiusDp.dp.toPx() }
    val deadZonePx = with(density) { config.deadZoneRadiusDp.dp.toPx() }

    val activeOpen = gestureState as? GestureState.ArcOpen
    val isOpen = activeOpen != null

    val fanProgress by animateFloatAsState(
        targetValue = if (isOpen) 1f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "arcFan"
    )

    val primaryColor = MaterialTheme.colorScheme.primary
    val outlineVariant = MaterialTheme.colorScheme.outlineVariant

    Box(modifier = modifier.fillMaxSize()) {
        if (activeOpen != null) {
            val origin = activeOpen.origin
            val slots = config.activeSlots()
            val slotPositions = ArcMath.computeSlotPositions(
                center = origin,
                radiusPx = radiusPx * fanProgress,
                slotCount = slots.size
            )

            // Guide line from origin to current touch & dead-zone circle
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawCircle(
                    color = outlineVariant.copy(alpha = 0.45f),
                    radius = deadZonePx,
                    center = Offset(origin.x, origin.y)
                )
                drawLine(
                    color = primaryColor.copy(alpha = 0.45f),
                    start = Offset(origin.x, origin.y),
                    end = Offset(activeOpen.touch.x, activeOpen.touch.y),
                    strokeWidth = with(density) { 3.dp.toPx() },
                    cap = StrokeCap.Round
                )
            }

            // Render each radial shortcut node
            slots.forEachIndexed { idx, slot ->
                val pos = slotPositions.getOrNull(idx) ?: return@forEachIndexed
                val isHighlighted = activeOpen.highlightedIndex == idx

                val nodeScale by animateFloatAsState(
                    targetValue = if (isHighlighted) 1.28f else 1.0f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMedium
                    ),
                    label = "nodeScale_$idx"
                )
                val cornerRadius by animateDpAsState(
                    targetValue = if (isHighlighted) 18.dp else 28.dp,
                    animationSpec = spring(stiffness = Spring.StiffnessMedium),
                    label = "nodeShape_$idx"
                )

                val nodeSizePx = with(density) { 56.dp.toPx() }
                Surface(
                    shape = RoundedCornerShape(cornerRadius),
                    color = if (isHighlighted) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                    tonalElevation = if (isHighlighted) 8.dp else 2.dp,
                    shadowElevation = if (isHighlighted) 10.dp else 3.dp,
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                x = (pos.x - nodeSizePx / 2f).roundToInt(),
                                y = (pos.y - nodeSizePx / 2f).roundToInt()
                            )
                        }
                        .size(56.dp)
                        .graphicsLayer {
                            scaleX = nodeScale * fanProgress.coerceAtLeast(0.01f)
                            scaleY = nodeScale * fanProgress.coerceAtLeast(0.01f)
                            alpha = fanProgress.coerceIn(0f, 1f)
                        }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        ActionIcon(
                            action = slot.action,
                            size = 26.dp,
                            tint = if (isHighlighted) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            }
                        )
                    }
                }
            }

            // Highlighted action label pill above the arc
            val highlightedSlot = activeOpen.highlightedIndex?.let { slots.getOrNull(it) }
            AnimatedVisibility(
                visible = highlightedSlot?.action != null,
                enter = fadeIn() + scaleIn(initialScale = 0.85f),
                exit = fadeOut() + scaleOut(targetScale = 0.85f),
                modifier = Modifier
                    .offset {
                        IntOffset(
                            x = (origin.x - with(density) { 90.dp.toPx() }).roundToInt(),
                            y = (origin.y - radiusPx - with(density) { 84.dp.toPx() }).roundToInt()
                        )
                    }
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(width = 180.dp, height = 36.dp)
                ) {
                    Text(
                        text = highlightedSlot?.action?.label.orEmpty(),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
}
