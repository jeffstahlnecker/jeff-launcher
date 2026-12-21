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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import dev.jeffstahlnecker.launcher.domain.model.LauncherMode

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
                                    Color(0x52080C14),
                                    Color(0x28080C14),
                                    Color(0x70080C14)
                                )
                            )
                        )
                )
            }
        } else {
            val brush = if (activeMode == LauncherMode.WORK) {
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF15253A),
                        Color(0xFF0E1726),
                        Color(0xFF090D15)
                    )
                )
            } else {
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF172722),
                        Color(0xFF101916),
                        Color(0xFF080C0B)
                    )
                )
            }
            Box(modifier = Modifier.fillMaxSize().background(brush))
        }
    }
}
