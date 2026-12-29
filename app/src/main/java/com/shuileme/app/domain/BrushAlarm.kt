package com.shuileme.app.domain

import java.time.LocalDateTime

enum class BrushPhase {
    IDLE,
    RINGING,
    DISMISSED,
    SNOOZED,
}

data class BrushAlarmState(
    val phase: BrushPhase = BrushPhase.IDLE,
    val ringing: Boolean = false,
    val playSound: Boolean = false,
    val snoozeAtEpochMs: Long? = null,
    val firedAtEpochMs: Long? = null,
)

data class BrushSchedulePlan(
    val triggerAt: LocalDateTime,
    val alarmClock: Boolean = true,
)

object BrushAlarmPlanner {
    const val SNOOZE_MINUTES = 5

    fun daily(
        now: LocalDateTime,
        hour: Int,
        minute: Int,
        enabled: Boolean,
        skipTonight: Boolean = false,
    ): BrushSchedulePlan? {
        if (!enabled) return null
        var triggerAt = NightDate.nextTrigger(now, hour, minute)
        if (skipTonight && NightDate.of(triggerAt) == NightDate.of(now)) {
            triggerAt = triggerAt.plusDays(1)
        }
        return BrushSchedulePlan(
            triggerAt = triggerAt,
            alarmClock = true,
        )
    }

    fun snoozeAt(now: LocalDateTime, minutes: Int = SNOOZE_MINUTES): LocalDateTime {
        return now.plusMinutes(minutes.toLong())
    }
}

object BrushAlarmSession {
    fun fire(nowEpochMs: Long, soundAndVibrate: Boolean): BrushAlarmState {
        return BrushAlarmState(
            phase = BrushPhase.RINGING,
            ringing = true,
            playSound = soundAndVibrate,
            snoozeAtEpochMs = null,
            firedAtEpochMs = nowEpochMs,
        )
    }

    fun dismiss(state: BrushAlarmState): BrushAlarmState {
        return state.copy(
            phase = BrushPhase.DISMISSED,
            ringing = false,
            playSound = false,
            snoozeAtEpochMs = null,
        )
    }

    fun snooze(state: BrushAlarmState, nowEpochMs: Long, minutes: Int = BrushAlarmPlanner.SNOOZE_MINUTES): BrushAlarmState {
        return state.copy(
            phase = BrushPhase.SNOOZED,
            ringing = false,
            playSound = false,
            snoozeAtEpochMs = nowEpochMs + minutes * 60_000L,
        )
    }
}
