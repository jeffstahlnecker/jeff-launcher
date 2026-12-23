package dev.jeffstahlnecker.launcher.ui

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.jeffstahlnecker.launcher.data.agent.AgentNotificationMirror
import dev.jeffstahlnecker.launcher.data.agent.AgentRelayRepository
import dev.jeffstahlnecker.launcher.data.apps.AppRepository
import dev.jeffstahlnecker.launcher.data.apps.BrowserLaunchResult
import dev.jeffstahlnecker.launcher.data.briefing.BriefingRepository
import dev.jeffstahlnecker.launcher.data.briefing.CachedBriefing
import dev.jeffstahlnecker.launcher.data.calendar.DeviceCalendarInfo
import dev.jeffstahlnecker.launcher.data.calendar.VacationDetector
import dev.jeffstahlnecker.launcher.data.prefs.LauncherPreferences
import dev.jeffstahlnecker.launcher.data.prefs.SecretStore
import dev.jeffstahlnecker.launcher.data.seed.DefaultLayoutSeeder
import dev.jeffstahlnecker.launcher.data.wallpaper.WallpaperStore
import dev.jeffstahlnecker.launcher.domain.agent.AgentIslandEngine
import dev.jeffstahlnecker.launcher.domain.agent.AgentOpenTarget
import dev.jeffstahlnecker.launcher.domain.mode.ModeEngine
import dev.jeffstahlnecker.launcher.domain.mode.ModeResolution
import dev.jeffstahlnecker.launcher.domain.model.AgentIslandConfig
import dev.jeffstahlnecker.launcher.domain.model.AgentPromptKind
import dev.jeffstahlnecker.launcher.domain.model.AgentProvider
import dev.jeffstahlnecker.launcher.domain.model.AgentSession
import dev.jeffstahlnecker.launcher.domain.model.AgentSessionStatus
import dev.jeffstahlnecker.launcher.domain.model.AppCategory
import dev.jeffstahlnecker.launcher.domain.model.AppKey
import dev.jeffstahlnecker.launcher.domain.model.BriefingAuthType
import dev.jeffstahlnecker.launcher.domain.model.BriefingBrowserTarget
import dev.jeffstahlnecker.launcher.domain.model.BriefingConfig
import dev.jeffstahlnecker.launcher.domain.model.BriefingSourceType
import dev.jeffstahlnecker.launcher.domain.model.InstalledApp
import dev.jeffstahlnecker.launcher.domain.model.LauncherMode
import dev.jeffstahlnecker.launcher.domain.model.LauncherPersistedState
import dev.jeffstahlnecker.launcher.domain.model.ManualOverride
import dev.jeffstahlnecker.launcher.domain.model.PinnedItem
import dev.jeffstahlnecker.launcher.domain.model.ScheduleConfig
import dev.jeffstahlnecker.launcher.domain.model.VacationConfig
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.ZonedDateTime

enum class TargetPage {
    DOCK,
    WORK,
    HOME
}

data class LauncherUiState(
    val prefs: LauncherPersistedState = LauncherPersistedState(),
    val installedApps: List<InstalledApp> = emptyList(),
    val appsByKey: Map<String, InstalledApp> = emptyMap(),
    val hasWorkProfile: Boolean = false,
    val isWorkProfilePaused: Boolean = false,
    val resolution: ModeResolution = ModeEngine.resolve(
        now = ZonedDateTime.now(),
        schedule = ScheduleConfig(),
        manualOverride = null,
        vacationEventTitle = null,
        hasWorkProfile = false,
        isWorkProfilePaused = false,
        dismissedPausePromptDate = null
    ),
    val briefing: CachedBriefing? = null,
    val briefingLoading: Boolean = false,
    val briefingError: String? = null,
    val hasSavedBriefingSecret: Boolean = false,
    val workWallpaper: ImageBitmap? = null,
    val homeWallpaper: ImageBitmap? = null,
    val deviceCalendars: List<DeviceCalendarInfo> = emptyList(),
    val hasCalendarPermission: Boolean = false,
    val pendingShortcutEdit: PinnedItem.ShortcutSlot? = null,
    val pendingShortcutTargetPage: TargetPage = TargetPage.HOME,
    val agentSessions: List<AgentSession> = emptyList(),
    val agentRelayLoading: Boolean = false,
    val agentRelayError: String? = null,
    val hasNotificationAccess: Boolean = false,
    val hasSavedAgentRelaySecret: Boolean = false
)

class LauncherViewModel(application: Application) : AndroidViewModel(application) {

    val appRepository = AppRepository(application)
    private val preferences = LauncherPreferences(application)
    private val secretStore = SecretStore(application)
    private val briefingRepository = BriefingRepository(application, secretStore)
    private val agentRelayRepository = AgentRelayRepository(application, secretStore)
    private val vacationDetector = VacationDetector(application)
    private val wallpaperStore = WallpaperStore(application)

