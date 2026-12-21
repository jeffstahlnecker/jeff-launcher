package dev.jeffstahlnecker.launcher.ui.home

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.activity.compose.BackHandler
import dev.jeffstahlnecker.launcher.domain.mode.ModeEngine
import dev.jeffstahlnecker.launcher.domain.model.AgentIslandPlacement
import dev.jeffstahlnecker.launcher.domain.model.AppCategory
import dev.jeffstahlnecker.launcher.domain.model.LauncherMode
import dev.jeffstahlnecker.launcher.domain.model.PinnedItem
import dev.jeffstahlnecker.launcher.ui.LauncherUiState
import dev.jeffstahlnecker.launcher.ui.LauncherViewModel
import dev.jeffstahlnecker.launcher.ui.TargetPage
import dev.jeffstahlnecker.launcher.ui.briefing.BriefingScreen
import dev.jeffstahlnecker.launcher.ui.island.AgentIslandPill
import dev.jeffstahlnecker.launcher.ui.island.AgentIslandSheet
import dev.jeffstahlnecker.launcher.ui.theme.LauncherColors
import dev.jeffstahlnecker.launcher.ui.widgets.WidgetHostController
import dev.jeffstahlnecker.launcher.ui.widgets.WidgetSlotTarget

private data class SelectedSlotAction(
    val page: TargetPage,
    val index: Int,
    val item: PinnedItem
)

