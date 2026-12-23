package dev.jeffstahlnecker.launcher.ui.home

import android.app.DatePickerDialog
import android.app.TimePickerDialog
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.jeffstahlnecker.launcher.domain.mode.ModeEngine
import dev.jeffstahlnecker.launcher.domain.mode.ModeReason
import dev.jeffstahlnecker.launcher.domain.model.LauncherMode
import dev.jeffstahlnecker.launcher.domain.model.ScheduleConfig
import dev.jeffstahlnecker.launcher.ui.theme.LauncherColors
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

@Composable
fun ModeControlBar(
    activeMode: LauncherMode,
    reason: ModeReason,
    overrideExpiresAt: Long?,
    vacationEventTitle: String?,
    showEndOfWorkPausePrompt: Boolean,
    onModePillClick: () -> Unit,
    onClearOverride: () -> Unit,
    onPauseWorkProfile: () -> Unit,
    onDismissPausePrompt: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = if (activeMode == LauncherMode.WORK) LauncherColors.WorkAccent else LauncherColors.HomeAccent
    val modeLabel = if (activeMode == LauncherMode.WORK) "Work" else "Home"
    val extraContext = when (reason) {
        ModeReason.MANUAL_OVERRIDE -> overrideExpiresAt?.let { formatExpiry(it) } ?: "Override"
        ModeReason.VACATION_DETECTED -> vacationEventTitle ?: "Vacation"
        ModeReason.SCHEDULE_WORK, ModeReason.SCHEDULE_HOME -> null
    }
    val pillBg = Color(0x660B0F17)
    val pillBorder = Color(0x1FFFFFFF)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AnimatedVisibility(visible = showEndOfWorkPausePrompt) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(999.dp))
                    .background(LauncherColors.GlassElevated)
                    .border(0.75.dp, pillBorder, RoundedCornerShape(999.dp))
                    .padding(start = 12.dp, end = 6.dp, top = 5.dp, bottom = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.WorkOutline,
                    contentDescription = null,
                    tint = LauncherColors.WorkAccent,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "Work ended",
                    color = LauncherColors.TextPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "Pause",
                    color = LauncherColors.WorkAccent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(LauncherColors.WorkAccent.copy(alpha = 0.16f))
                        .clickable(onClick = onPauseWorkProfile)
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                )
                IconButton(
                    onClick = onDismissPausePrompt,
                    modifier = Modifier.size(26.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Dismiss",
                        tint = LauncherColors.TextSecondary,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier
                    .height(32.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(pillBg)
                    .border(0.75.dp, pillBorder, RoundedCornerShape(999.dp))
                    .clickable(onClick = onModePillClick)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(accent)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = modeLabel,
                    color = LauncherColors.TextPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
                if (!extraContext.isNullOrBlank()) {
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "· $extraContext",
                        color = LauncherColors.TextSecondary,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (reason == ModeReason.MANUAL_OVERRIDE) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Clear override",
                        tint = LauncherColors.TextSecondary,
                        modifier = Modifier
                            .size(14.dp)
                            .clickable(onClick = onClearOverride)
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(pillBg)
                        .border(0.75.dp, pillBorder, CircleShape)
                        .clickable(onClick = onOpenSearch),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Search,
                        contentDescription = "Search apps",
                        tint = LauncherColors.TextPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(pillBg)
                        .border(0.75.dp, pillBorder, CircleShape)
                        .clickable(onClick = onOpenSettings),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Settings,
                        contentDescription = "Launcher settings",
                        tint = LauncherColors.TextPrimary,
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
    val context = LocalContext.current
    val targetMode = if (currentMode == LauncherMode.WORK) LauncherMode.HOME else LauncherMode.WORK
    val targetLabel = if (targetMode == LauncherMode.WORK) "Work" else "Home"
    val presets = ModeEngine.overridePresets(ZonedDateTime.now(), schedule)
    var validationError by remember { mutableStateOf<String?>(null) }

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
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Until ${preset.label}")
                    }
                }
                OutlinedButton(
                    onClick = {
                        val today = LocalDate.now()
                        val defaultHour = if (targetMode == LauncherMode.HOME) 7 else 18
                        val defaultMin = if (targetMode == LauncherMode.HOME) 30 else 0
                        DatePickerDialog(
                            context,
                            { _, year, monthZeroBased, dayOfMonth ->
                                val pickedDate = LocalDate.of(year, monthZeroBased + 1, dayOfMonth)
                                TimePickerDialog(
                                    context,
                                    { _, hour, minute ->
                                        val chosen = ZonedDateTime.of(
                                            pickedDate,
                                            LocalTime.of(hour, minute),
                                            ZoneId.systemDefault()
                                        )
                                        val millis = chosen.toInstant().toEpochMilli()
                                        if (millis > System.currentTimeMillis()) {
                                            validationError = null
                                            onApplyOverride(targetMode, millis)
                                            onDismiss()
                                        } else {
                                            validationError = "Pick a future date and time."
                                        }
                                    },
                                    defaultHour,
                                    defaultMin,
                                    true
                                ).show()
                            },
                            today.year,
                            today.monthValue - 1,
                            today.dayOfMonth
                        ).apply {
                            datePicker.minDate = System.currentTimeMillis()
                        }.show()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Pick custom date & time…")
                }
                validationError?.let { msg ->
                    Text(
                        text = msg,
                        color = LauncherColors.ErrorText,
                        style = MaterialTheme.typography.labelSmall
                    )
                }
                if (hasWorkProfile) {
                    OutlinedButton(
                        onClick = {
                            onToggleWorkProfilePaused(!isWorkProfilePaused)
                            onDismiss()
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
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

internal fun formatExpiry(epochMillis: Long, now: ZonedDateTime = ZonedDateTime.now()): String {
    val zdt = Instant.ofEpochMilli(epochMillis).atZone(now.zone)
    val daysAway = ChronoUnit.DAYS.between(now.toLocalDate(), zdt.toLocalDate())
    return when {
        daysAway <= 0L -> "until ${zdt.format(DateTimeFormatter.ofPattern("HH:mm"))}"
        daysAway < 6L -> "until ${zdt.format(DateTimeFormatter.ofPattern("EEE HH:mm"))}"
        else -> "until ${zdt.format(DateTimeFormatter.ofPattern("MMM d HH:mm"))}"
    }
}
