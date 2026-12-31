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

    fun launchApp(app: InstalledApp) {
        val component = ComponentName(app.packageName, app.activityName)
        runCatching {
            launcherApps.startMainActivity(component, Process.myUserHandle(), null, null)
        }.onFailure {
            val fallback = context.packageManager.getLaunchIntentForPackage(app.packageName)
            fallback?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (fallback != null) {
                context.startActivity(fallback)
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
}
