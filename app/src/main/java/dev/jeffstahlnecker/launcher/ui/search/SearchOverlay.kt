package dev.jeffstahlnecker.launcher.ui.search

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Label
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.jeffstahlnecker.launcher.domain.model.AppCategory
import dev.jeffstahlnecker.launcher.domain.model.InstalledApp
import dev.jeffstahlnecker.launcher.domain.model.PinnedItem
import dev.jeffstahlnecker.launcher.domain.search.AppSearchEngine
import dev.jeffstahlnecker.launcher.ui.LauncherUiState
import dev.jeffstahlnecker.launcher.ui.LauncherViewModel
import dev.jeffstahlnecker.launcher.ui.TargetPage
import dev.jeffstahlnecker.launcher.ui.home.FallbackGlyph
import dev.jeffstahlnecker.launcher.ui.theme.LauncherColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SearchOverlay(
    uiState: LauncherUiState,
    viewModel: LauncherViewModel,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    var query by remember { mutableStateOf("") }
    var actionApp by remember { mutableStateOf<InstalledApp?>(null) }
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val haptics = LocalHapticFeedback.current

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
        keyboard?.show()
    }

    val excludedSet = uiState.prefs.excludedFromSuggestions
    val suggested = remember(uiState.installedApps, uiState.prefs.appLaunchCounts, uiState.prefs.appLastLaunchMs, excludedSet) {
        AppSearchEngine.suggestedApps(
            allApps = uiState.installedApps,
            launchCounts = uiState.prefs.appLaunchCounts,
            lastLaunchMs = uiState.prefs.appLastLaunchMs,
            excludedSet = excludedSet,
            limit = 5
        )
    }

    val results = remember(query, uiState.installedApps, uiState.prefs.appLaunchCounts, excludedSet) {
        AppSearchEngine.searchApps(
            query = query,
            allApps = uiState.installedApps,
            launchCounts = uiState.prefs.appLaunchCounts,
            excludedSet = excludedSet
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(LauncherColors.SearchScrim)
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .imePadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(focusRequester),
                    singleLine = true,
                    placeholder = { Text("Search apps…") },
                    leadingIcon = {
                        Icon(Icons.Outlined.Search, contentDescription = null)
                    },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(Icons.Outlined.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(
                        onGo = {
                            results.firstOrNull()?.let { top ->
                                keyboard?.hide()
                                viewModel.launchApp(top.key)
                                onDismiss()
                            }
                        }
                    ),
                    shape = RoundedCornerShape(999.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = LauncherColors.SurfaceCard,
                        unfocusedContainerColor = LauncherColors.SurfaceCard,
                        focusedBorderColor = LauncherColors.WorkAccent,
                        unfocusedBorderColor = LauncherColors.GlassBorder,
                        focusedTextColor = LauncherColors.TextPrimary,
                        unfocusedTextColor = LauncherColors.TextPrimary
                    )
                )
                TextButton(onClick = {
                    keyboard?.hide()
                    onDismiss()
                }) {
                    Text("Close", color = LauncherColors.TextSecondary)
                }
            }

            if (query.isBlank() && suggested.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Suggested",
                        color = LauncherColors.TextSecondary,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        items(suggested, key = { "sug_${it.key.serialized()}" }) { app ->
                            val bmp = produceState<ImageBitmap?>(null, app.key.serialized()) {
                                value = withContext(Dispatchers.IO) { viewModel.appRepository.loadIcon(app.key) }
                            }.value
                            // Frameless icon tiles directly over the frosted search backdrop.
                            Column(
                                modifier = Modifier
                                    .width(62.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .combinedClickable(
                                        onClick = {
                                            keyboard?.hide()
                                            viewModel.launchApp(app.key)
                                            onDismiss()
                                        },
                                        onLongClick = {
                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                            actionApp = app
                                        }
                                    )
                                    .padding(vertical = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                if (bmp != null) {
                                    Image(bmp, contentDescription = app.label, modifier = Modifier.size(48.dp))
                                } else {
                                    FallbackGlyph(app.label, LauncherColors.WorkAccent, 48.dp)
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = app.label,
                                    color = LauncherColors.TextPrimary,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }

            Text(
                text = if (query.isBlank()) "All Apps" else "Results (${results.size})",
                color = LauncherColors.TextSecondary,
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.padding(horizontal = 4.dp)
            )

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                items(results, key = { it.key.serialized() }) { app ->
                    val paused = app.isWorkProfile && uiState.isWorkProfilePaused
                    val isWork = viewModel.isWorkApp(app)
                    val bmp = produceState<ImageBitmap?>(null, app.key.serialized()) {
                        value = withContext(Dispatchers.IO) { viewModel.appRepository.loadIcon(app.key) }
                    }.value

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .combinedClickable(
                                onClick = {
                                    keyboard?.hide()
                                    viewModel.launchApp(app.key)
                                    onDismiss()
                                },
                                onLongClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    actionApp = app
                                }
                            )
                            .padding(horizontal = 8.dp, vertical = 9.dp)
                            .alpha(if (paused) 0.5f else 1f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (bmp != null) {
                            Image(bmp, contentDescription = app.label, modifier = Modifier.size(46.dp))
                        } else {
                            FallbackGlyph(app.label, LauncherColors.FallbackTileBg, 46.dp)
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = app.label,
                                color = LauncherColors.TextPrimary,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (isWork) {
                                Text(
                                    text = if (paused) "Work (paused)" else "Work",
                                    color = LauncherColors.WorkAccent,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    }
                }
                if (query.isNotBlank() && results.isEmpty()) {
                    item(key = "empty_search_state") {
                        Text(
                            text = "No installed apps match \"$query\"",
                            color = LauncherColors.TextSecondary,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 18.dp)
                        )
                    }
                }
            }
        }

        actionApp?.let { app ->
            val isExcluded = AppSearchEngine.isExcluded(app, excludedSet)
            val currentlyWork = viewModel.isWorkApp(app)
            val bmp = produceState<ImageBitmap?>(null, app.key.serialized()) {
                value = withContext(Dispatchers.IO) { viewModel.appRepository.loadIcon(app.key) }
            }.value
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x9905080E))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { actionApp = null }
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
                    verticalArrangement = Arrangement.spacedBy(2.dp)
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
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (bmp != null) {
                            Image(bmp, contentDescription = null, modifier = Modifier.size(38.dp))
                        } else {
                            FallbackGlyph(app.label, LauncherColors.FallbackTileBg, 38.dp)
                        }
                        Text(
                            text = app.label,
                            color = LauncherColors.TextPrimary,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { actionApp = null }, modifier = Modifier.size(30.dp)) {
                            Icon(Icons.Outlined.Close, contentDescription = "Close", tint = LauncherColors.TextSecondary)
                        }
                    }
                    HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                    SearchActionRow(Icons.Outlined.PushPin, "Pin to Work page") {
                        viewModel.addItemToPage(TargetPage.WORK, PinnedItem.AppSlot(app.key.serialized()))
                        actionApp = null
                    }
                    SearchActionRow(Icons.Outlined.PushPin, "Pin to Home page") {
                        viewModel.addItemToPage(TargetPage.HOME, PinnedItem.AppSlot(app.key.serialized()))
                        actionApp = null
                    }
                    SearchActionRow(Icons.Outlined.PushPin, "Pin to Dock") {
                        viewModel.addItemToPage(TargetPage.DOCK, PinnedItem.AppSlot(app.key.serialized()))
                        actionApp = null
                    }
                    SearchActionRow(
                        Icons.AutoMirrored.Outlined.Label,
                        if (currentlyWork) "Tag as Home app" else "Tag as Work app"
                    ) {
                        viewModel.setAppCategoryOverride(app.key, if (currentlyWork) AppCategory.HOME else AppCategory.WORK)
                        actionApp = null
                    }
                    SearchActionRow(
                        Icons.Outlined.VisibilityOff,
                        if (isExcluded) "Include in search suggestions" else "Exclude from search suggestions"
                    ) {
                        viewModel.toggleExcludedFromSuggestions(app.packageName)
                        actionApp = null
                    }
                    SearchActionRow(Icons.Outlined.Info, "App info") {
                        viewModel.openAppInfo(app.key)
                        actionApp = null
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchActionRow(icon: ImageVector, label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Icon(icon, contentDescription = null, tint = LauncherColors.TextPrimary.copy(alpha = 0.9f), modifier = Modifier.size(20.dp))
        Text(text = label, color = LauncherColors.TextPrimary, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
    }
}
