package com.quickarc.xposed

import android.content.Context
import android.graphics.PixelFormat
import android.os.Handler
import android.os.Looper
import android.view.HapticFeedbackConstants
import android.view.WindowManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.quickarc.app.ui.components.ArcOverlayCanvas
import com.quickarc.app.ui.theme.QuickArcTheme
import com.quickarc.common.GestureState
import com.quickarc.common.QuickArcConfig
import de.robv.android.xposed.XposedBridge

/**
 * Renders the Material 3 Expressive blurred backdrop and radial shortcut arc
 * inside SystemUI's WindowManager.
 */
class OverlayController(private val systemUiContext: Context) {

    private val windowManager =
        systemUiContext.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val mainHandler = Handler(Looper.getMainLooper())

    private var composeView: ComposeView? = null
    private var lifecycleOwner: OverlayLifecycleOwner? = null
    private var isAttached = false

    private var currentConfig by mutableStateOf(QuickArcConfig())
    private var currentGestureState by mutableStateOf<GestureState>(GestureState.Idle)

    fun show(config: QuickArcConfig, gestureState: GestureState) {
        mainHandler.post {
            currentConfig = config
            currentGestureState = gestureState
            if (!isAttached) {
                attachOverlay()
            }
        }
    }

    fun update(gestureState: GestureState) {
        mainHandler.post {
            currentGestureState = gestureState
        }
    }

    fun performHaptic(tickType: Int) {
        mainHandler.post {
            if (currentConfig.hapticsEnabled) {
                composeView?.performHapticFeedback(tickType)
            }
        }
    }

    fun dismiss() {
        mainHandler.post {
            currentGestureState = GestureState.Idle
            if (isAttached) {
                detachOverlay()
            }
        }
    }

    private fun attachOverlay() {
        runCatching {
            val owner = OverlayLifecycleOwner()
            owner.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
            owner.handleLifecycleEvent(Lifecycle.Event.ON_START)
            owner.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)

            val view = ComposeView(systemUiContext).apply {
                setViewTreeLifecycleOwner(owner)
                setViewTreeSavedStateRegistryOwner(owner)
                setContent {
                    QuickArcTheme {
                        ArcOverlayCanvas(
                            config = currentConfig,
                            gestureState = currentGestureState
                        )
                    }
                }
            }

            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_DIM_BEHIND or
                    WindowManager.LayoutParams.FLAG_BLUR_BEHIND,
                PixelFormat.TRANSLUCENT
            ).apply {
                dimAmount = 0.35f
                blurBehindRadius = 48
            }

            windowManager.addView(view, params)
            composeView = view
            lifecycleOwner = owner
            isAttached = true
        }.onFailure { err ->
            XposedBridge.log("Quick-Arc: Failed to attach overlay: ${err.message}")
        }
    }

    private fun detachOverlay() {
        runCatching {
            lifecycleOwner?.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
            lifecycleOwner?.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
            lifecycleOwner?.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
            composeView?.let { windowManager.removeViewImmediate(it) }
        }
        composeView = null
        lifecycleOwner = null
        isAttached = false
    }

    private class OverlayLifecycleOwner : LifecycleOwner, SavedStateRegistryOwner {
        private val registry = LifecycleRegistry(this)
        private val savedStateController = SavedStateRegistryController.create(this)

        init {
            savedStateController.performRestore(null)
        }

        override val lifecycle: Lifecycle get() = registry
        override val savedStateRegistry: SavedStateRegistry
            get() = savedStateController.savedStateRegistry

        fun handleLifecycleEvent(event: Lifecycle.Event) {
            registry.handleLifecycleEvent(event)
        }
    }

    companion object {
        const val HAPTIC_ARC_SPAWN = HapticFeedbackConstants.CLOCK_TICK
        const val HAPTIC_SLOT_SNAP = HapticFeedbackConstants.CONTEXT_CLICK
    }
}
