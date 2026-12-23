package dev.jeffstahlnecker.launcher.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object LauncherColors {
    val GlassDark = Color(0x730B0F17)
    val GlassElevated = Color(0xCC111621)
    val GlassBorder = Color(0x1FFFFFFF)
    val SurfaceModal = Color(0xFF10141D)
    val SurfaceCard = Color(0xFF181E2B)
    val TextPrimary = Color(0xFFF3F6FB)
    val TextSecondary = Color(0xB8E2E8F0)
    val WorkAccent = Color(0xFF6EA8FF)
    val HomeAccent = Color(0xFF5ED4A8)
    val WarningAccent = Color(0xFFF4B266)
    val DangerAccent = Color(0xFFF87171)

    // Scrims & overlays
    val BriefingScrim = Color(0xE80A0E16)
    val SearchScrim = Color(0xE00A0E16)
    val TextShadow = Color(0xCC000000)
    val PageDotInactive = Color(0x55FFFFFF)
    val FallbackTileBg = Color(0xFF475569)
    val MissingTileBorder = Color(0x6694A3B8)
    val ShortcutBorder = Color(0x2EFFFFFF)
    val SetupBadgeBg = Color(0xE60B1018)

    // Semantic status banners
    val ErrorContainer = Color(0x33F87171)
    val ErrorBorder = Color(0x66F87171)
    val ErrorText = Color(0xFFFECACA)
    val WarningContainer = Color(0x2EF4B266)
    val WarningBorder = Color(0x66F4B266)
    val WarningText = Color(0xFFFDE68A)

    // Wallpaper scrim & default gradients
    val WallpaperScrimTop = Color(0x38000000)
    val WallpaperScrimMid = Color(0x00000000)
    val WallpaperScrimBottom = Color(0x52000000)
    val WorkDefaultTop = Color(0xFF15253A)
    val WorkDefaultMid = Color(0xFF0E1726)
    val WorkDefaultBottom = Color(0xFF090D15)
    val HomeDefaultTop = Color(0xFF172722)
    val HomeDefaultMid = Color(0xFF101916)
    val HomeDefaultBottom = Color(0xFF080C0B)

    // Unified Agent Island (Antigravity + Claude)
    val ClaudeAccent = Color(0xFFD97757)
    val ClaudeContainer = Color(0x33D97757)
    val ClaudeBorder = Color(0x70D97757)
    val ClaudeText = Color(0xFFFED7AA)
    val AntigravityContainer = Color(0x336EA8FF)
    val AntigravityBorder = Color(0x6B6EA8FF)
    val AntigravityText = Color(0xFFBFDBFE)
    val DoneContainer = Color(0x295ED4A8)
    val DoneBorder = Color(0x705ED4A8)
    val DoneText = Color(0xFFA7F3D0)
    val IslandCutoutBg = Color(0xFF05070C)
    val IslandScrim = Color(0xB805080E)
    val IslandSheetBg = Color(0xFF101622)
    val IslandCodeBg = Color(0xFF080C14)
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
