package com.quickarc.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.quickarc.R
import com.quickarc.app.data.ShortcutRepository
import com.quickarc.app.ui.components.ActionIcon
import com.quickarc.app.ui.components.LivePracticePad
import com.quickarc.common.QuickArcConfig
import com.quickarc.common.ShortcutAction
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    config: QuickArcConfig,
    isModuleActive: Boolean,
    safeModeEnabled: Boolean,
    lastCrashReason: String?,
    repository: ShortcutRepository,
    onConfigChange: (QuickArcConfig) -> Unit,
    onResetSafeMode: () -> Unit,
    onTestExecuteAction: (ShortcutAction) -> Unit
) {
    var editingSlotIndex by remember { mutableStateOf<Int?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            painter = painterResource(R.drawable.ic_fingerprint_arc),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "Quick-Arc",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        bottomBar = {
            LivePracticePad(
                config = config,
                onActionTriggered = onTestExecuteAction
            )
        }
    ) { innerPadding ->
        LazyColumn(
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = innerPadding.calculateTopPadding() + 8.dp,
                bottom = innerPadding.calculateBottomPadding() + 16.dp
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            if (safeModeEnabled) {
                item {
                    SafeModeBanner(
                        reason = lastCrashReason,
                        onResetSafeMode = onResetSafeMode
                    )
                }
            }

            item {
                ModuleStatusCard(isModuleActive = isModuleActive)
            }

            item {
                ShortcutSlotsCard(
                    config = config,
                    onIconCountChange = { newCount ->
                        onConfigChange(config.copy(iconCount = newCount))
                    },
                    onEditSlot = { index -> editingSlotIndex = index },
                    onSwapSlots = { from, to ->
                        val mutable = config.slots.toMutableList()
                        val temp = mutable[from].action
                        mutable[from] = mutable[from].copy(action = mutable[to].action)
                        mutable[to] = mutable[to].copy(action = temp)
                        onConfigChange(config.copy(slots = mutable))
                    }
                )
            }

            item {
                GestureTuningCard(
                    config = config,
                    onConfigChange = onConfigChange
                )
            }
        }
    }

    val targetSlot = editingSlotIndex
    if (targetSlot != null) {
        ShortcutPickerSheet(
            slotIndex = targetSlot,
            repository = repository,
            onSelect = { action ->
                val updatedSlots = config.slots.map { slot ->
                    if (slot.index == targetSlot) slot.copy(action = action) else slot
                }
                onConfigChange(config.copy(slots = updatedSlots))
                editingSlotIndex = null
            },
            onDismiss = { editingSlotIndex = null }
        )
    }
}

@Composable
private fun SafeModeBanner(
    reason: String?,
    onResetSafeMode: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.errorContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    painter = painterResource(R.drawable.ic_warning),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = "Safe Mode Active",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
            }
            if (!reason.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = reason,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Button(
                onClick = onResetSafeMode,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                )
            ) {
                Text("Re-enable Hooks")
            }
        }
    }
}

@Composable
private fun ModuleStatusCard(isModuleActive: Boolean) {
    val containerColor = if (isModuleActive) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.secondaryContainer
    }
    val contentColor = if (isModuleActive) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSecondaryContainer
    }

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = containerColor,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(18.dp)
        ) {
            Icon(
                painter = painterResource(
                    if (isModuleActive) R.drawable.ic_check_circle else R.drawable.ic_warning
                ),
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(26.dp)
            )
            Spacer(modifier = Modifier.width(14.dp))
            Column {
                Text(
                    text = if (isModuleActive) "LSPosed Active" else "LSPosed Inactive",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = contentColor
                )
                Text(
                    text = if (isModuleActive) {
                        "SystemUI hook ready"
                    } else {
                        "Enable Quick-Arc for SystemUI in LSPosed"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = contentColor.copy(alpha = 0.85f)
                )
            }
        }
    }
}

