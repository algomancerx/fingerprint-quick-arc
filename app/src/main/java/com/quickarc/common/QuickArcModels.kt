package com.quickarc.common

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class BuiltInAction(val title: String) {
    WEB_SEARCH("Web Search"),
    FLASHLIGHT("Flashlight"),
    RINGER_TOGGLE("Silent / Ringer"),
    ADD_EVENT("Add Event")
}

@Serializable
sealed interface ShortcutAction {
    val label: String

    @Serializable
    @SerialName("app")
    data class InstalledApp(
        val packageName: String,
        override val label: String,
        val activityName: String? = null
    ) : ShortcutAction

    @Serializable
    @SerialName("direct_shortcut")
    data class DirectShortcut(
        val packageName: String,
        val shortcutId: String,
        override val label: String
    ) : ShortcutAction

    @Serializable
    @SerialName("built_in")
    data class BuiltIn(
        val action: BuiltInAction
    ) : ShortcutAction {
        override val label: String get() = action.title
    }
}

@Serializable
data class ShortcutSlot(
    val index: Int,
    val action: ShortcutAction? = null
)

@Serializable
data class QuickArcConfig(
    val holdDelayMs: Int = DEFAULT_HOLD_DELAY_MS,
    val iconCount: Int = DEFAULT_ICON_COUNT,
    val arcRadiusDp: Float = DEFAULT_ARC_RADIUS_DP,
    val offsetXDp: Float = 0f,
    val offsetYDp: Float = 0f,
    val deadZoneRadiusDp: Float = DEFAULT_DEAD_ZONE_DP,
    val disableAodTrigger: Boolean = false,
    val hapticsEnabled: Boolean = true,
    val slots: List<ShortcutSlot> = defaultSlots()
) {
    fun activeSlots(): List<ShortcutSlot> =
        slots.take(iconCount.coerceIn(MIN_ICON_COUNT, MAX_ICON_COUNT))

    companion object {
        const val MIN_HOLD_DELAY_MS = 150
        const val MAX_HOLD_DELAY_MS = 800
        const val DEFAULT_HOLD_DELAY_MS = 350

        const val MIN_ICON_COUNT = 2
        const val MAX_ICON_COUNT = 5
        const val DEFAULT_ICON_COUNT = 3

        const val MIN_ARC_RADIUS_DP = 88f
        const val MAX_ARC_RADIUS_DP = 180f
        const val DEFAULT_ARC_RADIUS_DP = 128f

        const val DEFAULT_DEAD_ZONE_DP = 32f

        fun defaultSlots(): List<ShortcutSlot> = listOf(
            ShortcutSlot(0, ShortcutAction.BuiltIn(BuiltInAction.WEB_SEARCH)),
            ShortcutSlot(1, ShortcutAction.BuiltIn(BuiltInAction.FLASHLIGHT)),
            ShortcutSlot(2, ShortcutAction.BuiltIn(BuiltInAction.RINGER_TOGGLE)),
            ShortcutSlot(3, null),
            ShortcutSlot(4, null)
        )
    }
}
