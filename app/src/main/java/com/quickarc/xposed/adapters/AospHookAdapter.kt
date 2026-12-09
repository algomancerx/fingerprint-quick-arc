package com.quickarc.xposed.adapters

import android.content.Context
import android.graphics.PointF
import android.graphics.Rect
import android.os.PowerManager
import android.view.MotionEvent
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.XposedHelpers
import de.robv.android.xposed.callbacks.XC_LoadPackage

/**
 * Android 13–15+ AOSP / Pixel SystemUI adapter targeting UdfpsController
 * and BiometricUnlockController.
 */
class AospHookAdapter : RomHookAdapter {

    override val name: String = "AOSP / Pixel UDFPS"

    @Volatile
    private var cachedSensorCenter: PointF? = null

    override fun detectCompatibility(lpparam: XC_LoadPackage.LoadPackageParam): Boolean {
        return XposedHelpers.findClassIfExists(UDFPS_CONTROLLER_CLASS, lpparam.classLoader) != null
    }

    override fun hookUnlockSuccess(
        lpparam: XC_LoadPackage.LoadPackageParam,
        callback: (UnlockContext) -> Unit
    ) {
        val unlockControllerClass = XposedHelpers.findClassIfExists(
            BIOMETRIC_UNLOCK_CONTROLLER_CLASS,
            lpparam.classLoader
        )
        if (unlockControllerClass == null) {
            XposedBridge.log("Quick-Arc: BiometricUnlockController not found")
            return
        }

        XposedBridge.hookAllMethods(
            unlockControllerClass,
            "onBiometricAuthenticated",
            object : XC_MethodHook() {
                override fun afterHookedMethod(param: MethodHookParam) {
                    val controller = param.thisObject ?: return
                    val isAod = runCatching {
                        val context = XposedHelpers.getObjectField(controller, "mContext") as? Context
                        val pm = context?.getSystemService(Context.POWER_SERVICE) as? PowerManager
                        pm?.isInteractive == false
                    }.getOrDefault(false)

                    callback(
                        UnlockContext(
                            isAod = isAod,
                            sensorCenter = getUdfpsCenterCoordinates()
                        )
                    )
                }
            }
        )
    }

    override fun hookTouchPipeline(
        lpparam: XC_LoadPackage.LoadPackageParam,
        callback: (MotionEvent) -> Boolean
    ) {
        val udfpsClass = XposedHelpers.findClassIfExists(UDFPS_CONTROLLER_CLASS, lpparam.classLoader)
            ?: return

        // Update cached UDFPS bounds whenever overlay params are set
        XposedBridge.hookAllMethods(
            udfpsClass,
            "updateOverlayParams",
            object : XC_MethodHook() {
                override fun afterHookedMethod(param: MethodHookParam) {
                    extractSensorCenterFromController(param.thisObject)
                }
            }
        )

        XposedBridge.hookAllMethods(
            udfpsClass,
            "onTouch",
            object : XC_MethodHook() {
                override fun beforeHookedMethod(param: MethodHookParam) {
                    extractSensorCenterFromController(param.thisObject)
                    val event = param.args.firstOrNull { it is MotionEvent } as? MotionEvent
                        ?: return
                    if (callback(event)) {
                        param.result = true
                    }
                }
            }
        )
    }

    override fun getUdfpsCenterCoordinates(): PointF? = cachedSensorCenter

    private fun extractSensorCenterFromController(controller: Any?) {
        if (controller == null) return
        runCatching {
            val overlayParams = XposedHelpers.getObjectField(controller, "mOverlayParams")
                ?: return
            val bounds = XposedHelpers.getObjectField(overlayParams, "sensorBounds") as? Rect
                ?: return
            cachedSensorCenter = PointF(bounds.exactCenterX(), bounds.exactCenterY())
        }
    }

    companion object {
        private const val UDFPS_CONTROLLER_CLASS =
            "com.android.systemui.biometrics.UdfpsController"
        private const val BIOMETRIC_UNLOCK_CONTROLLER_CLASS =
            "com.android.systemui.statusbar.phone.BiometricUnlockController"
    }
}
