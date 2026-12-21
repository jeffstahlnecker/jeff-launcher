package dev.jeffstahlnecker.launcher.domain.mode

import dev.jeffstahlnecker.launcher.domain.model.LauncherMode
import dev.jeffstahlnecker.launcher.domain.model.ManualOverride
import dev.jeffstahlnecker.launcher.domain.model.ScheduleConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class ModeEngineTest {

    private val zone = ZoneId.of("Europe/Berlin")
    private val schedule = ScheduleConfig() // Mon-Fri 07:30-16:30

    private fun at(day: Int, hour: Int, minute: Int): ZonedDateTime =
        // 2026-12-21 is Monday
        ZonedDateTime.of(2026, 12, day, hour, minute, 0, 0, zone)

    @Test
    fun `monday boundaries switch exactly at 07_30 and 16_30`() {
        val beforeWork = ModeEngine.resolve(at(21, 7, 29), schedule, null, null, true, false, null)
        assertEquals(LauncherMode.HOME, beforeWork.activeMode)
        assertEquals(ModeReason.SCHEDULE_HOME, beforeWork.reason)
        assertFalse(beforeWork.showEndOfWorkPausePrompt)

        val workStart = ModeEngine.resolve(at(21, 7, 30), schedule, null, null, true, false, null)
        assertEquals(LauncherMode.WORK, workStart.activeMode)
        assertEquals(ModeReason.SCHEDULE_WORK, workStart.reason)
        assertFalse(workStart.showEndOfWorkPausePrompt)

        val lastWorkMin = ModeEngine.resolve(at(21, 16, 29), schedule, null, null, true, false, null)
        assertEquals(LauncherMode.WORK, lastWorkMin.activeMode)
        assertFalse(lastWorkMin.showEndOfWorkPausePrompt)

        val workEnd = ModeEngine.resolve(at(21, 16, 30), schedule, null, null, true, false, null)
        assertEquals(LauncherMode.HOME, workEnd.activeMode)
        assertEquals(ModeReason.SCHEDULE_HOME, workEnd.reason)
        assertTrue(workEnd.showEndOfWorkPausePrompt)
    }

    @Test
    fun `weekend stays in home mode without pause prompt`() {
        // 2026-12-26 is Saturday
        val sat = ModeEngine.resolve(at(26, 10, 0), schedule, null, null, true, false, null)
        assertEquals(LauncherMode.HOME, sat.activeMode)
        assertFalse(sat.showEndOfWorkPausePrompt)

        val satEvening = ModeEngine.resolve(at(26, 18, 0), schedule, null, null, true, false, null)
        assertEquals(LauncherMode.HOME, satEvening.activeMode)
        assertFalse(satEvening.showEndOfWorkPausePrompt)
    }

    @Test
    fun `manual override wins until expiry then reverts to schedule`() {
        val now = at(21, 10, 0)
        val activeOverride = ManualOverride(
            mode = LauncherMode.HOME,
            expiresAtEpochMillis = now.plusHours(2).toInstant().toEpochMilli()
        )
        val resActive = ModeEngine.resolve(now, schedule, activeOverride, null, true, false, null)
        assertEquals(LauncherMode.HOME, resActive.activeMode)
        assertEquals(ModeReason.MANUAL_OVERRIDE, resActive.reason)

        val afterExpiry = at(21, 12, 1)
        val resExpired = ModeEngine.resolve(afterExpiry, schedule, activeOverride, null, true, false, null)
        assertEquals(LauncherMode.WORK, resExpired.activeMode)
        assertEquals(ModeReason.SCHEDULE_WORK, resExpired.reason)
    }

    @Test
    fun `vacation forces home mode unless manually overridden to work`() {
        val now = at(22, 9, 0) // Tuesday
        val vac = ModeEngine.resolve(now, schedule, null, "Family Vacation", true, false, null)
        assertEquals(LauncherMode.HOME, vac.activeMode)
        assertEquals(ModeReason.VACATION_DETECTED, vac.reason)
        assertEquals("Family Vacation", vac.vacationEventTitle)

        val forceWork = ManualOverride(LauncherMode.WORK, now.plusHours(1).toInstant().toEpochMilli())
        val overridden = ModeEngine.resolve(now, schedule, forceWork, "Family Vacation", true, false, null)
        assertEquals(LauncherMode.WORK, overridden.activeMode)
        assertEquals(ModeReason.MANUAL_OVERRIDE, overridden.reason)
    }

    @Test
    fun `end of work prompt suppressed when paused or dismissed or no work profile or overridden to work`() {
        val evening = at(21, 17, 15)

        val paused = ModeEngine.resolve(evening, schedule, null, null, true, true, null)
        assertFalse(paused.showEndOfWorkPausePrompt)

        val dismissed = ModeEngine.resolve(evening, schedule, null, null, true, false, "2026-12-21")
        assertFalse(dismissed.showEndOfWorkPausePrompt)

        val noProfile = ModeEngine.resolve(evening, schedule, null, null, false, false, null)
        assertFalse(noProfile.showEndOfWorkPausePrompt)

        val longDay = ManualOverride(LauncherMode.WORK, evening.plusHours(2).toInstant().toEpochMilli())
        val overriddenWork = ModeEngine.resolve(evening, schedule, longDay, null, true, false, null)
        assertEquals(LauncherMode.WORK, overriddenWork.activeMode)
        assertFalse(overriddenWork.showEndOfWorkPausePrompt)
    }

    @Test
    fun `multi day custom override holds home mode across workdays until expiry`() {
        val expiry = at(28, 7, 30) // Next Monday 07:30
        val override = ManualOverride(
            mode = LauncherMode.HOME,
            expiresAtEpochMillis = expiry.toInstant().toEpochMilli()
        )
        val wedWorkHours = ModeEngine.resolve(at(23, 11, 0), schedule, override, null, true, false, null)
        assertEquals(LauncherMode.HOME, wedWorkHours.activeMode)
        assertEquals(ModeReason.MANUAL_OVERRIDE, wedWorkHours.reason)

        val afterReturn = ModeEngine.resolve(at(28, 7, 30), schedule, override, null, true, false, null)
        assertEquals(LauncherMode.WORK, afterReturn.activeMode)
        assertEquals(ModeReason.SCHEDULE_WORK, afterReturn.reason)
    }
}