    private val _nowTick = MutableStateFlow(ZonedDateTime.now())
    private val _vacationTitle = MutableStateFlow<String?>(null)
    private val _briefing = MutableStateFlow<CachedBriefing?>(briefingRepository.sampleBriefing())
    private val _briefingLoading = MutableStateFlow(false)
    private val _briefingError = MutableStateFlow<String?>(null)
    private val _workWallpaper = MutableStateFlow<ImageBitmap?>(null)
    private val _homeWallpaper = MutableStateFlow<ImageBitmap?>(null)
    private val _deviceCalendars = MutableStateFlow<List<DeviceCalendarInfo>>(emptyList())
    private val _hasCalendarPerm = MutableStateFlow(vacationDetector.hasCalendarPermission())
    private val _pendingShortcutEdit = MutableStateFlow<PinnedItem.ShortcutSlot?>(null)
    private val _pendingShortcutTargetPage = MutableStateFlow(TargetPage.HOME)
    private val _hasSavedSecret = MutableStateFlow(secretStore.hasBriefingSecret())

    private val _relayAgentSessions = MutableStateFlow<List<AgentSession>>(emptyList())
    private val _dismissedAgentSessions = MutableStateFlow<Map<String, Long>>(emptyMap())
    private val _checkedAgentSteps = MutableStateFlow<Map<String, Set<Int>>>(emptyMap())
    private val _agentRelayLoading = MutableStateFlow(false)
    private val _agentRelayError = MutableStateFlow<String?>(null)
    private val _hasNotificationAccess = MutableStateFlow(AgentNotificationMirror.isNotificationAccessEnabled(application))
    private val _hasSavedAgentRelaySecret = MutableStateFlow(secretStore.hasAgentRelaySecret())

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private val _uiState = MutableStateFlow(LauncherUiState())
    val uiState: StateFlow<LauncherUiState> = _uiState.asStateFlow()

    private var lastSyncedSystemMode: LauncherMode? = null
    private var initialBriefingFetched = false
    private var agentPollJob: Job? = null

    init {
        appRepository.registerCallback()
        viewModelScope.launch {
            appRepository.refresh()
            val apps = appRepository.appsFlow.value
            preferences.update { current ->
                DefaultLayoutSeeder.seedIfNeeded(current, apps)
            }
            val initialPrefs = preferences.stateFlow.first()
            _workWallpaper.value = wallpaperStore.loadBitmap(initialPrefs.workWallpaperPath)
            _homeWallpaper.value = wallpaperStore.loadBitmap(initialPrefs.homeWallpaperPath)
            _hasSavedSecret.value = secretStore.hasBriefingSecret()
            _hasSavedAgentRelaySecret.value = secretStore.hasAgentRelaySecret()
            _hasNotificationAccess.value = AgentNotificationMirror.isNotificationAccessEnabled(getApplication())

            // Load offline cache immediately, then refresh URL/file source quietly.
            val cached = briefingRepository.loadCached()
            if (cached != null && initialPrefs.briefingConfig.sourceType != BriefingSourceType.SAMPLE) {
                _briefing.value = cached
            } else if (initialPrefs.briefingConfig.sourceType == BriefingSourceType.SAMPLE) {
                _briefing.value = briefingRepository.sampleBriefing()
            }
            if (!initialBriefingFetched && initialPrefs.briefingConfig.sourceType != BriefingSourceType.SAMPLE) {
                initialBriefingFetched = true
                refreshBriefing(initialPrefs.briefingConfig)
            }

            val cachedAgent = agentRelayRepository.loadCached()
            if (cachedAgent.isNotEmpty() && initialPrefs.agentIslandConfig.relayUrl.isNotBlank()) {
                _relayAgentSessions.value = cachedAgent
            }
            if (initialPrefs.agentIslandConfig.enabled && initialPrefs.agentIslandConfig.relayUrl.isNotBlank()) {
                refreshAgentRelay(initialPrefs.agentIslandConfig)
            }

            refreshCalendarsAndVacation(initialPrefs.vacationConfig)
        }

        val agentFlow = combine(
            combine(_relayAgentSessions, AgentNotificationMirror.sessions, _dismissedAgentSessions, _checkedAgentSteps) { relay, notif, dismissed, checked ->
                AgentSessionSources(relay, notif, dismissed, checked)
            },
            combine(_agentRelayLoading, _agentRelayError, _hasNotificationAccess, _hasSavedAgentRelaySecret) { loading, err, access, hasSec ->
                AgentMetaSnapshot(loading, err, access, hasSec)
            }
        ) { sources, meta ->
            AgentSnapshot(sources, meta)
        }

        viewModelScope.launch {
            combine(
                combine(preferences.stateFlow, appRepository.appsFlow, appRepository.hasWorkProfile, appRepository.isWorkProfilePaused) { p, apps, hasWp, wpPaused ->
                    CoreSnapshot(p, apps, hasWp, wpPaused)
                },
                combine(_nowTick, _vacationTitle, _briefing, _briefingLoading, _briefingError) { now, vac, br, load, err ->
                    DynamicSnapshot(now, vac, br, load, err)
                },
                combine(_workWallpaper, _homeWallpaper, _deviceCalendars, _hasCalendarPerm, _hasSavedSecret) { ww, hw, cals, perm, sec ->
                    AssetSnapshot(ww, hw, cals, perm, sec)
                },
                combine(_pendingShortcutEdit, _pendingShortcutTargetPage) { edit, page -> edit to page },
                agentFlow
            ) { core, dyn, assets, pendingEdit, agent ->
                val resolution = ModeEngine.resolve(
                    now = dyn.now,
                    schedule = core.prefs.schedule,
                    manualOverride = core.prefs.manualOverride,
                    vacationEventTitle = dyn.vacationTitle,
                    hasWorkProfile = core.hasWorkProfile,
                    isWorkProfilePaused = core.isWorkProfilePaused,
                    dismissedPausePromptDate = core.prefs.dismissedPausePromptDate
                )

                // Clear expired override cleanly in background without blocking.
                val ov = core.prefs.manualOverride
                if (ov != null && ov.expiresAtEpochMillis <= dyn.now.toInstant().toEpochMilli()) {
                    clearExpiredOverrideAsync(ov.expiresAtEpochMillis)
                }

                if (core.prefs.syncSystemWallpaper && lastSyncedSystemMode != resolution.activeMode) {
                    lastSyncedSystemMode = resolution.activeMode
                    val wpPath = if (resolution.activeMode == LauncherMode.WORK) {
                        core.prefs.workWallpaperPath
                    } else {
                        core.prefs.homeWallpaperPath
                    }
                    if (!wpPath.isNullOrBlank()) {
                        viewModelScope.launch { wallpaperStore.maybeSyncSystemWallpaper(wpPath) }
                    }
                }

                val notifSessions = if (core.prefs.agentIslandConfig.notificationMirrorEnabled) {
                    agent.sources.notificationSessions
                } else {
                    emptyList()
                }
                val relaySessions = if (core.prefs.agentIslandConfig.relayUrl.isNotBlank()) {
                    agent.sources.relaySessions
                } else {
                    emptyList()
                }
                val mergedAgentSessions = if (core.prefs.agentIslandConfig.enabled) {
                    AgentIslandEngine.mergeAndSort(
                        relaySessions = relaySessions,
                        notificationSessions = notifSessions,
                        dismissedAtById = agent.sources.dismissedAtById,
                        checkedStepsById = agent.sources.checkedStepsById,
                        activeMode = resolution.activeMode,
                        matchActiveMode = core.prefs.agentIslandConfig.matchActiveMode
                    )
                } else {
                    emptyList()
                }

                LauncherUiState(
                    prefs = core.prefs,
                    installedApps = core.apps,
                    appsByKey = core.apps.associateBy { it.key.serialized() },
                    hasWorkProfile = core.hasWorkProfile,
                    isWorkProfilePaused = core.isWorkProfilePaused,
                    resolution = resolution,
                    briefing = dyn.briefing,
                    briefingLoading = dyn.loading,
                    briefingError = dyn.error,
                    hasSavedBriefingSecret = assets.hasSecret,
                    workWallpaper = assets.workWallpaper,
                    homeWallpaper = assets.homeWallpaper,
                    deviceCalendars = assets.calendars,
                    hasCalendarPermission = assets.hasCalendarPermission,
                    pendingShortcutEdit = pendingEdit.first,
                    pendingShortcutTargetPage = pendingEdit.second,
                    agentSessions = mergedAgentSessions,
                    agentRelayLoading = agent.meta.loading,
                    agentRelayError = agent.meta.error,
                    hasNotificationAccess = agent.meta.hasNotificationAccess,
                    hasSavedAgentRelaySecret = agent.meta.hasSecret
                )
            }.collect { combined ->
                _uiState.value = combined
            }
        }
    }

