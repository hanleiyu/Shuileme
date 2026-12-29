package com.shuileme.app.domain

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.time.LocalDateTime

class BrushAlarmTest {
    @Test
    fun schedule_usesAlarmClockAndNextBrushTime() {
        val now = LocalDateTime.of(2026, 12, 29, 22, 0)
        val plan = BrushAlarmPlanner.daily(now, 23, 30, enabled = true)
        assertThat(plan).isNotNull()
        assertThat(plan!!.alarmClock).isTrue()
        assertThat(plan.triggerAt).isEqualTo(LocalDateTime.of(2026, 12, 29, 23, 30))
    }

    @Test
    fun schedule_rollsToTomorrowAfterBrushTime() {
        val now = LocalDateTime.of(2026, 12, 29, 23, 31)
        val plan = BrushAlarmPlanner.daily(now, 23, 30, enabled = true)
        assertThat(plan!!.triggerAt).isEqualTo(LocalDateTime.of(2026, 12, 30, 23, 30))
        assertThat(plan.alarmClock).isTrue()
    }

    @Test
    fun schedule_disabled_returnsNull() {
        val plan = BrushAlarmPlanner.daily(LocalDateTime.of(2026, 12, 29, 22, 0), 23, 30, enabled = false)
        assertThat(plan).isNull()
    }

    @Test
    fun schedule_skipsTonightWhenEarlyReadyOrSleepCompleted() {
        val now = LocalDateTime.of(2026, 12, 29, 22, 0)
        val skipped = BrushAlarmPlanner.daily(now, 23, 30, enabled = true, skipTonight = true)
        assertThat(skipped!!.triggerAt).isEqualTo(LocalDateTime.of(2026, 12, 30, 23, 30))

        val restored = BrushAlarmPlanner.daily(now, 23, 30, enabled = true, skipTonight = false)
        assertThat(restored!!.triggerAt).isEqualTo(LocalDateTime.of(2026, 12, 29, 23, 30))
    }

    @Test
    fun schedule_skipTonightDoesNotSkipNextEveningAfterMidnight() {
        val now = LocalDateTime.of(2026, 12, 30, 0, 30)
        val plan = BrushAlarmPlanner.daily(now, 23, 30, enabled = true, skipTonight = true)
        assertThat(plan!!.triggerAt).isEqualTo(LocalDateTime.of(2026, 12, 30, 23, 30))
    }

    @Test
    fun fire_startsRingingAndHonorsSoundToggle() {
        val ringing = BrushAlarmSession.fire(nowEpochMs = 1_000L, soundAndVibrate = true)
        assertThat(ringing.phase).isEqualTo(BrushPhase.RINGING)
        assertThat(ringing.ringing).isTrue()
        assertThat(ringing.playSound).isTrue()

        val silent = BrushAlarmSession.fire(nowEpochMs = 1_000L, soundAndVibrate = false)
        assertThat(silent.ringing).isTrue()
        assertThat(silent.playSound).isFalse()
    }

    @Test
    fun dismiss_stopsImmediatelyWithoutDualHold() {
        val ringing = BrushAlarmSession.fire(2_000L, soundAndVibrate = true)
        val dismissed = BrushAlarmSession.dismiss(ringing)
        assertThat(dismissed.phase).isEqualTo(BrushPhase.DISMISSED)
        assertThat(dismissed.ringing).isFalse()
        assertThat(dismissed.playSound).isFalse()
        assertThat(dismissed.snoozeAtEpochMs).isNull()
    }

    @Test
    fun snooze_stopsNowAndSchedulesFiveMinutesLater() {
        val ringing = BrushAlarmSession.fire(10_000L, soundAndVibrate = true)
        val snoozed = BrushAlarmSession.snooze(ringing, nowEpochMs = 10_000L)
        assertThat(snoozed.phase).isEqualTo(BrushPhase.SNOOZED)
        assertThat(snoozed.ringing).isFalse()
        assertThat(snoozed.playSound).isFalse()
        assertThat(snoozed.snoozeAtEpochMs).isEqualTo(10_000L + 5 * 60_000L)

        val again = BrushAlarmSession.fire(snoozed.snoozeAtEpochMs!!, soundAndVibrate = true)
        assertThat(again.phase).isEqualTo(BrushPhase.RINGING)
        assertThat(again.ringing).isTrue()
    }

    @Test
    fun snoozePlanner_addsFiveMinutes() {
        val now = LocalDateTime.of(2026, 12, 29, 23, 30)
        assertThat(BrushAlarmPlanner.snoozeAt(now)).isEqualTo(LocalDateTime.of(2026, 12, 29, 23, 35))
    }
}
