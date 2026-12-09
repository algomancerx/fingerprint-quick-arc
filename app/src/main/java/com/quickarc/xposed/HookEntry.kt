package com.quickarc.xposed

import android.app.AndroidAppHelper
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import com.quickarc.common.ActionExecutor
import com.quickarc.common.ArcPoint
import com.quickarc.common.GestureCallbacks
import com.quickarc.common.GestureEngine
import com.quickarc.common.GestureState
import com.quickarc.common.QuickArcConfig
import com.quickarc.common.QuickArcPrefs
import com.quickarc.xposed.adapters.AospHookAdapter
import com.quickarc.xposed.adapters.RomHookAdapter
import de.robv.android.xposed.IXposedHookLoadPackage
import de.robv.android.xposed.XC_MethodReplacement
import de.robv.android.xposed.XSharedPreferences
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.XposedHelpers
import de.robv.android.xposed.callbacks.XC_LoadPackage

class HookEntry : IXposedHookLoadPackage {

    private val adapters: List<RomHookAdapter> = listOf(
        AospHookAdapter()
    )

    override fun handleLoadPackage(lpparam: XC_LoadPackage.LoadPackageParam) {
        when (lpparam.packageName) {
            QuickArcPrefs.PACKAGE_NAME -> hookCompanionStatus(lpparam)
            SYSTEMUI_PACKAGE -> hookSystemUi(lpparam)
        }
    }

    private fun hookCompanionStatus(lpparam: XC_LoadPackage.LoadPackageParam) {
        val statusClass = XposedHelpers.findClassIfExists(
            "com.quickarc.app.LSPosedStatus",
            lpparam.classLoader
        ) ?: return
        XposedHelpers.findAndHookMethod(
            statusClass,
            "isHookActive",
            XC_MethodReplacement.returnConstant(true)
        )
    }

    private fun hookSystemUi(lpparam: XC_LoadPackage.LoadPackageParam) {
        val adapter = adapters.firstOrNull { it.detectCompatibility(lpparam) }
        if (adapter == null) {
            XposedBridge.log("Quick-Arc: No compatible RomHookAdapter found for SystemUI.")
            return
        }

        val xPrefs = XSharedPreferences(QuickArcPrefs.PACKAGE_NAME, QuickArcPrefs.PREFS_NAME)
        xPrefs.makeWorldReadable()

        val mainHandler = Handler(Looper.getMainLooper())
        var initialized = false
        var safeModeGuard: SafeModeGuard? = null
        var overlayController: OverlayController? = null
        var gestureEngine: GestureEngine? = null
        var activeConfig = QuickArcConfig()
        var pendingUnlock = false
        var holdRunnable: Runnable? = null

        fun ensureInitialized(): Context? {
            val ctx = AndroidAppHelper.currentApplication()?.applicationContext ?: return null
            if (initialized) return ctx

            val guard = SafeModeGuard(ctx)
            xPrefs.reload()
            if (guard.shouldBypassHooks(companionResetToken = 0L)) {
                XposedBridge.log("Quick-Arc: Safe Mode active — bypassing hooks.")
                return null
            }
            guard.recordProcessStartAndArmReset()
            safeModeGuard = guard
            overlayController = OverlayController(ctx)
            initialized = true
            return ctx
        }

        adapter.hookUnlockSuccess(lpparam) { unlockContext ->
            val ctx = ensureInitialized() ?: return@hookUnlockSuccess
            xPrefs.reload()
            activeConfig = QuickArcPrefs.loadConfig(xPrefs)

            if (unlockContext.isAod && activeConfig.disableAodTrigger) {
                pendingUnlock = false
                return@hookUnlockSuccess
            }
            pendingUnlock = true
        }

        adapter.hookTouchPipeline(lpparam) { event ->
            val ctx = ensureInitialized() ?: return@hookTouchPipeline false
            val overlay = overlayController ?: return@hookTouchPipeline false

            val density = ctx.resources.displayMetrics.density
            val deadZonePx = activeConfig.deadZoneRadiusDp * density
            val offsetXPx = activeConfig.offsetXDp * density
            val offsetYPx = activeConfig.offsetYDp * density

            if (gestureEngine == null) {
                gestureEngine = GestureEngine(
                    config = activeConfig,
                    deadZoneRadiusPx = deadZonePx,
                    callbacks = object : GestureCallbacks {
                        override fun onArcOpened() {
                            overlay.show(activeConfig, gestureEngine!!.state)
                            overlay.performHaptic(OverlayController.HAPTIC_ARC_SPAWN)
                        }

                        override fun onSlotSnapped(slotIndex: Int) {
                            overlay.performHaptic(OverlayController.HAPTIC_SLOT_SNAP)
                        }

                        override fun onExecuteSlot(slotIndex: Int) {
                            overlay.dismiss()
                            val action = activeConfig.activeSlots().getOrNull(slotIndex)?.action
                            if (action != null) {
                                ActionExecutor.execute(ctx, action)
                            }
                        }

                        override fun onCancelled() {
                            overlay.dismiss()
                        }
                    }
                )
            }

            val engine = gestureEngine!!
            engine.updateConfig(activeConfig, deadZonePx)

            val touchPoint = ArcPoint(event.rawX, event.rawY)
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    if (!pendingUnlock) return@hookTouchPipeline false
                    val center = adapter.getUdfpsCenterCoordinates()
                    val origin = ArcPoint(
                        x = (center?.x ?: event.rawX) + offsetXPx,
                        y = (center?.y ?: event.rawY) + offsetYPx
                    )
                    engine.onDown(origin, SystemClock.uptimeMillis())
                    holdRunnable?.let { mainHandler.removeCallbacks(it) }
                    val runnable = Runnable {
                        engine.onTick(SystemClock.uptimeMillis(), touchPoint)
                    }
                    holdRunnable = runnable
                    mainHandler.postDelayed(runnable, activeConfig.holdDelayMs.toLong())
                    false
                }
                MotionEvent.ACTION_MOVE -> {
                    if (engine.state is GestureState.Idle) return@hookTouchPipeline false
                    engine.onMove(touchPoint, SystemClock.uptimeMillis())
                    if (engine.state is GestureState.ArcOpen) {
                        overlay.update(engine.state)
                        true
                    } else {
                        false
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    holdRunnable?.let { mainHandler.removeCallbacks(it) }
                    pendingUnlock = false
                    val wasOpen = engine.state is GestureState.ArcOpen
                    if (event.actionMasked == MotionEvent.ACTION_CANCEL) {
                        engine.cancel()
                    } else {
                        engine.onUp(touchPoint, SystemClock.uptimeMillis())
                    }
                    engine.reset()
                    wasOpen
                }
                else -> false
            }
        }
    }

    companion object {
        private const val SYSTEMUI_PACKAGE = "com.android.systemui"
    }
}
