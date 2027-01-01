package com.glasslauncher.app

import android.Manifest
import android.app.Activity
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import com.glasslauncher.app.service.FloatingBubbleService
import com.glasslauncher.app.ui.screens.LauncherRootScreen
import com.glasslauncher.app.viewmodel.LauncherViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class MainActivity : ComponentActivity() {

    private val viewModel: LauncherViewModel by viewModels()

    private lateinit var appWidgetManager: AppWidgetManager
    private lateinit var appWidgetHost: AppWidgetHost
    private var pendingWidgetId: Int = AppWidgetManager.INVALID_APPWIDGET_ID

    private var backupStatusMessage by mutableStateOf<String?>(null)
    private var hasOverlayPermission by mutableStateOf(false)
    private var hasWriteSettingsPermission by mutableStateOf(false)
    private var pendingStartBubbleAfterOverlayGrant = false
    private var pendingAppBubbleAfterOverlayGrant: com.glasslauncher.app.data.InstalledApp? = null
    private var pendingNavTarget by mutableStateOf<Pair<String, Long>?>(null)
    private var resumePulse by mutableStateOf(0)
    private var hasStoppedOnce = false

    private val packageChangeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            viewModel.refreshApps()
        }
    }

    private val calendarPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        viewModel.refreshCalendarEvent()
    }

    private val pickWallpaperLauncher = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri == null) return@registerForActivityResult
        lifecycleScope.launch {
            val savedPath = withContext(Dispatchers.IO) {
                runCatching {
                    // Remove previous custom wallpaper files to keep storage tidy
                    filesDir.listFiles()?.filter { it.name.startsWith("custom_wallpaper_") }
                        ?.forEach { it.delete() }
                    val outFile = File(filesDir, "custom_wallpaper_${System.currentTimeMillis()}.jpg")
                    contentResolver.openInputStream(uri)?.use { input ->
                        outFile.outputStream().use { output ->
                            input.copyTo(output)
                        }
                    } ?: return@runCatching null
                    outFile.absolutePath
                }.getOrNull()
            }
            if (savedPath != null) {
                val current = viewModel.uiState.value.settings
                viewModel.updateSettings {
                    it.copy(customWallpaperPath = savedPath, useThemeBackdrop = false)
                }
                if (current.syncSystemWallpaper) {
                    com.glasslauncher.app.data.SystemWallpaperSync.syncCustomPhotoWallpaper(
                        context = this@MainActivity,
                        photoPath = savedPath,
                        dimAlpha = current.wallpaperDim,
                        includeLockScreen = current.syncLockScreenWallpaper
                    )
                }
            }
        }
    }

    private val exportBackupLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@registerForActivityResult
        lifecycleScope.launch {
            val result = runCatching {
                val json = viewModel.exportBackupJson()
                withContext(Dispatchers.IO) {
                    contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                    } ?: error("Could not open output file")
                }
            }
            backupStatusMessage = if (result.isSuccess) {
                "Backup exported successfully."
            } else {
                "Export failed: ${result.exceptionOrNull()?.localizedMessage}"
            }
        }
    }

    private val importBackupLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@registerForActivityResult
        lifecycleScope.launch {
            val result = runCatching {
                val raw = withContext(Dispatchers.IO) {
                    contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
                        it.readText()
                    } ?: error("Could not read selected file")
                }
                viewModel.importBackupJson(raw).getOrThrow()
            }
            backupStatusMessage = if (result.isSuccess) {
                "Backup restored successfully."
            } else {
                "Restore failed: ${result.exceptionOrNull()?.localizedMessage}"
            }
        }
    }

    private val bindWidgetLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val widgetId = result.data?.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            pendingWidgetId
        ) ?: pendingWidgetId

        if (result.resultCode == Activity.RESULT_OK && widgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            completeWidgetBindOrConfigure(widgetId)
        } else if (widgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            appWidgetHost.deleteAppWidgetId(widgetId)
        }
        pendingWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID
    }

    private val configureWidgetLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val widgetId = result.data?.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            pendingWidgetId
        ) ?: pendingWidgetId

        if (result.resultCode == Activity.RESULT_OK && widgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            addHostedWidgetWithNaturalSize(widgetId)
        } else if (widgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            appWidgetHost.deleteAppWidgetId(widgetId)
        }
        pendingWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
        }

        appWidgetManager = AppWidgetManager.getInstance(this)
        appWidgetHost = AppWidgetHost(this, APPWIDGET_HOST_ID)
        refreshSystemSpecialPermissions()
        handleNavIntent(intent)

        val pkgFilter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addDataScheme("package")
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(packageChangeReceiver, pkgFilter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            registerReceiver(packageChangeReceiver, pkgFilter)
        }

        setContent {
            LauncherRootScreen(
                viewModel = viewModel,
                appWidgetHost = appWidgetHost,
                appWidgetManager = appWidgetManager,
                hasOverlayPermission = hasOverlayPermission,
                hasWriteSettingsPermission = hasWriteSettingsPermission,
                backupStatusMessage = backupStatusMessage,
                pendingNavTarget = pendingNavTarget,
                resumePulse = resumePulse,
                onConsumeNavTarget = { pendingNavTarget = null },
                onBindAndroidWidget = ::bindSelectedAndroidWidget,
                onRemoveSystemWidget = ::removeHostedWidget,
                onPickWallpaperImage = { pickWallpaperLauncher.launch("image/*") },
                onOpenSystemWallpaperPicker = ::openSystemWallpaperPicker,
                onClearCustomWallpaper = ::clearCustomWallpaper,
                onToggleFloatingBubble = ::toggleFloatingBubble,
                onUpdateFloatingBubbleOpacity = ::updateFloatingBubbleOpacity,
                onOpenAppInFloatingBubble = ::openAppInFloatingBubble,
                onOpenSelfAppInfo = ::openSelfAppInfo,
                onOpenOverlaySettings = ::openOverlaySettings,
                onOpenWriteSettings = ::openWriteSettings,
                onRequestCalendarPermission = {
                    calendarPermissionLauncher.launch(Manifest.permission.READ_CALENDAR)
                },
                onExportBackup = {
                    backupStatusMessage = null
                    exportBackupLauncher.launch("glasslauncher-backup.json")
                },
                onImportBackup = {
                    backupStatusMessage = null
                    importBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                }
            )
        }

        // One-time sync on first launch of v2.2.1+ so Recents/Home transition matches active theme immediately
        val syncMeta = getSharedPreferences("glass_wallpaper_sync", Context.MODE_PRIVATE)
        if (!syncMeta.getBoolean("initial_v221_synced", false)) {
            lifecycleScope.launch {
                val s = viewModel.uiState.value.settings
                if (s.syncSystemWallpaper) {
                    viewModel.syncWallpaperToSystem { ok ->
                        if (ok) {
                            syncMeta.edit().putBoolean("initial_v221_synced", true).apply()
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleNavIntent(intent)
    }

    private fun handleNavIntent(intent: Intent?) {
        val target = intent?.getStringExtra(FloatingBubbleService.EXTRA_NAV_TARGET)
        if (!target.isNullOrBlank()) {
            pendingNavTarget = target to System.currentTimeMillis()
            intent.removeExtra(FloatingBubbleService.EXTRA_NAV_TARGET)
        }
    }

    override fun onStart() {
        super.onStart()
        runCatching { appWidgetHost.startListening() }
    }

    override fun onResume() {
        super.onResume()
        refreshSystemSpecialPermissions()
        viewModel.refreshPermissionsAndLiveInfo()
        viewModel.refreshApps()

        if (hasStoppedOnce) {
            hasStoppedOnce = false
            resumePulse += 1
        }

        if (pendingStartBubbleAfterOverlayGrant && hasOverlayPermission) {
            pendingStartBubbleAfterOverlayGrant = false
            toggleFloatingBubble(true)
        } else if (viewModel.uiState.value.settings.floatingBubbleEnabled && !FloatingBubbleService.isRunning) {
            if (hasOverlayPermission) {
                viewModel.updateSettings { it.copy(floatingBubbleEnabled = false) }
            }
        }

        val pendingApp = pendingAppBubbleAfterOverlayGrant
        if (pendingApp != null && hasOverlayPermission) {
            pendingAppBubbleAfterOverlayGrant = null
            FloatingBubbleService.addAppBubble(this, pendingApp.packageName, pendingApp.label)
        }
    }

    override fun onStop() {
        super.onStop()
        hasStoppedOnce = true
        runCatching { appWidgetHost.stopListening() }
    }

    override fun onDestroy() {
        super.onDestroy()
        runCatching { unregisterReceiver(packageChangeReceiver) }
    }

    private fun refreshSystemSpecialPermissions() {
        hasOverlayPermission = Settings.canDrawOverlays(this)
        hasWriteSettingsPermission = Settings.System.canWrite(this)
    }

    private fun toggleFloatingBubble(enable: Boolean) {
        if (enable) {
            if (!Settings.canDrawOverlays(this)) {
                pendingStartBubbleAfterOverlayGrant = true
                openOverlaySettings()
                return
            }
            val opacity = viewModel.uiState.value.settings.floatingBubbleOpacity
            FloatingBubbleService.start(this, opacity)
            viewModel.updateSettings { it.copy(floatingBubbleEnabled = true) }
        } else {
            FloatingBubbleService.stop(this)
            viewModel.updateSettings { it.copy(floatingBubbleEnabled = false) }
        }
    }

    private fun openAppInFloatingBubble(app: com.glasslauncher.app.data.InstalledApp) {
        if (!Settings.canDrawOverlays(this)) {
            pendingAppBubbleAfterOverlayGrant = app
            openOverlaySettings()
            return
        }
        FloatingBubbleService.addAppBubble(this, app.packageName, app.label)
    }

    private fun updateFloatingBubbleOpacity(opacity: Float) {
        viewModel.updateSettings { it.copy(floatingBubbleOpacity = opacity) }
        if (FloatingBubbleService.isRunning && Settings.canDrawOverlays(this)) {
            FloatingBubbleService.start(this, opacity)
        }
    }

    private fun openSystemWallpaperPicker() {
        val intent = Intent(Intent.ACTION_SET_WALLPAPER)
        runCatching {
            startActivity(Intent.createChooser(intent, "Choose Wallpaper"))
        }
    }

    private fun clearCustomWallpaper() {
        lifecycleScope.launch(Dispatchers.IO) {
            filesDir.listFiles()?.filter { it.name.startsWith("custom_wallpaper_") }
                ?.forEach { it.delete() }
        }
        viewModel.updateSettings { it.copy(customWallpaperPath = null) }
    }

    private fun openSelfAppInfo() {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        startActivity(intent)
    }

    private fun openOverlaySettings() {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:$packageName")
        ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
        startActivity(intent)
    }

    private fun openWriteSettings() {
        val intent = Intent(
            Settings.ACTION_MANAGE_WRITE_SETTINGS,
            Uri.parse("package:$packageName")
        ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
        startActivity(intent)
    }

    private fun bindSelectedAndroidWidget(providerInfo: android.appwidget.AppWidgetProviderInfo) {
        val widgetId = appWidgetHost.allocateAppWidgetId()
        pendingWidgetId = widgetId
        val bound = runCatching {
            appWidgetManager.bindAppWidgetIdIfAllowed(widgetId, providerInfo.provider)
        }.getOrDefault(false)

        if (bound) {
            completeWidgetBindOrConfigure(widgetId)
            pendingWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID
        } else {
            val bindIntent = Intent(AppWidgetManager.ACTION_APPWIDGET_BIND).apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, providerInfo.provider)
            }
            bindWidgetLauncher.launch(bindIntent)
        }
    }

    private fun completeWidgetBindOrConfigure(widgetId: Int) {
        val info = appWidgetManager.getAppWidgetInfo(widgetId)
        if (info?.configure != null) {
            val configureIntent = Intent(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE).apply {
                component = info.configure
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
            }
            runCatching {
                configureWidgetLauncher.launch(configureIntent)
            }.onFailure {
                addHostedWidgetWithNaturalSize(widgetId)
            }
        } else {
            addHostedWidgetWithNaturalSize(widgetId)
        }
    }

    private fun addHostedWidgetWithNaturalSize(widgetId: Int) {
        val info = appWidgetManager.getAppWidgetInfo(widgetId)
        val density = resources.displayMetrics.density.coerceAtLeast(1f)
        val cols = when {
            info == null -> 4
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && info.targetCellWidth > 0 ->
                info.targetCellWidth.coerceIn(1, LauncherViewModel.GRID_COLS)
            else -> (((info.minWidth / density) + 30f) / 86f).toInt().coerceIn(2, LauncherViewModel.GRID_COLS)
        }
        val rows = when {
            info == null -> 2
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && info.targetCellHeight > 0 ->
                info.targetCellHeight.coerceIn(1, 5)
            else -> (((info.minHeight / density) + 30f) / 86f).toInt().coerceIn(1, 5)
        }
        viewModel.addHostedAppWidgetId(widgetId, preferredColSpan = cols, preferredRowSpan = rows)
    }

    private fun removeHostedWidget(widgetId: Int) {
        appWidgetHost.deleteAppWidgetId(widgetId)
        viewModel.removeHostedAppWidgetId(widgetId)
    }

    companion object {
        private const val APPWIDGET_HOST_ID = 1024
    }
}
