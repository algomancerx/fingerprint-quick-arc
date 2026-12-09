package com.quickarc.common

import android.annotation.SuppressLint
import android.content.Context
import android.content.SharedPreferences
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Shared preference keys and serialization helpers used by both the Companion App
 * (via LSPosed MODE_WORLD_READABLE) and the SystemUI hook (via XSharedPreferences).
 */
object QuickArcPrefs {
    const val PACKAGE_NAME = "com.quickarc"
    const val PREFS_NAME = "quick_arc_config"

    const val KEY_CONFIG_JSON = "config_json"
    const val KEY_SAFE_MODE = "safe_mode_enabled"
    const val KEY_CRASH_STREAK = "crash_streak"
    const val KEY_LAST_CRASH_REASON = "last_crash_reason"
    const val KEY_DETECTED_UDFPS_X = "detected_udfps_x"
    const val KEY_DETECTED_UDFPS_Y = "detected_udfps_y"

    val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    @SuppressLint("WorldReadableFiles")
    @Suppress("DEPRECATION")
    fun openWritablePrefs(context: Context): SharedPreferences {
        return try {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_WORLD_READABLE)
        } catch (_: SecurityException) {
            // LSPosed New XSharedPreferences is not active (e.g. module not enabled yet)
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        }
    }

    fun loadConfig(prefs: SharedPreferences): QuickArcConfig {
        val raw = prefs.getString(KEY_CONFIG_JSON, null) ?: return QuickArcConfig()
        return runCatching { json.decodeFromString<QuickArcConfig>(raw) }
            .getOrDefault(QuickArcConfig())
    }

    fun saveConfig(prefs: SharedPreferences, config: QuickArcConfig) {
        prefs.edit()
            .putString(KEY_CONFIG_JSON, json.encodeToString(config))
            .apply()
    }
}
