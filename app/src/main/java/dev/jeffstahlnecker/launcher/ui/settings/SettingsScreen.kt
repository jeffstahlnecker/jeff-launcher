package dev.jeffstahlnecker.launcher.ui.settings

import android.app.TimePickerDialog
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import dev.jeffstahlnecker.launcher.domain.mode.ModeEngine
import dev.jeffstahlnecker.launcher.domain.model.AgentIslandConfig
import dev.jeffstahlnecker.launcher.domain.model.AgentIslandPlacement
import dev.jeffstahlnecker.launcher.domain.model.AppCategory
import dev.jeffstahlnecker.launcher.domain.model.BriefingAuthType
import dev.jeffstahlnecker.launcher.domain.model.BriefingBrowserTarget
import dev.jeffstahlnecker.launcher.domain.model.BriefingConfig
import dev.jeffstahlnecker.launcher.domain.model.BriefingSourceType
import dev.jeffstahlnecker.launcher.domain.model.LauncherMode
import dev.jeffstahlnecker.launcher.domain.model.PinnedItem
import dev.jeffstahlnecker.launcher.ui.LauncherUiState
import dev.jeffstahlnecker.launcher.ui.LauncherViewModel
import dev.jeffstahlnecker.launcher.ui.TargetPage
import dev.jeffstahlnecker.launcher.ui.home.FallbackGlyph
import dev.jeffstahlnecker.launcher.ui.theme.LauncherColors
import dev.jeffstahlnecker.launcher.ui.widgets.WidgetSlotTarget
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.UUID

