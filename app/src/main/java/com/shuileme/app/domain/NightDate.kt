package com.shuileme.app.domain

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

object NightDate {
    fun of(now: LocalDateTime): LocalDate {
        return if (now.hour < 12) now.toLocalDate().minusDays(1) else now.toLocalDate()
    }

    fun nextTrigger(now: LocalDateTime, hour: Int, minute: Int): LocalDateTime {
        val todayTarget = LocalDateTime.of(now.toLocalDate(), LocalTime.of(hour, minute))
        return if (todayTarget.isAfter(now)) todayTarget else todayTarget.plusDays(1)
    }

    fun nextTriggerSkippingTonight(
        now: LocalDateTime,
        hour: Int,
        minute: Int,
        skipTonight: Boolean,
    ): LocalDateTime {
        var trigger = nextTrigger(now, hour, minute)
        if (skipTonight && of(trigger) == of(now)) {
            trigger = trigger.plusDays(1)
        }
        return trigger
    }

    fun plusMinutes(hour: Int, minute: Int, deltaMinutes: Int): Pair<Int, Int> {
        val total = ((hour * 60 + minute + deltaMinutes) % (24 * 60) + (24 * 60)) % (24 * 60)
        return total / 60 to total % 60
    }
}