    override fun onCleared() {
        stopAgentPolling()
        appRepository.unregisterCallback()
        super.onCleared()
    }

    fun onTimeOrProfileTick() {
        _nowTick.value = ZonedDateTime.now()
        viewModelScope.launch {
            appRepository.refresh()
            refreshCalendarsAndVacation(_uiState.value.prefs.vacationConfig)
        }
    }

    fun onResumeRefresh() {
        _nowTick.value = ZonedDateTime.now()
        _hasCalendarPerm.value = vacationDetector.hasCalendarPermission()
        _hasNotificationAccess.value = AgentNotificationMirror.isNotificationAccessEnabled(getApplication())
        _hasSavedAgentRelaySecret.value = secretStore.hasAgentRelaySecret()
        viewModelScope.launch {
            appRepository.refresh()
        }
    }

    private var clearingExpiry: Long? = null
    private fun clearExpiredOverrideAsync(expiredAt: Long) {
        if (clearingExpiry == expiredAt) return
        clearingExpiry = expiredAt
        viewModelScope.launch {
            preferences.update { state ->
                if (state.manualOverride?.expiresAtEpochMillis == expiredAt) {
                    state.copy(manualOverride = null)
                } else {
                    state
                }
            }
            clearingExpiry = null
        }
    }

    fun setManualOverride(mode: LauncherMode, expiresAtEpochMillis: Long) {
        viewModelScope.launch {
            preferences.update { it.copy(manualOverride = ManualOverride(mode, expiresAtEpochMillis)) }
            _nowTick.value = ZonedDateTime.now()
            val label = if (mode == LauncherMode.WORK) "Work" else "Home"
            _messages.tryEmit("$label mode override active")
        }
    }

    fun clearManualOverride() {
        viewModelScope.launch {
            preferences.update { it.copy(manualOverride = null) }
            _nowTick.value = ZonedDateTime.now()
            _messages.tryEmit("Returned to automatic schedule")
        }
    }

