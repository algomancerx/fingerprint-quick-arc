package com.quickarc.xposed

import android.content.Context
import android.os.Handler
import android.os.Looper
import de.robv.android.xposed.XposedBridge

/**
 * 2-strike anti-bootloop protection running inside SystemUI.
 * Increments a crash-streak counter on SystemUI init and resets it to 0
 * once SystemUI stays alive for 15 seconds. Two consecutive crashes
 * flip safe mode on and bypass all hooks on subsequent boots.
 */
class SafeModeGuard(private val systemUiContext: Context) {

    private val prefs by lazy {
        systemUiContext.getSharedPreferences(GUARD_PREFS, Context.MODE_PRIVATE)
    }

    fun shouldBypassHooks(companionResetToken: Long): Boolean {
        val lastResetToken = prefs.getLong(KEY_APPLIED_RESET_TOKEN, 0L)
        if (companionResetToken > lastResetToken) {
            prefs.edit()
                .putBoolean(KEY_LOCAL_SAFE_MODE, false)
                .putInt(KEY_CRASH_STREAK, 0)
                .putLong(KEY_APPLIED_RESET_TOKEN, companionResetToken)
                .apply()
            return false
        }
        return prefs.getBoolean(KEY_LOCAL_SAFE_MODE, false)
    }

    fun recordProcessStartAndArmReset() {
        val nextStreak = prefs.getInt(KEY_CRASH_STREAK, 0) + 1
        if (nextStreak > MAX_CONSECUTIVE_CRASHES) {
            prefs.edit()
                .putBoolean(KEY_LOCAL_SAFE_MODE, true)
                .putInt(KEY_CRASH_STREAK, nextStreak)
                .apply()
            XposedBridge.log("Quick-Arc: Safe Mode tripped after $nextStreak consecutive SystemUI restarts.")
            return
        }

        prefs.edit().putInt(KEY_CRASH_STREAK, nextStreak).apply()

        Handler(Looper.getMainLooper()).postDelayed({
            prefs.edit().putInt(KEY_CRASH_STREAK, 0).apply()
            XposedBridge.log("Quick-Arc: SystemUI stable for 15s; crash streak reset.")
        }, STABILITY_WINDOW_MS)
    }

    companion object {
        private const val GUARD_PREFS = "quick_arc_boot_guard"
        private const val KEY_CRASH_STREAK = "crash_streak"
        private const val KEY_LOCAL_SAFE_MODE = "local_safe_mode"
        private const val KEY_APPLIED_RESET_TOKEN = "applied_reset_token"
        private const val MAX_CONSECUTIVE_CRASHES = 2
        private const val STABILITY_WINDOW_MS = 15_000L
    }
}
