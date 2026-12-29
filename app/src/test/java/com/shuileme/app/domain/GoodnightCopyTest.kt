package com.shuileme.app.domain

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class GoodnightCopyTest {
    @Test
    fun dualSyncedCompletion_usesBothNicknamesAndStreak() {
        val display = GoodnightCopy.of(
            kind = CompletionKind.DUAL_SYNC,
            localNickname = "蕾",
            partnerNickname = "米",
            timeHm = "23:58",
            streakDays = 6,
            newBedtimeHm = "00:30",
        )
        assertThat(display.headline).isEqualTo("晚安 · 蕾 & 米")
        assertThat(display.pill).isEqualTo("23:58 达成 · 连续 6 天")
        assertThat(display.icon).isEqualTo(GoodnightPillIcon.CHECK)
        assertThat(display.claimsSyncedSleep).isTrue()
        assertThat(display.headline).doesNotContain("3.0s")
        assertThat(display.pill).doesNotContain("3.0s")
    }

    @Test
    fun approvedDelay_doesNotClaimSyncedSleep() {
        val display = GoodnightCopy.of(
            kind = CompletionKind.APPROVED_DELAY,
            localNickname = "蕾",
            partnerNickname = "米",
            timeHm = "00:05",
            streakDays = 6,
            newBedtimeHm = "00:30",
        )
        assertThat(display.headline).isEqualTo("已延后 30 分钟")
        assertThat(display.pill).isEqualTo("新的睡觉时间 00:30")
        assertThat(display.icon).isEqualTo(GoodnightPillIcon.CLOCK)
        assertThat(display.claimsSyncedSleep).isFalse()
        assertThat(display.headline).doesNotContain("同步")
        assertThat(display.pill).doesNotContain("达成")
    }

    @Test
    fun businessTripCompletion_usesSoloGoodnightCopy() {
        val display = GoodnightCopy.of(
            kind = CompletionKind.BUSINESS_TRIP,
            localNickname = "蕾",
            partnerNickname = "米",
            timeHm = "23:41",
            streakDays = 4,
            newBedtimeHm = "00:00",
        )
        assertThat(display.headline).isEqualTo("晚安 · 蕾")
        assertThat(display.pill).isEqualTo("23:41 出差独自入睡 · 连续 4 天")
        assertThat(display.icon).isEqualTo(GoodnightPillIcon.CHECK)
        assertThat(display.claimsSyncedSleep).isFalse()
        assertThat(display.headline).doesNotContain("米")
    }
}