    fun requestSetWorkProfilePaused(pause: Boolean) {
        appRepository.requestSetWorkProfilePaused(pause)
            .onSuccess {
                viewModelScope.launch { appRepository.refresh() }
                _messages.tryEmit(if (pause) "Work profile pause requested" else "Work profile resume requested")
            }
            .onFailure { err ->
                val msg = if (err is SecurityException) {
                    "Set Jeff Launcher as your default Home app to pause the work profile"
                } else {
                    err.message ?: "Unable to toggle work profile"
                }
                _messages.tryEmit(msg)
            }
    }

    fun dismissEndOfWorkPromptToday() {
        val today = ZonedDateTime.now().toLocalDate().toString()
        viewModelScope.launch {
            preferences.update { it.copy(dismissedPausePromptDate = today) }
        }
    }

    fun launchApp(appKey: AppKey) {
        val res = appRepository.launchApp(appKey)
        res.onSuccess {
            val serialized = appKey.serialized()
            val now = System.currentTimeMillis()
            viewModelScope.launch {
                preferences.update { state ->
                    val counts = state.appLaunchCounts.toMutableMap()
                    counts[serialized] = (counts[serialized] ?: 0) + 1
                    val last = state.appLastLaunchMs.toMutableMap()
                    last[serialized] = now
                    state.copy(appLaunchCounts = counts, appLastLaunchMs = last)
                }
            }
        }.onFailure {
            _messages.tryEmit(it.message ?: "Could not launch app")
        }
    }

    fun launchShortcut(shortcut: PinnedItem.ShortcutSlot, targetPage: TargetPage) {
        if (shortcut.url.isBlank()) {
            _pendingShortcutTargetPage.value = targetPage
            _pendingShortcutEdit.value = shortcut
            return
        }
        appRepository.launchShortcut(shortcut).onFailure {
            _messages.tryEmit(it.message ?: "Could not open shortcut")
        }
    }

    fun openExternalUrl(url: String) {
        appRepository.openExternalUrl(url).onFailure {
            _messages.tryEmit(it.message ?: "Could not open link")
        }
    }

    fun openBriefingInBrowser(url: String) {
        val target = _uiState.value.prefs.briefingConfig.browserTarget
        appRepository.openUrlForBriefing(url, target)
            .onSuccess { outcome ->
                if (outcome == BrowserLaunchResult.OPENED_WORK_CHROME_WITH_COPIED_URL) {
                    _messages.tryEmit("Opened Work Chrome — briefing URL copied to paste")
                }
            }
            .onFailure {
                _messages.tryEmit(it.message ?: "Could not open briefing")
            }
    }

    fun openAppInfo(appKey: AppKey) {
        appRepository.openAppInfo(appKey).onFailure {
            _messages.tryEmit(it.message ?: "Could not open app info")
        }
    }

    fun startEditingShortcut(shortcut: PinnedItem.ShortcutSlot, targetPage: TargetPage) {
        _pendingShortcutTargetPage.value = targetPage
        _pendingShortcutEdit.value = shortcut
    }

    fun dismissShortcutEditor() {
        _pendingShortcutEdit.value = null
    }

    fun saveShortcut(updated: PinnedItem.ShortcutSlot, targetPage: TargetPage) {
        _pendingShortcutEdit.value = null
        viewModelScope.launch {
            preferences.update { state ->
                val list = pageList(state, targetPage).toMutableList()
                val idx = list.indexOfFirst { it is PinnedItem.ShortcutSlot && it.id == updated.id }
                if (idx >= 0) {
                    list[idx] = updated
                } else {
                    list += updated
                }
                withPageList(state, targetPage, list)
            }
            _messages.tryEmit("Saved ${updated.label}")
        }
    }

    fun addItemToPage(page: TargetPage, item: PinnedItem) {
        viewModelScope.launch {
            preferences.update { state ->
                val list = pageList(state, page).toMutableList()
                if (item !in list) {
                    list += item
                }
                withPageList(state, page, list)
            }
            val label = when (page) {
                TargetPage.DOCK -> "dock"
                TargetPage.WORK -> "work page"
                TargetPage.HOME -> "home page"
            }
            _messages.tryEmit("Added to $label")
        }
    }

    fun removeItemFromPage(page: TargetPage, index: Int) {
        viewModelScope.launch {
            preferences.update { state ->
                val list = pageList(state, page).toMutableList()
                if (index in list.indices) {
                    list.removeAt(index)
                }
                withPageList(state, page, list)
            }
        }
    }

    fun moveItemOnPage(page: TargetPage, fromIndex: Int, toIndex: Int) {
        viewModelScope.launch {
            preferences.update { state ->
                val list = pageList(state, page).toMutableList()
                if (fromIndex in list.indices && toIndex in list.indices && fromIndex != toIndex) {
                    val moved = list.removeAt(fromIndex)
                    list.add(toIndex, moved)
                }
                withPageList(state, page, list)
            }
        }
    }

    fun moveItemBetweenPages(from: TargetPage, index: Int, to: TargetPage) {
        viewModelScope.launch {
            preferences.update { state ->
                val src = pageList(state, from).toMutableList()
                if (index !in src.indices) return@update state
                val item = src.removeAt(index)
                val dst = pageList(state, to).toMutableList()
                if (item !in dst) dst += item
                withPageList(withPageList(state, from, src), to, dst)
            }
        }
    }

