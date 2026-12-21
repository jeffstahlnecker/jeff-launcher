package dev.jeffstahlnecker.launcher.domain.mode

import dev.jeffstahlnecker.launcher.domain.model.LauncherMode
import dev.jeffstahlnecker.launcher.domain.model.ManualOverride
import dev.jeffstahlnecker.launcher.domain.model.ScheduleConfig
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.temporal.TemporalAdjusters

enum class ModeReason {
    SCHEDULE_WORK,
    SCHEDULE_HOME,
    MANUAL_OVERRIDE,
    VACATION_DETECTED
}

data class ModeResolution(
    val activeMode: LauncherMode,
    val reason: ModeReason,
    val overrideExpiresAt: Long? = null,
    val vacationEventTitle: String? = null,
    val showEndOfWorkPausePrompt: Boolean = false
)

data class OverridePreset(
    val label: String,
    val expiresAtEpochMillis: Long
)

object ModeEngine {

    fun resolve(
        now: ZonedDateTime,
        schedule: ScheduleConfig,
        manualOverride: ManualOverride?,
        vacationEventTitle: String?,
        hasWorkProfile: Boolean,
        isWorkProfilePaused: Boolean,
        dismissedPausePromptDate: String?
    ): ModeResolution {
        val nowMillis = now.toInstant().toEpochMilli()
        val dayIso = now.dayOfWeek.value
        val minuteOfDay = now.hour * 60 + now.minute
        val isScheduledWorkDay = dayIso in schedule.workDays
        val isScheduledWorkHours = isScheduledWorkDay && isMinuteWithinWindow(
            minuteOfDay = minuteOfDay,
            startMinute = schedule.workStartMinute,
            endMinute = schedule.workEndMinute
        )

        val activeMode: LauncherMode
        val reason: ModeReason
        val activeExpiry: Long?

        when {
            manualOverride != null && manualOverride.expiresAtEpochMillis > nowMillis -> {
                activeMode = manualOverride.mode
                reason = ModeReason.MANUAL_OVERRIDE
                activeExpiry = manualOverride.expiresAtEpochMillis
            }

            !vacationEventTitle.isNullOrBlank() -> {
                activeMode = LauncherMode.HOME
                reason = ModeReason.VACATION_DETECTED
                activeExpiry = null
            }

            isScheduledWorkHours -> {
                activeMode = LauncherMode.WORK
                reason = ModeReason.SCHEDULE_WORK
                activeExpiry = null
            }

            else -> {
                activeMode = LauncherMode.HOME
                reason = ModeReason.SCHEDULE_HOME
                activeExpiry = null
            }
        }

        val todayStr = now.toLocalDate().toString()
        val isAfterWorkEnd = isScheduledWorkDay && minuteOfDay >= schedule.workEndMinute
        val showPausePrompt = activeMode == LauncherMode.HOME &&
            isAfterWorkEnd &&
            hasWorkProfile &&
            !isWorkProfilePaused &&
            dismissedPausePromptDate != todayStr

        return ModeResolution(
            activeMode = activeMode,
            reason = reason,
            overrideExpiresAt = activeExpiry,
            vacationEventTitle = vacationEventTitle?.takeIf { it.isNotBlank() },
            showEndOfWorkPausePrompt = showPausePrompt
        )
    }

    fun pageOneIsWork(mode: LauncherMode): Boolean = mode == LauncherMode.WORK

    fun overridePresets(now: ZonedDateTime, schedule: ScheduleConfig): List<OverridePreset> {
        val startTime = LocalTime.of(
            (schedule.workStartMinute / 60).coerceIn(0, 23),
            (schedule.workStartMinute % 60).coerceIn(0, 59)
        )
        val endOfToday = now.toLocalDate().atTime(23, 59).atZone(now.zone)
        var nextWorkday = now.toLocalDate().plusDays(1)
        while (nextWorkday.dayOfWeek.value !in schedule.workDays) {
            nextWorkday = nextWorkday.plusDays(1)
            if (nextWorkday.isAfter(now.toLocalDate().plusDays(8))) break
        }
        val nextWorkStart = nextWorkday.atTime(startTime).atZone(now.zone)
        val nextMonday = now.toLocalDate().with(TemporalAdjusters.next(DayOfWeek.MONDAY))
            .atTime(startTime).atZone(now.zone)

        return listOf(
            OverridePreset("+1 hour", now.plusHours(1).toInstant().toEpochMilli()),
            OverridePreset("+2 hours", now.plusHours(2).toInstant().toEpochMilli()),
            OverridePreset("End of today (23:59)", endOfToday.toInstant().toEpochMilli()),
            OverridePreset("Next workday (${formatTime(schedule.workStartMinute)})", nextWorkStart.toInstant().toEpochMilli()),
            OverridePreset("Next Monday (${formatTime(schedule.workStartMinute)})", nextMonday.toInstant().toEpochMilli())
        )
    }

    fun formatTime(minuteOfDay: Int): String {
        val safe = minuteOfDay.coerceIn(0, 24 * 60 - 1)
        val h = safe / 60
        val m = safe % 60
        return "%02d:%02d".format(h, m)
    }

    private fun isMinuteWithinWindow(
        minuteOfDay: Int,
        startMinute: Int,
        endMinute: Int
    ): Boolean {
        return if (startMinute <= endMinute) {
            minuteOfDay in startMinute until endMinute
        } else {
            minuteOfDay >= startMinute || minuteOfDay < endMinute
        }
    }
}
