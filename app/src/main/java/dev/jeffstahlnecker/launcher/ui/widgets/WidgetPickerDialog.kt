package dev.jeffstahlnecker.launcher.ui.widgets

import android.appwidget.AppWidgetProviderInfo
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.jeffstahlnecker.launcher.ui.theme.LauncherColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class WidgetSlotTarget(val title: String) {
    CALENDAR("Widget Slot 1 (Calendar / Any)"),
    WEATHER("Widget Slot 2 (Weather / Any)")
}

private data class WidgetEntry(
    val info: AppWidgetProviderInfo,
    val label: String,
    val appLabel: String,
    val spanLabel: String,
    val priority: Int
)

@Composable
fun WidgetPickerDialog(
    target: WidgetSlotTarget,
    providers: List<AppWidgetProviderInfo>,
    widgetHostController: WidgetHostController,
    onPick: (AppWidgetProviderInfo) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val pm = context.packageManager
    var query by remember { mutableStateOf("") }

    val entries = remember(providers, target) {
        providers.map { info ->
            val label = runCatching { info.loadLabel(pm) }.getOrDefault(info.provider.shortClassName)
            val pkg = info.provider.packageName
            val appLabel = runCatching {
                pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
            }.getOrDefault(pkg)
            val priority = when (target) {
                WidgetSlotTarget.CALENDAR -> when {
                    pkg.contains("daely", ignoreCase = true) ||
                        label.contains("daely", ignoreCase = true) ||
                        label.contains("dæly", ignoreCase = true) -> 0

                    label.contains("calendar", ignoreCase = true) ||
                        pkg.contains("calendar", ignoreCase = true) ||
                        appLabel.contains("calendar", ignoreCase = true) -> 1

                    else -> 2
                }

                WidgetSlotTarget.WEATHER -> when {
                    label.contains("weather", ignoreCase = true) ||
                        pkg.contains("weather", ignoreCase = true) ||
                        appLabel.contains("weather", ignoreCase = true) -> 0

                    else -> 1
                }
            }
            WidgetEntry(
                info = info,
                label = label,
                appLabel = appLabel,
                spanLabel = widgetHostController.widgetGridSpanLabel(info),
                priority = priority
            )
        }.sortedWith(
            compareBy<WidgetEntry> { it.priority }
                .thenBy { it.appLabel.lowercase() }
                .thenBy { it.label.lowercase() }
        )
    }

    val filtered = remember(entries, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) entries
        else entries.filter { entry ->
            entry.label.lowercase().contains(q) ||
                entry.appLabel.lowercase().contains(q) ||
                entry.info.provider.packageName.lowercase().contains(q)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xA605080E))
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
                .heightIn(max = 680.dp)
                .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                .background(LauncherColors.SurfaceModal)
                .border(
                    width = 1.dp,
                    color = LauncherColors.GlassBorder,
                    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
                )
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 18.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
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
                        text = target.title,
                        color = LauncherColors.TextPrimary,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Pick any widget — long-press it later to swap, resize, or clear.",
                        color = LauncherColors.TextSecondary,
                        style = MaterialTheme.typography.labelSmall
                    )
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Close",
                        tint = LauncherColors.TextSecondary
                    )
                }
            }

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                placeholder = { Text("Search any widget…") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Outlined.Close, contentDescription = "Clear")
                        }
                    }
                },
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

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filtered, key = { it.info.provider.flattenToString() }) { entry ->
                    val isRecommended = entry.priority == 0
                    val previewBitmap = produceState<ImageBitmap?>(
                        initialValue = null,
                        key1 = entry.info.provider.flattenToString()
                    ) {
                        value = withContext(Dispatchers.IO) {
                            widgetHostController.loadWidgetPreview(entry.info)
                        }
                    }.value
                    val appIcon = produceState<ImageBitmap?>(
                        initialValue = null,
                        key1 = entry.info.provider.packageName
                    ) {
                        value = withContext(Dispatchers.IO) {
                            widgetHostController.loadAppLabelAndIcon(entry.info.provider.packageName).second
                        }
                    }.value

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(
                                if (isRecommended) LauncherColors.WorkAccent.copy(alpha = 0.12f)
                                else LauncherColors.SurfaceCard
                            )
                            .border(
                                width = 1.dp,
                                color = if (isRecommended) LauncherColors.WorkAccent.copy(alpha = 0.35f)
                                else LauncherColors.GlassBorder,
                                shape = RoundedCornerShape(18.dp)
                            )
                            .clickable { onPick(entry.info) }
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (appIcon != null) {
                                Image(
                                    bitmap = appIcon,
                                    contentDescription = null,
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(RoundedCornerShape(7.dp))
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Outlined.Widgets,
                                    contentDescription = null,
                                    tint = LauncherColors.TextSecondary,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = entry.label,
                                    color = LauncherColors.TextPrimary,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = entry.appLabel,
                                    color = LauncherColors.TextSecondary,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (isRecommended) {
                                Text(
                                    text = "Match",
                                    color = LauncherColors.WorkAccent,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(LauncherColors.WorkAccent.copy(alpha = 0.16f))
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                            Text(
                                text = entry.spanLabel,
                                color = LauncherColors.TextSecondary,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color.White.copy(alpha = 0.08f))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        if (previewBitmap != null) {
                            HorizontalDivider(color = Color.White.copy(alpha = 0.06f))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 56.dp, max = 112.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color.Black.copy(alpha = 0.25f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Image(
                                    bitmap = previewBitmap,
                                    contentDescription = entry.label,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(6.dp)
                                )
                            }
                        }
                    }
                }
                if (filtered.isEmpty()) {
                    item(key = "empty_widgets") {
                        Text(
                            text = "No widgets match \"$query\"",
                            color = LauncherColors.TextSecondary,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(vertical = 24.dp)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(2.dp))
        }
    }
}