    fun setAppCategoryOverride(appKey: AppKey, category: AppCategory?) {
        viewModelScope.launch {
            val serialized = appKey.serialized()
            preferences.update { state ->
                val map = state.manualCategoryOverrides.toMutableMap()
                if (category == null) map.remove(serialized) else map[serialized] = category
                state.copy(manualCategoryOverrides = map)
            }
        }
    }

    fun toggleExcludedFromSuggestions(identifier: String) {
        viewModelScope.launch {
            preferences.update { state ->
                val set = state.excludedFromSuggestions.toMutableSet()
                val added = if (set.contains(identifier)) {
                    set.remove(identifier)
                    false
                } else {
                    set.add(identifier)
                    true
                }
                _messages.tryEmit(if (added) "Excluded from search suggestions" else "Restored to search suggestions")
                state.copy(excludedFromSuggestions = set)
            }
        }
    }

    fun isWorkApp(app: InstalledApp): Boolean {
        val override = _uiState.value.prefs.manualCategoryOverrides[app.key.serialized()]
        return when (override) {
            AppCategory.WORK -> true
            AppCategory.HOME -> false
            null -> app.isWorkProfile
        }
    }

    fun updateSchedule(schedule: ScheduleConfig) {
        viewModelScope.launch {
            preferences.update { it.copy(schedule = schedule) }
            _nowTick.value = ZonedDateTime.now()
        }
    }

    fun updateEdgeSafeZone(dp: Int) {
        viewModelScope.launch {
            preferences.update { it.copy(edgeSafeZoneDp = dp.coerceIn(16, 56)) }
        }
    }

    fun updateSyncSystemWallpaper(enabled: Boolean) {
        viewModelScope.launch {
            preferences.update { it.copy(syncSystemWallpaper = enabled) }
        }
    }

    fun setWallpaper(mode: LauncherMode, uri: Uri) {
        viewModelScope.launch {
            wallpaperStore.importWallpaper(mode, uri)
                .onSuccess { path ->
                    val bmp = wallpaperStore.loadBitmap(path)
                    if (mode == LauncherMode.WORK) _workWallpaper.value = bmp else _homeWallpaper.value = bmp
                    preferences.update { state ->
                        if (mode == LauncherMode.WORK) state.copy(workWallpaperPath = path)
                        else state.copy(homeWallpaperPath = path)
                    }
                    if (_uiState.value.prefs.syncSystemWallpaper && _uiState.value.resolution.activeMode == mode) {
                        wallpaperStore.maybeSyncSystemWallpaper(path)
                    }
                    _messages.tryEmit("${if (mode == LauncherMode.WORK) "Work" else "Home"} wallpaper updated")
                }
                .onFailure {
                    _messages.tryEmit(it.message ?: "Could not load wallpaper")
                }
        }
    }

    fun clearWallpaper(mode: LauncherMode) {
        viewModelScope.launch {
            wallpaperStore.deleteWallpaper(mode)
            if (mode == LauncherMode.WORK) _workWallpaper.value = null else _homeWallpaper.value = null
            preferences.update { state ->
                if (mode == LauncherMode.WORK) state.copy(workWallpaperPath = null)
                else state.copy(homeWallpaperPath = null)
            }
        }
    }

    fun setCalendarWidget(widgetId: Int) {
        viewModelScope.launch {
            preferences.update { it.copy(widgetSlots = it.widgetSlots.copy(calendarWidgetId = widgetId)) }
        }
    }

    fun setWeatherWidget(widgetId: Int) {
        viewModelScope.launch {
            preferences.update { it.copy(widgetSlots = it.widgetSlots.copy(weatherWidgetId = widgetId)) }
        }
    }

    fun clearCalendarWidget(onDeleted: (Int) -> Unit = {}) {
        val prevId = _uiState.value.prefs.widgetSlots.calendarWidgetId
        viewModelScope.launch {
            preferences.update { it.copy(widgetSlots = it.widgetSlots.copy(calendarWidgetId = -1)) }
            if (prevId >= 0) onDeleted(prevId)
            _messages.tryEmit("Calendar widget removed")
        }
    }

    fun clearWeatherWidget(onDeleted: (Int) -> Unit = {}) {
        val prevId = _uiState.value.prefs.widgetSlots.weatherWidgetId
        viewModelScope.launch {
            preferences.update { it.copy(widgetSlots = it.widgetSlots.copy(weatherWidgetId = -1)) }
            if (prevId >= 0) onDeleted(prevId)
            _messages.tryEmit("Weather widget removed")
        }
    }

    fun updateWidgetHeights(calendarHeightDp: Int, weatherHeightDp: Int) {
        viewModelScope.launch {
            preferences.update {
                it.copy(
                    widgetSlots = it.widgetSlots.copy(
                        calendarHeightDp = calendarHeightDp.coerceIn(72, 320),
                        weatherHeightDp = weatherHeightDp.coerceIn(56, 220)
                    )
                )
            }
        }
    }

