package com.shuileme.app.domain

sealed interface SyncEvent {
    data class BindDevices(val localDeviceId: String, val partnerDeviceId: String) : SyncEvent
    data class StartSession(
        val nowMs: Long,
        val sessionDate: String,
        val reringIntervalMs: Long,
        val partnerOnline: Boolean,
        val businessTripMode: Boolean = false,
    ) : SyncEvent
    data class SetBusinessTripMode(val enabled: Boolean) : SyncEvent
    data object LocalConfirmReady : SyncEvent
    data object LocalHoldDown : SyncEvent
    data object LocalHoldUp : SyncEvent
    data class PartnerReady(val ready: Boolean) : SyncEvent
    data class PartnerHolding(val holding: Boolean) : SyncEvent
    data class PartnerOnline(val online: Boolean) : SyncEvent
    data class Tick(val nowMs: Long, val deltaMs: Long) : SyncEvent
    data object LocalDelayRequest : SyncEvent
    data object IncomingDelayRequest : SyncEvent
    data class DelayDecision(val accepted: Boolean) : SyncEvent
    data object MarkTonightDelayApproved : SyncEvent
    data object ResetSession : SyncEvent
    data class RestoreNightFlags(
        val nightDate: String,
        val localEarlyReady: Boolean,
        val partnerEarlyReady: Boolean,
        val tonightCompleted: Boolean,
    ) : SyncEvent
    data class LocalEarlyReady(val sessionDate: String) : SyncEvent
    data object CancelLocalEarlyReady : SyncEvent
    data class PartnerEarlyReady(val ready: Boolean, val sessionDate: String) : SyncEvent
}

object SyncStateMachine {
    const val HOLD_TARGET_MS = 3_000L

    fun reduce(state: SyncSnapshot, event: SyncEvent): SyncSnapshot {
        return when (event) {
            is SyncEvent.BindDevices -> state.copy(
                localDeviceId = event.localDeviceId,
                partnerDeviceId = event.partnerDeviceId,
            )
            is SyncEvent.StartSession -> startSession(state, event)
            is SyncEvent.SetBusinessTripMode -> state.copy(businessTripMode = event.enabled)
            SyncEvent.LocalConfirmReady -> markLocalReady(state)
            SyncEvent.LocalHoldDown -> onLocalHoldDown(state)
            SyncEvent.LocalHoldUp -> onLocalHoldUp(state)
            is SyncEvent.PartnerReady -> onPartnerReady(state, event.ready)
            is SyncEvent.PartnerHolding -> onPartnerHolding(state, event.holding)
            is SyncEvent.PartnerOnline -> onPartnerOnline(state, event.online)
            is SyncEvent.Tick -> onTick(state, event.nowMs, event.deltaMs)
            SyncEvent.LocalDelayRequest -> state.copy(delayOutgoingPending = true)
            SyncEvent.IncomingDelayRequest -> state.copy(delayIncomingPending = true)
            is SyncEvent.DelayDecision -> onDelayDecision(state, event.accepted)
            SyncEvent.MarkTonightDelayApproved -> state.copy(tonightDelayApproved = true)
            is SyncEvent.RestoreNightFlags -> restoreNightFlags(state, event)
            is SyncEvent.LocalEarlyReady -> onLocalEarlyReady(state, event.sessionDate)
            SyncEvent.CancelLocalEarlyReady -> onCancelLocalEarlyReady(state)
            is SyncEvent.PartnerEarlyReady -> onPartnerEarlyReady(state, event.ready, event.sessionDate)
            SyncEvent.ResetSession -> state.copy(
                phase = NightPhase.IDLE,
                sessionActive = false,
                localReady = state.earlyReady,
                partnerReady = state.partnerEarlyReady,
                localHolding = false,
                partnerHolding = false,
                holdElapsedMs = 0L,
                shouldRing = false,
                delayOutgoingPending = false,
                delayIncomingPending = false,
                completedStatus = null,
                completionKind = CompletionKind.NONE,
            )
        }
    }

