package dev.jeffstahlnecker.launcher.ui.home

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import dev.jeffstahlnecker.launcher.domain.model.LauncherMode
import dev.jeffstahlnecker.launcher.ui.theme.LauncherColors

@Composable
fun WallpaperBackdrop(
    mode: LauncherMode,
    workWallpaper: ImageBitmap?,
    homeWallpaper: ImageBitmap?,
    modifier: Modifier = Modifier
) {
    Crossfade(
        targetState = mode,
        animationSpec = tween(durationMillis = 380),
        label = "wallpaper_crossfade",
        modifier = modifier.fillMaxSize()
    ) { activeMode ->
        val bmp = if (activeMode == LauncherMode.WORK) workWallpaper else homeWallpaper
        if (bmp != null) {
            Box(modifier = Modifier.fillMaxSize()) {
                Image(
                    bitmap = bmp,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                // Gentle scrim keeps widget & icon labels readable over bright photos.
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    LauncherColors.WallpaperScrimTop,
                                    LauncherColors.WallpaperScrimMid,
                                    LauncherColors.WallpaperScrimBottom
                                )
                            )
                        )
                )
            }
        } else {
            val brush = if (activeMode == LauncherMode.WORK) {
                Brush.verticalGradient(
                    colors = listOf(
                        LauncherColors.WorkDefaultTop,
                        LauncherColors.WorkDefaultMid,
                        LauncherColors.WorkDefaultBottom
                    )
                )
            } else {
                Brush.verticalGradient(
                    colors = listOf(
                        LauncherColors.HomeDefaultTop,
                        LauncherColors.HomeDefaultMid,
                        LauncherColors.HomeDefaultBottom
                    )
                )
            }
            Box(modifier = Modifier.fillMaxSize().background(brush))
        }
    }
}
