package dev.jeffstahlnecker.launcher.ui.home

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.jeffstahlnecker.launcher.data.apps.AppRepository
import dev.jeffstahlnecker.launcher.domain.model.InstalledApp
import dev.jeffstahlnecker.launcher.domain.model.PinnedItem
import dev.jeffstahlnecker.launcher.ui.theme.LauncherColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun AppGridPage(
    title: String,
    items: List<PinnedItem>,
    appsByKey: Map<String, InstalledApp>,
    appRepository: AppRepository,
    isWorkProfilePaused: Boolean,
    onItemClick: (PinnedItem) -> Unit,
    onItemLongClick: (Int, PinnedItem) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp)
    ) {
        Text(
            text = title,
            color = LauncherColors.TextSecondary,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(start = 6.dp, bottom = 8.dp)
        )

        if (items.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "No apps pinned yet.\nOpen Settings → Pages & Shortcuts to add apps.",
                    color = LauncherColors.TextSecondary,
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center
                )
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(4),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(top = 4.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                itemsIndexed(
                    items = items,
                    key = { index, item ->
                        when (item) {
                            is PinnedItem.AppSlot -> "app_${item.appKey}_$index"
                            is PinnedItem.ShortcutSlot -> "sc_${item.id}_$index"
                        }
                    }
                ) { index, item ->
                    PinnedIconTile(
                        item = item,
                        appsByKey = appsByKey,
                        appRepository = appRepository,
                        isWorkProfilePaused = isWorkProfilePaused,
                        iconSize = 54.dp,
                        showLabel = true,
                        onClick = { onItemClick(item) },
                        onLongClick = { onItemLongClick(index, item) }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PinnedIconTile(
    item: PinnedItem,
    appsByKey: Map<String, InstalledApp>,
    appRepository: AppRepository,
    isWorkProfilePaused: Boolean,
    iconSize: Dp,
    showLabel: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    when (item) {
        is PinnedItem.AppSlot -> {
            val app = appsByKey[item.appKey]
            val dimmed = app?.isWorkProfile == true && isWorkProfilePaused
            val iconBitmap = produceState<ImageBitmap?>(initialValue = null, key1 = item.appKey) {
                value = app?.let {
                    withContext(Dispatchers.IO) {
                        appRepository.loadIcon(it.key)
                    }
                }
            }.value

            Column(
                modifier = modifier
                    .clip(RoundedCornerShape(16.dp))
                    .combinedClickable(onClick = onClick, onLongClick = onLongClick)
                    .padding(vertical = 4.dp, horizontal = 2.dp)
                    .alpha(if (dimmed) 0.45f else 1f),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (iconBitmap != null) {
                    Image(
                        bitmap = iconBitmap,
                        contentDescription = app?.label,
                        modifier = Modifier.size(iconSize)
                    )
                } else {
                    FallbackGlyph(
                        label = app?.label ?: "?",
                        accent = Color(0xFF475569),
                        size = iconSize
                    )
                }
                if (showLabel) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = app?.label ?: "Missing",
                        color = LauncherColors.TextPrimary,
                        style = MaterialTheme.typography.labelSmall.copy(
                            shadow = Shadow(
                                color = Color(0x99000000),
                                offset = Offset(0f, 1f),
                                blurRadius = 4f
                            )
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        is PinnedItem.ShortcutSlot -> {
            val needsSetup = item.url.isBlank()
            Column(
                modifier = modifier
                    .clip(RoundedCornerShape(16.dp))
                    .combinedClickable(onClick = onClick, onLongClick = onLongClick)
                    .padding(vertical = 4.dp, horizontal = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(iconSize)
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    Color(item.accentColorHex),
                                    Color(item.accentColorHex).copy(alpha = 0.72f)
                                )
                            )
                        )
                        .border(1.dp, Color(0x44FFFFFF), RoundedCornerShape(16.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Language,
                        contentDescription = item.label,
                        tint = Color.White,
                        modifier = Modifier.size(iconSize * 0.52f)
                    )
                }
                if (showLabel) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (needsSetup) "${item.label}*" else item.label,
                        color = LauncherColors.TextPrimary,
                        style = MaterialTheme.typography.labelSmall.copy(
                            shadow = Shadow(
                                color = Color(0x99000000),
                                offset = Offset(0f, 1f),
                                blurRadius = 4f
                            )
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
fun FallbackGlyph(label: String, accent: Color, size: Dp) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(16.dp))
            .background(accent),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label.take(1).uppercase(),
            color = Color.White,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
    }
}