    private fun startSession(state: SyncSnapshot, event: SyncEvent.StartSession): SyncSnapshot {
        val sameNight = state.earlyNightDate == event.sessionDate || state.sessionDate == event.sessionDate
        val localReady = sameNight && state.earlyReady
        val partnerReady = sameNight && state.partnerEarlyReady
        val firstReady = if (sameNight) state.firstReadyDeviceId else null
        val started = state.copy(
            phase = NightPhase.RINGING,
            sessionActive = true,
            localReady = localReady,
            partnerReady = partnerReady,
            localHolding = false,
            partnerHolding = false,
            holdElapsedMs = 0L,
            firstReadyDeviceId = firstReady,
            partnerOnline = event.partnerOnline,
            businessTripMode = event.businessTripMode,
            shouldRing = !localReady,
            ringGeneration = state.ringGeneration + 1,
            reringIntervalMs = event.reringIntervalMs,
            lastRingAtMs = event.nowMs,
            delayOutgoingPending = false,
            delayIncomingPending = false,
            completedStatus = null,
            completionKind = CompletionKind.NONE,
            sessionDate = event.sessionDate,
            earlyNightDate = event.sessionDate,
        )
        return refreshPhase(started)
    }

    private fun restoreNightFlags(state: SyncSnapshot, event: SyncEvent.RestoreNightFlags): SyncSnapshot {
        if (state.sessionActive || state.phase == NightPhase.COMPLETED || state.phase == NightPhase.DELAY_APPROVED) {
            return state.copy(
                earlyNightDate = event.nightDate,
                earlyReady = event.localEarlyReady || state.earlyReady,
                partnerEarlyReady = event.partnerEarlyReady || state.partnerEarlyReady,
            )
        }
        return state.copy(
            earlyNightDate = event.nightDate,
            earlyReady = event.localEarlyReady,
            partnerEarlyReady = event.partnerEarlyReady,
            sessionDate = event.nightDate,
            localReady = event.localEarlyReady,
            partnerReady = event.partnerEarlyReady,
            shouldRing = false,
        )
    }

    private fun onLocalEarlyReady(state: SyncSnapshot, sessionDate: String): SyncSnapshot {
        if (state.phase == NightPhase.COMPLETED) return state
        if (state.sessionActive) return markLocalReady(state)
        val first = state.firstReadyDeviceId
            ?: state.localDeviceId.ifBlank { null }
        val next = state.copy(
            earlyReady = true,
            localReady = true,
            shouldRing = false,
            sessionActive = false,
            sessionDate = sessionDate,
            earlyNightDate = sessionDate,
            firstReadyDeviceId = first,
            phase = NightPhase.IDLE,
        )
        if (next.businessTripMode) {
            return completeEarly(next, CompletionKind.BUSINESS_TRIP)
        }
        if (next.partnerEarlyReady) {
            return completeEarly(next, CompletionKind.DUAL_SYNC)
        }
        return next
    }

    private fun onCancelLocalEarlyReady(state: SyncSnapshot): SyncSnapshot {
        if (state.phase == NightPhase.COMPLETED || state.sessionActive) return state
        return state.copy(
            earlyReady = false,
            localReady = false,
            shouldRing = false,
            firstReadyDeviceId = if (state.partnerEarlyReady) state.partnerDeviceId.ifBlank { null } else null,
        )
    }

    private fun onPartnerEarlyReady(state: SyncSnapshot, ready: Boolean, sessionDate: String): SyncSnapshot {
        if (state.sessionActive) return onPartnerReady(state, ready)
        if (state.phase == NightPhase.COMPLETED) return state
        val first = if (ready) {
            state.firstReadyDeviceId ?: state.partnerDeviceId.ifBlank { null }
        } else if (state.earlyReady) {
            state.localDeviceId.ifBlank { null }
        } else {
            null
        }
        val next = state.copy(
            partnerEarlyReady = ready,
            partnerReady = ready,
            sessionDate = sessionDate,
            earlyNightDate = sessionDate,
            firstReadyDeviceId = first,
        )
        if (ready && next.earlyReady && !next.businessTripMode) {
            return completeEarly(next, CompletionKind.DUAL_SYNC)
        }
        return next
    }

