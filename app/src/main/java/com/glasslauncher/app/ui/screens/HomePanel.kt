package com.glasslauncher.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.glasslauncher.app.data.AppAlignment
import com.glasslauncher.app.data.AppFolder
import com.glasslauncher.app.data.AppNotificationItem
import com.glasslauncher.app.data.IconStyleOption
import com.glasslauncher.app.data.InstalledApp
import com.glasslauncher.app.data.QuickActionType
import com.glasslauncher.app.data.SurfaceEffect
import com.glasslauncher.app.data.SwipeDownAction
import com.glasslauncher.app.ui.components.AlphabetIndexRail
import com.glasslauncher.app.ui.components.CustomLauncherClock
import com.glasslauncher.app.ui.components.MediaControlWidget
import com.glasslauncher.app.ui.components.ThemedAppIcon
import com.glasslauncher.app.ui.components.expandAndroidNotificationShade
import com.glasslauncher.app.ui.components.triggerLauncherHaptic
import com.glasslauncher.app.ui.theme.LocalFrostOpacity
import com.glasslauncher.app.ui.theme.LocalGlassPalette
import com.glasslauncher.app.ui.theme.LocalSurfaceEffect
import com.glasslauncher.app.viewmodel.LauncherUiState
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomePanel(
    uiState: LauncherUiState,
    onOpenThemeGallery: () -> Unit,
    onOpenCustomize: () -> Unit,
    onOpenSearch: () -> Unit,
    onRequestCalendarPermission: () -> Unit,
    onOpenNotificationAccess: () -> Unit,
    onMediaPrev: () -> Unit,
    onMediaTogglePlayPause: () -> Unit,
    onMediaNext: () -> Unit,
    onDismissNotification: (String) -> Unit,
    onLaunchApp: (InstalledApp) -> Unit,
    onLongPressApp: (InstalledApp) -> Unit,
    modifier: Modifier = Modifier
) {
    val settings = uiState.settings
    val palette = LocalGlassPalette.current
    val frostOpacity = LocalFrostOpacity.current
    val surfaceEffect = LocalSurfaceEffect.current
    val context = LocalContext.current
    val view = LocalView.current
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    val animatedIconSize by animateDpAsState(
        targetValue = settings.iconSize.sizeDp.dp,
        label = "homeIconSize"
    )

    val expandedFolders = remember { mutableStateMapOf<String, Boolean>() }
    val appByPackage = remember(uiState.allApps) { uiState.allApps.associateBy { it.packageName } }

    fun runQuickAction(action: QuickActionType) {
        when (action) {
            QuickActionType.SEARCH -> onOpenSearch()
            QuickActionType.THEME_STUDIO -> onOpenThemeGallery()
            QuickActionType.CUSTOMIZE -> onOpenCustomize()
            QuickActionType.NONE -> Unit
        }
    }

    // Customizable swipe-down-from-top gesture (Open Search OR Notification Shade)
    var pullDownDistance by remember { mutableFloatStateOf(0f) }
    val swipeDownConnection = remember(listState, settings.swipeDownAction, settings.hapticStrength) {
        object : NestedScrollConnection {
            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                if (source == NestedScrollSource.UserInput &&
                    listState.firstVisibleItemIndex == 0 &&
                    listState.firstVisibleItemScrollOffset == 0 &&
                    available.y > 0f
                ) {
                    pullDownDistance += available.y
                    if (pullDownDistance > 100f) {
                        pullDownDistance = 0f
                        triggerLauncherHaptic(context, view, settings.hapticStrength)
                        when (settings.swipeDownAction) {
                            SwipeDownAction.OPEN_SEARCH -> onOpenSearch()
                            SwipeDownAction.NOTIFICATION_SHADE -> expandAndroidNotificationShade(context)
                        }
                    }
                } else if (available.y < 0f) {
                    pullDownDistance = 0f
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                pullDownDistance = 0f
                return Velocity.Zero
            }
        }
    }

    // Build ★ (Favorites) + A-Z index mapping
    val indexLetters = remember(uiState.visibleApps, uiState.favoriteApps) {
        val appLetters = uiState.visibleApps
            .mapNotNull { it.label.firstOrNull()?.uppercaseChar() }
            .map { if (it in 'A'..'Z') it else '#' }
            .distinct()
        if (uiState.favoriteApps.isNotEmpty() || settings.folders.isNotEmpty()) {
            listOf('★') + appLetters
        } else {
            appLetters
        }
    }

    var scrubbedLetter by remember { mutableStateOf<Char?>(null) }

    val hasPinnedTop = uiState.favoriteApps.isNotEmpty() || settings.folders.isNotEmpty()
    val allAppsStartIndex = remember(uiState.favoriteApps.size, settings.folders.size) {
        // item 0 = clock_zone
        // folders = settings.folders.size
        // favorites = uiState.favoriteApps.size
        // divider = 1 if hasPinnedTop else 0
        1 + settings.folders.size + uiState.favoriteApps.size + (if (hasPinnedTop) 1 else 0)
    }

    val activeLetter by remember(uiState.visibleApps, allAppsStartIndex, hasPinnedTop) {
        derivedStateOf {
            if (listState.firstVisibleItemIndex < allAppsStartIndex && hasPinnedTop) {
                '★'
            } else {
                val firstIdx = (listState.firstVisibleItemIndex - allAppsStartIndex).coerceAtLeast(0)
                uiState.visibleApps.getOrNull(firstIdx)?.label?.firstOrNull()?.uppercaseChar()
                    ?.let { if (it in 'A'..'Z') it else '#' }
            }
        }
    }

    val rowContainerAlpha = when {
        settings.contrastProtection -> if (palette.isDark) 0.44f else 0.62f
        !settings.useThemeBackdrop -> when (surfaceEffect) {
            SurfaceEffect.PURE_CLEAR -> 0f
            SurfaceEffect.FULL_FROST -> (frostOpacity + 0.35f).coerceAtMost(0.85f)
            else -> (frostOpacity * 0.65f).coerceIn(0f, 0.60f)
        }
        else -> 0f
    }

    val textShadow = if (settings.contrastProtection || (!settings.useThemeBackdrop && palette.isDark)) {
        Shadow(
            color = Color.Black.copy(alpha = 0.65f),
            offset = Offset(0f, 1.5f),
            blurRadius = 6f
        )
    } else {
        Shadow.None
    }

    val startPadding = if (settings.leftHandedMode) 44.dp else 24.dp
    val endPadding = if (settings.leftHandedMode) 24.dp else 44.dp

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .nestedScroll(swipeDownConnection)
    ) {
        // Smart contrast scrim behind full Home when contrast protection is enabled over busy wallpapers
        if (settings.contrastProtection && !settings.useThemeBackdrop) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = 0.42f),
                                Color.Black.copy(alpha = 0.28f),
                                Color.Black.copy(alpha = 0.48f)
                            )
                        )
                    )
            )
        }

        val effectiveTopFraction = if (settings.bottomAnchorFavorites) {
            settings.topSpaceFraction.coerceAtLeast(0.48f)
        } else {
            settings.topSpaceFraction
        }
        val topZoneHeight = maxHeight * effectiveTopFraction

        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            contentPadding = PaddingValues(bottom = 84.dp)
        ) {
            // 1. TOP BREATHING SPACE + CUSTOM CLOCK + CALENDAR NEXT-UP + INLINE NOW PLAYING
            item(key = "clock_zone") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(topZoneHeight)
                        .combinedClickable(
                            onClick = {},
                            onDoubleClick = {
                                if (settings.doubleTapAction != QuickActionType.NONE) {
                                    triggerLauncherHaptic(context, view, settings.hapticStrength)
                                    runQuickAction(settings.doubleTapAction)
                                }
                            }
                        )
                        .padding(horizontal = 26.dp)
                ) {
                    // Top-right minimalist Sparkle icon (tap = Theme Studio Gallery, hold = Customize Studio)
                    Box(
                        modifier = Modifier
                            .align(if (settings.leftHandedMode) Alignment.TopStart else Alignment.TopEnd)
                            .padding(top = 8.dp)
                            .size(44.dp)
                            .clip(CircleShape)
                            .combinedClickable(
                                onClick = onOpenThemeGallery,
                                onLongClick = {
                                    triggerLauncherHaptic(context, view, settings.hapticStrength, isHeavy = true)
                                    onOpenCustomize()
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AutoAwesome,
                            contentDescription = "Open Theme Studio",
                            tint = palette.wallpaperOverlayText.copy(alpha = 0.88f),
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    // Bottom-anchored Clock + Calendar Next-Up + Inline Media Controls
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(bottom = 18.dp),
                        horizontalAlignment = when (settings.clockAlignment) {
                            AppAlignment.LEFT -> Alignment.Start
                            AppAlignment.CENTER -> Alignment.CenterHorizontally
                            AppAlignment.RIGHT -> Alignment.End
                        },
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .combinedClickable(
                                    onClick = onOpenCustomize,
                                    onLongClick = {
                                        triggerLauncherHaptic(context, view, settings.hapticStrength, isHeavy = true)
                                        onOpenThemeGallery()
                                    }
                                )
                                .padding(vertical = 4.dp)
                        ) {
                            CustomLauncherClock(
                                clockStyle = settings.clockStyle,
                                clockScale = settings.clockScale,
                                alignment = settings.clockAlignment,
                                showBattery = settings.showBatteryInClock,
                                fontStyle = settings.fontStyle,
                                textColor = palette.wallpaperOverlayText
                            )
                        }

                        // Next Calendar Event subtle line right beneath clock
                        if (settings.showNextCalendarEvent) {
                            val event = uiState.nextCalendarEvent
                            if (event != null) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.semantics {
                                        contentDescription = "Next event ${event.title} at ${event.timeLabel}"
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.CalendarToday,
                                        contentDescription = null,
                                        tint = palette.wallpaperOverlayText.copy(alpha = 0.72f),
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = "${event.timeLabel} · ${event.title}",
                                        style = MaterialTheme.typography.labelSmall.copy(shadow = textShadow),
                                        color = palette.wallpaperOverlayText.copy(alpha = 0.78f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            } else if (!uiState.hasCalendarPermission) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .clickable(onClick = onRequestCalendarPermission)
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.CalendarToday,
                                        contentDescription = null,
                                        tint = palette.wallpaperOverlayText.copy(alpha = 0.55f),
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = "Tap to show next calendar event",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.wallpaperOverlayText.copy(alpha = 0.55f)
                                    )
                                }
                            }
                        }

                        // Inline Live Now Playing bar on Home when audio is active
                        if (settings.showMediaOnHome && uiState.mediaPlayback != null) {
                            MediaControlWidget(
                                media = uiState.mediaPlayback,
                                hasNotificationAccess = uiState.hasNotificationAccess,
                                interactive = true,
                                onPrevious = onMediaPrev,
                                onTogglePlayPause = onMediaTogglePlayPause,
                                onNext = onMediaNext,
                                onRequestAccess = onOpenNotificationAccess,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 2.dp)
                            )
                        }
                    }
                }
            }

            // 2. MINIMAL EXPANDABLE FOLDERS
            itemsIndexed(
                items = settings.folders,
                key = { _, folder -> "folder_${folder.id}" }
            ) { _, folder ->
                val isExpanded = expandedFolders[folder.id] == true
                val folderApps = folder.packageNames.mapNotNull { appByPackage[it] }
                ExpandableFolderBlock(
                    folder = folder,
                    apps = folderApps,
                    isExpanded = isExpanded,
                    iconStyle = settings.iconStyle,
                    iconSize = animatedIconSize,
                    labelScale = settings.labelScale,
                    rowVerticalPadding = settings.rowDensity.verticalPaddingDp.dp,
                    startPadding = startPadding,
                    endPadding = endPadding,
                    reducedMotion = settings.reducedMotion,
                    textShadow = textShadow,
                    onToggleExpand = { expandedFolders[folder.id] = !isExpanded },
                    onLaunchApp = onLaunchApp,
                    onLongPressApp = { app ->
                        triggerLauncherHaptic(context, view, settings.hapticStrength, isHeavy = true)
                        onLongPressApp(app)
                    }
                )
            }

            // 3. PINNED FAVORITES (with Niagara-style Inline Notification Previews & Swipe-to-Dismiss)
            itemsIndexed(
                items = uiState.favoriteApps,
                key = { _, app -> "fav_${app.packageName}" }
            ) { _, app ->
                val notifications = uiState.notificationsByPackage[app.packageName].orEmpty()
                MinimalAppRow(
                    app = app,
                    iconStyle = settings.iconStyle,
                    iconSize = animatedIconSize,
                    labelScale = settings.labelScale,
                    rowVerticalPadding = settings.rowDensity.verticalPaddingDp.dp,
                    startPadding = startPadding,
                    endPadding = endPadding,
                    alignment = settings.appAlignment,
                    notifications = notifications,
                    showInlinePreview = settings.showInlineNotifications,
                    containerAlpha = rowContainerAlpha,
                    textShadow = textShadow,
                    onDismissNotification = {
                        triggerLauncherHaptic(context, view, settings.hapticStrength)
                        onDismissNotification(app.packageName)
                    },
                    onClick = { onLaunchApp(app) },
                    onLongClick = {
                        triggerLauncherHaptic(context, view, settings.hapticStrength, isHeavy = true)
                        onLongPressApp(app)
                    }
                )
            }

            // Subtle hairline divider separating Pinned Folders/Favorites from All Apps
            if (hasPinnedTop) {
                item(key = "fav_divider") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = startPadding + 10.dp, end = endPadding + 20.dp, top = 8.dp, bottom = 8.dp)
                            .height(0.75.dp)
                            .background(palette.wallpaperOverlayText.copy(alpha = 0.14f))
                    )
                }
            }

            // 4. ALPHABETICAL ALL APPS LIST
            itemsIndexed(
                items = uiState.visibleApps,
                key = { _, app -> "app_${app.packageName}_${app.activityName}" }
            ) { _, app ->
                val notifications = uiState.notificationsByPackage[app.packageName].orEmpty()
                MinimalAppRow(
                    app = app,
                    iconStyle = settings.iconStyle,
                    iconSize = animatedIconSize,
                    labelScale = settings.labelScale,
                    rowVerticalPadding = settings.rowDensity.verticalPaddingDp.dp,
                    startPadding = startPadding,
                    endPadding = endPadding,
                    alignment = settings.appAlignment,
                    notifications = notifications,
                    showInlinePreview = settings.showInlineNotifications,
                    containerAlpha = rowContainerAlpha,
                    textShadow = textShadow,
                    onDismissNotification = {
                        triggerLauncherHaptic(context, view, settings.hapticStrength)
                        onDismissNotification(app.packageName)
                    },
                    onClick = { onLaunchApp(app) },
                    onLongClick = {
                        triggerLauncherHaptic(context, view, settings.hapticStrength, isHeavy = true)
                        onLongPressApp(app)
                    }
                )
            }

            item(key = "bottom_nav_spacer") {
                Spacer(modifier = Modifier.navigationBarsPadding().height(28.dp))
            }
        }

        // THUMB-ZONE Interactive Wave Alphabet Scrubber (anchored in lower thumb arc!)
        if (indexLetters.isNotEmpty()) {
            AlphabetIndexRail(
                letters = indexLetters,
                activeLetter = activeLetter,
                heightFraction = settings.alphabetRailHeightFraction,
                isLeftHanded = settings.leftHandedMode,
                reducedMotion = settings.reducedMotion,
                hapticStrength = settings.hapticStrength,
                onLetterSelected = { letter ->
                    if (letter == '★') {
                        scope.launch { listState.scrollToItem(0) }
                    } else {
                        val targetIdx = uiState.visibleApps.indexOfFirst { app ->
                            val ch = app.label.firstOrNull()?.uppercaseChar()?.let {
                                if (it in 'A'..'Z') it else '#'
                            } ?: '#'
                            ch == letter
                        }
                        if (targetIdx >= 0) {
                            scope.launch {
                                listState.scrollToItem(allAppsStartIndex + targetIdx)
                            }
                        }
                    }
                },
                onScrubStateChanged = { scrubbing, letter ->
                    scrubbedLetter = if (scrubbing) letter else null
                },
                modifier = Modifier
                    .align(if (settings.leftHandedMode) Alignment.BottomStart else Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(
                        bottom = settings.alphabetRailBottomOffsetDp.dp,
                        start = if (settings.leftHandedMode) 2.dp else 0.dp,
                        end = if (settings.leftHandedMode) 0.dp else 2.dp
                    )
            )
        }

        // Reachable Bottom-Corner Quick Action Button (tucked right near the thumb!)
        if (settings.bottomQuickAction != QuickActionType.NONE) {
            val quickIcon = when (settings.bottomQuickAction) {
                QuickActionType.SEARCH -> Icons.Outlined.Search
                QuickActionType.THEME_STUDIO -> Icons.Outlined.AutoAwesome
                QuickActionType.CUSTOMIZE -> Icons.Outlined.Tune
                QuickActionType.NONE -> Icons.Outlined.Search
            }
            val quickLabel = settings.bottomQuickAction.displayName
            Box(
                modifier = Modifier
                    .align(if (settings.leftHandedMode) Alignment.BottomStart else Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(
                        start = if (settings.leftHandedMode) 52.dp else 0.dp,
                        end = if (settings.leftHandedMode) 0.dp else 52.dp,
                        bottom = 20.dp
                    )
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(palette.dialogBaseTint.copy(alpha = 0.86f))
                    .border(1.dp, palette.borderColor, CircleShape)
                    .combinedClickable(
                        onClick = {
                            triggerLauncherHaptic(context, view, settings.hapticStrength)
                            runQuickAction(settings.bottomQuickAction)
                        },
                        onLongClick = {
                            triggerLauncherHaptic(context, view, settings.hapticStrength, isHeavy = true)
                            onOpenCustomize()
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = quickIcon,
                    contentDescription = quickLabel,
                    tint = palette.primaryTextOnCard,
                    modifier = Modifier.size(21.dp)
                )
            }
        }

        // Clean top section letter indicator while scrubbing
        scrubbedLetter?.let { letter ->
            Text(
                text = if (letter == '★') "Favorites" else letter.toString(),
                style = MaterialTheme.typography.headlineMedium.copy(shadow = textShadow),
                color = palette.wallpaperOverlayText,
                modifier = Modifier
                    .align(if (settings.leftHandedMode) Alignment.TopEnd else Alignment.TopStart)
                    .statusBarsPadding()
                    .padding(horizontal = 28.dp, vertical = 14.dp)
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ExpandableFolderBlock(
    folder: AppFolder,
    apps: List<InstalledApp>,
    isExpanded: Boolean,
    iconStyle: IconStyleOption,
    iconSize: Dp,
    labelScale: Float,
    rowVerticalPadding: Dp,
    startPadding: Dp,
    endPadding: Dp,
    reducedMotion: Boolean,
    textShadow: Shadow,
    onToggleExpand: () -> Unit,
    onLaunchApp: (InstalledApp) -> Unit,
    onLongPressApp: (InstalledApp) -> Unit
) {
    val palette = LocalGlassPalette.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = startPadding, end = endPadding, top = 2.dp, bottom = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .clickable(onClick = onToggleExpand)
                .padding(horizontal = 10.dp, vertical = rowVerticalPadding)
                .semantics {
                    contentDescription = "Folder ${folder.name}, ${apps.size} apps, ${if (isExpanded) "expanded" else "collapsed"}"
                },
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(iconSize)
                        .clip(RoundedCornerShape((iconSize.value * 0.28f).dp))
                        .border(1.dp, palette.iconTint.copy(alpha = 0.35f), RoundedCornerShape((iconSize.value * 0.28f).dp))
                        .background(palette.iconTint.copy(alpha = 0.08f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Folder,
                        contentDescription = null,
                        tint = palette.iconTint,
                        modifier = Modifier.size((iconSize.value * 0.56f).dp)
                    )
                }
                Column {
                    Text(
                        text = folder.name,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontSize = (15.5f * labelScale).sp,
                            shadow = textShadow
                        ),
                        color = palette.primaryTextOnSheet
                    )
                    Text(
                        text = "${apps.size} apps",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.secondaryTextOnSheet.copy(alpha = 0.72f)
                    )
                }
            }

            Icon(
                imageVector = if (isExpanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                contentDescription = null,
                tint = palette.secondaryTextOnSheet,
                modifier = Modifier.size(18.dp)
            )
        }

        AnimatedVisibility(
            visible = isExpanded,
            enter = if (reducedMotion) fadeIn() else fadeIn() + expandVertically(),
            exit = if (reducedMotion) fadeOut() else fadeOut() + shrinkVertically()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 18.dp, top = 2.dp, bottom = 6.dp)
                    .border(
                        width = 0.75.dp,
                        color = palette.wallpaperOverlayText.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(14.dp)
                    )
                    .padding(vertical = 4.dp)
            ) {
                if (apps.isEmpty()) {
                    Text(
                        text = "Hold any app → Add to Folder",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.secondaryTextOnSheet,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    )
                } else {
                    apps.forEach { app ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .combinedClickable(
                                    onClick = { onLaunchApp(app) },
                                    onLongClick = { onLongPressApp(app) }
                                )
                                .padding(horizontal = 12.dp, vertical = (rowVerticalPadding.value * 0.85f).dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            ThemedAppIcon(
                                drawable = app.icon,
                                contentDescription = app.label,
                                iconStyle = iconStyle,
                                size = (iconSize.value * 0.85f).dp
                            )
                            Text(
                                text = app.label,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontSize = (14.5f * labelScale).sp,
                                    shadow = textShadow
                                ),
                                color = palette.primaryTextOnSheet,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MinimalAppRow(
    app: InstalledApp,
    iconStyle: IconStyleOption,
    iconSize: Dp,
    labelScale: Float,
    rowVerticalPadding: Dp,
    startPadding: Dp,
    endPadding: Dp,
    alignment: AppAlignment,
    notifications: List<AppNotificationItem>,
    showInlinePreview: Boolean,
    containerAlpha: Float,
    textShadow: Shadow,
    onDismissNotification: () -> Unit,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val palette = LocalGlassPalette.current
    var notifSwipeOffset by remember(app.packageName) { mutableFloatStateOf(0f) }

    val latestPreview = remember(notifications) {
        val first = notifications.firstOrNull() ?: return@remember null
        listOf(first.title, first.text).filter { it.isNotBlank() }.joinToString(": ").ifBlank { null }
    }

    val horizontalArrangement = when (alignment) {
        AppAlignment.LEFT -> Arrangement.SpaceBetween
        AppAlignment.CENTER -> Arrangement.Center
        AppAlignment.RIGHT -> Arrangement.End
    }

    val a11yDescription = buildString {
        append(app.label)
        if (notifications.isNotEmpty()) {
            append(", ${notifications.size} notifications")
            if (latestPreview != null) append(", $latestPreview")
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = startPadding, end = endPadding, top = 2.dp, bottom = 2.dp)
            .offset { IntOffset(notifSwipeOffset.roundToInt().coerceIn(0, 120), 0) }
            .clip(RoundedCornerShape(14.dp))
            .then(
                if (containerAlpha > 0.01f) {
                    Modifier.background(palette.sheetBaseTint.copy(alpha = containerAlpha))
                } else {
                    Modifier
                }
            )
            .then(
                // Swipe right on an app row with a notification to dismiss it cleanly
                if (notifications.isNotEmpty() && showInlinePreview) {
                    Modifier.pointerInput(app.packageName, notifications.size) {
                        detectHorizontalDragGestures(
                            onDragEnd = {
                                if (notifSwipeOffset > 85f) {
                                    onDismissNotification()
                                }
                                notifSwipeOffset = 0f
                            },
                            onDragCancel = { notifSwipeOffset = 0f }
                        ) { _, dragAmount ->
                            if (dragAmount > 0f || notifSwipeOffset > 0f) {
                                notifSwipeOffset = (notifSwipeOffset + dragAmount).coerceAtLeast(0f)
                            }
                        }
                    }
                } else {
                    Modifier
                }
            )
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .padding(horizontal = 10.dp, vertical = rowVerticalPadding)
            .semantics { contentDescription = a11yDescription },
        horizontalArrangement = horizontalArrangement,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(18.dp),
            modifier = Modifier.weight(1f, fill = alignment == AppAlignment.LEFT)
        ) {
            ThemedAppIcon(
                drawable = app.icon,
                contentDescription = null,
                iconStyle = iconStyle,
                size = iconSize
            )

            Column(
                modifier = Modifier.weight(1f, fill = false),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = app.label,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontSize = (15.5f * labelScale).sp,
                        shadow = textShadow
                    ),
                    color = palette.primaryTextOnSheet,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = when (alignment) {
                        AppAlignment.LEFT -> TextAlign.Start
                        AppAlignment.CENTER -> TextAlign.Center
                        AppAlignment.RIGHT -> TextAlign.End
                    }
                )

                // Niagara-style quiet single-line inline notification preview
                if (showInlinePreview && latestPreview != null) {
                    Text(
                        text = latestPreview,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = (11.5f * labelScale).sp,
                            shadow = textShadow
                        ),
                        color = palette.secondaryTextOnSheet.copy(alpha = 0.82f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        if (notifications.isNotEmpty()) {
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(palette.accent)
                    .border(0.5.dp, palette.borderColor, CircleShape)
                    .padding(horizontal = 7.dp, vertical = 2.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = notifications.size.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.onAccent
                )
            }
        }
    }
}
