package com.quickarc.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.quickarc.app.data.ShortcutRepository
import com.quickarc.app.ui.screens.HomeScreen
import com.quickarc.app.ui.theme.QuickArcTheme
import com.quickarc.common.ActionExecutor
import com.quickarc.common.QuickArcPrefs

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val prefs = QuickArcPrefs.openWritablePrefs(this)
        val repository = ShortcutRepository(this)
        val isModuleActive = LSPosedStatus.isHookActive() ||
            LSPosedStatus.isXSharedPrefsAvailable(this)

        setContent {
            QuickArcTheme {
                var config by remember { mutableStateOf(QuickArcPrefs.loadConfig(prefs)) }
                var safeModeEnabled by remember {
                    mutableStateOf(prefs.getBoolean(QuickArcPrefs.KEY_SAFE_MODE, false))
                }
                val lastCrashReason = remember {
                    prefs.getString(QuickArcPrefs.KEY_LAST_CRASH_REASON, null)
                }

                var showAddEventSheet by remember { mutableStateOf(false) }

                HomeScreen(
                    config = config,
                    isModuleActive = isModuleActive,
                    safeModeEnabled = safeModeEnabled,
                    lastCrashReason = lastCrashReason,
                    repository = repository,
                    onConfigChange = { updated ->
                        config = updated
                        QuickArcPrefs.saveConfig(prefs, updated)
                    },
                    onResetSafeMode = {
                        prefs.edit()
                            .putBoolean(QuickArcPrefs.KEY_SAFE_MODE, false)
                            .putInt(QuickArcPrefs.KEY_CRASH_STREAK, 0)
                            .remove(QuickArcPrefs.KEY_LAST_CRASH_REASON)
                            .apply()
                        safeModeEnabled = false
                    },
                    onTestExecuteAction = { action ->
                        if (action is com.quickarc.common.ShortcutAction.BuiltIn &&
                            action.action == com.quickarc.common.BuiltInAction.ADD_EVENT
                        ) {
                            showAddEventSheet = true
                        } else {
                            ActionExecutor.execute(this, action)
                        }
                    }
                )

                if (showAddEventSheet) {
                    com.quickarc.app.ui.screens.AddEventSheet(
                        hapticsEnabled = config.hapticsEnabled,
                        onDismiss = { showAddEventSheet = false }
                    )
                }
            }
        }
    }
}
