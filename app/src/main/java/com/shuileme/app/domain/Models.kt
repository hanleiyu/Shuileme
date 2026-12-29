package com.shuileme.app.domain

enum class RecordStatus {
    SYNCED,
    APPROVED_DELAY,
    TIMEOUT,
}

enum class CompletionKind {
    NONE,
    DUAL_SYNC,
    APPROVED_DELAY,
    BUSINESS_TRIP,
}

enum class NightPhase {
    IDLE,
    RINGING,
    WAITING_PARTNER,
    LOCAL_UNCONFIRMED,
    BOTH_READY,
    BOTH_HOLDING,
    COMPLETED,
    DELAY_APPROVED,
}

data class SleepRecord(
    val date: String,
    val status: RecordStatus,
    val firstReadyDeviceId: String?,
    val completedAtEpochMs: Long,
)

data class SyncSnapshot(
    val phase: NightPhase = NightPhase.IDLE,
    val sessionActive: Boolean = false,
    val localDeviceId: String = "",
    val partnerDeviceId: String = "",
    val localReady: Boolean = false,
    val partnerReady: Boolean = false,
    val localHolding: Boolean = false,
    val partnerHolding: Boolean = false,
    val holdElapsedMs: Long = 0L,
    val firstReadyDeviceId: String? = null,
    val partnerOnline: Boolean = true,
    val businessTripMode: Boolean = false,
    val shouldRing: Boolean = false,
    val ringGeneration: Int = 0,
    val reringIntervalMs: Long = 60_000L,
    val lastRingAtMs: Long = 0L,
    val delayOutgoingPending: Boolean = false,
    val delayIncomingPending: Boolean = false,
    val tonightDelayApproved: Boolean = false,
    val completedStatus: RecordStatus? = null,
    val completionKind: CompletionKind = CompletionKind.NONE,
    val sessionDate: String = "",
    val earlyReady: Boolean = false,
    val partnerEarlyReady: Boolean = false,
    val earlyNightDate: String = "",
) {
    val holdProgress: Float
        get() = (holdElapsedMs.toFloat() / SyncStateMachine.HOLD_TARGET_MS).coerceIn(0f, 1f)

    val remainingHoldSeconds: Float
        get() = ((SyncStateMachine.HOLD_TARGET_MS - holdElapsedMs).coerceAtLeast(0L) / 1000f)
}
