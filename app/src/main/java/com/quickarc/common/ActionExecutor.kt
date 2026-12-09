package com.quickarc.common

import android.app.SearchManager
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.os.Process

/**
 * Executes a [ShortcutAction] from either SystemUI or the Companion App (Practice Pad).
 */
object ActionExecutor {

    private var torchEnabled = false

    fun execute(context: Context, action: ShortcutAction): Boolean {
        return runCatching {
            when (action) {
                is ShortcutAction.InstalledApp -> launchApp(context, action)
                is ShortcutAction.DirectShortcut -> launchDirectShortcut(context, action)
                is ShortcutAction.BuiltIn -> executeBuiltIn(context, action.action)
            }
        }.getOrDefault(false)
    }

    private fun launchApp(context: Context, app: ShortcutAction.InstalledApp): Boolean {
        val pm = context.packageManager
        val intent = pm.getLaunchIntentForPackage(app.packageName)
            ?: if (!app.activityName.isNullOrBlank()) {
                Intent(Intent.ACTION_MAIN).apply {
                    addCategory(Intent.CATEGORY_LAUNCHER)
                    setClassName(app.packageName, app.activityName)
                }
            } else {
                null
            } ?: return false

        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        context.startActivity(intent)
        return true
    }

    private fun launchDirectShortcut(
        context: Context,
        shortcut: ShortcutAction.DirectShortcut
    ): Boolean {
        val launcherApps = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps
            ?: return false
        launcherApps.startShortcut(
            shortcut.packageName,
            shortcut.shortcutId,
            null,
            null,
            Process.myUserHandle()
        )
        return true
    }

    private fun executeBuiltIn(context: Context, action: BuiltInAction): Boolean {
        return when (action) {
            BuiltInAction.WEB_SEARCH -> {
                val intent = Intent(Intent.ACTION_WEB_SEARCH).apply {
                    putExtra(SearchManager.QUERY, "")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                val fallback = Intent(Intent.ACTION_VIEW).apply {
                    data = android.net.Uri.parse("https://www.google.com")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                if (intent.resolveActivity(context.packageManager) != null) {
                    context.startActivity(intent)
                } else {
                    context.startActivity(fallback)
                }
                true
            }
            BuiltInAction.FLASHLIGHT -> toggleFlashlight(context)
            BuiltInAction.RINGER_TOGGLE -> toggleRingerMode(context)
            BuiltInAction.ADD_EVENT -> {
                val intent = Intent().apply {
                    setClassName(QuickArcPrefs.PACKAGE_NAME, "${QuickArcPrefs.PACKAGE_NAME}.app.AddEventActivity")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                }
                context.startActivity(intent)
                true
            }
        }
    }

    private fun toggleFlashlight(context: Context): Boolean {
        val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
            ?: return false
        val backFlashId = cameraManager.cameraIdList.firstOrNull { id ->
            val chars = cameraManager.getCameraCharacteristics(id)
            val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            val facing = chars.get(CameraCharacteristics.LENS_FACING)
            hasFlash && facing == CameraCharacteristics.LENS_FACING_BACK
        } ?: cameraManager.cameraIdList.firstOrNull { id ->
            cameraManager.getCameraCharacteristics(id)
                .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        } ?: return false

        torchEnabled = !torchEnabled
        cameraManager.setTorchMode(backFlashId, torchEnabled)
        return true
    }

    private fun toggleRingerMode(context: Context): Boolean {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            ?: return false
        val nextMode = when (audioManager.ringerMode) {
            AudioManager.RINGER_MODE_NORMAL -> AudioManager.RINGER_MODE_VIBRATE
            AudioManager.RINGER_MODE_VIBRATE -> AudioManager.RINGER_MODE_SILENT
            else -> AudioManager.RINGER_MODE_NORMAL
        }
        audioManager.ringerMode = nextMode
        return true
    }
}