    fun saveBriefingConfig(config: BriefingConfig, newSecret: String?, clearSecret: Boolean) {
        viewModelScope.launch {
            if (clearSecret) {
                secretStore.clearBriefingSecret()
            } else if (!newSecret.isNullOrEmpty()) {
                secretStore.saveBriefingSecret(newSecret)
            }
            _hasSavedSecret.value = secretStore.hasBriefingSecret()
            preferences.update { it.copy(briefingConfig = config) }
            refreshBriefing(config)
        }
    }

    fun setBriefingLocalFile(uri: Uri) {
        viewModelScope.launch {
            val updated = _uiState.value.prefs.briefingConfig.copy(
                sourceType = BriefingSourceType.LOCAL_FILE,
                localFileUri = uri.toString()
            )
            preferences.update { it.copy(briefingConfig = updated) }
            refreshBriefing(updated)
        }
    }

    fun refreshBriefing(overrideConfig: BriefingConfig? = null) {
        val cfg = overrideConfig ?: _uiState.value.prefs.briefingConfig
        viewModelScope.launch {
            _briefingLoading.value = true
            _briefingError.value = null
            briefingRepository.refresh(cfg)
                .onSuccess { cached ->
                    _briefing.value = cached
                }
                .onFailure { err ->
                    _briefingError.value = err.message ?: "Could not load briefing"
                }
            _briefingLoading.value = false
        }
    }

    fun updateVacationConfig(config: VacationConfig) {
        viewModelScope.launch {
            preferences.update { it.copy(vacationConfig = config) }
            refreshCalendarsAndVacation(config)
        }
    }

    fun onCalendarPermissionResult(granted: Boolean) {
        _hasCalendarPerm.value = granted
        viewModelScope.launch {
            refreshCalendarsAndVacation(_uiState.value.prefs.vacationConfig)
        }
    }

    fun startAgentPolling() {
        if (agentPollJob?.isActive == true) return
        agentPollJob = viewModelScope.launch {
            while (isActive) {
                val cfg = _uiState.value.prefs.agentIslandConfig
                if (cfg.enabled && cfg.relayUrl.isNotBlank()) {
                    refreshAgentRelay(cfg)
                }
                delay(8_000L)
            }
        }
    }

    fun stopAgentPolling() {
        agentPollJob?.cancel()
        agentPollJob = null
    }

    fun updateAgentIslandQuickConfig(transform: (AgentIslandConfig) -> AgentIslandConfig) {
        viewModelScope.launch {
            preferences.update { state ->
                state.copy(agentIslandConfig = transform(state.agentIslandConfig))
            }
        }
    }

    fun previewAgentIsland() {
        AgentNotificationMirror.injectPreviewSample()
        _messages.tryEmit("Sample cloud cards added — return Home to preview Agent Island")
    }

    fun saveAgentIslandConfig(config: AgentIslandConfig, newSecret: String?, clearSecret: Boolean) {
        viewModelScope.launch {
            if (clearSecret) {
                secretStore.clearAgentRelaySecret()
            } else if (!newSecret.isNullOrEmpty()) {
                secretStore.saveAgentRelaySecret(newSecret)
            }
            _hasSavedAgentRelaySecret.value = secretStore.hasAgentRelaySecret()
            preferences.update { state ->
                val updatedHome = if (config.antigravityWebUrl.isNotBlank()) {
                    state.homePageItems.map { item ->
                        if (item is PinnedItem.ShortcutSlot && item.id == "antigravity" && item.url.isBlank()) {
                            item.copy(url = config.antigravityWebUrl.trim())
                        } else {
                            item
                        }
                    }
                } else {
                    state.homePageItems
                }
                state.copy(agentIslandConfig = config, homePageItems = updatedHome)
            }
            if (config.enabled && config.relayUrl.isNotBlank()) {
                refreshAgentRelay(config)
            } else {
                _agentRelayError.value = null
                _relayAgentSessions.value = emptyList()
            }
            _messages.tryEmit("Agent Island settings saved")
        }
    }

    fun refreshAgentRelay(overrideConfig: AgentIslandConfig? = null) {
        val cfg = overrideConfig ?: _uiState.value.prefs.agentIslandConfig
        if (cfg.relayUrl.isBlank()) {
            _agentRelayError.value = null
            return
        }
        viewModelScope.launch {
            _agentRelayLoading.value = true
            agentRelayRepository.fetchSessions(cfg)
                .onSuccess { sessions ->
                    _relayAgentSessions.value = sessions
                    _agentRelayError.value = null
                }
                .onFailure { err ->
                    _agentRelayError.value = err.message ?: "Host unreachable"
                }
            _agentRelayLoading.value = false
        }
    }

    fun approveAgentSession(session: AgentSession) {
        viewModelScope.launch {
            val handledNotif = session.fromNotification && AgentNotificationMirror.triggerApprove(session.notificationKey)
            val cfg = _uiState.value.prefs.agentIslandConfig
            if (cfg.relayUrl.isNotBlank() && !session.id.startsWith("notif:")) {
                agentRelayRepository.sendDecision(cfg, session.id, "approve")
                    .onSuccess {
                        updateLocalRelaySession(session.id) {
                            it.copy(
                                status = AgentSessionStatus.RUNNING,
                                kind = AgentPromptKind.RUNNING,
                                shortLabel = "Approved",
                                currentTool = "Resuming after approval",
                                updatedAtEpochMillis = System.currentTimeMillis()
                            )
                        }
                        _messages.tryEmit("Approved · ${session.repo}")
                    }
                    .onFailure { err ->
                        _messages.tryEmit(err.message ?: "Could not reach relay")
                    }
            } else if (handledNotif) {
                _messages.tryEmit("Approved · ${session.repo}")
            } else {
                _messages.tryEmit("Open ${session.provider.displayName} to approve")
                openAgentSession(session)
            }
        }
    }

