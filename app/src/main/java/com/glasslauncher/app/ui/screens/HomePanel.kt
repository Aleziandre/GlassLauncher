package com.glasslauncher.app.ui.screens

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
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
import com.glasslauncher.app.data.AppSortOrder
import com.glasslauncher.app.data.InstalledApp
import com.glasslauncher.app.data.SurfaceEffect
import com.glasslauncher.app.ui.components.AlphabetIndexRail
import com.glasslauncher.app.ui.theme.GlassSurface
import com.glasslauncher.app.ui.theme.LocalFrostOpacity
import com.glasslauncher.app.ui.theme.LocalGlassPalette
import com.glasslauncher.app.ui.theme.LocalSurfaceEffect
import com.glasslauncher.app.viewmodel.LauncherUiState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomePanel(
    uiState: LauncherUiState,
    currentPage: Int,
    onOpenWidgets: () -> Unit,
    onOpenNotes: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenSearch: () -> Unit,
    onLaunchApp: (InstalledApp) -> Unit,
    onLongPressApp: (InstalledApp) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalGlassPalette.current
    val frostOpacity = LocalFrostOpacity.current
    val surfaceEffect = LocalSurfaceEffect.current
    val haptic = LocalHapticFeedback.current
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    val animatedIconSize by animateDpAsState(
        targetValue = uiState.settings.iconSize.sizeDp.dp,
        label = "homeIconSize"
    )

    // Swipe-down-from-top gesture detector to bring down Search Bar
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
                    if (pullDownDistance > 110f) {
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

    // Live clock & date updated every 15 seconds
    var currentTime by remember { mutableStateOf(Date()) }
    LaunchedEffect(Unit) {
        while (true) {
            currentTime = Date()
            delay(15_000L)
        }
    }
    val timeText = remember(currentTime) {
        SimpleDateFormat("h:mm", Locale.getDefault()).format(currentTime)
    }
    val dateText = remember(currentTime) {
        SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(currentTime)
    }

    // Build ★ (Favorites) + A-Z index mapping for the visible apps
    val indexLetters = remember(uiState.visibleApps, uiState.favoriteApps) {
        val appLetters = uiState.visibleApps
            .mapNotNull { it.label.firstOrNull()?.uppercaseChar() }
            .map { if (it in 'A'..'Z') it else '#' }
            .distinct()
        if (uiState.favoriteApps.isNotEmpty()) {
            listOf('★') + appLetters
        } else {
            appLetters
        }
    }

    var scrubbedLetter by remember { mutableStateOf<Char?>(null) }

    val favCount = uiState.favoriteApps.size
    val allAppsStartIndex = remember(favCount) {
        2 + favCount + 1
    }

    val activeLetter by remember(uiState.visibleApps, allAppsStartIndex) {
        derivedStateOf {
            if (listState.firstVisibleItemIndex < allAppsStartIndex && uiState.favoriteApps.isNotEmpty()) {
                '★'
            } else {
                val firstIdx = (listState.firstVisibleItemIndex - allAppsStartIndex).coerceAtLeast(0)
                uiState.visibleApps.getOrNull(firstIdx)?.label?.firstOrNull()?.uppercaseChar()
                    ?.let { if (it in 'A'..'Z') it else '#' }
            }
        }
    }

    val effectiveSheetAlpha = when (surfaceEffect) {
        SurfaceEffect.PURE_CLEAR -> 0.05f
        SurfaceEffect.FULL_FROST -> (frostOpacity + 0.44f).coerceIn(0.68f, 0.96f)
        SurfaceEffect.NEUMORPHISM -> (frostOpacity + 0.52f).coerceIn(0.75f, 0.95f)
        SurfaceEffect.LIQUID_GLASS -> (frostOpacity * 0.85f).coerceIn(0.20f, 0.82f)
        SurfaceEffect.GLASSMORPHISM -> frostOpacity
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .nestedScroll(swipeDownSearchConnection)
    ) {
        val wallpaperZoneHeight = maxHeight * 0.68f

        // Subtle top gradient scrim so clock & icons stay legible over bright wallpapers
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(210.dp)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = 0.55f),
                            Color.Black.copy(alpha = 0.25f),
                            Color.Transparent
                        )
                    )
                )
        )

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            // 1. TOP ~70% WALLPAPER BREATHING ZONE
            item(key = "wallpaper_zone") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(wallpaperZoneHeight)
                        .statusBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    // Ambient Clock + Search & Frost Settings triggers
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = timeText,
                                style = MaterialTheme.typography.displayLarge,
                                color = palette.wallpaperOverlayText
                            )
                            Text(
                                text = dateText,
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.wallpaperOverlayText.copy(alpha = 0.92f)
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            GlassSurface(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clickable(onClick = onOpenSearch),
                                shape = CircleShape,
                                baseTint = palette.cardBaseTint,
                                opacity = 0.72f,
                                cornerRadiusHint = 22.dp
                            ) {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Search,
                                        contentDescription = "Search apps",
                                        tint = palette.primaryTextOnCard,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }

                            GlassSurface(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clickable(onClick = onOpenSettings),
                                shape = CircleShape,
                                baseTint = palette.cardBaseTint,
                                opacity = 0.72f,
                                cornerRadiusHint = 22.dp
                            ) {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Tune,
                                        contentDescription = "Adjust frost opacity and theme",
                                        tint = palette.primaryTextOnCard,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Bottom swipe hint pills & page dots
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SwipeHintPill(
                            label = "Widgets",
                            leadingChevron = true,
                            onClick = onOpenWidgets
                        )

                        GlassSurface(
                            shape = CircleShape,
                            baseTint = palette.cardBaseTint,
                            opacity = 0.60f,
                            cornerRadiusHint = 16.dp
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                repeat(3) { idx ->
                                    Box(
                                        modifier = Modifier
                                            .height(6.dp)
                                            .width(if (idx == currentPage) 16.dp else 6.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (idx == currentPage) palette.accent
                                                else palette.secondaryTextOnCard.copy(alpha = 0.45f)
                                            )
                                    )
                                }
                            }
                        }

                        SwipeHintPill(
                            label = "Notes",
                            leadingChevron = false,
                            onClick = onOpenNotes
                        )
                    }
                }
            }

            // 2. BOTTOM ~30% FROSTED GLASS SHEET TOP CAP + FAVORITES HEADER
            item(key = "sheet_header") {
                GlassSheetTopCap(
                    hasFavorites = uiState.favoriteApps.isNotEmpty(),
                    effectiveAlpha = effectiveSheetAlpha,
                    surfaceEffect = surfaceEffect
                )
            }

            // 3. FAVORITE APPS ROWS
            itemsIndexed(
                items = uiState.favoriteApps,
                key = { _, app -> "fav_${app.packageName}" }
            ) { _, app ->
                val notifications = uiState.notificationsByPackage[app.packageName].orEmpty()
                GlassSheetBodySlice(effectiveAlpha = effectiveSheetAlpha) {
                    AppListRow(
                        app = app,
                        showIcon = uiState.settings.showFavoritesIcons,
                        iconSize = animatedIconSize,
                        alignment = uiState.settings.appAlignment,
                        notifications = notifications,
                        onClick = { onLaunchApp(app) },
                        onLongClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onLongPressApp(app)
                        }
                    )
                }
            }

            // 4. ALL APPS HEADER
            item(key = "all_apps_header") {
                val sortLabel = if (uiState.settings.sortOrder == AppSortOrder.ALPHABETICAL_ASC) "A–Z" else "Z–A"
                GlassSheetBodySlice(effectiveAlpha = effectiveSheetAlpha) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 8.dp, end = 8.dp, top = 14.dp, bottom = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "ALL APPS · $sortLabel",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.secondaryTextOnSheet
                        )
                        if (uiState.favoriteApps.isEmpty()) {
                            Text(
                                text = "Swipe down to search · Hold app",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.secondaryTextOnSheet.copy(alpha = 0.8f)
                            )
                        }
                    }
                }
            }

            // 5. ALPHABETICAL ALL APPS LIST
            itemsIndexed(
                items = uiState.visibleApps,
                key = { _, app -> "app_${app.packageName}_${app.activityName}" }
            ) { _, app ->
                val notifications = uiState.notificationsByPackage[app.packageName].orEmpty()
                GlassSheetBodySlice(
                    effectiveAlpha = effectiveSheetAlpha,
                    endPadding = 36.dp
                ) {
                    AppListRow(
                        app = app,
                        showIcon = uiState.settings.showAppIconsInAllApps,
                        iconSize = animatedIconSize,
                        alignment = uiState.settings.appAlignment,
                        notifications = notifications,
                        onClick = { onLaunchApp(app) },
                        onLongClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onLongPressApp(app)
                        }
                    )
                }
            }

            // Bottom cap & navigation bar padding
            item(key = "sheet_footer") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            palette.sheetBaseTint.copy(
                                alpha = (effectiveSheetAlpha + 0.04f).coerceAtMost(0.96f)
                            )
                        )
                        .navigationBarsPadding()
                        .height(36.dp)
                )
            }
        }

        // Niagara-style interactive wave Alphabet Scrubber along the right edge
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

        // Crisp section letter header on top-left while scrubbing (like Niagara's "E" header)
        scrubbedLetter?.let { letter ->
            Text(
                text = if (letter == '★') "Favorites" else letter.toString(),
                style = MaterialTheme.typography.headlineMedium.copy(
                    shadow = androidx.compose.ui.graphics.Shadow(
                        color = Color.Black.copy(alpha = 0.55f),
                        offset = Offset(0f, 2f),
                        blurRadius = 6f
                    )
                ),
                color = Color.White,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .statusBarsPadding()
                    .padding(start = 24.dp, top = 12.dp)
            )
        }
    }
}

