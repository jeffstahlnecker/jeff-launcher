package dev.jeffstahlnecker.launcher.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.jeffstahlnecker.launcher.data.apps.AppRepository
import dev.jeffstahlnecker.launcher.domain.model.InstalledApp
import dev.jeffstahlnecker.launcher.domain.model.PinnedItem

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
    // Frameless One UI-style dock icons directly over the wallpaper.
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        dockItems.forEachIndexed { index, item ->
            PinnedIconTile(
                item = item,
                appsByKey = appsByKey,
                appRepository = appRepository,
                isWorkProfilePaused = isWorkProfilePaused,
                iconSize = 56.dp,
                showLabel = false,
                onClick = { onItemClick(item) },
                onLongClick = { onItemLongClick(index, item) }
            )
        }
    }
}
