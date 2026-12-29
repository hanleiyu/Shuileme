package com.shuileme.app.domain

enum class GoodnightPillIcon {
    CHECK,
    CLOCK,
    MOON,
}

data class GoodnightDisplay(
    val headline: String,
    val pill: String,
    val icon: GoodnightPillIcon,
    val claimsSyncedSleep: Boolean,
)

object GoodnightCopy {
    fun of(
        kind: CompletionKind,
        localNickname: String,
        partnerNickname: String,
        timeHm: String,
        streakDays: Int,
        newBedtimeHm: String,
    ): GoodnightDisplay {
        return when (kind) {
            CompletionKind.DUAL_SYNC -> GoodnightDisplay(
                headline = "晚安 · $localNickname & $partnerNickname",
                pill = "$timeHm 达成 · 连续 $streakDays 天",
                icon = GoodnightPillIcon.CHECK,
                claimsSyncedSleep = true,
            )
            CompletionKind.BUSINESS_TRIP -> GoodnightDisplay(
                headline = "晚安 · $localNickname",
                pill = "$timeHm 出差独自入睡 · 连续 $streakDays 天",
                icon = GoodnightPillIcon.CHECK,
                claimsSyncedSleep = false,
            )
            CompletionKind.APPROVED_DELAY -> GoodnightDisplay(
                headline = "已延后 30 分钟",
                pill = "新的睡觉时间 $newBedtimeHm",
                icon = GoodnightPillIcon.CLOCK,
                claimsSyncedSleep = false,
            )
            CompletionKind.NONE -> GoodnightDisplay(
                headline = "晚安 · $localNickname",
                pill = timeHm,
                icon = GoodnightPillIcon.MOON,
                claimsSyncedSleep = false,
            )
        }
    }

    fun streakIncludingTonight(records: List<SleepRecord>, night: java.time.LocalDate): Int {
        val tonight = RecordsStats.statusOn(records, night)
        if (tonight != null && RecordsStats.isSuccess(tonight)) {
            return RecordsStats.consecutiveStreak(records, night)
        }
        return RecordsStats.consecutiveStreak(records, night.minusDays(1)) + 1
    }
}
