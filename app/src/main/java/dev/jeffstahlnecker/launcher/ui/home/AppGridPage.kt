package dev.jeffstahlnecker.launcher.ui.home

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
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
    isEditMode: Boolean = false,
    onMoveItem: (fromIndex: Int, toIndex: Int) -> Unit = { _, _ -> },
    onQuickRemoveItem: (Int) -> Unit = {},
    onItemClick: (PinnedItem) -> Unit,
    onItemLongClick: (Int, PinnedItem) -> Unit,
    onMissingAppClick: (Int) -> Unit = {},
    gridState: LazyGridState = rememberLazyGridState(),
    topPadding: Dp = 0.dp,
    bottomPadding: Dp = 0.dp,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    val currentItems by rememberUpdatedState(items)
    val currentOnMove by rememberUpdatedState(onMoveItem)

    var draggingIndex by remember { mutableStateOf<Int?>(null) }
    var dragOffset by remember { mutableStateOf(Offset.Zero) }

    val labelShadow = Shadow(
        color = LauncherColors.TextShadow,
        offset = Offset(0f, 1.5f),
        blurRadius = 6f
    )

    if (items.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .padding(start = 28.dp, end = 28.dp, top = topPadding, bottom = bottomPadding),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = title,
                    color = LauncherColors.TextPrimary,
                    style = MaterialTheme.typography.titleSmall.copy(shadow = labelShadow),
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Long-press or open Settings to pin apps.",
                    color = LauncherColors.TextSecondary,
                    style = MaterialTheme.typography.bodySmall.copy(shadow = labelShadow),
                    textAlign = TextAlign.Center
                )
            }
        }
    } else {
        // Bottom-weighted grid keeps fixed manual muscle-memory order inside thumb reach on S26 Ultra.
        LazyVerticalGrid(
            state = gridState,
            columns = GridCells.Fixed(4),
            userScrollEnabled = !isEditMode,
            modifier = modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp)
                .then(
                    if (isEditMode) {
                        Modifier.pointerInput(isEditMode) {
                            detectDragGestures(
                                onDragStart = { startOffset ->
                                    val hit = gridState.layoutInfo.visibleItemsInfo.firstOrNull { info ->
                                        info.index in currentItems.indices &&
                                            startOffset.x >= info.offset.x &&
                                            startOffset.x <= info.offset.x + info.size.width &&
                                            startOffset.y >= info.offset.y &&
                                            startOffset.y <= info.offset.y + info.size.height
                                    }
                                    if (hit != null) {
                                        draggingIndex = hit.index
                                        dragOffset = Offset.Zero
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    }
                                },
                                onDrag = { change, dragAmount ->
                                    val fromIdx = draggingIndex ?: return@detectDragGestures
                                    change.consume()
                                    dragOffset += dragAmount
                                    val visible = gridState.layoutInfo.visibleItemsInfo
                                    val fromInfo = visible.firstOrNull { it.index == fromIdx } ?: return@detectDragGestures
                                    val centerX = fromInfo.offset.x + fromInfo.size.width / 2f + dragOffset.x
                                    val centerY = fromInfo.offset.y + fromInfo.size.height / 2f + dragOffset.y
                                    val target = visible.firstOrNull { info ->
                                        info.index in currentItems.indices &&
                                            info.index != fromIdx &&
                                            centerX >= info.offset.x &&
                                            centerX <= info.offset.x + info.size.width &&
                                            centerY >= info.offset.y &&
                                            centerY <= info.offset.y + info.size.height
                                    }
                                    if (target != null) {
                                        val deltaX = (fromInfo.offset.x - target.offset.x).toFloat()
                                        val deltaY = (fromInfo.offset.y - target.offset.y).toFloat()
                                        currentOnMove(fromIdx, target.index)
                                        draggingIndex = target.index
                                        dragOffset = Offset(dragOffset.x + deltaX, dragOffset.y + deltaY)
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                },
                                onDragEnd = {
                                    draggingIndex = null
                                    dragOffset = Offset.Zero
                                },
                                onDragCancel = {
                                    draggingIndex = null
                                    dragOffset = Offset.Zero
                                }
                            )
                        }
                    } else {
                        Modifier
                    }
                ),
            contentPadding = PaddingValues(
                top = topPadding + 10.dp,
                bottom = bottomPadding + 18.dp
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.Bottom),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            itemsIndexed(
                items = items,
                key = { _, item ->
                    when (item) {
                        is PinnedItem.AppSlot -> "app_${item.appKey}"
                        is PinnedItem.ShortcutSlot -> "sc_${item.id}"
                    }
                }
            ) { index, item ->
                val isMissing = item is PinnedItem.AppSlot && !appsByKey.containsKey(item.appKey)
                val isDragged = draggingIndex == index
                val tileModifier = Modifier
                    .zIndex(if (isDragged) 10f else 0f)
                    .graphicsLayer {
                        if (isDragged) {
                            translationX = dragOffset.x
                            translationY = dragOffset.y
                            scaleX = 1.08f
                            scaleY = 1.08f
                        }
                    }
                Box(modifier = tileModifier) {
                    PinnedIconTile(
                        item = item,
                        appsByKey = appsByKey,
                        appRepository = appRepository,
                        isWorkProfilePaused = isWorkProfilePaused,
                        iconSize = 56.dp,
                        showLabel = true,
                        onClick = {
                            if (isEditMode) return@PinnedIconTile
                            if (isMissing) onMissingAppClick(index) else onItemClick(item)
                        },
                        onLongClick = {
                            if (!isEditMode) {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onItemLongClick(index, item)
                            }
                        }
                    )
                    if (isEditMode) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .offset(x = (-2).dp, y = 0.dp)
                                .size(20.dp)
                                .clip(CircleShape)
                                .background(LauncherColors.SurfaceModal)
                                .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape)
                                .clickable { onQuickRemoveItem(index) },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Remove,
                                contentDescription = "Remove",
                                tint = LauncherColors.TextPrimary,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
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
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.92f else 1f,
        animationSpec = tween(durationMillis = 90),
        label = "tilePressScale"
    )
    val labelShadow = Shadow(
        color = LauncherColors.TextShadow,
        offset = Offset(0f, 1.5f),
        blurRadius = 6f
    )

    when (item) {
        is PinnedItem.AppSlot -> {
            val app = appsByKey[item.appKey]
            val isMissing = app == null
            val dimmed = isMissing || (app.isWorkProfile && isWorkProfilePaused)
            val iconBitmap = produceState<ImageBitmap?>(initialValue = null, key1 = item.appKey) {
                value = app?.let {
                    withContext(Dispatchers.IO) {
                        appRepository.loadIcon(it.key)
                    }
                }
            }.value

            Column(
                modifier = modifier
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                    }
                    .clip(RoundedCornerShape(16.dp))
                    .combinedClickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = onClick,
                        onLongClick = onLongClick
                    )
                    .padding(vertical = 4.dp, horizontal = 2.dp)
                    .alpha(if (dimmed) 0.46f else 1f),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                when {
                    iconBitmap != null -> {
                        Image(
                            bitmap = iconBitmap,
                            contentDescription = app?.label,
                            modifier = Modifier.size(iconSize)
                        )
                    }

                    isMissing -> {
                        Box(
                            modifier = Modifier
                                .size(iconSize)
                                .clip(RoundedCornerShape(16.dp))
                                .background(LauncherColors.FallbackTileBg.copy(alpha = 0.4f))
                                .border(1.dp, LauncherColors.MissingTileBorder, RoundedCornerShape(16.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "?",
                                color = LauncherColors.TextSecondary,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    else -> {
                        FallbackGlyph(
                            label = app.label,
                            accent = LauncherColors.FallbackTileBg,
                            size = iconSize
                        )
                    }
                }
                if (showLabel) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (isMissing) "Uninstalled" else app.label,
                        color = if (isMissing) LauncherColors.TextSecondary else LauncherColors.TextPrimary,
                        fontSize = 11.5.sp,
                        lineHeight = 13.sp,
                        fontWeight = FontWeight.Medium,
                        style = MaterialTheme.typography.labelSmall.copy(shadow = labelShadow),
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
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                    }
                    .clip(RoundedCornerShape(16.dp))
                    .combinedClickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = onClick,
                        onLongClick = onLongClick
                    )
                    .padding(vertical = 4.dp, horizontal = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier.size(iconSize),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        Color(item.accentColorHex),
                                        Color(item.accentColorHex).copy(alpha = 0.72f)
                                    )
                                )
                            )
                            .border(0.75.dp, LauncherColors.ShortcutBorder, RoundedCornerShape(16.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Language,
                            contentDescription = item.label,
                            tint = LauncherColors.TextPrimary,
                            modifier = Modifier.size(iconSize * 0.48f)
                        )
                    }
                    if (needsSetup) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .offset { IntOffset(-2, 2) }
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(LauncherColors.WarningAccent)
                                .border(1.5.dp, LauncherColors.SurfaceModal, CircleShape)
                        )
                    }
                }
                if (showLabel) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = item.label,
                        color = LauncherColors.TextPrimary,
                        fontSize = 11.5.sp,
                        lineHeight = 13.sp,
                        fontWeight = FontWeight.Medium,
                        style = MaterialTheme.typography.labelSmall.copy(shadow = labelShadow),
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
            color = LauncherColors.TextPrimary,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
    }
}
