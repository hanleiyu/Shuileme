package com.shuileme.app.domain

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class NightDateTest {
    @Test
    fun midnightAlarm_belongsToPreviousEvening() {
        val night = NightDate.of(LocalDateTime.of(2026, 12, 30, 0, 0))
        assertThat(night).isEqualTo(LocalDate.of(2026, 12, 29))
    }

    @Test
    fun eveningPrepare_usesSameCalendarDay() {
        val night = NightDate.of(LocalDateTime.of(2026, 12, 29, 23, 40))
        assertThat(night).isEqualTo(LocalDate.of(2026, 12, 29))
    }

    @Test
    fun nextTrigger_rollsToTomorrowWhenPassed() {
        val now = LocalDateTime.of(2026, 12, 29, 23, 45)
        val next = NightDate.nextTrigger(now, 23, 30)
        assertThat(next).isEqualTo(LocalDateTime.of(2026, 12, 30, 23, 30))
    }

    @Test
    fun plusThirtyMinutes_wrapsPastMidnight() {
        assertThat(NightDate.plusMinutes(23, 50, 30)).isEqualTo(0 to 20)
        assertThat(NightDate.plusMinutes(0, 0, 30)).isEqualTo(0 to 30)
    }
}
