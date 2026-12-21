package dev.jeffstahlnecker.launcher.ui.widgets

import android.appwidget.AppWidgetProviderInfo
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.jeffstahlnecker.launcher.ui.theme.LauncherColors

enum class WidgetSlotTarget(val title: String) {
    CALENDAR("Home Calendar Widget (Dæly)"),
    WEATHER("Weather Widget")
}

@Composable
fun WidgetPickerDialog(
    target: WidgetSlotTarget,
    providers: List<AppWidgetProviderInfo>,
    onPick: (AppWidgetProviderInfo) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val pm = context.packageManager
    var query by remember { mutableStateOf("") }

    val labeled = remember(providers, target) {
        providers.map { info ->
            val label = runCatching { info.loadLabel(pm) }.getOrDefault(info.provider.className)
            val pkg = info.provider.packageName
            val priority = when (target) {
                WidgetSlotTarget.CALENDAR -> when {
                    pkg.contains("daely", ignoreCase = true) || label.contains("daely", ignoreCase = true) || label.contains("dæly", ignoreCase = true) -> 0
                    label.contains("calendar", ignoreCase = true) || pkg.contains("calendar", ignoreCase = true) -> 1
                    else -> 2
                }

                WidgetSlotTarget.WEATHER -> when {
                    label.contains("weather", ignoreCase = true) || pkg.contains("weather", ignoreCase = true) -> 0
                    else -> 1
                }
            }
            Triple(info, label, priority)
        }.sortedWith(compareBy<Triple<AppWidgetProviderInfo, String, Int>> { it.third }.thenBy { it.second.lowercase() })
    }

    val filtered = remember(labeled, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) labeled
        else labeled.filter { (info, label, _) ->
            label.lowercase().contains(q) || info.provider.packageName.lowercase().contains(q)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = LauncherColors.SurfaceModal,
        title = {
            Text(
                text = "Pick ${target.title}",
                color = LauncherColors.TextPrimary,
                style = MaterialTheme.typography.titleMedium
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = { Text("Search widgets (e.g. Dæly, Weather)") }
                )
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(filtered, key = { it.first.provider.flattenToString() }) { (info, label, priority) ->
                        val isRecommended = priority == 0
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (isRecommended) LauncherColors.WorkAccent.copy(alpha = 0.16f)
                                    else LauncherColors.SurfaceCard
                                )
                                .clickable { onPick(info) }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = label,
                                    color = LauncherColors.TextPrimary,
                                    fontWeight = if (isRecommended) FontWeight.SemiBold else FontWeight.Medium,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Text(
                                    text = info.provider.packageName,
                                    color = LauncherColors.TextSecondary,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                            if (isRecommended) {
                                Text(
                                    text = "Match",
                                    color = LauncherColors.WorkAccent,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
