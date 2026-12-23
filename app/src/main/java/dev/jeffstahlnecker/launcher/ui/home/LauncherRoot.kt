package dev.jeffstahlnecker.launcher.ui.home

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Label
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DragIndicator
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs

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
    onExpandNotifications: () -> Unit,
    onPickWidget: (WidgetSlotTarget) -> Unit,
    onReconfigureWidget: (Int, WidgetSlotTarget) -> Unit,
    onRemoveWidget: (WidgetSlotTarget) -> Unit,
    modifier: Modifier = Modifier
) {
    // 3 pages: 0 = Left-swipe Personal Briefing (-1), 1 = Active Mode front page, 2 = Secondary page.
    val pagerState = rememberPagerState(initialPage = 1, pageCount = { 3 })
    val page1GridState = rememberLazyGridState()
    val page2GridState = rememberLazyGridState()
    val density = LocalDensity.current
    val edgeSafeZonePx = with(density) { uiState.prefs.edgeSafeZoneDp.dp.toPx() }
    val swipeSearchThresholdPx = with(density) { 48.dp.toPx() }
    val swipeShadeThresholdPx = with(density) { 52.dp.toPx() }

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
    var editingWidgetSlot by remember { mutableStateOf<WidgetSlotTarget?>(null) }
    var editMode by remember { mutableStateOf(false) }
    var quickAddPage by remember { mutableStateOf<TargetPage?>(null) }

    val topOverlayHeightDp = with(density) { topOverlayHeightPx.toDp() }
    val bottomOverlayHeightDp = with(density) { bottomOverlayHeightPx.toDp() }

    val anyOverlayOpen = showAgentIslandSheet ||
        editingWidgetSlot != null ||
        slotActionTarget != null ||
        quickAddPage != null ||
        showModeOverrideDialog

    val latestAnyOverlayOpen by rememberUpdatedState(anyOverlayOpen)
    val latestEditMode by rememberUpdatedState(editMode)

    BackHandler(enabled = showAgentIslandSheet || editingWidgetSlot != null || slotActionTarget != null || quickAddPage != null || editMode) {
        when {
            quickAddPage != null -> quickAddPage = null
            slotActionTarget != null -> slotActionTarget = null
            editingWidgetSlot != null -> editingWidgetSlot = null
            showAgentIslandSheet -> showAgentIslandSheet = false
            editMode -> editMode = false
        }
    }

    // Pressing the hardware/gesture Home button snaps back cleanly to Page 1.
    LaunchedEffect(homeResetSignal) {
        if (homeResetSignal > 0) {
            showAgentIslandSheet = false
            editingWidgetSlot = null
            slotActionTarget = null
            quickAddPage = null
            editMode = false
            if (pagerState.currentPage != 1) {
                pagerState.animateScrollToPage(1)
            }
        }
    }

    val pageOneIsWork = ModeEngine.pageOneIsWork(uiState.resolution.activeMode)
    val activeGridTarget = when (pagerState.currentPage) {
        1 -> if (pageOneIsWork) TargetPage.WORK else TargetPage.HOME
        2 -> if (pageOneIsWork) TargetPage.HOME else TargetPage.WORK
        else -> if (pageOneIsWork) TargetPage.WORK else TargetPage.HOME
    }

    // NestedScrollConnection observes unconsumed vertical drags from the grid itself.
    val swipeSearchOrShadeConnection = remember(pagerState, swipeSearchThresholdPx, swipeShadeThresholdPx) {
        var accumulatedUpDrag = 0f
        var accumulatedDownDrag = 0f
        object : NestedScrollConnection {
            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                if (source != NestedScrollSource.UserInput ||
                    pagerState.currentPage == 0 ||
                    touchInRightEdge ||
                    lastPointerWasStylus ||
                    latestEditMode ||
                    latestAnyOverlayOpen
                ) {
                    accumulatedUpDrag = 0f
                    accumulatedDownDrag = 0f
                    return Offset.Zero
                }
                if (available.y < 0f) {
                    accumulatedDownDrag = 0f
                    accumulatedUpDrag += available.y
                    if (accumulatedUpDrag < -swipeSearchThresholdPx) {
                        accumulatedUpDrag = 0f
                        onOpenSearch()
                    }
                } else if (available.y > 0f) {
                    accumulatedUpDrag = 0f
                    accumulatedDownDrag += available.y
                    if (accumulatedDownDrag > swipeShadeThresholdPx) {
                        accumulatedDownDrag = 0f
                        onExpandNotifications()
                    }
                }
                return Offset.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                accumulatedUpDrag = 0f
                accumulatedDownDrag = 0f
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
            // Passive vertical swipe detector over empty wallpaper / dock / non-scrolling areas.
            .pointerInput(pagerState, swipeSearchThresholdPx, swipeShadeThresholdPx) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val isStylus = down.type == PointerType.Stylus || down.type == PointerType.Eraser
                    val inRightEdge = down.position.x >= (containerWidthPx - edgeSafeZonePx)
                    if (isStylus || inRightEdge || latestEditMode || latestAnyOverlayOpen || pagerState.currentPage == 0) {
                        return@awaitEachGesture
                    }
                    var triggered = false
                    var lastPos = down.position
                    val gridState = if (pagerState.currentPage == 1) page1GridState else page2GridState
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        lastPos = change.position
                        if (!triggered && !latestEditMode && !latestAnyOverlayOpen) {
                            val dx = lastPos.x - down.position.x
                            val dy = lastPos.y - down.position.y
                            if (abs(dy) > swipeSearchThresholdPx && abs(dy) > abs(dx) * 1.35f) {
                                if (dy < 0f && !gridState.canScrollForward) {
                                    triggered = true
                                    onOpenSearch()
                                } else if (dy > 0f && dy > swipeShadeThresholdPx && !gridState.canScrollBackward) {
                                    triggered = true
                                    onExpandNotifications()
                                }
                            }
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
                userScrollEnabled = !touchInRightEdge && !editMode && !anyOverlayOpen,
                modifier = Modifier
                    .fillMaxSize()
                    .nestedScroll(swipeSearchOrShadeConnection)
            ) { page ->
                when (page) {
                    0 -> {
                        BriefingScreen(
                            briefing = uiState.briefing,
                            isLoading = uiState.briefingLoading,
                            error = uiState.briefingError,
                            allowHtmlJavaScript = uiState.prefs.briefingConfig.allowHtmlJavaScript,
                            configuredUrl = uiState.prefs.briefingConfig.url,
                            browserTarget = uiState.prefs.briefingConfig.browserTarget,
                            onRefresh = { viewModel.refreshBriefing() },
                            onOpenSettings = onOpenSettings,
                            onOpenExternalUrl = { url -> viewModel.openExternalUrl(url) },
                            onOpenBriefingInBrowser = { url -> viewModel.openBriefingInBrowser(url) }
                        )
                    }

                    1, 2 -> {
                        val showWork = if (page == 1) pageOneIsWork else !pageOneIsWork
                        val targetPage = if (showWork) TargetPage.WORK else TargetPage.HOME
                        val items = if (showWork) uiState.prefs.workPageItems else uiState.prefs.homePageItems
                        val title = if (showWork) "Work" else "Home"
                        val gridState = if (page == 1) page1GridState else page2GridState
                        AppGridPage(
                            title = title,
                            items = items,
                            appsByKey = uiState.appsByKey,
                            appRepository = viewModel.appRepository,
                            isWorkProfilePaused = uiState.isWorkProfilePaused,
                            isEditMode = editMode,
                            onMoveItem = { from, to -> viewModel.moveItemOnPage(targetPage, from, to) },
                            onQuickRemoveItem = { idx -> viewModel.removeItemFromPage(targetPage, idx) },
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

            // Layer 2: Single persistent reserved widget strip (always composed, never locked in)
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
                if (editMode) {
                    EditModeBanner(
                        onAddApp = { quickAddPage = activeGridTarget },
                        onDone = { editMode = false }
                    )
                }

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
                    onTapEmptySlot = { slot -> onPickWidget(slot) },
                    onLongPressSlot = { slot -> editingWidgetSlot = slot }
                )
            }

            // Layer 3: Bottom thumb cluster (Agent Island Bottom Thumb + minimal mode pill + dots + frameless dock)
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
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                }

                ModeControlBar(
                    activeMode = uiState.resolution.activeMode,
                    reason = uiState.resolution.reason,
                    overrideExpiresAt = uiState.resolution.overrideExpiresAt,
                    vacationEventTitle = uiState.resolution.vacationEventTitle,
                    showEndOfWorkPausePrompt = uiState.resolution.showEndOfWorkPausePrompt,
                    onModePillClick = { showModeOverrideDialog = true },
                    onClearOverride = { viewModel.clearManualOverride() },
                    onPauseWorkProfile = { viewModel.requestSetWorkProfilePaused(true) },
                    onDismissPausePrompt = { viewModel.dismissEndOfWorkPromptToday() },
                    onOpenSearch = onOpenSearch,
                    onOpenSettings = onOpenSettings,
                    modifier = Modifier.padding(horizontal = 20.dp)
                )

                // Subtle page dots for Briefing / Page 1 / Page 2
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    repeat(3) { idx ->
                        val isSelected = pagerState.currentPage == idx
                        Box(
                            modifier = Modifier
                                .size(width = if (isSelected) 16.dp else 5.dp, height = 5.dp)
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

            editingWidgetSlot?.let { slot ->
                val widgetId = if (slot == WidgetSlotTarget.CALENDAR) {
                    uiState.prefs.widgetSlots.calendarWidgetId
                } else {
                    uiState.prefs.widgetSlots.weatherWidgetId
                }
                val currentHeightDp = if (slot == WidgetSlotTarget.CALENDAR) {
                    uiState.prefs.widgetSlots.calendarHeightDp
                } else {
                    uiState.prefs.widgetSlots.weatherHeightDp
                }
                WidgetOptionsSheet(
                    slot = slot,
                    widgetId = widgetId,
                    currentHeightDp = currentHeightDp,
                    widgetHostController = widgetHostController,
                    onChangeWidget = {
                        editingWidgetSlot = null
                        onPickWidget(slot)
                    },
                    onResizeHeight = { newHeight ->
                        if (slot == WidgetSlotTarget.CALENDAR) {
                            viewModel.updateWidgetHeights(newHeight, uiState.prefs.widgetSlots.weatherHeightDp)
                        } else {
                            viewModel.updateWidgetHeights(uiState.prefs.widgetSlots.calendarHeightDp, newHeight)
                        }
                    },
                    onReconfigure = {
                        editingWidgetSlot = null
                        onReconfigureWidget(widgetId, slot)
                    },
                    onClearKeepSpace = {
                        editingWidgetSlot = null
                        onRemoveWidget(slot)
                    },
                    onDismiss = { editingWidgetSlot = null }
                )
            }

            slotActionTarget?.let { action ->
                SlotActionSheet(
                    action = action,
                    uiState = uiState,
                    viewModel = viewModel,
                    onStartReorder = {
                        slotActionTarget = null
                        editMode = true
                    },
                    onAddAppToPage = { page ->
                        slotActionTarget = null
                        quickAddPage = page
                    },
                    onDismiss = { slotActionTarget = null }
                )
            }

            quickAddPage?.let { page ->
                QuickAddAppSheet(
                    targetPage = page,
                    uiState = uiState,
                    viewModel = viewModel,
                    onAdd = { app ->
                        viewModel.addItemToPage(page, PinnedItem.AppSlot(app.key.serialized()))
                        quickAddPage = null
                    },
                    onDismiss = { quickAddPage = null }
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
                        placeholder = { Text("https://antigravity.google or Tailscale URL") },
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
private fun EditModeBanner(
    onAddApp: () -> Unit,
    onDone: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(999.dp))
            .background(LauncherColors.GlassElevated)
            .border(1.dp, LauncherColors.GlassBorder, RoundedCornerShape(999.dp))
            .padding(start = 12.dp, end = 6.dp, top = 5.dp, bottom = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = Icons.Outlined.DragIndicator,
            contentDescription = null,
            tint = LauncherColors.WorkAccent,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = "Drag icons to reorder",
            color = LauncherColors.TextPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f)
        )
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(Color.White.copy(alpha = 0.08f))
                .clickable(onClick = onAddApp)
                .padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(Icons.Outlined.Add, contentDescription = null, tint = LauncherColors.TextPrimary, modifier = Modifier.size(14.dp))
            Text("Add", color = LauncherColors.TextPrimary, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
        }
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(LauncherColors.WorkAccent)
                .clickable(onClick = onDone)
                .padding(horizontal = 12.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(Icons.Outlined.Check, contentDescription = null, tint = Color(0xFF06101F), modifier = Modifier.size(14.dp))
            Text("Done", color = Color(0xFF06101F), fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun PersistentWidgetStrip(
    calendarWidgetId: Int,
    weatherWidgetId: Int,
    calendarHeightDp: Int,
    weatherHeightDp: Int,
    widgetHostController: WidgetHostController,
    onTapEmptySlot: (WidgetSlotTarget) -> Unit,
    onLongPressSlot: (WidgetSlotTarget) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        WidgetSlotBox(
            slotTarget = WidgetSlotTarget.CALENDAR,
            widgetId = calendarWidgetId,
            heightDp = calendarHeightDp,
            widgetHostController = widgetHostController,
            emptyHint = "Calendar / Widget 1",
            onTapEmpty = { onTapEmptySlot(WidgetSlotTarget.CALENDAR) },
            onLongPress = { onLongPressSlot(WidgetSlotTarget.CALENDAR) }
        )
        WidgetSlotBox(
            slotTarget = WidgetSlotTarget.WEATHER,
            widgetId = weatherWidgetId,
            heightDp = weatherHeightDp,
            widgetHostController = widgetHostController,
            emptyHint = "Weather / Widget 2",
            onTapEmpty = { onTapEmptySlot(WidgetSlotTarget.WEATHER) },
            onLongPress = { onLongPressSlot(WidgetSlotTarget.WEATHER) }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun WidgetSlotBox(
    slotTarget: WidgetSlotTarget,
    widgetId: Int,
    heightDp: Int,
    widgetHostController: WidgetHostController,
    emptyHint: String,
    onTapEmpty: () -> Unit,
    onLongPress: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    val hasBoundWidget = widgetId >= 0 && widgetHostController.getProviderInfo(widgetId) != null

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(heightDp.dp)
            .clip(RoundedCornerShape(20.dp))
    ) {
        val widthDp = maxWidth.value.toInt().coerceAtLeast(200)
        if (hasBoundWidget) {
            // key(widgetId) guarantees AndroidView re-creates whenever the user swaps widgets.
            key(widgetId) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        widgetHostController.getOrCreateHostView(
                            widgetId = widgetId,
                            widthDp = widthDp,
                            heightDp = heightDp,
                            onLongPress = onLongPress
                        ) ?: android.view.View(ctx)
                    },
                    update = { view ->
                        if (view is dev.jeffstahlnecker.launcher.ui.widgets.LauncherAppWidgetHostView) {
                            view.onLongPress = onLongPress
                        }
                        if (view is android.appwidget.AppWidgetHostView) {
                            val opts = android.os.Bundle().apply {
                                putInt(android.appwidget.AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, widthDp)
                                putInt(android.appwidget.AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, widthDp)
                                putInt(android.appwidget.AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, heightDp)
                                putInt(android.appwidget.AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, heightDp)
                            }
                            runCatching { view.updateAppWidgetOptions(opts) }
                        }
                    }
                )
            }
        } else {
            // Whisper-subtle ghost slot reserves top widget space without chunky boxes.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x220B0F17))
                    .border(0.75.dp, Color(0x1AFFFFFF), RoundedCornerShape(20.dp))
                    .combinedClickable(
                        onClick = onTapEmpty,
                        onLongClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            onLongPress()
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = null,
                        tint = LauncherColors.TextSecondary.copy(alpha = 0.72f),
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = emptyHint,
                        color = LauncherColors.TextSecondary.copy(alpha = 0.72f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}

@Composable
private fun WidgetOptionsSheet(
    slot: WidgetSlotTarget,
    widgetId: Int,
    currentHeightDp: Int,
    widgetHostController: WidgetHostController,
    onChangeWidget: () -> Unit,
    onResizeHeight: (Int) -> Unit,
    onReconfigure: () -> Unit,
    onClearKeepSpace: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val info = remember(widgetId) { widgetHostController.getProviderInfo(widgetId) }
    val widgetLabel = remember(info) {
        info?.let { runCatching { it.loadLabel(context.packageManager) }.getOrNull() }
            ?: "Empty widget slot"
    }
    val hasBound = info != null
    val isConfigurable = info?.configure != null

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x9905080E))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            ),
        contentAlignment = Alignment.BottomCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                .background(LauncherColors.SurfaceModal)
                .border(1.dp, LauncherColors.GlassBorder, RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Box(
                    modifier = Modifier
                        .size(width = 36.dp, height = 4.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color.White.copy(alpha = 0.22f))
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = widgetLabel,
                        color = LauncherColors.TextPrimary,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = slot.title,
                        color = LauncherColors.TextSecondary,
                        style = MaterialTheme.typography.labelSmall
                    )
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(30.dp)) {
                    Icon(Icons.Outlined.Close, contentDescription = "Close", tint = LauncherColors.TextSecondary)
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Reserved height · $currentHeightDp dp",
                    color = LauncherColors.TextSecondary,
                    style = MaterialTheme.typography.labelSmall
                )
                Slider(
                    value = currentHeightDp.toFloat(),
                    onValueChange = { onResizeHeight(it.toInt()) },
                    valueRange = 56f..280f
                )
            }

            Button(
                onClick = onChangeWidget,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(if (hasBound) "Change widget" else "Choose widget")
            }

            if (hasBound && isConfigurable) {
                OutlinedButton(
                    onClick = onReconfigure,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Outlined.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Widget settings")
                }
            }

            if (hasBound) {
                OutlinedButton(
                    onClick = onClearKeepSpace,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(
                        Icons.Outlined.DeleteOutline,
                        contentDescription = null,
                        tint = LauncherColors.DangerAccent,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Clear slot (keep space)", color = LauncherColors.DangerAccent)
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
        }
    }
}

@Composable
private fun SlotActionSheet(
    action: SelectedSlotAction,
    uiState: LauncherUiState,
    viewModel: LauncherViewModel,
    onStartReorder: () -> Unit,
    onAddAppToPage: (TargetPage) -> Unit,
    onDismiss: () -> Unit
) {
    val app = (action.item as? PinnedItem.AppSlot)?.let { uiState.appsByKey[it.appKey] }
    val title = when (val item = action.item) {
        is PinnedItem.AppSlot -> app?.label ?: "Uninstalled App"
        is PinnedItem.ShortcutSlot -> item.label
    }
    val isExcluded = app != null && (
        uiState.prefs.excludedFromSuggestions.contains(app.packageName) ||
            uiState.prefs.excludedFromSuggestions.contains(app.key.serialized())
        )
    val iconBitmap = produceState<ImageBitmap?>(initialValue = null, key1 = app?.key?.serialized()) {
        value = app?.let { withContext(Dispatchers.IO) { viewModel.appRepository.loadIcon(it.key) } }
    }.value

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x9905080E))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            ),
        contentAlignment = Alignment.BottomCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                .background(LauncherColors.SurfaceModal)
                .border(1.dp, LauncherColors.GlassBorder, RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Box(
                    modifier = Modifier
                        .size(width = 36.dp, height = 4.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color.White.copy(alpha = 0.22f))
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (iconBitmap != null) {
                    Image(bitmap = iconBitmap, contentDescription = null, modifier = Modifier.size(38.dp))
                } else {
                    FallbackGlyph(label = title, accent = LauncherColors.FallbackTileBg, size = 38.dp)
                }
                Text(
                    text = title,
                    color = LauncherColors.TextPrimary,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onDismiss, modifier = Modifier.size(30.dp)) {
                    Icon(Icons.Outlined.Close, contentDescription = "Close", tint = LauncherColors.TextSecondary)
                }
            }
            HorizontalDivider(color = Color.White.copy(alpha = 0.08f))

            if (action.page != TargetPage.DOCK) {
                SheetActionRow(Icons.Outlined.DragIndicator, "Reorder icons", onClick = onStartReorder)
                SheetActionRow(Icons.Outlined.Add, "Add app to this page", onClick = { onAddAppToPage(action.page) })
            }
            if (action.page == TargetPage.WORK) {
                SheetActionRow(Icons.Outlined.SwapHoriz, "Move to Home page") {
                    viewModel.moveItemBetweenPages(TargetPage.WORK, action.index, TargetPage.HOME)
                    onDismiss()
                }
            } else if (action.page == TargetPage.HOME) {
                SheetActionRow(Icons.Outlined.SwapHoriz, "Move to Work page") {
                    viewModel.moveItemBetweenPages(TargetPage.HOME, action.index, TargetPage.WORK)
                    onDismiss()
                }
            }
            if (action.item is PinnedItem.ShortcutSlot) {
                SheetActionRow(Icons.Outlined.Link, "Edit shortcut URL") {
                    viewModel.startEditingShortcut(action.item, action.page)
                    onDismiss()
                }
            }
            if (app != null) {
                val currentlyWork = viewModel.isWorkApp(app)
                SheetActionRow(
                    Icons.AutoMirrored.Outlined.Label,
                    if (currentlyWork) "Tag as Home app" else "Tag as Work app"
                ) {
                    viewModel.setAppCategoryOverride(app.key, if (currentlyWork) AppCategory.HOME else AppCategory.WORK)
                    onDismiss()
                }
                SheetActionRow(
                    Icons.Outlined.VisibilityOff,
                    if (isExcluded) "Allow in search suggestions" else "Exclude from search suggestions"
                ) {
                    viewModel.toggleExcludedFromSuggestions(app.packageName)
                    onDismiss()
                }
                SheetActionRow(Icons.Outlined.Info, "App info") {
                    viewModel.openAppInfo(app.key)
                    onDismiss()
                }
            }
            SheetActionRow(
                Icons.Outlined.DeleteOutline,
                "Remove from page",
                tint = LauncherColors.DangerAccent
            ) {
                viewModel.removeItemFromPage(action.page, action.index)
                onDismiss()
            }
            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}

@Composable
private fun SheetActionRow(
    icon: ImageVector,
    label: String,
    tint: Color = LauncherColors.TextPrimary,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Icon(icon, contentDescription = null, tint = tint.copy(alpha = 0.9f), modifier = Modifier.size(20.dp))
        Text(text = label, color = tint, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun QuickAddAppSheet(
    targetPage: TargetPage,
    uiState: LauncherUiState,
    viewModel: LauncherViewModel,
    onAdd: (dev.jeffstahlnecker.launcher.domain.model.InstalledApp) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(query, uiState.installedApps) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) uiState.installedApps
        else uiState.installedApps.filter {
            it.label.lowercase().contains(q) || it.packageName.lowercase().contains(q)
        }
    }
    val pageLabel = when (targetPage) {
        TargetPage.WORK -> "Work"
        TargetPage.HOME -> "Home"
        TargetPage.DOCK -> "Dock"
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x9905080E))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            ),
        contentAlignment = Alignment.BottomCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 580.dp)
                .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                .background(LauncherColors.SurfaceModal)
                .border(1.dp, LauncherColors.GlassBorder, RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Add app to $pageLabel",
                    color = LauncherColors.TextPrimary,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                IconButton(onClick = onDismiss, modifier = Modifier.size(30.dp)) {
                    Icon(Icons.Outlined.Close, contentDescription = "Close", tint = LauncherColors.TextSecondary)
                }
            }
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Filter apps…") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(999.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = LauncherColors.SurfaceCard,
                    unfocusedContainerColor = LauncherColors.SurfaceCard,
                    focusedBorderColor = LauncherColors.WorkAccent,
                    unfocusedBorderColor = LauncherColors.GlassBorder
                ),
                modifier = Modifier.fillMaxWidth()
            )
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                items(filtered, key = { it.key.serialized() }) { app ->
                    val bmp = produceState<ImageBitmap?>(null, app.key.serialized()) {
                        value = withContext(Dispatchers.IO) { viewModel.appRepository.loadIcon(app.key) }
                    }.value
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onAdd(app) }
                            .padding(horizontal = 8.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (bmp != null) {
                            Image(bitmap = bmp, contentDescription = app.label, modifier = Modifier.size(38.dp))
                        } else {
                            FallbackGlyph(app.label, LauncherColors.FallbackTileBg, 38.dp)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(app.label, color = LauncherColors.TextPrimary, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (app.isWorkProfile) {
                                Text("Work Profile", color = LauncherColors.WorkAccent, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        }
    }
}