private data class MissingSlotPrompt(
    val page: TargetPage,
    val index: Int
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
    val page1GridState = rememberLazyGridState()
    val page2GridState = rememberLazyGridState()
    val density = LocalDensity.current
    val edgeSafeZonePx = with(density) { uiState.prefs.edgeSafeZoneDp.dp.toPx() }
    val swipeSearchThresholdPx = with(density) { 56.dp.toPx() }

    var containerWidthPx by remember { mutableFloatStateOf(1080f) }
    var topOverlayHeightPx by remember { mutableIntStateOf(0) }
    var bottomOverlayHeightPx by remember { mutableIntStateOf(0) }
    var touchInRightEdge by remember { mutableStateOf(false) }
    var lastPointerWasStylus by remember { mutableStateOf(false) }
    var showModeOverrideDialog by remember { mutableStateOf(false) }
    var showAgentIslandSheet by remember { mutableStateOf(false) }
    var selectedAgentSessionId by remember { mutableStateOf<String?>(null) }
    var slotActionTarget by remember { mutableStateOf<SelectedSlotAction?>(null) }
    var missingSlotPrompt by remember { mutableStateOf<MissingSlotPrompt?>(null) }

    val topOverlayHeightDp = with(density) { topOverlayHeightPx.toDp() }
    val bottomOverlayHeightDp = with(density) { bottomOverlayHeightPx.toDp() }

    BackHandler(enabled = showAgentIslandSheet) {
        showAgentIslandSheet = false
    }

    // Pressing the hardware/gesture Home button snaps back cleanly to Page 1.
    LaunchedEffect(homeResetSignal) {
        if (homeResetSignal > 0) {
            showAgentIslandSheet = false
            if (pagerState.currentPage != 1) {
                pagerState.animateScrollToPage(1)
            }
        }
    }

    val pageOneIsWork = ModeEngine.pageOneIsWork(uiState.resolution.activeMode)
    val currentPageShowsWork = when (pagerState.currentPage) {
        1 -> pageOneIsWork
        2 -> !pageOneIsWork
        else -> pageOneIsWork
    }

    // NestedScrollConnection observes unconsumed upward drags from the grid itself so swipe-up
    // search works reliably anywhere over icons without fighting LazyVerticalGrid scrolling.
    val swipeUpSearchConnection = remember(pagerState, swipeSearchThresholdPx) {
        var accumulatedUpDrag = 0f
        object : NestedScrollConnection {
            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                if (source != NestedScrollSource.UserInput ||
                    pagerState.currentPage == 0 ||
                    touchInRightEdge ||
                    lastPointerWasStylus
                ) {
                    accumulatedUpDrag = 0f
                    return Offset.Zero
                }
                if (available.y < 0f) {
                    accumulatedUpDrag += available.y
                    if (accumulatedUpDrag < -swipeSearchThresholdPx) {
                        accumulatedUpDrag = 0f
                        onOpenSearch()
                    }
                } else if (available.y > 0f) {
                    accumulatedUpDrag = 0f
                }
                return Offset.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                accumulatedUpDrag = 0f
                return Velocity.Zero
            }
        }
    }

    // Offset factor: 0f on Pages 1 & 2 (persistent widgets + dock stay fixed); slides right as user enters Page 0 (Briefing).
    val briefingProgress = (1f - (pagerState.currentPage + pagerState.currentPageOffsetFraction)).coerceIn(0f, 1f)
    val sharedOverlayAlpha = (1f - briefingProgress * 1.1f).coerceIn(0f, 1f)
    val sharedOverlayShiftPx = briefingProgress * containerWidthPx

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
                        val isStylus = first.type == PointerType.Stylus || first.type == PointerType.Eraser
                        if (isStylus) {
                            lastPointerWasStylus = true
                            touchInRightEdge = false
                            continue
                        }
                        if (first.pressed && !first.previousPressed) {
                            lastPointerWasStylus = false
                            touchInRightEdge = first.position.x >= (containerWidthPx - edgeSafeZonePx)
                        } else if (event.changes.none { it.pressed }) {
                            touchInRightEdge = false
                            lastPointerWasStylus = false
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

        // Layered Box keeps Briefing full-height from pixel 0 and keeps the single AppWidgetHostView
        // strip + bottom thumb cluster always composed (zero detach/snap during page swipes).
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars)
        ) {
            // Layer 1: Full-height 3-page HorizontalPager
            HorizontalPager(
                state = pagerState,
                userScrollEnabled = !touchInRightEdge,
                modifier = Modifier
                    .fillMaxSize()
                    .nestedScroll(swipeUpSearchConnection)
            ) { page ->
                when (page) {
                    0 -> {
                        BriefingScreen(
                            briefing = uiState.briefing,
                            isLoading = uiState.briefingLoading,
                            error = uiState.briefingError,
                            allowHtmlJavaScript = uiState.prefs.briefingConfig.allowHtmlJavaScript,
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
                        val gridState = if (page == 1) page1GridState else page2GridState
                        AppGridPage(
                            title = title,
                            items = items,
                            appsByKey = uiState.appsByKey,
                            appRepository = viewModel.appRepository,
                            isWorkProfilePaused = uiState.isWorkProfilePaused,
                            gridState = gridState,
                            topPadding = topOverlayHeightDp,
                            bottomPadding = bottomOverlayHeightDp,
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
                            onMissingAppClick = { index ->
                                missingSlotPrompt = MissingSlotPrompt(targetPage, index)
                            },
                            onItemLongClick = { index, item ->
                                slotActionTarget = SelectedSlotAction(targetPage, index, item)
                            }
                        )
                    }
                }
            }

            val islandConfig = uiState.prefs.agentIslandConfig
            val showIsland = islandConfig.enabled && uiState.agentSessions.isNotEmpty()

            // Layer 2: Single persistent Dæly Calendar & Weather widget strip (always composed)
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .onSizeChanged { topOverlayHeightPx = it.height }
                    .graphicsLayer {
                        translationX = sharedOverlayShiftPx
                        alpha = sharedOverlayAlpha
                    }
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (showIsland && (islandConfig.placement == AgentIslandPlacement.TOP_CUTOUT || islandConfig.placement == AgentIslandPlacement.TOP_GLANCE)) {
                    AgentIslandPill(
                        sessions = uiState.agentSessions,
                        placement = islandConfig.placement,
                        onClick = {
                            selectedAgentSessionId = selectedAgentSessionId
                                ?.takeIf { id -> uiState.agentSessions.any { it.id == id } }
                                ?: uiState.agentSessions.firstOrNull()?.id
                            showAgentIslandSheet = true
                        }
                    )
                }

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

            // Layer 3: Bottom thumb cluster (Agent Island Bottom Thumb + End-of-work prompt + Mode pill/Settings + dots + Dock)
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .onSizeChanged { bottomOverlayHeightPx = it.height }
                    .graphicsLayer {
                        translationX = sharedOverlayShiftPx
                        alpha = sharedOverlayAlpha
                    }
                    .padding(top = 6.dp, bottom = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (showIsland && islandConfig.placement == AgentIslandPlacement.BOTTOM_THUMB) {
                    AgentIslandPill(
                        sessions = uiState.agentSessions,
                        placement = AgentIslandPlacement.BOTTOM_THUMB,
                        onClick = {
                            selectedAgentSessionId = selectedAgentSessionId
                                ?.takeIf { id -> uiState.agentSessions.any { it.id == id } }
                                ?: uiState.agentSessions.firstOrNull()?.id
                            showAgentIslandSheet = true
                        },
                        modifier = Modifier.padding(horizontal = 24.dp)
                    )
                }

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
                    onOpenSettings = onOpenSettings,
                    modifier = Modifier.padding(horizontal = 24.dp)
                )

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
                                        LauncherColors.PageDotInactive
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

            if (showAgentIslandSheet) {
                val installedPackages = remember(uiState.installedApps) {
                    uiState.installedApps.map { it.packageName }.toSet()
                }
                AgentIslandSheet(
                    sessions = uiState.agentSessions,
                    selectedSessionId = selectedAgentSessionId,
                    placement = islandConfig.placement,
                    relayError = uiState.agentRelayError,
                    installedPackages = installedPackages,
                    onSelectSession = { selectedAgentSessionId = it },
                    onRetryRelay = { viewModel.refreshAgentRelay() },
                    onApprove = { viewModel.approveAgentSession(it) },
                    onDeny = { viewModel.denyAgentSession(it) },
                    onReply = { session, text -> viewModel.replyAgentSession(session, text) },
                    onToggleNextStep = { id, idx -> viewModel.toggleAgentNextStep(id, idx) },
                    onRunNextStep = { session, idx -> viewModel.runAgentNextStep(session, idx) },
                    onRetryStep = { viewModel.retryAgentSession(it) },
                    onOpenInApp = { session ->
                        showAgentIslandSheet = false
                        viewModel.openAgentSession(session)
                    },
                    onDismissSession = { session ->
                        viewModel.dismissAgentSession(session)
                        if (uiState.agentSessions.size <= 1) {
                            showAgentIslandSheet = false
                        }
                    },
                    onClose = { showAgentIslandSheet = false }
                )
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

    missingSlotPrompt?.let { prompt ->
        AlertDialog(
            onDismissRequest = { missingSlotPrompt = null },
            containerColor = LauncherColors.SurfaceModal,
            title = { Text("App no longer installed", color = LauncherColors.TextPrimary) },
            text = {
                Text(
                    text = "Remove this placeholder from the grid?",
                    color = LauncherColors.TextSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.removeItemFromPage(prompt.page, prompt.index)
                    missingSlotPrompt = null
                }) { Text("Remove") }
            },
            dismissButton = {
                TextButton(onClick = { missingSlotPrompt = null }) { Text("Keep") }
            }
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
                    is PinnedItem.AppSlot -> app?.label ?: "Uninstalled App"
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
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        WidgetSlotBox(
            widgetId = calendarWidgetId,
            heightDp = calendarHeightDp,
            widgetHostController = widgetHostController,
            placeholderTitle = "Add Dæly Calendar widget",
            placeholderSubtitle = "Always visible on both Work and Home pages",
            isCalendar = true,
            onPick = onPickCalendar
        )
        WidgetSlotBox(
            widgetId = weatherWidgetId,
            heightDp = weatherHeightDp,
            widgetHostController = widgetHostController,
            placeholderTitle = "Add Weather widget",
            placeholderSubtitle = "Tap to select your preferred weather widget",
            isCalendar = false,
            onPick = onPickWeather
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
    onPick: () -> Unit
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
