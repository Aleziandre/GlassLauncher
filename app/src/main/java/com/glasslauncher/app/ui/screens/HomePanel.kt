package com.glasslauncher.app.ui.screens

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.glasslauncher.app.data.AppAlignment
import com.glasslauncher.app.data.AppNotificationItem
import com.glasslauncher.app.data.IconStyleOption
import com.glasslauncher.app.data.InstalledApp
import com.glasslauncher.app.data.SurfaceEffect
import com.glasslauncher.app.ui.components.AlphabetIndexRail
import com.glasslauncher.app.ui.components.CustomLauncherClock
import com.glasslauncher.app.ui.components.ThemedAppIcon
import com.glasslauncher.app.ui.theme.LocalFrostOpacity
import com.glasslauncher.app.ui.theme.LocalGlassPalette
import com.glasslauncher.app.ui.theme.LocalSurfaceEffect
import com.glasslauncher.app.viewmodel.LauncherUiState
import kotlinx.coroutines.launch

/**
 * Redesigned ultra-minimal monochrome Home Screen inspired by Image 1:
 * - Clean top breathing space with subtle top-right sparkle Theme Studio trigger
 * - Signature adjustable Custom Clock (Split-Day "THU | 5:00 AUG 30 100%" by default); tap clock to customize
 * - Clean, left-aligned alphabetical app list with crisp Monochrome/Tinted/Color icons & Favorites at top
 * - Swipe down to search, swipe right for 4-col Widgets grid, swipe left for Notes & Tasks
 * - Niagara-style interactive wave Alphabet Scrubber with vibration feedback on right edge
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomePanel(
    uiState: LauncherUiState,
    onOpenThemeGallery: () -> Unit,
    onOpenCustomize: () -> Unit,
    onOpenSearch: () -> Unit,
    onLaunchApp: (InstalledApp) -> Unit,
    onLongPressApp: (InstalledApp) -> Unit,
    modifier: Modifier = Modifier
) {
    val settings = uiState.settings
    val palette = LocalGlassPalette.current
    val frostOpacity = LocalFrostOpacity.current
    val surfaceEffect = LocalSurfaceEffect.current
    val haptic = LocalHapticFeedback.current
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    val animatedIconSize by animateDpAsState(
        targetValue = settings.iconSize.sizeDp.dp,
        label = "homeIconSize"
    )

    // Swipe-down-from-top gesture brings down Search Bar smoothly
    var pullDownDistance by remember { mutableFloatStateOf(0f) }
    val swipeDownSearchConnection = remember(listState) {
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
                    if (pullDownDistance > 105f) {
                        pullDownDistance = 0f
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onOpenSearch()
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
        if (uiState.favoriteApps.isNotEmpty()) listOf('★') + appLetters else appLetters
    }

    var scrubbedLetter by remember { mutableStateOf<Char?>(null) }

    val favCount = uiState.favoriteApps.size
    val allAppsStartIndex = remember(favCount) {
        // 0 = top clock zone
        // if favCount > 0: 1..favCount = favorite rows, favCount + 1 = divider/spacer -> all apps start at favCount + 2
        // if favCount == 0: all apps start at 1
        if (favCount > 0) favCount + 2 else 1
    }

    val activeLetter by remember(uiState.visibleApps, allAppsStartIndex, favCount) {
        derivedStateOf {
            if (listState.firstVisibleItemIndex < allAppsStartIndex && favCount > 0) {
                '★'
            } else {
                val firstIdx = (listState.firstVisibleItemIndex - allAppsStartIndex).coerceAtLeast(0)
                uiState.visibleApps.getOrNull(firstIdx)?.label?.firstOrNull()?.uppercaseChar()
                    ?.let { if (it in 'A'..'Z') it else '#' }
            }
        }
    }

    // Only apply subtle glass tint behind the app list if the user turned off Theme Backdrop (live Android wallpaper)
    val rowContainerAlpha = if (!settings.useThemeBackdrop) {
        when (surfaceEffect) {
            SurfaceEffect.PURE_CLEAR -> 0f
            SurfaceEffect.FULL_FROST -> (frostOpacity + 0.35f).coerceAtMost(0.85f)
            else -> (frostOpacity * 0.65f).coerceIn(0f, 0.60f)
        }
    } else {
        0f
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .nestedScroll(swipeDownSearchConnection)
    ) {
        val topZoneHeight = maxHeight * settings.topSpaceFraction

        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            contentPadding = PaddingValues(bottom = 44.dp)
        ) {
            // 1. TOP BREATHING SPACE + ADJUSTABLE CUSTOM CLOCK
            item(key = "clock_zone") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(topZoneHeight)
                        .padding(horizontal = 28.dp)
                ) {
                    // Top-right minimalist Sparkle icon (tap = Theme Studio Gallery, hold = Customize Studio)
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 8.dp)
                            .size(40.dp)
                            .clip(CircleShape)
                            .combinedClickable(
                                onClick = onOpenThemeGallery,
                                onLongClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onOpenCustomize()
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AutoAwesome,
                            contentDescription = "Theme Studio",
                            tint = palette.wallpaperOverlayText.copy(alpha = 0.88f),
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    // Custom Clock positioned cleanly in the lower-middle of the breathing space
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(bottom = 26.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .combinedClickable(
                                onClick = onOpenCustomize,
                                onLongClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onOpenThemeGallery()
                                }
                            )
                            .padding(vertical = 6.dp)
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
                }
            }

            // 2. PINNED FAVORITES (pinned cleanly at the very top of the app list)
            if (uiState.favoriteApps.isNotEmpty()) {
                itemsIndexed(
                    items = uiState.favoriteApps,
                    key = { _, app -> "fav_${app.packageName}" }
                ) { _, app ->
                    val notifications = uiState.notificationsByPackage[app.packageName].orEmpty()
                    MinimalAppRow(
                        app = app,
                        iconStyle = settings.iconStyle,
                        iconSize = animatedIconSize,
                        alignment = settings.appAlignment,
                        notifications = notifications,
                        containerAlpha = rowContainerAlpha,
                        onClick = { onLaunchApp(app) },
                        onLongClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onLongPressApp(app)
                        }
                    )
                }

                // Subtle hairline divider separating Favorites from All Apps
                item(key = "fav_divider") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 36.dp, end = 64.dp, top = 10.dp, bottom = 10.dp)
                            .height(0.75.dp)
                            .background(palette.wallpaperOverlayText.copy(alpha = 0.14f))
                    )
                }
            }

            // 3. ALPHABETICAL ALL APPS LIST
            itemsIndexed(
                items = uiState.visibleApps,
                key = { _, app -> "app_${app.packageName}_${app.activityName}" }
            ) { _, app ->
                val notifications = uiState.notificationsByPackage[app.packageName].orEmpty()
                MinimalAppRow(
                    app = app,
                    iconStyle = settings.iconStyle,
                    iconSize = animatedIconSize,
                    alignment = settings.appAlignment,
                    notifications = notifications,
                    containerAlpha = rowContainerAlpha,
                    onClick = { onLaunchApp(app) },
                    onLongClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onLongPressApp(app)
                    }
                )
            }

            item(key = "bottom_nav_spacer") {
                Spacer(modifier = Modifier.navigationBarsPadding().height(24.dp))
            }
        }

        // Niagara-style Interactive Wave Alphabet Scrubber on the right edge
        if (indexLetters.isNotEmpty()) {
            AlphabetIndexRail(
                letters = indexLetters,
                activeLetter = activeLetter,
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
                    .align(Alignment.CenterEnd)
                    .padding(end = 2.dp)
            )
        }

        // Clean top-left section letter indicator while scrubbing
        scrubbedLetter?.let { letter ->
            Text(
                text = if (letter == '★') "Favorites" else letter.toString(),
                style = MaterialTheme.typography.headlineMedium.copy(
                    shadow = if (palette.isDark) {
                        Shadow(
                            color = Color.Black.copy(alpha = 0.55f),
                            offset = Offset(0f, 2f),
                            blurRadius = 6f
                        )
                    } else {
                        Shadow.None
                    }
                ),
                color = palette.wallpaperOverlayText,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .statusBarsPadding()
                    .padding(start = 28.dp, top = 14.dp)
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MinimalAppRow(
    app: InstalledApp,
    iconStyle: IconStyleOption,
    iconSize: Dp,
    alignment: AppAlignment,
    notifications: List<AppNotificationItem>,
    containerAlpha: Float,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val palette = LocalGlassPalette.current

    val horizontalArrangement = when (alignment) {
        AppAlignment.LEFT -> Arrangement.SpaceBetween
        AppAlignment.CENTER -> Arrangement.Center
        AppAlignment.RIGHT -> Arrangement.End
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 24.dp, end = 42.dp, top = 2.dp, bottom = 2.dp)
            .clip(RoundedCornerShape(14.dp))
            .then(
                if (containerAlpha > 0.01f) {
                    Modifier.background(palette.sheetBaseTint.copy(alpha = containerAlpha))
                } else {
                    Modifier
                }
            )
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .padding(horizontal = 10.dp, vertical = 10.dp),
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
                contentDescription = app.label,
                iconStyle = iconStyle,
                size = iconSize
            )

            Text(
                text = app.label,
                style = MaterialTheme.typography.bodyLarge,
                color = palette.primaryTextOnSheet,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = when (alignment) {
                    AppAlignment.LEFT -> TextAlign.Start
                    AppAlignment.CENTER -> TextAlign.Center
                    AppAlignment.RIGHT -> TextAlign.End
                }
            )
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
