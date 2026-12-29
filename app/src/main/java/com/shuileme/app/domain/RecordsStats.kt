package com.shuileme.app.domain

import java.time.LocalDate
import java.time.YearMonth

data class FirstReadyTally(
    val localCount: Int,
    val partnerCount: Int,
)

object RecordsStats {
    fun isSuccess(status: RecordStatus): Boolean {
        return status == RecordStatus.SYNCED || status == RecordStatus.APPROVED_DELAY
    }

    fun monthlySyncCount(records: List<SleepRecord>, month: YearMonth): Int {
        return records.count { record ->
            val date = LocalDate.parse(record.date)
            YearMonth.from(date) == month && isSuccess(record.status)
        }
    }

    fun consecutiveStreak(records: List<SleepRecord>, today: LocalDate): Int {
        val byDate = records.associateBy { LocalDate.parse(it.date) }
        val todayRecord = byDate[today]
        if (todayRecord != null && !isSuccess(todayRecord.status)) return 0
        val successDates = records
            .filter { isSuccess(it.status) }
            .map { LocalDate.parse(it.date) }
            .toSet()
        if (successDates.isEmpty()) return 0
        var cursor = if (today in successDates) today else today.minusDays(1)
        if (cursor !in successDates) return 0
        var streak = 0
        while (cursor in successDates) {
            streak += 1
            cursor = cursor.minusDays(1)
        }
        return streak
    }

    fun firstReadyTallies(
        records: List<SleepRecord>,
        localDeviceId: String,
        partnerDeviceId: String,
    ): FirstReadyTally {
        var local = 0
        var partner = 0
        records.forEach { record ->
            when (record.firstReadyDeviceId) {
                localDeviceId -> local += 1
                partnerDeviceId -> partner += 1
            }
        }
        return FirstReadyTally(local, partner)
    }

    fun statusOn(records: List<SleepRecord>, date: LocalDate): RecordStatus? {
        return records.firstOrNull { it.date == date.toString() }?.status
    }
}