@Composable
private fun SwipeHintPill(
    label: String,
    leadingChevron: Boolean,
    onClick: () -> Unit
) {
    val palette = LocalGlassPalette.current
    GlassSurface(
        modifier = Modifier.clickable(onClick = onClick),
        shape = CircleShape,
        baseTint = palette.cardBaseTint,
        opacity = 0.72f,
        cornerRadiusHint = 18.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            if (leadingChevron) {
                Icon(
                    imageVector = Icons.Outlined.ChevronLeft,
                    contentDescription = null,
                    tint = palette.primaryTextOnCard,
                    modifier = Modifier.size(16.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = palette.primaryTextOnCard
            )
            if (!leadingChevron) {
                Icon(
                    imageVector = Icons.Outlined.ChevronRight,
                    contentDescription = null,
                    tint = palette.primaryTextOnCard,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun GlassSheetTopCap(
    hasFavorites: Boolean,
    effectiveAlpha: Float,
    surfaceEffect: SurfaceEffect
) {
    val palette = LocalGlassPalette.current
    val topShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)

    val borderBrush = if (surfaceEffect == SurfaceEffect.LIQUID_GLASS) {
        Brush.linearGradient(
            listOf(
                Color.White.copy(alpha = 0.85f),
                Color(0xFF9EB8FF).copy(alpha = 0.70f),
                Color.White.copy(alpha = 0.75f)
            )
        )
    } else {
        Brush.linearGradient(listOf(palette.borderColor, palette.borderColor))
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(topShape)
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        if (surfaceEffect == SurfaceEffect.LIQUID_GLASS) {
                            Color.White.copy(alpha = 0.34f)
                        } else {
                            palette.topHighlight.copy(alpha = if (surfaceEffect == SurfaceEffect.PURE_CLEAR) 0.10f else 0.28f)
                        },
                        palette.sheetBaseTint.copy(alpha = effectiveAlpha)
                    )
                )
            )
            .border(
                width = if (surfaceEffect == SurfaceEffect.LIQUID_GLASS) 1.5.dp else 1.dp,
                brush = borderBrush,
                shape = topShape
            )
            .padding(horizontal = 20.dp, vertical = 10.dp)
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .width(40.dp)
                .height(4.dp)
                .clip(CircleShape)
                .background(palette.primaryTextOnSheet.copy(alpha = 0.50f))
        )

        if (hasFavorites) {
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "FAVORITES",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.primaryTextOnSheet
                )
                Text(
                    text = "Hold app for options",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.secondaryTextOnSheet.copy(alpha = 0.85f)
                )
            }
        }
    }
}