    private fun completeEarly(state: SyncSnapshot, kind: CompletionKind): SyncSnapshot {
        return state.copy(
            phase = NightPhase.COMPLETED,
            sessionActive = false,
            shouldRing = false,
            localReady = true,
            partnerReady = kind == CompletionKind.DUAL_SYNC || state.partnerReady,
            localHolding = false,
            partnerHolding = false,
            holdElapsedMs = 0L,
            completedStatus = RecordStatus.SYNCED,
            completionKind = kind,
            firstReadyDeviceId = state.firstReadyDeviceId
                ?: state.localDeviceId.ifBlank { null },
        )
    }

    private fun markLocalReady(state: SyncSnapshot): SyncSnapshot {
        if (!state.sessionActive || state.phase == NightPhase.COMPLETED) return state
        val first = state.firstReadyDeviceId
            ?: if (!state.localReady) state.localDeviceId.ifBlank { null } else state.firstReadyDeviceId
        return refreshPhase(
            state.copy(
                localReady = true,
                shouldRing = false,
                firstReadyDeviceId = first ?: state.localDeviceId,
            ),
        )
    }

    private fun onLocalHoldDown(state: SyncSnapshot): SyncSnapshot {
        if (!state.sessionActive) return state
        val ready = markLocalReady(state)
        return refreshHold(ready.copy(localHolding = true))
    }

    private fun onLocalHoldUp(state: SyncSnapshot): SyncSnapshot {
        if (!state.sessionActive) return state
        return refreshHold(
            state.copy(
                localHolding = false,
                holdElapsedMs = 0L,
            ),
        )
    }

    private fun onPartnerReady(state: SyncSnapshot, ready: Boolean): SyncSnapshot {
        if (!state.sessionActive) return state
        if (!ready) {
            return refreshPhase(
                state.copy(
                    partnerReady = false,
                    partnerHolding = false,
                    holdElapsedMs = if (state.businessTripMode) state.holdElapsedMs else 0L,
                ),
            )
        }
        val first = state.firstReadyDeviceId
            ?: if (!state.partnerReady) state.partnerDeviceId.ifBlank { null } else state.firstReadyDeviceId
        return refreshPhase(
            state.copy(
                partnerReady = true,
                firstReadyDeviceId = first ?: state.partnerDeviceId,
            ),
        )
    }

    private fun onPartnerHolding(state: SyncSnapshot, holding: Boolean): SyncSnapshot {
        if (!state.sessionActive) return state
        val next = if (holding) {
            val ready = onPartnerReady(state, true)
            ready.copy(partnerHolding = true)
        } else {
            state.copy(
                partnerHolding = false,
                holdElapsedMs = if (state.businessTripMode) state.holdElapsedMs else 0L,
            )
        }
        return refreshHold(next)
    }

    private fun onPartnerOnline(state: SyncSnapshot, online: Boolean): SyncSnapshot {
        val next = state.copy(
            partnerOnline = online,
            partnerHolding = if (online) state.partnerHolding else false,
            holdElapsedMs = if (online || state.businessTripMode) state.holdElapsedMs else 0L,
        )
        return refreshHold(next)
    }

    private fun onTick(state: SyncSnapshot, nowMs: Long, deltaMs: Long): SyncSnapshot {
        if (!state.sessionActive || state.phase == NightPhase.COMPLETED) return state
        var next = state

        if (!next.localReady && next.sessionActive) {
            val elapsed = nowMs - next.lastRingAtMs
            if (elapsed >= next.reringIntervalMs) {
                next = next.copy(
                    shouldRing = true,
                    ringGeneration = next.ringGeneration + 1,
                    lastRingAtMs = nowMs,
                )
            } else if (!next.shouldRing) {
                next = next.copy(shouldRing = true)
            }
        }

        val soloHolding = next.businessTripMode && next.localHolding
        val bothHolding = canAdvanceDualHold(next)
        if (soloHolding) {
            val held = next.holdElapsedMs + deltaMs
            next = next.copy(holdElapsedMs = held, localReady = true, shouldRing = false)
            if (held >= HOLD_TARGET_MS) {
                return completeBusinessTrip(next)
            }
        } else if (bothHolding) {
            val held = next.holdElapsedMs + deltaMs
            next = next.copy(
                holdElapsedMs = held,
                phase = NightPhase.BOTH_HOLDING,
            )
            if (held >= HOLD_TARGET_MS) {
                return complete(next)
            }
        } else {
            next = next.copy(holdElapsedMs = 0L)
            if (next.phase == NightPhase.BOTH_HOLDING) {
                next = refreshPhase(next)
            }
        }

        return next
    }

