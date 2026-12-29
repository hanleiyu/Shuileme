package com.shuileme.app.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.shuileme.app.domain.RecordStatus
import com.shuileme.app.domain.SleepRecord

@Entity(tableName = "sleep_records")
data class SleepRecordEntity(
    @PrimaryKey val date: String,
    val status: String,
    val firstReadyDeviceId: String?,
    val completedAtEpochMs: Long,
) {
    fun toDomain(): SleepRecord = SleepRecord(
        date = date,
        status = RecordStatus.valueOf(status),
        firstReadyDeviceId = firstReadyDeviceId,
        completedAtEpochMs = completedAtEpochMs,
    )

    companion object {
        fun fromDomain(record: SleepRecord): SleepRecordEntity = SleepRecordEntity(
            date = record.date,
            status = record.status.name,
            firstReadyDeviceId = record.firstReadyDeviceId,
            completedAtEpochMs = record.completedAtEpochMs,
        )
    }
}