    fun denyAgentSession(session: AgentSession) {
        viewModelScope.launch {
            val handledNotif = session.fromNotification && AgentNotificationMirror.triggerDeny(session.notificationKey)
            val cfg = _uiState.value.prefs.agentIslandConfig
            if (cfg.relayUrl.isNotBlank() && !session.id.startsWith("notif:")) {
                agentRelayRepository.sendDecision(cfg, session.id, "deny")
                    .onSuccess {
                        updateLocalRelaySession(session.id) {
                            it.copy(
                                status = AgentSessionStatus.ERROR,
                                kind = AgentPromptKind.ERROR,
                                shortLabel = "Denied",
                                errorText = "Denied from launcher — returned control to terminal.",
                                updatedAtEpochMillis = System.currentTimeMillis()
                            )
                        }
                        _messages.tryEmit("Denied · ${session.repo}")
                    }
                    .onFailure { err ->
                        _messages.tryEmit(err.message ?: "Could not reach relay")
                    }
            } else if (handledNotif) {
                _messages.tryEmit("Denied · ${session.repo}")
            } else {
                _messages.tryEmit("Open ${session.provider.displayName} to respond")
                openAgentSession(session)
            }
        }
    }

    fun replyAgentSession(session: AgentSession, text: String) {
        val cleaned = text.trim()
        if (cleaned.isEmpty()) return
        viewModelScope.launch {
            val handledNotif = session.fromNotification &&
                AgentNotificationMirror.triggerReply(getApplication(), session.notificationKey, cleaned)
            val cfg = _uiState.value.prefs.agentIslandConfig
            if (cfg.relayUrl.isNotBlank() && !session.id.startsWith("notif:")) {
                agentRelayRepository.sendDecision(cfg, session.id, "reply", cleaned)
                    .onSuccess {
                        updateLocalRelaySession(session.id) {
                            it.copy(
                                status = AgentSessionStatus.RUNNING,
                                kind = AgentPromptKind.RUNNING,
                                shortLabel = "Resuming",
                                currentTool = "Applying reply: $cleaned",
                                updatedAtEpochMillis = System.currentTimeMillis()
                            )
                        }
                        _messages.tryEmit("Reply sent to ${session.provider.displayName}")
                    }
                    .onFailure { err ->
                        _messages.tryEmit(err.message ?: "Could not reach relay")
                    }
            } else if (handledNotif) {
                _messages.tryEmit("Reply sent to ${session.provider.displayName}")
            } else {
                _messages.tryEmit("Open ${session.provider.displayName} to reply")
                openAgentSession(session)
            }
        }
    }

    fun toggleAgentNextStep(sessionId: String, stepIndex: Int) {
        val current = _checkedAgentSteps.value[sessionId].orEmpty()
        val updated = if (current.contains(stepIndex)) current - stepIndex else current + stepIndex
        _checkedAgentSteps.value = _checkedAgentSteps.value + (sessionId to updated)
    }

    fun runAgentNextStep(session: AgentSession, stepIndex: Int) {
        val stepText = session.nextSteps.getOrNull(stepIndex)?.text ?: return
        copyToClipboard("Agent Next Step", stepText)
        toggleAgentNextStep(session.id, stepIndex)
        val cfg = _uiState.value.prefs.agentIslandConfig
        if (cfg.relayUrl.isNotBlank() && !session.id.startsWith("notif:")) {
            viewModelScope.launch {
                agentRelayRepository.sendDecision(cfg, session.id, "run_next", stepText)
                    .onSuccess {
                        _messages.tryEmit("Copied & queued: $stepText")
                    }
                    .onFailure {
                        _messages.tryEmit("Copied step — opening ${session.provider.displayName} Web")
                        openAgentSession(session)
                    }
            }
        } else {
            _messages.tryEmit("Copied step — paste in ${session.provider.displayName}")
            openAgentSession(session)
        }
    }

    fun retryAgentSession(session: AgentSession) {
        val cfg = _uiState.value.prefs.agentIslandConfig
        if (cfg.relayUrl.isNotBlank() && !session.id.startsWith("notif:")) {
            viewModelScope.launch {
                agentRelayRepository.sendDecision(cfg, session.id, "retry")
                    .onSuccess {
                        _messages.tryEmit("Retrying ${session.repo}")
                    }
                    .onFailure {
                        openAgentSession(session)
                    }
            }
        } else {
            openAgentSession(session)
        }
    }

