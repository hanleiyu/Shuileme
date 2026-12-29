package com.shuileme.app.domain

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class SyncStateMachineTest {
    private val localId = "device-lei"
    private val partnerId = "device-mi"

    private fun bound(): SyncSnapshot {
        return SyncStateMachine.reduce(
            SyncSnapshot(),
            SyncEvent.BindDevices(localId, partnerId),
        )
    }

    private fun started(now: Long = 1_000L, interval: Long = 60_000L, online: Boolean = true): SyncSnapshot {
        return SyncStateMachine.reduce(
            bound(),
            SyncEvent.StartSession(now, "2026-12-29", interval, online),
        )
    }

    @Test
    fun alarmStart_ringsLocally() {
        val state = started()
        assertThat(state.sessionActive).isTrue()
        assertThat(state.shouldRing).isTrue()
        assertThat(state.phase).isEqualTo(NightPhase.RINGING)
        assertThat(state.localReady).isFalse()
    }

    @Test
    fun singleSideReady_silencesLocal_andKeepsPartnerUnconfirmed() {
        var local = started()
        var partner = SyncStateMachine.reduce(
            SyncStateMachine.reduce(SyncSnapshot(), SyncEvent.BindDevices(partnerId, localId)),
            SyncEvent.StartSession(1_000L, "2026-12-29", 60_000L, true),
        )

        local = SyncStateMachine.reduce(local, SyncEvent.LocalConfirmReady)
        partner = SyncStateMachine.reduce(partner, SyncEvent.PartnerReady(true))

        assertThat(local.localReady).isTrue()
        assertThat(local.shouldRing).isFalse()
        assertThat(local.phase).isEqualTo(NightPhase.WAITING_PARTNER)
        assertThat(local.firstReadyDeviceId).isEqualTo(localId)

        assertThat(partner.localReady).isFalse()
        assertThat(partner.shouldRing).isTrue()
        assertThat(partner.phase).isEqualTo(NightPhase.LOCAL_UNCONFIRMED)
        assertThat(partner.firstReadyDeviceId).isEqualTo(localId)
    }

    @Test
    fun unconfirmedPartner_reringsEveryConfiguredInterval() {
        var partner = started(now = 0L, interval = 60_000L)
        partner = SyncStateMachine.reduce(partner, SyncEvent.PartnerReady(true))
        val genAfterReady = partner.ringGeneration

        partner = SyncStateMachine.reduce(partner, SyncEvent.Tick(nowMs = 59_000L, deltaMs = 59_000L))
        assertThat(partner.shouldRing).isTrue()
        assertThat(partner.ringGeneration).isEqualTo(genAfterReady)

        partner = SyncStateMachine.reduce(partner, SyncEvent.Tick(nowMs = 60_000L, deltaMs = 1_000L))
        assertThat(partner.shouldRing).isTrue()
        assertThat(partner.ringGeneration).isEqualTo(genAfterReady + 1)
        assertThat(partner.localReady).isFalse()
    }

    @Test
    fun readyPhone_doesNotRering() {
        var local = started(now = 0L, interval = 60_000L)
        local = SyncStateMachine.reduce(local, SyncEvent.LocalConfirmReady)
        val gen = local.ringGeneration
        local = SyncStateMachine.reduce(local, SyncEvent.Tick(nowMs = 120_000L, deltaMs = 120_000L))
        assertThat(local.shouldRing).isFalse()
        assertThat(local.ringGeneration).isEqualTo(gen)
    }

    @Test
    fun simultaneousHold_completesAtThreeSeconds() {
        var state = bothReadyHolding()
        state = SyncStateMachine.reduce(state, SyncEvent.Tick(nowMs = 2_000L, deltaMs = 2_000L))
        assertThat(state.phase).isEqualTo(NightPhase.BOTH_HOLDING)
        assertThat(state.holdElapsedMs).isEqualTo(2_000L)
        assertThat(state.sessionActive).isTrue()

        state = SyncStateMachine.reduce(state, SyncEvent.Tick(nowMs = 3_000L, deltaMs = 1_000L))
        assertThat(state.phase).isEqualTo(NightPhase.COMPLETED)
        assertThat(state.sessionActive).isFalse()
        assertThat(state.shouldRing).isFalse()
        assertThat(state.completedStatus).isEqualTo(RecordStatus.SYNCED)
        assertThat(state.firstReadyDeviceId).isEqualTo(localId)
    }

    @Test
    fun earlyRelease_resetsHoldProgress_keepsReady() {
        var state = bothReadyHolding()
        state = SyncStateMachine.reduce(state, SyncEvent.Tick(nowMs = 2_100L, deltaMs = 2_100L))
        assertThat(state.holdElapsedMs).isEqualTo(2_100L)

        state = SyncStateMachine.reduce(state, SyncEvent.LocalHoldUp)
        assertThat(state.holdElapsedMs).isEqualTo(0L)
        assertThat(state.localReady).isTrue()
        assertThat(state.partnerReady).isTrue()
        assertThat(state.phase).isEqualTo(NightPhase.BOTH_READY)
        assertThat(state.sessionActive).isTrue()
        assertThat(state.completedStatus).isNull()
    }

    @Test
    fun partnerRelease_alsoResetsHold() {
        var state = bothReadyHolding()
        state = SyncStateMachine.reduce(state, SyncEvent.Tick(nowMs = 1_500L, deltaMs = 1_500L))
        state = SyncStateMachine.reduce(state, SyncEvent.PartnerHolding(false))
        assertThat(state.holdElapsedMs).isEqualTo(0L)
        assertThat(state.localReady).isTrue()
        assertThat(state.partnerReady).isTrue()
        assertThat(state.phase).isEqualTo(NightPhase.BOTH_READY)
    }

    @Test
    fun businessTripOff_soloHoldNeverCompletesWhenUnpairedOrOffline() {
        var unpaired = SyncStateMachine.reduce(
            SyncSnapshot(businessTripMode = false),
            SyncEvent.StartSession(0L, "2026-12-29", 60_000L, partnerOnline = false, businessTripMode = false),
        )
        unpaired = SyncStateMachine.reduce(unpaired, SyncEvent.LocalHoldDown)
        unpaired = SyncStateMachine.reduce(unpaired, SyncEvent.Tick(nowMs = 3_000L, deltaMs = 3_000L))
        assertThat(unpaired.sessionActive).isTrue()
        assertThat(unpaired.phase).isNotEqualTo(NightPhase.COMPLETED)

        var offline = started(online = false)
        offline = SyncStateMachine.reduce(offline, SyncEvent.SetBusinessTripMode(false))
        offline = SyncStateMachine.reduce(offline, SyncEvent.LocalHoldDown)
        offline = SyncStateMachine.reduce(offline, SyncEvent.Tick(nowMs = 3_000L, deltaMs = 3_000L))
        assertThat(offline.sessionActive).isTrue()
        assertThat(offline.phase).isNotEqualTo(NightPhase.COMPLETED)
        assertThat(offline.holdElapsedMs).isEqualTo(0L)
    }

    @Test
    fun businessTripOn_soloThreeSecondHoldCompletes() {
        var state = SyncStateMachine.reduce(
            SyncSnapshot(localDeviceId = localId),
            SyncEvent.BindDevices(localId, ""),
        )
        state = SyncStateMachine.reduce(
            state,
            SyncEvent.StartSession(0L, "2026-12-29", 60_000L, partnerOnline = false, businessTripMode = true),
        )
        state = SyncStateMachine.reduce(state, SyncEvent.LocalHoldDown)
        state = SyncStateMachine.reduce(state, SyncEvent.Tick(nowMs = 2_000L, deltaMs = 2_000L))
        assertThat(state.sessionActive).isTrue()
        assertThat(state.holdElapsedMs).isEqualTo(2_000L)
        assertThat(state.shouldRing).isFalse()

        state = SyncStateMachine.reduce(state, SyncEvent.Tick(nowMs = 3_000L, deltaMs = 1_000L))
        assertThat(state.phase).isEqualTo(NightPhase.COMPLETED)
        assertThat(state.sessionActive).isFalse()
        assertThat(state.completedStatus).isEqualTo(RecordStatus.SYNCED)
        assertThat(state.completionKind).isEqualTo(CompletionKind.BUSINESS_TRIP)
        assertThat(state.firstReadyDeviceId).isEqualTo(localId)
    }

    @Test
    fun businessTripOn_earlyReleaseResetsHold() {
        var state = SyncStateMachine.reduce(
            bound(),
            SyncEvent.StartSession(0L, "2026-12-29", 60_000L, partnerOnline = false, businessTripMode = true),
        )
        state = SyncStateMachine.reduce(state, SyncEvent.LocalHoldDown)
        state = SyncStateMachine.reduce(state, SyncEvent.Tick(nowMs = 1_800L, deltaMs = 1_800L))
        assertThat(state.holdElapsedMs).isEqualTo(1_800L)
        state = SyncStateMachine.reduce(state, SyncEvent.LocalHoldUp)
        assertThat(state.holdElapsedMs).isEqualTo(0L)
        assertThat(state.sessionActive).isTrue()
        assertThat(state.phase).isNotEqualTo(NightPhase.COMPLETED)
        assertThat(state.localReady).isTrue()
    }

    @Test
    fun unpairedHold_neverCompletesEvenAfterTenSeconds() {
        var state = SyncStateMachine.reduce(
            SyncSnapshot(),
            SyncEvent.StartSession(0L, "2026-12-29", 60_000L, partnerOnline = false),
        )
        state = SyncStateMachine.reduce(state, SyncEvent.LocalHoldDown)
        state = SyncStateMachine.reduce(state, SyncEvent.Tick(nowMs = 5_000L, deltaMs = 5_000L))
        assertThat(state.sessionActive).isTrue()
        assertThat(state.phase).isNotEqualTo(NightPhase.COMPLETED)
        assertThat(state.holdElapsedMs).isEqualTo(0L)
        assertThat(state.completedStatus).isNull()

        state = SyncStateMachine.reduce(state, SyncEvent.Tick(nowMs = 10_000L, deltaMs = 5_000L))
        assertThat(state.sessionActive).isTrue()
        assertThat(state.phase).isNotEqualTo(NightPhase.COMPLETED)
        assertThat(state.completedStatus).isNull()
    }

    @Test
    fun partnerOfflineHold_neverCompletesEvenAfterTenSeconds() {
        var state = started(online = false)
        state = SyncStateMachine.reduce(state, SyncEvent.LocalConfirmReady)
        state = SyncStateMachine.reduce(state, SyncEvent.LocalHoldDown)
        state = SyncStateMachine.reduce(state, SyncEvent.PartnerReady(true))
        state = SyncStateMachine.reduce(state, SyncEvent.PartnerHolding(true))
        state = SyncStateMachine.reduce(state, SyncEvent.Tick(nowMs = 5_000L, deltaMs = 5_000L))
        assertThat(state.sessionActive).isTrue()
        assertThat(state.phase).isNotEqualTo(NightPhase.COMPLETED)
        assertThat(state.holdElapsedMs).isEqualTo(0L)

        state = SyncStateMachine.reduce(state, SyncEvent.Tick(nowMs = 10_000L, deltaMs = 5_000L))
        assertThat(state.sessionActive).isTrue()
        assertThat(state.phase).isNotEqualTo(NightPhase.COMPLETED)
        assertThat(state.completedStatus).isNull()
    }

    @Test
    fun delayRequest_approvalSilencesAndMarksApprovedDelay() {
        var state = started()
        state = SyncStateMachine.reduce(state, SyncEvent.LocalDelayRequest)
        assertThat(state.delayOutgoingPending).isTrue()

        state = SyncStateMachine.reduce(state, SyncEvent.DelayDecision(accepted = true))
        assertThat(state.delayOutgoingPending).isFalse()
        assertThat(state.tonightDelayApproved).isTrue()
        assertThat(state.shouldRing).isFalse()
        assertThat(state.sessionActive).isFalse()
        assertThat(state.phase).isEqualTo(NightPhase.DELAY_APPROVED)
        assertThat(state.completedStatus).isEqualTo(RecordStatus.APPROVED_DELAY)
    }

    @Test
    fun delayRejection_keepsAlarmSession() {
        var state = started()
        state = SyncStateMachine.reduce(state, SyncEvent.IncomingDelayRequest)
        assertThat(state.delayIncomingPending).isTrue()
        state = SyncStateMachine.reduce(state, SyncEvent.DelayDecision(accepted = false))
        assertThat(state.delayIncomingPending).isFalse()
        assertThat(state.tonightDelayApproved).isFalse()
        assertThat(state.sessionActive).isTrue()
        assertThat(state.shouldRing).isTrue()
        assertThat(state.completedStatus).isNull()
    }

    @Test
    fun firstReady_attributesWhoeverConfirmedFirst() {
        var partnerFirst = started()
        partnerFirst = SyncStateMachine.reduce(partnerFirst, SyncEvent.PartnerReady(true))
        partnerFirst = SyncStateMachine.reduce(partnerFirst, SyncEvent.LocalConfirmReady)
        assertThat(partnerFirst.firstReadyDeviceId).isEqualTo(partnerId)

        var localFirst = started()
        localFirst = SyncStateMachine.reduce(localFirst, SyncEvent.LocalHoldDown)
        localFirst = SyncStateMachine.reduce(localFirst, SyncEvent.PartnerReady(true))
        assertThat(localFirst.firstReadyDeviceId).isEqualTo(localId)
    }

    @Test
    fun holdStart_alsoMarksReadyAndSilences() {
        var state = started()
        state = SyncStateMachine.reduce(state, SyncEvent.LocalHoldDown)
        assertThat(state.localReady).isTrue()
        assertThat(state.shouldRing).isFalse()
        assertThat(state.localHolding).isTrue()
    }

    @Test
    fun delayedNight_completesAsApprovedDelay() {
        var state = started()
        state = SyncStateMachine.reduce(state, SyncEvent.MarkTonightDelayApproved)
        state = bothReadyHolding(state)
        state = SyncStateMachine.reduce(state, SyncEvent.Tick(nowMs = 3_000L, deltaMs = 3_000L))
        assertThat(state.completedStatus).isEqualTo(RecordStatus.APPROVED_DELAY)
    }

    @Test
    fun earlyReady_marksLocalReadyWithoutStartingAlarmSession() {
        var state = bound()
        state = SyncStateMachine.reduce(state, SyncEvent.LocalEarlyReady("2026-12-29"))
        assertThat(state.earlyReady).isTrue()
        assertThat(state.localReady).isTrue()
        assertThat(state.sessionActive).isFalse()
        assertThat(state.shouldRing).isFalse()
        assertThat(state.phase).isNotEqualTo(NightPhase.COMPLETED)
        assertThat(state.partnerReady).isFalse()
    }

    @Test
    fun cancelEarlyReady_clearsLocalReadyBeforeBedtime() {
        var state = bound()
        state = SyncStateMachine.reduce(state, SyncEvent.LocalEarlyReady("2026-12-29"))
        state = SyncStateMachine.reduce(state, SyncEvent.CancelLocalEarlyReady)
        assertThat(state.earlyReady).isFalse()
        assertThat(state.localReady).isFalse()
        assertThat(state.sessionActive).isFalse()
        assertThat(state.phase).isNotEqualTo(NightPhase.COMPLETED)
    }

    @Test
    fun bothEarlyReady_completesSyncedAndKeepsFirstReady() {
        var local = bound()
        local = SyncStateMachine.reduce(local, SyncEvent.LocalEarlyReady("2026-12-29"))
        local = SyncStateMachine.reduce(local, SyncEvent.PartnerEarlyReady(true, "2026-12-29"))
        assertThat(local.phase).isEqualTo(NightPhase.COMPLETED)
        assertThat(local.completedStatus).isEqualTo(RecordStatus.SYNCED)
        assertThat(local.completionKind).isEqualTo(CompletionKind.DUAL_SYNC)
        assertThat(local.firstReadyDeviceId).isEqualTo(localId)
        assertThat(local.shouldRing).isFalse()
        assertThat(local.sessionActive).isFalse()

        var partner = SyncStateMachine.reduce(
            SyncSnapshot(),
            SyncEvent.BindDevices(partnerId, localId),
        )
        partner = SyncStateMachine.reduce(partner, SyncEvent.PartnerEarlyReady(true, "2026-12-29"))
        assertThat(partner.partnerReady).isTrue()
        assertThat(partner.sessionActive).isFalse()
        assertThat(partner.shouldRing).isFalse()
        partner = SyncStateMachine.reduce(partner, SyncEvent.LocalEarlyReady("2026-12-29"))
        assertThat(partner.phase).isEqualTo(NightPhase.COMPLETED)
        assertThat(partner.firstReadyDeviceId).isEqualTo(localId)
    }

    @Test
    fun earlyReady_carriesSilentIntoBedtimeWhilePartnerStillRings() {
        var readySide = bound()
        readySide = SyncStateMachine.reduce(readySide, SyncEvent.LocalEarlyReady("2026-12-29"))
        readySide = SyncStateMachine.reduce(
            readySide,
            SyncEvent.StartSession(0L, "2026-12-29", 60_000L, partnerOnline = true),
        )
        assertThat(readySide.sessionActive).isTrue()
        assertThat(readySide.localReady).isTrue()
        assertThat(readySide.shouldRing).isFalse()
        assertThat(readySide.phase).isEqualTo(NightPhase.WAITING_PARTNER)

        var ringingSide = SyncStateMachine.reduce(
            SyncSnapshot(),
            SyncEvent.BindDevices(partnerId, localId),
        )
        ringingSide = SyncStateMachine.reduce(ringingSide, SyncEvent.PartnerEarlyReady(true, "2026-12-29"))
        ringingSide = SyncStateMachine.reduce(
            ringingSide,
            SyncEvent.StartSession(0L, "2026-12-29", 60_000L, partnerOnline = true),
        )
        assertThat(ringingSide.sessionActive).isTrue()
        assertThat(ringingSide.localReady).isFalse()
        assertThat(ringingSide.partnerReady).isTrue()
        assertThat(ringingSide.shouldRing).isTrue()
        ringingSide = SyncStateMachine.reduce(ringingSide, SyncEvent.Tick(nowMs = 60_000L, deltaMs = 60_000L))
        assertThat(ringingSide.shouldRing).isTrue()
        assertThat(ringingSide.ringGeneration).isGreaterThan(1)
    }

    @Test
    fun businessTrip_oneTapEarlyReadyCompletesSolo() {
        var state = SyncStateMachine.reduce(
            SyncSnapshot(localDeviceId = localId, businessTripMode = true),
            SyncEvent.BindDevices(localId, ""),
        )
        state = SyncStateMachine.reduce(state, SyncEvent.SetBusinessTripMode(true))
        state = SyncStateMachine.reduce(state, SyncEvent.LocalEarlyReady("2026-12-29"))
        assertThat(state.phase).isEqualTo(NightPhase.COMPLETED)
        assertThat(state.sessionActive).isFalse()
        assertThat(state.shouldRing).isFalse()
        assertThat(state.completedStatus).isEqualTo(RecordStatus.SYNCED)
        assertThat(state.completionKind).isEqualTo(CompletionKind.BUSINESS_TRIP)
        assertThat(state.firstReadyDeviceId).isEqualTo(localId)
    }

    private fun bothReadyHolding(seed: SyncSnapshot = started()): SyncSnapshot {
        var state = seed
        state = SyncStateMachine.reduce(state, SyncEvent.LocalConfirmReady)
        state = SyncStateMachine.reduce(state, SyncEvent.PartnerReady(true))
        state = SyncStateMachine.reduce(state, SyncEvent.LocalHoldDown)
        state = SyncStateMachine.reduce(state, SyncEvent.PartnerHolding(true))
        return state
    }
}
