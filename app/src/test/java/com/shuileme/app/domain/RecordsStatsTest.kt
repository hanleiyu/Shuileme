package com.shuileme.app.domain

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class RecordsStatsTest {
    private val records = listOf(
        rec("2026-11-30", RecordStatus.SYNCED, "lei"),
        rec("2026-12-01", RecordStatus.SYNCED, "lei"),
        rec("2026-12-02", RecordStatus.SYNCED, "mi"),
        rec("2026-12-03", RecordStatus.APPROVED_DELAY, "lei"),
        rec("2026-12-04", RecordStatus.TIMEOUT, null),
        rec("2026-12-05", RecordStatus.SYNCED, "lei"),
        rec("2026-12-06", RecordStatus.SYNCED, "mi"),
        rec("2026-12-07", RecordStatus.SYNCED, "lei"),
    )

    @Test
    fun monthlySyncCount_countsSyncedAndApprovedDelay() {
        val count = RecordsStats.monthlySyncCount(records, YearMonth.of(2026, 12))
        assertThat(count).isEqualTo(6)
    }

    @Test
    fun monthlySyncCount_ignoresOtherMonthsAndTimeouts() {
        val count = RecordsStats.monthlySyncCount(records, YearMonth.of(2026, 11))
        assertThat(count).isEqualTo(1)
    }

    @Test
    fun consecutiveStreak_countsBackFromTodayWhenTodaySucceeded() {
        val streak = RecordsStats.consecutiveStreak(records, LocalDate.parse("2026-12-07"))
        assertThat(streak).isEqualTo(3)
    }

    @Test
    fun consecutiveStreak_usesYesterdayWhenTodayMissing() {
        val streak = RecordsStats.consecutiveStreak(records, LocalDate.parse("2026-12-08"))
        assertThat(streak).isEqualTo(3)
    }

    @Test
    fun consecutiveStreak_breaksOnTimeoutGap() {
        val streak = RecordsStats.consecutiveStreak(records, LocalDate.parse("2026-12-04"))
        assertThat(streak).isEqualTo(0)
    }

    @Test
    fun firstReadyTallies_splitByDeviceId() {
        val tally = RecordsStats.firstReadyTallies(records, "lei", "mi")
        assertThat(tally.localCount).isEqualTo(5)
        assertThat(tally.partnerCount).isEqualTo(2)
    }

    @Test
    fun statusOn_returnsCalendarDayStatus() {
        assertThat(RecordsStats.statusOn(records, LocalDate.parse("2026-12-03")))
            .isEqualTo(RecordStatus.APPROVED_DELAY)
        assertThat(RecordsStats.statusOn(records, LocalDate.parse("2026-12-04")))
            .isEqualTo(RecordStatus.TIMEOUT)
        assertThat(RecordsStats.statusOn(records, LocalDate.parse("2026-12-09"))).isNull()
    }

    private fun rec(date: String, status: RecordStatus, first: String?) = SleepRecord(
        date = date,
        status = status,
        firstReadyDeviceId = first,
        completedAtEpochMs = 0L,
    )
}
