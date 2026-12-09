package com.quickarc.xposed.adapters

import android.graphics.PointF
import android.view.MotionEvent
import de.robv.android.xposed.callbacks.XC_LoadPackage

data class UnlockContext(
    val isAod: Boolean,
    val sensorCenter: PointF?
)

/**
 * Abstraction over ROM-specific SystemUI fingerprint/touch classes so AOSP
 * and OEM skins (One UI, OxygenOS, HyperOS, etc.) can be supported cleanly.
 */
interface RomHookAdapter {
    val name: String
    fun detectCompatibility(lpparam: XC_LoadPackage.LoadPackageParam): Boolean
    fun hookUnlockSuccess(
        lpparam: XC_LoadPackage.LoadPackageParam,
        callback: (UnlockContext) -> Unit
    )
    fun hookTouchPipeline(
        lpparam: XC_LoadPackage.LoadPackageParam,
        callback: (MotionEvent) -> Boolean
    )
    fun getUdfpsCenterCoordinates(): PointF?
}