@Composable
private fun GlassSheetBodySlice(
    effectiveAlpha: Float,
    endPadding: Dp = 20.dp,
    content: @Composable () -> Unit
) {
    val palette = LocalGlassPalette.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                palette.sheetBaseTint.copy(
                    alpha = (effectiveAlpha + 0.03f).coerceAtMost(0.96f)
                )
            )
            .padding(start = 20.dp, end = endPadding)
    ) {
        content()
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AppListRow(
    app: InstalledApp,
    showIcon: Boolean,
    iconSize: Dp,
    alignment: AppAlignment,
    notifications: List<AppNotificationItem>,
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
            .clip(RoundedCornerShape(14.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .padding(horizontal = 8.dp, vertical = 10.dp),
        horizontalArrangement = horizontalArrangement,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.weight(1f, fill = alignment == AppAlignment.LEFT)
        ) {
            if (showIcon && app.icon != null) {
                DrawableIcon(
                    drawable = app.icon,
                    contentDescription = app.label,
                    modifier = Modifier
                        .size(iconSize)
                        .clip(RoundedCornerShape((iconSize.value * 0.26f).dp))
                )
            }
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
                    .background(palette.accent.copy(alpha = 0.88f))
                    .border(0.75.dp, palette.borderColor, CircleShape)
                    .padding(horizontal = 8.dp, vertical = 2.dp),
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

@Composable
private fun DrawableIcon(
    drawable: Drawable,
    contentDescription: String?,
    modifier: Modifier = Modifier
) {
    val bitmap = remember(drawable) {
        val width = drawable.intrinsicWidth.takeIf { it > 0 }?.coerceAtMost(128) ?: 96
        val height = drawable.intrinsicHeight.takeIf { it > 0 }?.coerceAtMost(128) ?: 96
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        bmp.asImageBitmap()
    }
    Image(
        bitmap = bitmap,
        contentDescription = contentDescription,
        modifier = modifier
    )
}
