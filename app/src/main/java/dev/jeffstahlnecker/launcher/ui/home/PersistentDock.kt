package dev.jeffstahlnecker.launcher.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import dev.jeffstahlnecker.launcher.data.apps.AppRepository
import dev.jeffstahlnecker.launcher.domain.model.InstalledApp
import dev.jeffstahlnecker.launcher.domain.model.PinnedItem
import dev.jeffstahlnecker.launcher.ui.theme.LauncherColors

@Composable
fun PersistentDock(
    dockItems: List<PinnedItem>,
    appsByKey: Map<String, InstalledApp>,
    appRepository: AppRepository,
    isWorkProfilePaused: Boolean,
    onItemClick: (PinnedItem) -> Unit,
    onItemLongClick: (Int, PinnedItem) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(LauncherColors.GlassDark)
            .border(1.dp, LauncherColors.GlassBorder, RoundedCornerShape(24.dp))
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        dockItems.forEachIndexed { index, item ->
            PinnedIconTile(
                item = item,
                appsByKey = appsByKey,
                appRepository = appRepository,
                isWorkProfilePaused = isWorkProfilePaused,
                iconSize = 50.dp,
                showLabel = true,
                onClick = { onItemClick(item) },
                onLongClick = { onItemLongClick(index, item) }
            )
        }
    }
}
