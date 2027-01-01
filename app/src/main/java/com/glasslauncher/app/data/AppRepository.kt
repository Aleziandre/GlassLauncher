package com.glasslauncher.app.data

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.net.Uri
import android.os.Process
import android.provider.Settings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class AppRepository(private val context: Context) {

    private val launcherApps =
        context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as LauncherApps

    suspend fun loadInstalledApps(): List<InstalledApp> = withContext(Dispatchers.IO) {
        val selfPackage = context.packageName
        val userHandle = Process.myUserHandle()
        val activityList = launcherApps.getActivityList(null, userHandle)

        activityList
            .filter { it.applicationInfo.packageName != selfPackage }
            .map { info ->
                InstalledApp(
                    packageName = info.applicationInfo.packageName,
                    activityName = info.componentName.className,
                    label = info.label?.toString()?.trim().orEmpty()
                        .ifEmpty { info.applicationInfo.packageName },
                    icon = runCatching { info.getBadgedIcon(0) }.getOrNull()
                )
            }
            .distinctBy { "${it.packageName}/${it.activityName}" }
            .sortedBy { it.label.lowercase() }
    }

    fun hasShortcutAccess(): Boolean {
        return runCatching { launcherApps.hasShortcutHostPermission() }.getOrDefault(false)
    }

    suspend fun loadAppShortcuts(packageName: String): List<AppShortcutItem> = withContext(Dispatchers.IO) {
        if (!hasShortcutAccess()) return@withContext emptyList()
        runCatching {
            val query = LauncherApps.ShortcutQuery().apply {
                setPackage(packageName)
                setQueryFlags(
                    LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or
                        LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST or
                        LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED
                )
            }
            val densityDpi = context.resources.displayMetrics.densityDpi
            val shortcuts = launcherApps.getShortcuts(query, Process.myUserHandle()).orEmpty()
            shortcuts
                .filter { it.isEnabled }
                .sortedWith(compareByDescending<android.content.pm.ShortcutInfo> { it.isDeclaredInManifest }.thenBy { it.rank })
                .take(6)
                .map { info ->
                    val label = info.shortLabel?.toString()?.trim()
                        ?.ifEmpty { info.longLabel?.toString()?.trim() }
                        .orEmpty()
                        .ifEmpty { info.id }
                    val icon = runCatching {
                        launcherApps.getShortcutIconDrawable(info, densityDpi)
                    }.getOrNull()
                    AppShortcutItem(
                        id = info.id,
                        packageName = info.`package`,
                        label = label,
                        icon = icon,
                        shortcutInfo = info
                    )
                }
        }.getOrDefault(emptyList())
    }

    fun launchShortcut(shortcut: AppShortcutItem) {
        runCatching {
            launcherApps.startShortcut(shortcut.shortcutInfo, null, null)
        }
    }

    fun launchApp(
        app: InstalledApp,
        sourceView: android.view.View? = null,
        sourceBounds: android.graphics.Rect? = null
    ) {
        val component = ComponentName(app.packageName, app.activityName)
        val optionsBundle = if (sourceView != null && sourceBounds != null) {
            runCatching {
                val viewLoc = IntArray(2)
                sourceView.getLocationOnScreen(viewLoc)
                val startX = (sourceBounds.left - viewLoc[0]).coerceAtLeast(0)
                val startY = (sourceBounds.top - viewLoc[1]).coerceAtLeast(0)
                val w = sourceBounds.width().coerceAtLeast(48)
                val h = sourceBounds.height().coerceAtLeast(48)
                android.app.ActivityOptions.makeClipRevealAnimation(sourceView, startX, startY, w, h).toBundle()
            }.getOrNull()
        } else {
            null
        }

        runCatching {
            launcherApps.startMainActivity(component, Process.myUserHandle(), sourceBounds, optionsBundle)
        }.onFailure {
            val fallback = context.packageManager.getLaunchIntentForPackage(app.packageName)
            fallback?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (fallback != null) {
                if (optionsBundle != null) {
                    context.startActivity(fallback, optionsBundle)
                } else {
                    context.startActivity(fallback)
                }
            }
        }
    }

    fun openAppInfo(packageName: String) {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun requestUninstall(packageName: String) {
        val intent = Intent(Intent.ACTION_DELETE).apply {
            data = Uri.parse("package:$packageName")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun openDefaultHomeSettings() {
        val intent = Intent(Settings.ACTION_HOME_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }
}