    fun dismissAgentSession(session: AgentSession) {
        val markTime = maxOf(System.currentTimeMillis(), session.updatedAtEpochMillis)
        _dismissedAgentSessions.value = _dismissedAgentSessions.value + (session.id to markTime)
        val cfg = _uiState.value.prefs.agentIslandConfig
        if (cfg.relayUrl.isNotBlank() && !session.id.startsWith("notif:")) {
            viewModelScope.launch {
                agentRelayRepository.dismissRemote(cfg, session.id)
            }
        }
        _messages.tryEmit("Dismissed from Island")
    }

    fun openAgentSession(session: AgentSession) {
        if (session.fromNotification && AgentNotificationMirror.triggerOpen(session.notificationKey)) {
            return
        }
        val prefs = _uiState.value.prefs
        val antigravityShortcut = (prefs.homePageItems + prefs.workPageItems + prefs.dockItems)
            .filterIsInstance<PinnedItem.ShortcutSlot>()
            .firstOrNull { it.id == "antigravity" }
        val installedPackages = _uiState.value.installedApps.map { it.packageName }.toSet()
        val target = AgentIslandEngine.resolveOpenTarget(
            session = session.copy(fromNotification = false),
            installedPackages = installedPackages,
            antigravityWebUrl = prefs.agentIslandConfig.antigravityWebUrl,
            antigravityShortcutUrl = antigravityShortcut?.url
        )
        when (target) {
            is AgentOpenTarget.InstalledApp -> {
                val preferWork = session.tag == AppCategory.WORK
                val targetApp = _uiState.value.installedApps.firstOrNull {
                    it.packageName == target.packageName && it.isWorkProfile == preferWork
                } ?: _uiState.value.installedApps.firstOrNull {
                    it.packageName == target.packageName
                }
                if (targetApp != null) {
                    launchApp(targetApp.key)
                } else {
                    _messages.tryEmit("${session.provider.displayName} app not installed")
                }
            }

            is AgentOpenTarget.WebUrl -> {
                if (session.provider == AgentProvider.CLAUDE && session.tag == AppCategory.WORK) {
                    appRepository.openUrlForBriefing(target.url, BriefingBrowserTarget.WORK_CHROME)
                        .onSuccess { outcome ->
                            if (outcome == BrowserLaunchResult.OPENED_WORK_CHROME_WITH_COPIED_URL) {
                                _messages.tryEmit("Opened Work Chrome — link copied to paste")
                            }
                        }
                        .onFailure { _messages.tryEmit(it.message ?: "Could not open link") }
                } else {
                    val preferredBrowser = antigravityShortcut?.preferredBrowserPackage?.takeIf { it.isNotBlank() }
                        ?: "com.brave.browser"
                    appRepository.openExternalUrl(target.url, preferredBrowserPackage = preferredBrowser)
                        .onFailure { _messages.tryEmit(it.message ?: "Could not open link") }
                }
            }

            AgentOpenTarget.NotificationIntent -> Unit
        }
    }

    private fun copyToClipboard(label: String, text: String) {
        val clipboard = getApplication<Application>().getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText(label, text))
    }

    private fun updateLocalRelaySession(id: String, transform: (AgentSession) -> AgentSession) {
        _relayAgentSessions.value = _relayAgentSessions.value.map { session ->
            if (session.id == id) transform(session) else session
        }
    }

    private suspend fun refreshCalendarsAndVacation(config: VacationConfig) {
        _hasCalendarPerm.value = vacationDetector.hasCalendarPermission()
        _deviceCalendars.value = vacationDetector.listDeviceCalendars()
        _vacationTitle.value = vacationDetector.detectVacationToday(config)
    }

    private fun pageList(state: LauncherPersistedState, page: TargetPage): List<PinnedItem> = when (page) {
        TargetPage.DOCK -> state.dockItems
        TargetPage.WORK -> state.workPageItems
        TargetPage.HOME -> state.homePageItems
    }

    private fun withPageList(state: LauncherPersistedState, page: TargetPage, list: List<PinnedItem>): LauncherPersistedState = when (page) {
        TargetPage.DOCK -> state.copy(dockItems = list)
        TargetPage.WORK -> state.copy(workPageItems = list)
        TargetPage.HOME -> state.copy(homePageItems = list)
    }

    private data class CoreSnapshot(
        val prefs: LauncherPersistedState,
        val apps: List<InstalledApp>,
        val hasWorkProfile: Boolean,
        val isWorkProfilePaused: Boolean
    )

    private data class DynamicSnapshot(
        val now: ZonedDateTime,
        val vacationTitle: String?,
        val briefing: CachedBriefing?,
        val loading: Boolean,
        val error: String?
    )

    private data class AssetSnapshot(
        val workWallpaper: ImageBitmap?,
        val homeWallpaper: ImageBitmap?,
        val calendars: List<DeviceCalendarInfo>,
        val hasCalendarPermission: Boolean,
        val hasSecret: Boolean
    )

    private data class AgentSessionSources(
        val relaySessions: List<AgentSession>,
        val notificationSessions: List<AgentSession>,
        val dismissedAtById: Map<String, Long>,
        val checkedStepsById: Map<String, Set<Int>>
    )

    private data class AgentMetaSnapshot(
        val loading: Boolean,
        val error: String?,
        val hasNotificationAccess: Boolean,
        val hasSecret: Boolean
    )

    private data class AgentSnapshot(
        val sources: AgentSessionSources,
        val meta: AgentMetaSnapshot
    )
}
