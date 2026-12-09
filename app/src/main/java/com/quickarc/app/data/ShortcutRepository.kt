package com.quickarc.app.data

import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.os.Process
import com.quickarc.common.BuiltInAction
import com.quickarc.common.ShortcutAction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class AppEntry(
    val action: ShortcutAction.InstalledApp,
    val icon: Drawable?
)

data class DirectShortcutEntry(
    val action: ShortcutAction.DirectShortcut,
    val appLabel: String,
    val icon: Drawable?
)

class ShortcutRepository(private val context: Context) {

    fun getBuiltInActions(): List<ShortcutAction.BuiltIn> =
        BuiltInAction.entries.map { ShortcutAction.BuiltIn(it) }

    suspend fun getInstalledApps(): List<AppEntry> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolved = pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
        resolved
            .asSequence()
            .filter { it.activityInfo.packageName != context.packageName }
            .map { info ->
                val label = info.loadLabel(pm)?.toString().orEmpty()
                    .ifBlank { info.activityInfo.packageName }
                val icon = runCatching { info.loadIcon(pm) }.getOrNull()
                AppEntry(
                    action = ShortcutAction.InstalledApp(
                        packageName = info.activityInfo.packageName,
                        label = label,
                        activityName = info.activityInfo.name
                    ),
                    icon = icon
                )
            }
            .distinctBy { it.action.packageName to it.action.activityName }
            .sortedBy { it.action.label.lowercase() }
            .toList()
    }

    suspend fun getDirectShortcuts(): List<DirectShortcutEntry> = withContext(Dispatchers.IO) {
        val launcherApps = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps
            ?: return@withContext emptyList()
        if (!launcherApps.hasShortcutHostPermission()) {
            return@withContext emptyList()
        }

        val pm = context.packageManager
        val query = LauncherApps.ShortcutQuery().apply {
            setQueryFlags(
                LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST or
                    LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or
                    LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED
            )
        }
        val shortcuts = runCatching {
            launcherApps.getShortcuts(query, Process.myUserHandle())
        }.getOrNull().orEmpty()

        shortcuts.mapNotNull { info ->
            val label = (info.shortLabel ?: info.longLabel)?.toString()?.takeIf { it.isNotBlank() }
                ?: return@mapNotNull null
            val appLabel = runCatching {
                val appInfo = pm.getApplicationInfo(info.`package`, 0)
                pm.getApplicationLabel(appInfo).toString()
            }.getOrDefault(info.`package`)
            val icon = runCatching {
                launcherApps.getShortcutIconDrawable(info, 0)
            }.getOrNull()

            DirectShortcutEntry(
                action = ShortcutAction.DirectShortcut(
                    packageName = info.`package`,
                    shortcutId = info.id,
                    label = label
                ),
                appLabel = appLabel,
                icon = icon
            )
        }.sortedBy { it.action.label.lowercase() }
    }

    fun loadIconForAction(action: ShortcutAction?): Drawable? {
        if (action == null) return null
        val pm = context.packageManager
        return when (action) {
            is ShortcutAction.InstalledApp -> runCatching {
                pm.getApplicationIcon(action.packageName)
            }.getOrNull()
            is ShortcutAction.DirectShortcut -> runCatching {
                pm.getApplicationIcon(action.packageName)
            }.getOrNull()
            is ShortcutAction.BuiltIn -> null
        }
    }
}