@Composable
fun SettingsScreen(
    uiState: LauncherUiState,
    viewModel: LauncherViewModel,
    isDefaultLauncher: Boolean,
    onOpenHomeSettings: () -> Unit,
    onPickWallpaper: (LauncherMode) -> Unit,
    onPickWidget: (WidgetSlotTarget) -> Unit,
    onRemoveWidget: (WidgetSlotTarget) -> Unit,
    onPickBriefingFile: () -> Unit,
    onRequestCalendarPermission: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val prefs = uiState.prefs

    var addAppTarget by remember { mutableStateOf<TargetPage?>(null) }
    var appPickerQuery by remember { mutableStateOf("") }
    var showManageExcluded by remember { mutableStateOf(false) }

    var briefingSource by remember(prefs.briefingConfig.sourceType) { mutableStateOf(prefs.briefingConfig.sourceType) }
    var briefingUrl by remember(prefs.briefingConfig.url) { mutableStateOf(prefs.briefingConfig.url) }
    var briefingAuth by remember(prefs.briefingConfig.authType) { mutableStateOf(prefs.briefingConfig.authType) }
    var briefingUsername by remember(prefs.briefingConfig.basicUsername) { mutableStateOf(prefs.briefingConfig.basicUsername) }
    var briefingAllowJs by remember(prefs.briefingConfig.allowHtmlJavaScript) { mutableStateOf(prefs.briefingConfig.allowHtmlJavaScript) }
    var briefingBrowser by remember(prefs.briefingConfig.browserTarget) { mutableStateOf(prefs.briefingConfig.browserTarget) }
    var briefingSecretDraft by remember { mutableStateOf("") }

    var islandEnabled by remember(prefs.agentIslandConfig.enabled) { mutableStateOf(prefs.agentIslandConfig.enabled) }
    var islandPlacement by remember(prefs.agentIslandConfig.placement) { mutableStateOf(prefs.agentIslandConfig.placement) }
    var islandMatchMode by remember(prefs.agentIslandConfig.matchActiveMode) { mutableStateOf(prefs.agentIslandConfig.matchActiveMode) }
    var islandNotifMirror by remember(prefs.agentIslandConfig.notificationMirrorEnabled) { mutableStateOf(prefs.agentIslandConfig.notificationMirrorEnabled) }
    var islandRelayUrl by remember(prefs.agentIslandConfig.relayUrl) { mutableStateOf(prefs.agentIslandConfig.relayUrl) }
    var islandAgyWebUrl by remember(prefs.agentIslandConfig.antigravityWebUrl) { mutableStateOf(prefs.agentIslandConfig.antigravityWebUrl) }
    var islandUseBearer by remember(prefs.agentIslandConfig.useRelayBearerAuth) { mutableStateOf(prefs.agentIslandConfig.useRelayBearerAuth) }
    var islandSecretDraft by remember { mutableStateOf("") }
    var showRelayAdvanced by remember { mutableStateOf(prefs.agentIslandConfig.relayUrl.isNotBlank()) }

    var icsUrlDraft by remember(prefs.vacationConfig.icsUrl) { mutableStateOf(prefs.vacationConfig.icsUrl) }
    var keywordsDraft by remember(prefs.vacationConfig.keywords) { mutableStateOf(prefs.vacationConfig.keywords.joinToString(", ")) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF0B0E14))
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onClose) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = "Back",
                    tint = LauncherColors.TextPrimary
                )
            }
            Text(
                text = "Launcher Settings",
                color = LauncherColors.TextPrimary,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Default launcher status
            SettingsSection("Home App") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isDefaultLauncher) "Jeff Launcher is your default Home app" else "Not set as default Home app yet",
                            color = LauncherColors.TextPrimary,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = "Required for one-tap Work Profile pause and pressing Home to return.",
                            color = LauncherColors.TextSecondary,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    OutlinedButton(onClick = onOpenHomeSettings) {
                        Text(if (isDefaultLauncher) "Change" else "Set")
                    }
                }
            }

            // Work schedule & vacation detection
            SettingsSection("Work Hours & Vacation") {
                val dayLabels = listOf(1 to "M", 2 to "T", 3 to "W", 4 to "T", 5 to "F", 6 to "S", 7 to "S")
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    dayLabels.forEach { (iso, label) ->
                        val selected = iso in prefs.schedule.workDays
                        FilterChip(
                            selected = selected,
                            onClick = {
                                val next = prefs.schedule.workDays.toMutableSet()
                                if (selected) next.remove(iso) else next.add(iso)
                                viewModel.updateSchedule(prefs.schedule.copy(workDays = next))
                            },
                            label = { Text(label) }
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val h = prefs.schedule.workStartMinute / 60
                            val m = prefs.schedule.workStartMinute % 60
                            TimePickerDialog(context, { _, hour, min ->
                                viewModel.updateSchedule(prefs.schedule.copy(workStartMinute = hour * 60 + min))
                            }, h, m, true).show()
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Start ${ModeEngine.formatTime(prefs.schedule.workStartMinute)}")
                    }
                    OutlinedButton(
                        onClick = {
                            val h = prefs.schedule.workEndMinute / 60
                            val m = prefs.schedule.workEndMinute % 60
                            TimePickerDialog(context, { _, hour, min ->
                                viewModel.updateSchedule(prefs.schedule.copy(workEndMinute = hour * 60 + min))
                            }, h, m, true).show()
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("End ${ModeEngine.formatTime(prefs.schedule.workEndMinute)}")
                    }
                }

                HorizontalDivider(color = LauncherColors.GlassBorder)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Vacation detection (stretch)", color = LauncherColors.TextPrimary, style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "Checks selected personal calendars or an optional ICS URL. Company-managed Outlook may be blocked by IT; manual override always works.",
                            color = LauncherColors.TextSecondary,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Switch(
                        checked = prefs.vacationConfig.enabled,
                        onCheckedChange = { viewModel.updateVacationConfig(prefs.vacationConfig.copy(enabled = it)) }
                    )
                }

                if (prefs.vacationConfig.enabled) {
                    if (!uiState.hasCalendarPermission) {
                        OutlinedButton(onClick = onRequestCalendarPermission) {
                            Text("Grant Calendar permission (personal profile)")
                        }
                    } else if (uiState.deviceCalendars.isNotEmpty()) {
                        uiState.deviceCalendars.forEach { cal ->
                            val checked = cal.id in prefs.vacationConfig.selectedCalendarIds
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        val next = prefs.vacationConfig.selectedCalendarIds.toMutableSet()
                                        if (checked) next.remove(cal.id) else next.add(cal.id)
                                        viewModel.updateVacationConfig(prefs.vacationConfig.copy(selectedCalendarIds = next))
                                    },
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(checked = checked, onCheckedChange = null)
                                Column {
                                    Text(cal.displayName, color = LauncherColors.TextPrimary, style = MaterialTheme.typography.bodySmall)
                                    if (cal.accountName.isNotBlank()) {
                                        Text(cal.accountName, color = LauncherColors.TextSecondary, style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = icsUrlDraft,
                        onValueChange = { icsUrlDraft = it },
                        label = { Text("Optional ICS feed URL") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = keywordsDraft,
                        onValueChange = { keywordsDraft = it },
                        label = { Text("Vacation keywords (comma-separated)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            val parsedKeywords = keywordsDraft.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                            viewModel.updateVacationConfig(
                                prefs.vacationConfig.copy(
                                    icsUrl = icsUrlDraft.trim(),
                                    keywords = parsedKeywords
                                )
                            )
                        }
                    ) { Text("Save Vacation Settings") }
                }
            }

            // Wallpapers
            SettingsSection("Work & Home Wallpapers") {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    WallpaperPreviewCard(
                        label = "Work",
                        bitmap = uiState.workWallpaper,
                        defaultColors = listOf(
                            LauncherColors.WorkDefaultTop,
                            LauncherColors.WorkDefaultBottom
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    WallpaperPreviewCard(
                        label = "Home",
                        bitmap = uiState.homeWallpaper,
                        defaultColors = listOf(
                            LauncherColors.HomeDefaultTop,
                            LauncherColors.HomeDefaultBottom
                        ),
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { onPickWallpaper(LauncherMode.WORK) }, modifier = Modifier.weight(1f)) {
                        Text("Pick Work")
                    }
                    OutlinedButton(onClick = { onPickWallpaper(LauncherMode.HOME) }, modifier = Modifier.weight(1f)) {
                        Text("Pick Home")
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (prefs.workWallpaperPath != null) {
                        TextButton(onClick = { viewModel.clearWallpaper(LauncherMode.WORK) }) { Text("Reset Work") }
                    }
                    if (prefs.homeWallpaperPath != null) {
                        TextButton(onClick = { viewModel.clearWallpaper(LauncherMode.HOME) }) { Text("Reset Home") }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Also sync Android system wallpaper", color = LauncherColors.TextPrimary, style = MaterialTheme.typography.bodyMedium)
                        Text("Optional. Leave off to keep wallpaper switches instant and local to the launcher.", color = LauncherColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
                    }
                    Switch(
                        checked = prefs.syncSystemWallpaper,
                        onCheckedChange = { viewModel.updateSyncSystemWallpaper(it) }
                    )
                }
            }

            // Widgets
            SettingsSection("Top Widget Slots (Both Pages)") {
                Text(
                    text = "Long-press any widget or empty slot directly on your Home screen to swap, resize, configure, or clear it while keeping the space reserved.",
                    color = LauncherColors.TextSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { onPickWidget(WidgetSlotTarget.CALENDAR) }, modifier = Modifier.weight(1f)) {
                        Text("Widget Slot 1")
                    }
                    OutlinedButton(onClick = { onPickWidget(WidgetSlotTarget.WEATHER) }, modifier = Modifier.weight(1f)) {
                        Text("Widget Slot 2")
                    }
                }
                if (prefs.widgetSlots.calendarWidgetId >= 0 || prefs.widgetSlots.weatherWidgetId >= 0) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (prefs.widgetSlots.calendarWidgetId >= 0) {
                            TextButton(onClick = { onRemoveWidget(WidgetSlotTarget.CALENDAR) }) {
                                Text("Clear Slot 1", color = LauncherColors.DangerAccent)
                            }
                        }
                        if (prefs.widgetSlots.weatherWidgetId >= 0) {
                            TextButton(onClick = { onRemoveWidget(WidgetSlotTarget.WEATHER) }) {
                                Text("Clear Slot 2", color = LauncherColors.DangerAccent)
                            }
                        }
                    }
                }
                Text("Slot 1 height: ${prefs.widgetSlots.calendarHeightDp} dp", color = LauncherColors.TextSecondary, style = MaterialTheme.typography.labelSmall)
                Slider(
                    value = prefs.widgetSlots.calendarHeightDp.toFloat(),
                    onValueChange = { viewModel.updateWidgetHeights(it.toInt(), prefs.widgetSlots.weatherHeightDp) },
                    valueRange = 56f..280f
                )
                Text("Slot 2 height: ${prefs.widgetSlots.weatherHeightDp} dp", color = LauncherColors.TextSecondary, style = MaterialTheme.typography.labelSmall)
                Slider(
                    value = prefs.widgetSlots.weatherHeightDp.toFloat(),
                    onValueChange = { viewModel.updateWidgetHeights(prefs.widgetSlots.calendarHeightDp, it.toInt()) },
                    valueRange = 56f..220f
                )
            }

            // Pages, Dock & Custom Shortcuts
            SettingsSection("Pages, Dock & Custom Shortcuts") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { addAppTarget = TargetPage.WORK }, modifier = Modifier.weight(1f)) { Text("+ Work") }
                    OutlinedButton(onClick = { addAppTarget = TargetPage.HOME }, modifier = Modifier.weight(1f)) { Text("+ Home") }
                    OutlinedButton(onClick = { addAppTarget = TargetPage.DOCK }, modifier = Modifier.weight(1f)) { Text("+ Dock") }
                }
                OutlinedButton(
                    onClick = {
                        viewModel.startEditingShortcut(
                            PinnedItem.ShortcutSlot(
                                id = UUID.randomUUID().toString(),
                                label = "New Shortcut",
                                url = "",
                                preferredBrowserPackage = "com.brave.browser"
                            ),
                            TargetPage.HOME
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("+ Add URL / PWA Shortcut (opens in Brave)")
                }
                Text(
                    text = "Tip: Long-press any icon on the Work, Home, or Dock grid to reorder, move pages, tag Work/Home, or edit URLs (like Antigravity).",
                    color = LauncherColors.TextSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            // Distraction apps
            SettingsSection("Distraction Apps & Search Suggestions") {
                Text(
                    text = "Excluded (${prefs.excludedFromSuggestions.size}): ${prefs.excludedFromSuggestions.joinToString(", ")}",
                    color = LauncherColors.TextSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedButton(onClick = { showManageExcluded = true }) {
                    Text("Manage Excluded Apps")
                }
            }

            // Personal Briefing (-1 screen)
            SettingsSection("Personal Briefing (Left Swipe)") {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    BriefingSourceType.entries.forEach { src ->
                        FilterChip(
                            selected = briefingSource == src,
                            onClick = { briefingSource = src },
                            label = {
                                Text(
                                    when (src) {
                                        BriefingSourceType.SAMPLE -> "Preview"
                                        BriefingSourceType.LIVE_WEB -> "Live Web"
                                        BriefingSourceType.URL -> "Static URL"
                                        BriefingSourceType.LOCAL_FILE -> "Local File"
                                    }
                                )
                            }
                        )
                    }
                }

                when (briefingSource) {
                    BriefingSourceType.SAMPLE -> {
                        Text(
                            "Shows the built-in setup preview until you point this screen at a live Claude artifact, self-hosted URL, or local file.",
                            color = LauncherColors.TextSecondary,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }

                    BriefingSourceType.LIVE_WEB -> {
                        OutlinedTextField(
                            value = briefingUrl,
                            onValueChange = { briefingUrl = it },
                            label = { Text("Briefing Web URL (Claude / Web App)") },
                            placeholder = { Text("https://claude.ai/artifacts/...") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            "Renders live with persistent cookies & DOM storage so you can sign in once on the Briefing screen. If company MDM requires Work Chrome, tap Work Chrome at the top of the Briefing panel.",
                            color = LauncherColors.TextSecondary,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }

                    BriefingSourceType.URL -> {
                        OutlinedTextField(
                            value = briefingUrl,
                            onValueChange = { briefingUrl = it },
                            label = { Text("Briefing URL (HTML, Markdown, or JSON)") },
                            placeholder = { Text("http://100.x.y.z:8080/briefing.html") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            BriefingAuthType.entries.forEach { auth ->
                                FilterChip(
                                    selected = briefingAuth == auth,
                                    onClick = { briefingAuth = auth },
                                    label = {
                                        Text(
                                            when (auth) {
                                                BriefingAuthType.NONE -> "No Auth"
                                                BriefingAuthType.BEARER -> "Bearer"
                                                BriefingAuthType.BASIC -> "Basic"
                                            }
                                        )
                                    }
                                )
                            }
                        }
                        if (briefingAuth == BriefingAuthType.BASIC) {
                            OutlinedTextField(
                                value = briefingUsername,
                                onValueChange = { briefingUsername = it },
                                label = { Text("Username") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        if (briefingAuth != BriefingAuthType.NONE) {
                            OutlinedTextField(
                                value = briefingSecretDraft,
                                onValueChange = { briefingSecretDraft = it },
                                label = {
                                    val hint = if (briefingAuth == BriefingAuthType.BEARER) "Bearer Token" else "Password"
                                    Text(if (uiState.hasSavedBriefingSecret) "$hint (saved in Keystore — leave blank to keep)" else hint)
                                },
                                visualTransformation = PasswordVisualTransformation(),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    BriefingSourceType.LOCAL_FILE -> {
                        OutlinedButton(onClick = onPickBriefingFile, modifier = Modifier.fillMaxWidth()) {
                            Text("Pick HTML / Markdown / JSON File")
                        }
                        if (prefs.briefingConfig.localFileUri.isNotBlank()) {
                            Text(
                                text = "Selected: ${prefs.briefingConfig.localFileUri}",
                                color = LauncherColors.TextSecondary,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                }

                if (briefingSource == BriefingSourceType.LIVE_WEB || briefingSource == BriefingSourceType.URL) {
                    Text(
                        text = "Open briefing in",
                        color = LauncherColors.TextPrimary,
                        style = MaterialTheme.typography.labelMedium
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        BriefingBrowserTarget.entries.forEach { target ->
                            FilterChip(
                                selected = briefingBrowser == target,
                                onClick = { briefingBrowser = target },
                                label = {
                                    Text(
                                        when (target) {
                                            BriefingBrowserTarget.WORK_CHROME -> "Work Chrome"
                                            BriefingBrowserTarget.CHROME -> "Chrome"
                                            BriefingBrowserTarget.BRAVE -> "Brave"
                                            BriefingBrowserTarget.SYSTEM_CHOOSER -> "Ask"
                                        }
                                    )
                                }
                            )
                        }
                    }
                    Text(
                        text = "Work Chrome targets your Work Profile Chrome session for Claude. External news links inside briefings continue opening in Brave.",
                        color = LauncherColors.TextSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                if (briefingSource == BriefingSourceType.URL || briefingSource == BriefingSourceType.LOCAL_FILE) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Allow JavaScript in HTML briefings",
                                color = LauncherColors.TextPrimary,
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Text(
                                text = "Needed for interactive HTML artifacts. File/content access stays disabled.",
                                color = LauncherColors.TextSecondary,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Switch(
                            checked = briefingAllowJs,
                            onCheckedChange = { briefingAllowJs = it }
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = {
                        viewModel.saveBriefingConfig(
                            config = BriefingConfig(
                                sourceType = briefingSource,
                                url = briefingUrl.trim(),
                                localFileUri = prefs.briefingConfig.localFileUri,
                                authType = briefingAuth,
                                basicUsername = briefingUsername.trim(),
                                allowHtmlJavaScript = briefingAllowJs,
                                browserTarget = briefingBrowser
                            ),
                            newSecret = briefingSecretDraft.ifEmpty { null },
                            clearSecret = briefingSource == BriefingSourceType.URL && briefingAuth == BriefingAuthType.NONE
                        )
                        briefingSecretDraft = ""
                    }) {
                        Text("Save & Refresh")
                    }
                }
            }

            // Unified Agent Island (Antigravity + Claude)
            SettingsSection("Agent Island (Antigravity + Claude)") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Show Agent Island",
                            color = LauncherColors.TextPrimary,
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            text = "Collapses to 0 dp when idle. Never mutes notifications.",
                            color = LauncherColors.TextSecondary,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Switch(
                        checked = islandEnabled,
                        onCheckedChange = { enabled ->
                            islandEnabled = enabled
                            viewModel.updateAgentIslandQuickConfig { it.copy(enabled = enabled) }
                        }
                    )
                }

                Text(
                    text = "Placement",
                    color = LauncherColors.TextSecondary,
                    style = MaterialTheme.typography.labelSmall
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        AgentIslandPlacement.BOTTOM_THUMB to "Bottom Thumb",
                        AgentIslandPlacement.TOP_CUTOUT to "Top Cutout",
                        AgentIslandPlacement.TOP_GLANCE to "Top Glance"
                    ).forEach { (placement, label) ->
                        FilterChip(
                            selected = islandPlacement == placement,
                            onClick = {
                                islandPlacement = placement
                                viewModel.updateAgentIslandQuickConfig { it.copy(placement = placement) }
                            },
                            label = { Text(label) }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Match Work / Home mode",
                            color = LauncherColors.TextPrimary,
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            text = "Needs-you alerts still break through.",
                            color = LauncherColors.TextSecondary,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Switch(
                        checked = islandMatchMode,
                        onCheckedChange = { matchMode ->
                            islandMatchMode = matchMode
                            viewModel.updateAgentIslandQuickConfig { it.copy(matchActiveMode = matchMode) }
                        }
                    )
                }

                HorizontalDivider(color = LauncherColors.GlassBorder)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Cloud & App Notifications (No extra device)",
                            color = LauncherColors.TextPrimary,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = if (uiState.hasNotificationAccess) {
                                "Connected (read-only). Listening for Antigravity Web, Claude Web & Claude app across Personal and Work profiles."
                            } else {
                                "Read-only. Enable site notifications in Chrome/Brave for antigravity.google & claude.ai, plus the Claude app. Never mutes or dismisses."
                            },
                            color = LauncherColors.TextSecondary,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Switch(
                        checked = islandNotifMirror,
                        onCheckedChange = { mirror ->
                            islandNotifMirror = mirror
                            viewModel.updateAgentIslandQuickConfig { it.copy(notificationMirrorEnabled = mirror) }
                        }
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onOpenNotificationSettings,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            if (uiState.hasNotificationAccess) "Notification Access ✓"
                            else "Enable Notification Access"
                        )
                    }
                    OutlinedButton(
                        onClick = { viewModel.previewAgentIsland() }
                    ) {
                        Text("Preview Island")
                    }
                }

                HorizontalDivider(color = LauncherColors.GlassBorder)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { showRelayAdvanced = !showRelayAdvanced }
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Hook Relay (Optional — Local CLI / Server)",
                            color = LauncherColors.TextPrimary,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = if (islandRelayUrl.isNotBlank()) {
                                islandRelayUrl
                            } else {
                                "Optional — only needed for local Claude Code / CLI hooks on a Mac or server"
                            },
                            color = LauncherColors.TextSecondary,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                    Icon(
                        imageVector = if (showRelayAdvanced) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                        contentDescription = null,
                        tint = LauncherColors.TextSecondary
                    )
                }

                if (showRelayAdvanced) {
                    Text(
                        text = "No Antigravity Play Store app required. Receives live status, approvals, and Next Steps from ~/.gemini/config/hooks.json & ~/.claude/settings.json via tools/agent-island/.",
                        color = LauncherColors.TextSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = islandRelayUrl,
                        onValueChange = { islandRelayUrl = it },
                        label = { Text("Relay URL (e.g. https://island.tailnet.ts.net)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = islandAgyWebUrl,
                        onValueChange = { islandAgyWebUrl = it },
                        label = { Text("Antigravity Web URL (opens in Brave)") },
                        placeholder = { Text("https://antigravity.google or Tailscale URL") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Send Bearer token (Keystore AES/GCM)",
                            color = LauncherColors.TextPrimary,
                            style = MaterialTheme.typography.bodySmall
                        )
                        Switch(
                            checked = islandUseBearer,
                            onCheckedChange = { islandUseBearer = it }
                        )
                    }
                    if (islandUseBearer) {
                        OutlinedTextField(
                            value = islandSecretDraft,
                            onValueChange = { islandSecretDraft = it },
                            label = {
                                Text(
                                    if (uiState.hasSavedAgentRelaySecret) {
                                        "Relay Bearer Token (saved in Keystore — leave blank to keep)"
                                    } else {
                                        "Relay Bearer Token"
                                    }
                                )
                            },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (!uiState.agentRelayError.isNullOrBlank()) {
                        Text(
                            text = "Last relay error: ${uiState.agentRelayError}",
                            color = LauncherColors.WarningText,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = {
                            viewModel.saveAgentIslandConfig(
                                config = AgentIslandConfig(
                                    enabled = islandEnabled,
                                    placement = islandPlacement,
                                    matchActiveMode = islandMatchMode,
                                    notificationMirrorEnabled = islandNotifMirror,
                                    relayUrl = islandRelayUrl.trim(),
                                    useRelayBearerAuth = islandUseBearer,
                                    antigravityWebUrl = islandAgyWebUrl.trim()
                                ),
                                newSecret = islandSecretDraft.ifEmpty { null },
                                clearSecret = !islandUseBearer
                            )
                            islandSecretDraft = ""
                        }) {
                            Text("Save & Test")
                        }
                        if (uiState.hasSavedAgentRelaySecret) {
                            OutlinedButton(onClick = {
                                viewModel.saveAgentIslandConfig(
                                    config = AgentIslandConfig(
                                        enabled = islandEnabled,
                                        placement = islandPlacement,
                                        matchActiveMode = islandMatchMode,
                                        notificationMirrorEnabled = islandNotifMirror,
                                        relayUrl = islandRelayUrl.trim(),
                                        useRelayBearerAuth = islandUseBearer,
                                        antigravityWebUrl = islandAgyWebUrl.trim()
                                    ),
                                    newSecret = null,
                                    clearSecret = true
                                )
                            }) {
                                Text("Clear Token")
                            }
                        }
                    }
                }
            }

            // S26 Ultra Edge Panel Safe Zone
            SettingsSection("Samsung S26 Ultra Ergonomics") {
                Text(
                    text = "Right-edge safe zone for Samsung Edge Panel: ${prefs.edgeSafeZoneDp} dp",
                    color = LauncherColors.TextPrimary,
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = "Horizontal launcher swipes never capture touches inside this right-edge strip, so Samsung Edge Panel split-screen and S Pen Air Command stay unaffected.",
                    color = LauncherColors.TextSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
                Slider(
                    value = prefs.edgeSafeZoneDp.toFloat(),
                    onValueChange = { viewModel.updateEdgeSafeZone(it.toInt()) },
                    valueRange = 16f..56f
                )
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }

    // Add App to Page dialog
    addAppTarget?.let { target ->
        val filtered = uiState.installedApps.filter {
            val q = appPickerQuery.trim().lowercase()
            q.isEmpty() || it.label.lowercase().contains(q) || it.packageName.lowercase().contains(q)
        }
        AlertDialog(
            onDismissRequest = { addAppTarget = null; appPickerQuery = "" },
            containerColor = LauncherColors.SurfaceModal,
            title = { Text("Add app to ${target.name.lowercase()}", color = LauncherColors.TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = appPickerQuery,
                        onValueChange = { appPickerQuery = it },
                        placeholder = { Text("Filter apps…") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Column(
                        modifier = Modifier
                            .height(280.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        filtered.forEach { app ->
                            val isWork = viewModel.isWorkApp(app)
                            val bmp = produceState<ImageBitmap?>(null, app.key.serialized()) {
                                value = withContext(Dispatchers.IO) { viewModel.appRepository.loadIcon(app.key) }
                            }.value
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        viewModel.addItemToPage(target, PinnedItem.AppSlot(app.key.serialized()))
                                        if (target == TargetPage.WORK && !app.isWorkProfile) {
                                            viewModel.setAppCategoryOverride(app.key, AppCategory.WORK)
                                        }
                                        addAppTarget = null
                                        appPickerQuery = ""
                                    }
                                    .padding(horizontal = 8.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                if (bmp != null) {
                                    Image(bitmap = bmp, contentDescription = app.label, modifier = Modifier.size(34.dp))
                                } else {
                                    FallbackGlyph(app.label, LauncherColors.FallbackTileBg, 34.dp)
                                }
                                Text(
                                    text = app.label,
                                    color = LauncherColors.TextPrimary,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f)
                                )
                                if (isWork) {
                                    Text("Work", color = LauncherColors.WorkAccent, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { addAppTarget = null; appPickerQuery = "" }) { Text("Close") }
            }
        )
    }

    // Manage Excluded Apps dialog
    if (showManageExcluded) {
        AlertDialog(
            onDismissRequest = { showManageExcluded = false },
            containerColor = LauncherColors.SurfaceModal,
            title = { Text("Exclude from Search Suggestions", color = LauncherColors.TextPrimary) },
            text = {
                Column(
                    modifier = Modifier
                        .height(320.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    uiState.installedApps.forEach { app ->
                        val excluded = prefs.excludedFromSuggestions.contains(app.packageName) ||
                            prefs.excludedFromSuggestions.contains(app.key.serialized())
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { viewModel.toggleExcludedFromSuggestions(app.packageName) }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(checked = excluded, onCheckedChange = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Column {
                                Text(app.label, color = LauncherColors.TextPrimary, style = MaterialTheme.typography.bodyMedium)
                                Text(app.packageName, color = LauncherColors.TextSecondary, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showManageExcluded = false }) { Text("Done") }
            }
        )
    }
}

@Composable
private fun SettingsSection(
    title: String,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(Color(0xFF141923))
            .border(0.75.dp, LauncherColors.GlassBorder, RoundedCornerShape(22.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = title,
            color = LauncherColors.WorkAccent,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold
        )
        content()
    }
}

@Composable
private fun WallpaperPreviewCard(
    label: String,
    bitmap: ImageBitmap?,
    defaultColors: List<androidx.compose.ui.graphics.Color>,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .height(92.dp)
            .clip(RoundedCornerShape(14.dp))
            .border(0.75.dp, LauncherColors.GlassBorder, RoundedCornerShape(14.dp))
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = "$label wallpaper preview",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(LauncherColors.WallpaperScrimBottom)
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(defaultColors))
            )
        }
        Text(
            text = if (bitmap != null) "$label · Custom" else "$label · System",
            color = LauncherColors.TextPrimary,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(8.dp)
        )
    }
}