    private fun onDelayDecision(state: SyncSnapshot, accepted: Boolean): SyncSnapshot {
        val cleared = state.copy(
            delayOutgoingPending = false,
            delayIncomingPending = false,
        )
        if (!accepted) return cleared
        if (state.partnerDeviceId.isBlank() || !state.partnerOnline) return cleared
        return cleared.copy(
            tonightDelayApproved = true,
            sessionActive = false,
            shouldRing = false,
            localHolding = false,
            partnerHolding = false,
            holdElapsedMs = 0L,
            phase = NightPhase.DELAY_APPROVED,
            completedStatus = RecordStatus.APPROVED_DELAY,
            completionKind = CompletionKind.APPROVED_DELAY,
        )
    }

    private fun completeBusinessTrip(state: SyncSnapshot): SyncSnapshot {
        if (!state.businessTripMode || !state.localHolding) return state
        return state.copy(
            phase = NightPhase.COMPLETED,
            sessionActive = false,
            shouldRing = false,
            localReady = true,
            localHolding = false,
            partnerHolding = false,
            holdElapsedMs = HOLD_TARGET_MS,
            firstReadyDeviceId = state.localDeviceId.ifBlank { state.firstReadyDeviceId },
            completedStatus = RecordStatus.SYNCED,
            completionKind = CompletionKind.BUSINESS_TRIP,
        )
    }

    private fun complete(state: SyncSnapshot): SyncSnapshot {
        if (!canAdvanceDualHold(state)) return state
        val status = if (state.tonightDelayApproved) {
            RecordStatus.APPROVED_DELAY
        } else {
            RecordStatus.SYNCED
        }
        val kind = if (state.tonightDelayApproved) {
            CompletionKind.APPROVED_DELAY
        } else {
            CompletionKind.DUAL_SYNC
        }
        return state.copy(
            phase = NightPhase.COMPLETED,
            sessionActive = false,
            shouldRing = false,
            localHolding = false,
            partnerHolding = false,
            holdElapsedMs = HOLD_TARGET_MS,
            completedStatus = status,
            completionKind = kind,
        )
    }

    private fun canAdvanceDualHold(state: SyncSnapshot): Boolean {
        return state.sessionActive &&
            state.partnerDeviceId.isNotBlank() &&
            state.partnerOnline &&
            state.localReady &&
            state.partnerReady &&
            state.localHolding &&
            state.partnerHolding
    }

    private fun refreshHold(state: SyncSnapshot): SyncSnapshot {
        if (state.businessTripMode && state.localHolding) {
            return state.copy(localReady = true, shouldRing = false)
        }
        val bothHolding = canAdvanceDualHold(state)
        return if (bothHolding) {
            state.copy(phase = NightPhase.BOTH_HOLDING)
        } else {
            refreshPhase(state.copy(holdElapsedMs = 0L))
        }
    }

    private fun refreshPhase(state: SyncSnapshot): SyncSnapshot {
        if (!state.sessionActive) return state
        if (state.phase == NightPhase.COMPLETED || state.phase == NightPhase.DELAY_APPROVED) return state
        val phase = when {
            state.localReady && state.partnerReady &&
            state.localHolding && state.partnerHolding &&
            state.partnerOnline && state.partnerDeviceId.isNotBlank() ->
                NightPhase.BOTH_HOLDING
            state.localReady && state.partnerReady -> NightPhase.BOTH_READY
            state.localReady && !state.partnerReady -> NightPhase.WAITING_PARTNER
            !state.localReady && state.partnerReady -> NightPhase.LOCAL_UNCONFIRMED
            else -> NightPhase.RINGING
        }
        return state.copy(phase = phase)
    }
}
