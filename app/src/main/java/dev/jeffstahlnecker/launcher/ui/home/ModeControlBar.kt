package dev.jeffstahlnecker.launcher.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.jeffstahlnecker.launcher.domain.mode.ModeEngine
import dev.jeffstahlnecker.launcher.domain.mode.ModeReason
import dev.jeffstahlnecker.launcher.domain.model.LauncherMode
import dev.jeffstahlnecker.launcher.domain.model.ScheduleConfig
import dev.jeffstahlnecker.launcher.ui.theme.LauncherColors
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

@Composable
fun ModeControlBar(
    activeMode: LauncherMode,
    reason: ModeReason,
    overrideExpiresAt: Long?,
    vacationEventTitle: String?,
    showEndOfWorkPausePrompt: Boolean,
    isWorkPageCurrentlyShown: Boolean,
    onModePillClick: () -> Unit,
    onClearOverride: () -> Unit,
    onPauseWorkProfile: () -> Unit,
    onDismissPausePrompt: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = if (activeMode == LauncherMode.WORK) LauncherColors.WorkAccent else LauncherColors.HomeAccent
    val modeLabel = if (activeMode == LauncherMode.WORK) "Work" else "Home"
    val secondaryText = when (reason) {
        ModeReason.MANUAL_OVERRIDE -> overrideExpiresAt?.let { formatExpiry(it) } ?: "Override"
        ModeReason.VACATION_DETECTED -> vacationEventTitle ?: "Vacation"
        ModeReason.SCHEDULE_WORK, ModeReason.SCHEDULE_HOME -> if (isWorkPageCurrentlyShown) "Work page" else "Home page"
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(LauncherColors.GlassDark)
                    .border(1.dp, LauncherColors.GlassBorder, RoundedCornerShape(999.dp))
                    .clickable(onClick = onModePillClick)
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(accent)
                )
                Spacer(modifier = Modifier.width(7.dp))
                Text(
                    text = modeLabel,
                    color = LauncherColors.TextPrimary,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "· $secondaryText",
                    color = LauncherColors.TextSecondary,
                    style = MaterialTheme.typography.labelMedium
                )
                if (reason == ModeReason.MANUAL_OVERRIDE) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Clear override",
                        tint = LauncherColors.TextSecondary,
                        modifier = Modifier
                            .size(15.dp)
                            .clickable(onClick = onClearOverride)
                    )
                }
            }

            IconButton(
                onClick = onOpenSettings,
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(LauncherColors.GlassDark)
                    .border(1.dp, LauncherColors.GlassBorder, CircleShape)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Settings,
                    contentDescription = "Launcher settings",
                    tint = LauncherColors.TextPrimary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        AnimatedVisibility(visible = showEndOfWorkPausePrompt) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(LauncherColors.GlassElevated)
                    .border(1.dp, LauncherColors.GlassBorder, RoundedCornerShape(14.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.WorkOutline,
                        contentDescription = null,
                        tint = LauncherColors.WorkAccent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Work hours ended",
                        color = LauncherColors.TextPrimary,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium
                    )
                }
                TextButton(onClick = onPauseWorkProfile) {
                    Text(
                        text = "Pause work profile",
                        color = LauncherColors.WorkAccent,
                        fontWeight = FontWeight.SemiBold,
                        style = MaterialTheme.typography.labelMedium
                    )
                }
                IconButton(
                    onClick = onDismissPausePrompt,
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Dismiss",
                        tint = LauncherColors.TextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun ModeOverrideDialog(
    currentMode: LauncherMode,
    hasActiveOverride: Boolean,
    schedule: ScheduleConfig,
    hasWorkProfile: Boolean,
    isWorkProfilePaused: Boolean,
    onApplyOverride: (LauncherMode, Long) -> Unit,
    onClearOverride: () -> Unit,
    onToggleWorkProfilePaused: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val targetMode = if (currentMode == LauncherMode.WORK) LauncherMode.HOME else LauncherMode.WORK
    val targetLabel = if (targetMode == LauncherMode.WORK) "Work" else "Home"
    val presets = ModeEngine.overridePresets(ZonedDateTime.now(), schedule)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = LauncherColors.SurfaceModal,
        title = {
            Text(
                text = "Switch to $targetLabel mode",
                color = LauncherColors.TextPrimary,
                style = MaterialTheme.typography.titleMedium
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Pick when the schedule takes over again. Notifications are never muted by the launcher.",
                    color = LauncherColors.TextSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
                presets.forEach { preset ->
                    Button(
                        onClick = {
                            onApplyOverride(targetMode, preset.expiresAtEpochMillis)
                            onDismiss()
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = LauncherColors.SurfaceCard,
                            contentColor = LauncherColors.TextPrimary
                        ),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Until ${preset.label}")
                    }
                }
                if (hasWorkProfile) {
                    OutlinedButton(
                        onClick = {
                            onToggleWorkProfilePaused(!isWorkProfilePaused)
                            onDismiss()
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            if (isWorkProfilePaused) "Resume Work Profile" else "Pause Work Profile Now"
                        )
                    }
                }
            }
        },
        confirmButton = {
            if (hasActiveOverride) {
                TextButton(onClick = {
                    onClearOverride()
                    onDismiss()
                }) {
                    Text("Resume Schedule")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

private fun formatExpiry(epochMillis: Long): String {
    val zdt = Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault())
    val now = ZonedDateTime.now()
    return if (zdt.toLocalDate() == now.toLocalDate()) {
        "until ${zdt.format(DateTimeFormatter.ofPattern("HH:mm"))}"
    } else {
        "until ${zdt.format(DateTimeFormatter.ofPattern("EEE HH:mm"))}"
    }
}
