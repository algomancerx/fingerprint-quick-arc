package com.quickarc.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.quickarc.app.ui.screens.AddEventSheet
import com.quickarc.app.ui.theme.QuickArcTheme
import com.quickarc.common.QuickArcPrefs

/**
 * Translucent host activity launched by SystemUI when the user selects
 * the Add Event quick action from the fingerprint arc.
 */
class AddEventActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val prefs = QuickArcPrefs.openWritablePrefs(this)
        val config = QuickArcPrefs.loadConfig(prefs)

        setContent {
            QuickArcTheme {
                AddEventSheet(
                    hapticsEnabled = config.hapticsEnabled,
                    onDismiss = { finish() }
                )
            }
        }
    }
}
