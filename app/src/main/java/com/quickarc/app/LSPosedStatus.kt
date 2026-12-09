package com.quickarc.app

import android.content.Context

/**
 * Self-hooked by HookEntry when LSPosed loads Quick-Arc, with a fallback check
 * for LSPosed's New XSharedPreferences world-readable support.
 */
object LSPosedStatus {
    fun isHookActive(): Boolean = false

    fun isXSharedPrefsAvailable(context: Context): Boolean {
        return try {
            @Suppress("DEPRECATION")
            context.getSharedPreferences("quick_arc_probe", Context.MODE_WORLD_READABLE)
            true
        } catch (_: SecurityException) {
            false
        }
    }
}