@Composable
private fun ShortcutSlotsCard(
    config: QuickArcConfig,
    onIconCountChange: (Int) -> Unit,
    onEditSlot: (Int) -> Unit,
    onSwapSlots: (Int, Int) -> Unit
) {
    val density = LocalDensity.current
    val rowHeightPx = with(density) { 72.dp.toPx() }
    val latestOnSwapSlots by rememberUpdatedState(onSwapSlots)

    ElevatedCard(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Arc Slots",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                SingleChoiceSegmentedButtonRow {
                    (2..5).forEachIndexed { idx, count ->
                        SegmentedButton(
                            selected = config.iconCount == count,
                            onClick = { onIconCountChange(count) },
                            shape = SegmentedButtonDefaults.itemShape(index = idx, count = 4),
                            icon = {}
                        ) {
                            Text(count.toString())
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            val active = config.activeSlots()
            var draggingIndex by remember { mutableStateOf<Int?>(null) }
            var dragOffsetY by remember { mutableFloatStateOf(0f) }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                active.forEachIndexed { index, slot ->
                    val isDragging = draggingIndex == index
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = if (isDragging) {
                            MaterialTheme.colorScheme.surfaceContainerHighest
                        } else {
                            MaterialTheme.colorScheme.surfaceContainer
                        },
                        tonalElevation = if (isDragging) 6.dp else 0.dp,
                        shadowElevation = if (isDragging) 6.dp else 0.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .zIndex(if (isDragging) 1f else 0f)
                            .graphicsLayer {
                                translationY = if (isDragging) dragOffsetY else 0f
                            }
                            .clip(RoundedCornerShape(18.dp))
                            .clickable { onEditSlot(slot.index) }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer)
                            ) {
                                ActionIcon(
                                    action = slot.action,
                                    size = 22.dp,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = slot.action?.label ?: "Unassigned",
                                style = MaterialTheme.typography.bodyLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(36.dp)
                                    .pointerInput(active.size, index) {
                                        detectVerticalDragGestures(
                                            onDragStart = {
                                                draggingIndex = index
                                                dragOffsetY = 0f
                                            },
                                            onDragEnd = {
                                                draggingIndex = null
                                                dragOffsetY = 0f
                                            },
                                            onDragCancel = {
                                                draggingIndex = null
                                                dragOffsetY = 0f
                                            },
                                            onVerticalDrag = { _, dragAmount ->
                                                val currentIdx = draggingIndex ?: return@detectVerticalDragGestures
                                                dragOffsetY += dragAmount
                                                if (dragOffsetY > rowHeightPx * 0.65f &&
                                                    currentIdx < active.lastIndex
                                                ) {
                                                    latestOnSwapSlots(currentIdx, currentIdx + 1)
                                                    draggingIndex = currentIdx + 1
                                                    dragOffsetY -= rowHeightPx
                                                } else if (dragOffsetY < -rowHeightPx * 0.65f &&
                                                    currentIdx > 0
                                                ) {
                                                    latestOnSwapSlots(currentIdx, currentIdx - 1)
                                                    draggingIndex = currentIdx - 1
                                                    dragOffsetY += rowHeightPx
                                                }
                                            }
                                        )
                                    }
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_drag_handle),
                                    contentDescription = "Drag to reorder",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GestureTuningCard(
    config: QuickArcConfig,
    onConfigChange: (QuickArcConfig) -> Unit
) {
    ElevatedCard(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    painter = painterResource(R.drawable.ic_tune),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "Calibration",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            TuningSlider(
                label = "Hold Delay",
                valueText = "${config.holdDelayMs} ms",
                value = config.holdDelayMs.toFloat(),
                valueRange = QuickArcConfig.MIN_HOLD_DELAY_MS.toFloat()..QuickArcConfig.MAX_HOLD_DELAY_MS.toFloat(),
                onValueChange = { onConfigChange(config.copy(holdDelayMs = it.roundToInt())) }
            )

            TuningSlider(
                label = "Arc Radius",
                valueText = "${config.arcRadiusDp.roundToInt()} dp",
                value = config.arcRadiusDp,
                valueRange = QuickArcConfig.MIN_ARC_RADIUS_DP..QuickArcConfig.MAX_ARC_RADIUS_DP,
                onValueChange = { onConfigChange(config.copy(arcRadiusDp = it)) }
            )

            TuningSlider(
                label = "Vertical Offset",
                valueText = "${config.offsetYDp.roundToInt()} dp",
                value = config.offsetYDp,
                valueRange = -120f..80f,
                onValueChange = { onConfigChange(config.copy(offsetYDp = it)) }
            )

            TuningSlider(
                label = "Horizontal Offset",
                valueText = "${config.offsetXDp.roundToInt()} dp",
                value = config.offsetXDp,
                valueRange = -60f..60f,
                onValueChange = { onConfigChange(config.copy(offsetXDp = it)) }
            )

            Spacer(modifier = Modifier.height(6.dp))

            TuningSwitch(
                label = "Disable Screen-Off / AOD Trigger",
                checked = config.disableAodTrigger,
                onCheckedChange = { onConfigChange(config.copy(disableAodTrigger = it)) }
            )

            TuningSwitch(
                label = "Haptic Feedback",
                checked = config.hapticsEnabled,
                onCheckedChange = { onConfigChange(config.copy(hapticsEnabled = it)) }
            )
        }
    }
}

@Composable
private fun TuningSlider(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(text = label, style = MaterialTheme.typography.bodyMedium)
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange
        )
    }
}

@Composable
private fun TuningSwitch(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f)
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}
