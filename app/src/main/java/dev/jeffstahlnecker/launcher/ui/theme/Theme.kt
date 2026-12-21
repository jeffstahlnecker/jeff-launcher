package dev.jeffstahlnecker.launcher.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object LauncherColors {
    val GlassDark = Color(0x99101520)
    val GlassElevated = Color(0xCC131926)
    val GlassBorder = Color(0x2EFFFFFF)
    val SurfaceModal = Color(0xFF121824)
    val SurfaceCard = Color(0xFF1A2233)
    val TextPrimary = Color(0xFFF3F6FB)
    val TextSecondary = Color(0xB8E2E8F0)
    val WorkAccent = Color(0xFF6EA8FF)
    val HomeAccent = Color(0xFF5ED4A8)
    val WarningAccent = Color(0xFFF4B266)
    val DangerAccent = Color(0xFFF87171)
}

private val LauncherColorScheme = darkColorScheme(
    primary = LauncherColors.WorkAccent,
    onPrimary = Color(0xFF06101F),
    secondary = LauncherColors.HomeAccent,
    onSecondary = Color(0xFF041C14),
    background = Color(0xFF0B0F17),
    onBackground = LauncherColors.TextPrimary,
    surface = LauncherColors.SurfaceModal,
    onSurface = LauncherColors.TextPrimary,
    surfaceVariant = LauncherColors.SurfaceCard,
    onSurfaceVariant = LauncherColors.TextSecondary,
    outline = Color(0x33FFFFFF)
)

@Composable
fun JeffLauncherTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LauncherColorScheme,
        content = content
    )
}
