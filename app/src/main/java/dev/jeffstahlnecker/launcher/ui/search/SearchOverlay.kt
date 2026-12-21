package dev.jeffstahlnecker.launcher.ui.search

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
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
            .background(Color(0xF00B1018))
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .imePadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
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
                    shape = RoundedCornerShape(16.dp),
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
                    Text("Close")
                }
            }

            if (query.isBlank() && suggested.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Suggested",
                        color = LauncherColors.TextSecondary,
                        style = MaterialTheme.typography.labelMedium
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(suggested, key = { "sug_${it.key.serialized()}" }) { app ->
                            val bmp = produceState<ImageBitmap?>(null, app.key.serialized()) {
                                value = withContext(Dispatchers.IO) { viewModel.appRepository.loadIcon(app.key) }
                            }.value
                            Column(
                                modifier = Modifier
                                    .width(68.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(LauncherColors.SurfaceCard)
                                    .combinedClickable(
                                        onClick = {
                                            keyboard?.hide()
                                            viewModel.launchApp(app.key)
                                            onDismiss()
                                        },
                                        onLongClick = { actionApp = app }
                                    )
                                    .padding(8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                if (bmp != null) {
                                    Image(bmp, contentDescription = app.label, modifier = Modifier.size(40.dp))
                                } else {
                                    FallbackGlyph(app.label, LauncherColors.WorkAccent, 40.dp)
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = app.label,
                                    color = LauncherColors.TextPrimary,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            Text(
                text = if (query.isBlank()) "All Apps" else "Results (${results.size})",
                color = LauncherColors.TextSecondary,
                style = MaterialTheme.typography.labelMedium
            )

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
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
                            .clip(RoundedCornerShape(12.dp))
                            .combinedClickable(
                                onClick = {
                                    keyboard?.hide()
                                    viewModel.launchApp(app.key)
                                    onDismiss()
                                },
                                onLongClick = { actionApp = app }
                            )
                            .padding(horizontal = 8.dp, vertical = 8.dp)
                            .alpha(if (paused) 0.5f else 1f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (bmp != null) {
                            Image(bmp, contentDescription = app.label, modifier = Modifier.size(42.dp))
                        } else {
                            FallbackGlyph(app.label, Color(0xFF475569), 42.dp)
                        }
                        Spacer(modifier = Modifier.width(12.dp))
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
                        if (AppSearchEngine.isExcluded(app, excludedSet)) {
                            Text(
                                text = "Hidden from suggestions",
                                color = LauncherColors.TextSecondary,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier
                                    .border(1.dp, LauncherColors.GlassBorder, RoundedCornerShape(999.dp))
                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    actionApp?.let { app ->
        val isExcluded = AppSearchEngine.isExcluded(app, excludedSet)
        val currentlyWork = viewModel.isWorkApp(app)
        AlertDialog(
            onDismissRequest = { actionApp = null },
            containerColor = LauncherColors.SurfaceModal,
            title = { Text(app.label, color = LauncherColors.TextPrimary) },
            text = {
                Column {
                    TextButton(onClick = {
                        viewModel.toggleExcludedFromSuggestions(app.packageName)
                        actionApp = null
                    }) {
                        Text(if (isExcluded) "Include in search suggestions" else "Exclude from search suggestions")
                    }
                    TextButton(onClick = {
                        viewModel.setAppCategoryOverride(app.key, if (currentlyWork) AppCategory.HOME else AppCategory.WORK)
                        actionApp = null
                    }) {
                        Text(if (currentlyWork) "Tag as Home app" else "Tag as Work app")
                    }
                    TextButton(onClick = {
                        viewModel.addItemToPage(TargetPage.WORK, PinnedItem.AppSlot(app.key.serialized()))
                        actionApp = null
                    }) { Text("Pin to Work page") }
                    TextButton(onClick = {
                        viewModel.addItemToPage(TargetPage.HOME, PinnedItem.AppSlot(app.key.serialized()))
                        actionApp = null
                    }) { Text("Pin to Home page") }
                    TextButton(onClick = {
                        viewModel.addItemToPage(TargetPage.DOCK, PinnedItem.AppSlot(app.key.serialized()))
                        actionApp = null
                    }) { Text("Pin to Dock") }
                    TextButton(onClick = {
                        viewModel.openAppInfo(app.key)
                        actionApp = null
                    }) { Text("App info") }
                }
            },
            confirmButton = {
                TextButton(onClick = { actionApp = null }) { Text("Close") }
            }
        )
    }
}
