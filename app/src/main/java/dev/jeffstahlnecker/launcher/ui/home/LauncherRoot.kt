package dev.jeffstahlnecker.launcher.ui.home

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import dev.jeffstahlnecker.launcher.domain.mode.ModeEngine
import dev.jeffstahlnecker.launcher.domain.model.AppCategory
import dev.jeffstahlnecker.launcher.domain.model.LauncherMode
import dev.jeffstahlnecker.launcher.domain.model.PinnedItem
import dev.jeffstahlnecker.launcher.ui.LauncherUiState
import dev.jeffstahlnecker.launcher.ui.LauncherViewModel
import dev.jeffstahlnecker.launcher.ui.TargetPage
import dev.jeffstahlnecker.launcher.ui.briefing.BriefingScreen
import dev.jeffstahlnecker.launcher.ui.theme.LauncherColors
import dev.jeffstahlnecker.launcher.ui.widgets.WidgetHostController
import dev.jeffstahlnecker.launcher.ui.widgets.WidgetSlotTarget
import kotlin.math.abs

private data class SelectedSlotAction(
    val page: TargetPage,
    val index: Int,
    val item: PinnedItem
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LauncherRoot(
    uiState: LauncherUiState,
    viewModel: LauncherViewModel,
    widgetHostController: WidgetHostController,
    homeResetSignal: Int,
    onOpenSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    onPickWidget: (WidgetSlotTarget) -> Unit,
    modifier: Modifier = Modifier
) {
    // 3 pages: 0 = Left-swipe Personal Briefing (-1), 1 = Active Mode front page, 2 = Secondary page.
    val pagerState = rememberPagerState(initialPage = 1, pageCount = { 3 })
    val density = LocalDensity.current
    val edgeSafeZonePx = with(density) { uiState.prefs.edgeSafeZoneDp.dp.toPx() }

    var containerWidthPx by remember { mutableFloatStateOf(1080f) }
    var touchInRightEdge by remember { mutableStateOf(false) }
    var showModeOverrideDialog by remember { mutableStateOf(false) }
    var slotActionTarget by remember { mutableStateOf<SelectedSlotAction?>(null) }

    // Pressing the hardware/gesture Home button snaps back cleanly to Page 1.
    LaunchedEffect(homeResetSignal) {
        if (homeResetSignal > 0 && pagerState.currentPage != 1) {
            pagerState.animateScrollToPage(1)
        }
    }

    val pageOneIsWork = ModeEngine.pageOneIsWork(uiState.resolution.activeMode)
    val currentPageShowsWork = when (pagerState.currentPage) {
        1 -> pageOneIsWork
        2 -> !pageOneIsWork
        else -> pageOneIsWork
    }

    // Offset factor: 0f on Pages 1 & 2 (persistent widgets + dock stay fixed); slides right as user enters Page 0 (Briefing).
    val briefingProgress = (1f - (pagerState.currentPage + pagerState.currentPageOffsetFraction)).coerceIn(0f, 1f)

    Box(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { containerWidthPx = it.width.toFloat().coerceAtLeast(1f) }
            // Observe initial pointer down WITHOUT consuming so Samsung Edge Panel owns the right bezel.
            // Stylus events are never intercepted to keep S Pen Air Command & Quick Notes untouched.
            .pointerInput(edgeSafeZonePx, containerWidthPx) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val first = event.changes.firstOrNull() ?: continue
                        if (first.type == PointerType.Stylus || first.type == PointerType.Eraser) {
                            touchInRightEdge = false
                            continue
                        }
                        if (first.pressed && !first.previousPressed) {
                            touchInRightEdge = first.position.x >= (containerWidthPx - edgeSafeZonePx)
                        } else if (event.changes.none { it.pressed }) {
                            touchInRightEdge = false
                        }
                    }
                }
            }
    ) {
        WallpaperBackdrop(
            mode = uiState.resolution.activeMode,
            workWallpaper = uiState.workWallpaper,
            homeWallpaper = uiState.homeWallpaper
        )

        // Single persistent top zone (Mode bar + Dæly Calendar & Weather widgets) + bottom Dock
        // positioned in lockstep behind Page 1 & Page 2 so AppWidgetHostView never duplicates.
        val sharedOverlayAlpha = (1f - briefingProgress * 1.1f).coerceIn(0f, 1f)
        val sharedOverlayShiftPx = briefingProgress * containerWidthPx

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars)
        ) {
            if (briefingProgress < 0.99f) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                        .graphicsLayer {
                            translationX = sharedOverlayShiftPx
                            alpha = sharedOverlayAlpha
                        }
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        ModeControlBar(
                            activeMode = uiState.resolution.activeMode,
                            reason = uiState.resolution.reason,
                            overrideExpiresAt = uiState.resolution.overrideExpiresAt,
                            vacationEventTitle = uiState.resolution.vacationEventTitle,
                            showEndOfWorkPausePrompt = uiState.resolution.showEndOfWorkPausePrompt,
                            isWorkPageCurrentlyShown = currentPageShowsWork,
                            onModePillClick = { showModeOverrideDialog = true },
                            onClearOverride = { viewModel.clearManualOverride() },
                            onPauseWorkProfile = { viewModel.requestSetWorkProfilePaused(true) },
                            onDismissPausePrompt = { viewModel.dismissEndOfWorkPromptToday() },
                            onOpenSettings = onOpenSettings
                        )

                        PersistentWidgetStrip(
                            calendarWidgetId = uiState.prefs.widgetSlots.calendarWidgetId,
                            weatherWidgetId = uiState.prefs.widgetSlots.weatherWidgetId,
                            calendarHeightDp = uiState.prefs.widgetSlots.calendarHeightDp,
                            weatherHeightDp = uiState.prefs.widgetSlots.weatherHeightDp,
                            widgetHostController = widgetHostController,
                            onPickCalendar = { onPickWidget(WidgetSlotTarget.CALENDAR) },
                            onPickWeather = { onPickWidget(WidgetSlotTarget.WEATHER) }
                        )
                    }
                }
            }

            // Middle horizontal pager slot (leaves room for Briefing fullscreen when on page 0).
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .pointerInput(pagerState.currentPage, touchInRightEdge) {
                        if (pagerState.currentPage == 0 || touchInRightEdge) return@pointerInput
                        var cumulativeDragY = 0f
                        detectVerticalDragGestures(
                            onDragStart = { cumulativeDragY = 0f },
                            onVerticalDrag = { change, dragAmount ->
                                if (change.type == PointerType.Stylus || change.type == PointerType.Eraser) return@detectVerticalDragGestures
                                cumulativeDragY += dragAmount
                                if (cumulativeDragY < -90f && abs(cumulativeDragY) > 0f) {
                                    cumulativeDragY = 0f
                                    onOpenSearch()
                                }
                            }
                        )
                    }
            ) {
                HorizontalPager(
                    state = pagerState,
                    userScrollEnabled = !touchInRightEdge,
                    modifier = Modifier.fillMaxSize()
                ) { page ->
                    when (page) {
                        0 -> {
                            BriefingScreen(
                                briefing = uiState.briefing,
                                isLoading = uiState.briefingLoading,
                                error = uiState.briefingError,
                                onRefresh = { viewModel.refreshBriefing() },
                                onOpenSettings = onOpenSettings,
                                onOpenExternalUrl = { url -> viewModel.openExternalUrl(url) }
                            )
                        }

                        1, 2 -> {
                            val showWork = if (page == 1) pageOneIsWork else !pageOneIsWork
                            val targetPage = if (showWork) TargetPage.WORK else TargetPage.HOME
                            val items = if (showWork) uiState.prefs.workPageItems else uiState.prefs.homePageItems
                            val title = if (showWork) "Work Apps" else "Home Apps"
                            AppGridPage(
                                title = title,
                                items = items,
                                appsByKey = uiState.appsByKey,
                                appRepository = viewModel.appRepository,
                                isWorkProfilePaused = uiState.isWorkProfilePaused,
                                onItemClick = { item ->
                                    when (item) {
                                        is PinnedItem.AppSlot -> {
                                            uiState.appsByKey[item.appKey]?.let { viewModel.launchApp(it.key) }
                                        }

                                        is PinnedItem.ShortcutSlot -> {
                                            viewModel.launchShortcut(item, targetPage)
                                        }
                                    }
                                },
                                onItemLongClick = { index, item ->
                                    slotActionTarget = SelectedSlotAction(targetPage, index, item)
                                }
                            )
                        }
                    }
                }
            }

            if (briefingProgress < 0.99f) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp, bottom = 10.dp)
                        .graphicsLayer {
                            translationX = sharedOverlayShiftPx
                            alpha = sharedOverlayAlpha
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Page dots for Briefing / Page 1 / Page 2
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        repeat(3) { idx ->
                            val isSelected = pagerState.currentPage == idx
                            Box(
                                modifier = Modifier
                                    .size(width = if (isSelected) 16.dp else 6.dp, height = 6.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (isSelected) {
                                            if (uiState.resolution.activeMode == LauncherMode.WORK) LauncherColors.WorkAccent
                                            else LauncherColors.HomeAccent
                                        } else {
                                            Color(0x55FFFFFF)
                                        }
                                    )
                            )
                        }
                    }

                    PersistentDock(
                        dockItems = uiState.prefs.dockItems,
                        appsByKey = uiState.appsByKey,
                        appRepository = viewModel.appRepository,
                        isWorkProfilePaused = uiState.isWorkProfilePaused,
                        onItemClick = { item ->
                            when (item) {
                                is PinnedItem.AppSlot -> uiState.appsByKey[item.appKey]?.let { viewModel.launchApp(it.key) }
                                is PinnedItem.ShortcutSlot -> viewModel.launchShortcut(item, TargetPage.DOCK)
                            }
                        },
                        onItemLongClick = { index, item ->
                            slotActionTarget = SelectedSlotAction(TargetPage.DOCK, index, item)
                        }
                    )

                    Text(
                        text = "Swipe up for search",
                        color = LauncherColors.TextSecondary.copy(alpha = 0.72f),
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.clickable(onClick = onOpenSearch)
                    )
                }
            }
        }
    }

    if (showModeOverrideDialog) {
        ModeOverrideDialog(
            currentMode = uiState.resolution.activeMode,
            hasActiveOverride = uiState.prefs.manualOverride != null,
            schedule = uiState.prefs.schedule,
            hasWorkProfile = uiState.hasWorkProfile,
            isWorkProfilePaused = uiState.isWorkProfilePaused,
            onApplyOverride = { mode, expires -> viewModel.setManualOverride(mode, expires) },
            onClearOverride = { viewModel.clearManualOverride() },
            onToggleWorkProfilePaused = { pause -> viewModel.requestSetWorkProfilePaused(pause) },
            onDismiss = { showModeOverrideDialog = false }
        )
    }

    slotActionTarget?.let { action ->
        val listSize = when (action.page) {
            TargetPage.DOCK -> uiState.prefs.dockItems.size
            TargetPage.WORK -> uiState.prefs.workPageItems.size
            TargetPage.HOME -> uiState.prefs.homePageItems.size
        }
        val app = (action.item as? PinnedItem.AppSlot)?.let { uiState.appsByKey[it.appKey] }
        val isExcluded = app != null && (
            uiState.prefs.excludedFromSuggestions.contains(app.packageName) ||
                uiState.prefs.excludedFromSuggestions.contains(app.key.serialized())
            )
        AlertDialog(
            onDismissRequest = { slotActionTarget = null },
            containerColor = LauncherColors.SurfaceModal,
            title = {
                val title = when (val item = action.item) {
                    is PinnedItem.AppSlot -> app?.label ?: "App"
                    is PinnedItem.ShortcutSlot -> item.label
                }
                Text(title, color = LauncherColors.TextPrimary)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (action.index > 0) {
                        TextButton(onClick = {
                            viewModel.moveItemOnPage(action.page, action.index, action.index - 1)
                            slotActionTarget = null
                        }) { Text("Move earlier in grid") }
                    }
                    if (action.index < listSize - 1) {
                        TextButton(onClick = {
                            viewModel.moveItemOnPage(action.page, action.index, action.index + 1)
                            slotActionTarget = null
                        }) { Text("Move later in grid") }
                    }
                    if (action.page == TargetPage.WORK) {
                        TextButton(onClick = {
                            viewModel.moveItemBetweenPages(TargetPage.WORK, action.index, TargetPage.HOME)
                            slotActionTarget = null
                        }) { Text("Move to Home page") }
                    } else if (action.page == TargetPage.HOME) {
                        TextButton(onClick = {
                            viewModel.moveItemBetweenPages(TargetPage.HOME, action.index, TargetPage.WORK)
                            slotActionTarget = null
                        }) { Text("Move to Work page") }
                    }
                    if (action.item is PinnedItem.ShortcutSlot) {
                        TextButton(onClick = {
                            viewModel.startEditingShortcut(action.item, action.page)
                            slotActionTarget = null
                        }) { Text("Edit shortcut URL") }
                    }
                    if (app != null) {
                        val currentlyWork = viewModel.isWorkApp(app)
                        TextButton(onClick = {
                            viewModel.setAppCategoryOverride(
                                app.key,
                                if (currentlyWork) AppCategory.HOME else AppCategory.WORK
                            )
                            slotActionTarget = null
                        }) { Text(if (currentlyWork) "Tag as Home app" else "Tag as Work app") }
                        TextButton(onClick = {
                            viewModel.toggleExcludedFromSuggestions(app.packageName)
                            slotActionTarget = null
                        }) { Text(if (isExcluded) "Allow in search suggestions" else "Exclude from search suggestions") }
                        TextButton(onClick = {
                            viewModel.openAppInfo(app.key)
                            slotActionTarget = null
                        }) { Text("App info") }
                    }
                    TextButton(onClick = {
                        viewModel.removeItemFromPage(action.page, action.index)
                        slotActionTarget = null
                    }) { Text("Remove from page", color = LauncherColors.DangerAccent) }
                }
            },
            confirmButton = {
                TextButton(onClick = { slotActionTarget = null }) { Text("Close") }
            }
        )
    }

    uiState.pendingShortcutEdit?.let { shortcut ->
        var label by remember(shortcut.id) { mutableStateOf(shortcut.label) }
        var url by remember(shortcut.id) { mutableStateOf(shortcut.url) }
        AlertDialog(
            onDismissRequest = { viewModel.dismissShortcutEditor() },
            containerColor = LauncherColors.SurfaceModal,
            title = { Text("Configure ${shortcut.label} Shortcut", color = LauncherColors.TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = label,
                        onValueChange = { label = it },
                        label = { Text("Label") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = url,
                        onValueChange = { url = it },
                        label = { Text("URL (opens in Brave)") },
                        placeholder = { Text("https://antigravity.local or Tailscale URL") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.saveShortcut(
                        shortcut.copy(label = label.ifBlank { shortcut.label }, url = url.trim()),
                        uiState.pendingShortcutTargetPage
                    )
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.dismissShortcutEditor() }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun PersistentWidgetStrip(
    calendarWidgetId: Int,
    weatherWidgetId: Int,
    calendarHeightDp: Int,
    weatherHeightDp: Int,
    widgetHostController: WidgetHostController,
    onPickCalendar: () -> Unit,
    onPickWeather: () -> Unit
) {
    val density = LocalDensity.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        WidgetSlotBox(
            widgetId = calendarWidgetId,
            heightDp = calendarHeightDp,
            widgetHostController = widgetHostController,
            placeholderTitle = "Add Dæly Calendar widget",
            placeholderSubtitle = "Always visible on both Work and Home pages",
            isCalendar = true,
            onPick = onPickCalendar,
            density = density
        )
        WidgetSlotBox(
            widgetId = weatherWidgetId,
            heightDp = weatherHeightDp,
            widgetHostController = widgetHostController,
            placeholderTitle = "Add Weather widget",
            placeholderSubtitle = "Tap to select your preferred weather widget",
            isCalendar = false,
            onPick = onPickWeather,
            density = density
        )
    }
}

@Composable
private fun WidgetSlotBox(
    widgetId: Int,
    heightDp: Int,
    widgetHostController: WidgetHostController,
    placeholderTitle: String,
    placeholderSubtitle: String,
    isCalendar: Boolean,
    onPick: () -> Unit,
    density: androidx.compose.ui.unit.Density
) {
    val hasBoundWidget = widgetId >= 0 && widgetHostController.getProviderInfo(widgetId) != null
    if (hasBoundWidget) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(heightDp.dp)
                .clip(RoundedCornerShape(18.dp))
        ) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    widgetHostController.getOrCreateHostView(widgetId, widthDp = 360, heightDp = heightDp)
                        ?: android.view.View(ctx)
                },
                update = { view ->
                    if (view is android.appwidget.AppWidgetHostView) {
                        val opts = android.os.Bundle().apply {
                            putInt(android.appwidget.AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 340)
                            putInt(android.appwidget.AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 420)
                            putInt(android.appwidget.AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, heightDp)
                            putInt(android.appwidget.AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, heightDp)
                        }
                        runCatching { view.updateAppWidgetOptions(opts) }
                    }
                }
            )
        }
    } else {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(LauncherColors.GlassDark)
                .border(1.dp, LauncherColors.GlassBorder, RoundedCornerShape(16.dp))
                .clickable(onClick = onPick)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = if (isCalendar) Icons.Outlined.CalendarToday else Icons.Outlined.Cloud,
                contentDescription = null,
                tint = if (isCalendar) LauncherColors.HomeAccent else LauncherColors.WorkAccent,
                modifier = Modifier.size(20.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = placeholderTitle,
                    color = LauncherColors.TextPrimary,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = placeholderSubtitle,
                    color = LauncherColors.TextSecondary,
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }
    }
}
