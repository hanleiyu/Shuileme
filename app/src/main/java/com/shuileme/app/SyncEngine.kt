package com.shuileme.app

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.shuileme.app.alarm.AlarmForegroundService
import com.shuileme.app.alarm.AlarmScheduler
import com.shuileme.app.data.SleepRecordDao
import com.shuileme.app.data.SleepRecordEntity
import com.shuileme.app.data.UserPreferences
import com.shuileme.app.data.UserSettings
import com.shuileme.app.domain.NightDate
import com.shuileme.app.domain.RecordStatus
import com.shuileme.app.domain.SleepRecord
import com.shuileme.app.domain.SyncEvent
import com.shuileme.app.domain.SyncSnapshot
import com.shuileme.app.domain.SyncStateMachine
import com.shuileme.app.lan.LanCoordinator
import com.shuileme.app.protocol.HistoryRecordDto
import com.shuileme.app.protocol.LanMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.LocalDateTime

data class PairPrompt(
    val deviceId: String,
    val nickname: String,
    val ip: String,
)

data class DelayPrompt(
    val nickname: String,
    val minutes: Int,
)

class SyncEngine(
    private val context: Context,
    private val preferences: UserPreferences,
    private val dao: SleepRecordDao,
    private val lan: LanCoordinator,
    private val alarmScheduler: AlarmScheduler,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _snapshot = MutableStateFlow(SyncSnapshot())
    val snapshot: StateFlow<SyncSnapshot> = _snapshot

    private val _settings = MutableStateFlow(UserSettings())
    val settings: StateFlow<UserSettings> = _settings

    private val _records = MutableStateFlow<List<SleepRecord>>(emptyList())
    val records: StateFlow<List<SleepRecord>> = _records

    private val _pairPrompt = MutableStateFlow<PairPrompt?>(null)
    val pairPrompt: StateFlow<PairPrompt?> = _pairPrompt

    private val _delayPrompt = MutableStateFlow<DelayPrompt?>(null)
    val delayPrompt: StateFlow<DelayPrompt?> = _delayPrompt

    private val _pairRejected = MutableStateFlow(false)
    val pairRejected: StateFlow<Boolean> = _pairRejected

    @Volatile
    var latestSettings: UserSettings = UserSettings()
        private set

    private var tickJob: Job? = null
    private var applyingRemoteSchedule = false

    fun start() {
        scope.launch {
            val deviceId = preferences.ensureDeviceId()
            preferences.settings.collect { settings ->
                latestSettings = settings
                _settings.value = settings
                lan.updateIdentity(deviceId, settings.displayLocalName)
                lan.updatePartner(settings.partnerDeviceId, settings.partnerLastIp)
                dispatch(SyncEvent.BindDevices(deviceId, settings.partnerDeviceId))
                dispatch(SyncEvent.SetBusinessTripMode(settings.businessTripMode))
                val night = NightDate.of(LocalDateTime.now()).toString()
                dispatch(
                    SyncEvent.RestoreNightFlags(
                        nightDate = night,
                        localEarlyReady = settings.isEarlyReadyTonight(),
                        partnerEarlyReady = settings.isPartnerEarlyReadyTonight(),
                        tonightCompleted = settings.isTonightSleepCompleted(),
                    ),
                )
                if (settings.onboardingDone) {
                    lan.start(deviceId, settings.displayLocalName)
                }
                alarmScheduler.reschedule(settings)
            }
        }
        scope.launch {
            dao.observeAll().collect { rows ->
                _records.value = rows.map { it.toDomain() }
            }
        }
        scope.launch {
            lan.connected.collect { online ->
                val paired = latestSettings.partnerDeviceId.isNotBlank()
                dispatch(SyncEvent.PartnerOnline(paired && online))
                if (online) {
                    lan.send(LanMessage.Hello(latestSettings.localDeviceId, latestSettings.displayLocalName))
                    lan.send(currentScheduleMessage())
                    lan.send(
                        LanMessage.HistorySync(
                            _records.value.map {
                                HistoryRecordDto(it.date, it.status.name, it.firstReadyDeviceId, it.completedAtEpochMs)
                            },
                        ),
                    )
                    if (_snapshot.value.sessionActive || latestSettings.isEarlyReadyTonight()) {
                        lan.send(
                            LanMessage.ReadyState(
                                latestSettings.localDeviceId,
                                _snapshot.value.localReady || latestSettings.isEarlyReadyTonight(),
                                _snapshot.value.sessionDate.ifBlank { NightDate.of(LocalDateTime.now()).toString() },
                            ),
                        )
                    }
                }
            }
        }
        scope.launch {
            lan.incoming.collect { handleIncoming(it) }
        }
        startTicker()
    }

    fun startAlarmSession(settings: UserSettings = latestSettings) {
        if (settings.localDeviceId.isNotBlank() || settings.onboardingDone) {
            latestSettings = settings
            _settings.value = settings
        }
        val now = LocalDateTime.now()
        val date = NightDate.of(now).toString()
        if (latestSettings.isTonightSleepCompleted(now) || _snapshot.value.phase == com.shuileme.app.domain.NightPhase.COMPLETED) {
            return
        }
        dispatch(
            SyncEvent.RestoreNightFlags(
                nightDate = date,
                localEarlyReady = latestSettings.isEarlyReadyTonight(now),
                partnerEarlyReady = latestSettings.isPartnerEarlyReadyTonight(now),
                tonightCompleted = false,
            ),
        )
        val interval = latestSettings.reringIntervalMinutes.coerceAtLeast(1) * 60_000L
        val online = latestSettings.partnerDeviceId.isNotBlank() && lan.connected.value
        dispatch(
            SyncEvent.StartSession(
                nowMs = System.currentTimeMillis(),
                sessionDate = date,
                reringIntervalMs = interval,
                partnerOnline = online,
                businessTripMode = latestSettings.businessTripMode,
            ),
        )
        if (latestSettings.tonightDelayDate == date && latestSettings.tonightDelayMinutes > 0) {
            dispatch(SyncEvent.MarkTonightDelayApproved)
        }
        if (_snapshot.value.localReady) {
            scope.launch {
                lan.send(
                    LanMessage.ReadyState(
                        latestSettings.localDeviceId,
                        true,
                        date,
                    ),
                )
            }
        } else {
            scope.launch {
                lan.send(LanMessage.SessionStart(date, latestSettings.localDeviceId))
            }
        }
        if (_snapshot.value.shouldRing) {
            ContextCompat.startForegroundService(
                context,
                Intent(context, AlarmForegroundService::class.java).setAction(AlarmForegroundService.ACTION_START),
            )
        }
    }

    fun prepareEarly() {
        val now = LocalDateTime.now()
        val date = NightDate.of(now).toString()
        if (latestSettings.isTonightSleepCompleted(now)) return
        dispatch(SyncEvent.SetBusinessTripMode(latestSettings.businessTripMode))
        dispatch(SyncEvent.LocalEarlyReady(date))
        scope.launch {
            preferences.setLocalEarlyReady(date, true)
            lan.send(LanMessage.ReadyState(latestSettings.localDeviceId, true, date))
            alarmScheduler.reschedule(preferences.settings.first())
            maybeFinishEarlyCompletion()
        }
    }

    fun cancelEarlyReady() {
        val now = LocalDateTime.now()
        val date = NightDate.of(now).toString()
        if (latestSettings.isTonightSleepCompleted(now)) return
        dispatch(SyncEvent.CancelLocalEarlyReady)
        scope.launch {
            preferences.setLocalEarlyReady(date, false)
            lan.send(LanMessage.ReadyState(latestSettings.localDeviceId, false, date))
            alarmScheduler.reschedule(preferences.settings.first())
        }
    }

    fun acknowledgeCompletion() {
        dispatch(SyncEvent.ResetSession)
    }

    fun confirmReady() {
        dispatch(SyncEvent.LocalConfirmReady)
        scope.launch {
            lan.send(
                LanMessage.ReadyState(
                    latestSettings.localDeviceId,
                    true,
                    _snapshot.value.sessionDate,
                ),
            )
        }
    }

    fun holdDown() {
        dispatch(SyncEvent.LocalHoldDown)
        scope.launch {
            lan.send(LanMessage.ReadyState(latestSettings.localDeviceId, true, _snapshot.value.sessionDate))
            lan.send(LanMessage.HoldState(latestSettings.localDeviceId, true, _snapshot.value.sessionDate))
        }
    }

    fun holdUp() {
        dispatch(SyncEvent.LocalHoldUp)
        scope.launch {
            lan.send(LanMessage.HoldState(latestSettings.localDeviceId, false, _snapshot.value.sessionDate))
        }
    }

    fun requestDelay() {
        dispatch(SyncEvent.LocalDelayRequest)
        scope.launch {
            lan.send(
                LanMessage.DelayRequest(
                    latestSettings.localDeviceId,
                    latestSettings.displayLocalName,
                    30,
                ),
            )
        }
    }

    fun respondDelay(accepted: Boolean) {
        _delayPrompt.value = null
        scope.launch {
            lan.send(LanMessage.DelayResponse(accepted, 30))
            if (accepted) applyApprovedDelay()
            else dispatch(SyncEvent.DelayDecision(false))
        }
    }

    fun requestPair(deviceId: String, nickname: String, ip: String) {
        lan.updatePartner(deviceId, ip)
        lan.connectManual(ip)
        scope.launch {
            delay(250)
            lan.send(LanMessage.PairRequest(latestSettings.localDeviceId, latestSettings.displayLocalName))
        }
        _pairRejected.value = false
    }

    fun acceptPair() {
        val prompt = _pairPrompt.value ?: return
        _pairPrompt.value = null
        scope.launch {
            preferences.savePairing(prompt.deviceId, prompt.nickname, prompt.ip)
            lan.updatePartner(prompt.deviceId, prompt.ip)
            lan.send(LanMessage.PairAccept(latestSettings.localDeviceId, latestSettings.displayLocalName))
            lan.send(currentScheduleMessage())
        }
    }

    fun rejectPair() {
        val prompt = _pairPrompt.value
        _pairPrompt.value = null
        scope.launch {
            lan.send(LanMessage.PairReject(latestSettings.localDeviceId))
        }
        if (prompt != null) {
            // keep discovery running
        }
    }

    fun unpair() {
        scope.launch { preferences.clearPairing() }
        lan.updatePartner("", "")
    }

    fun connectManualIp(ip: String) {
        scope.launch {
            preferences.updatePartnerIp(ip)
            lan.connectManual(ip)
        }
    }

    suspend fun persistLocalSchedule(
        brushHour: Int? = null,
        brushMinute: Int? = null,
        bedtimeHour: Int? = null,
        bedtimeMinute: Int? = null,
        alarmEnabled: Boolean? = null,
    ) {
        val current = preferences.settings.first()
        if (brushHour != null && brushMinute != null) preferences.setBrushTime(brushHour, brushMinute)
        if (bedtimeHour != null && bedtimeMinute != null) preferences.setBedtime(bedtimeHour, bedtimeMinute)
        if (alarmEnabled != null) preferences.setAlarmEnabled(alarmEnabled)
        val updated = preferences.settings.first()
        if (!applyingRemoteSchedule) {
            lan.send(
                LanMessage.ScheduleSync(
                    brushHour = updated.brushHour,
                    brushMinute = updated.brushMinute,
                    bedtimeHour = updated.bedtimeHour,
                    bedtimeMinute = updated.bedtimeMinute,
                    alarmEnabled = updated.alarmEnabled,
                    delayMinutes = updated.tonightDelayMinutes,
                ),
            )
        }
        alarmScheduler.reschedule(updated)
    }

    private suspend fun handleIncoming(message: LanMessage) {
        when (message) {
            is LanMessage.Hello -> {
                if (latestSettings.partnerDeviceId == message.deviceId) {
                    preferences.updatePartnerNickname(message.nickname)
                    lan.peers.value.firstOrNull { it.deviceId == message.deviceId }?.let {
                        preferences.updatePartnerIp(it.ip)
                    }
                }
            }
            is LanMessage.PairRequest -> {
                val ip = lan.peers.value.firstOrNull { it.deviceId == message.deviceId }?.ip
                    ?: latestSettings.partnerLastIp
                _pairPrompt.value = PairPrompt(message.deviceId, message.nickname, ip)
            }
            is LanMessage.PairAccept -> {
                val ip = lan.peers.value.firstOrNull { it.deviceId == message.deviceId }?.ip
                    ?: latestSettings.partnerLastIp
                preferences.savePairing(message.deviceId, message.nickname, ip)
                lan.updatePartner(message.deviceId, ip)
            }
            is LanMessage.PairReject -> {
                _pairRejected.value = true
            }
            is LanMessage.ScheduleSync -> {
                applyingRemoteSchedule = true
                preferences.setBrushTime(message.brushHour, message.brushMinute)
                preferences.setBedtime(message.bedtimeHour, message.bedtimeMinute)
                preferences.setAlarmEnabled(message.alarmEnabled)
                applyingRemoteSchedule = false
            }
            is LanMessage.ReadyState -> {
                if (_snapshot.value.sessionActive) {
                    dispatch(SyncEvent.PartnerReady(message.ready))
                } else {
                    val date = message.sessionDate.ifBlank { NightDate.of(LocalDateTime.now()).toString() }
                    dispatch(SyncEvent.PartnerEarlyReady(message.ready, date))
                    preferences.setPartnerEarlyReady(date, message.ready)
                    maybeFinishEarlyCompletion()
                }
            }
            is LanMessage.HoldState -> {
                dispatch(SyncEvent.PartnerHolding(message.holding))
            }
            is LanMessage.SleepCompleted -> {
                persistRecord(
                    SleepRecord(
                        date = message.date,
                        status = RecordStatus.valueOf(message.status),
                        firstReadyDeviceId = message.firstReadyDeviceId,
                        completedAtEpochMs = message.completedAtEpochMs,
                    ),
                )
                val tonight = NightDate.of(LocalDateTime.now()).toString()
                if (message.date == tonight) {
                    preferences.setTonightSleepCompleted(tonight, true)
                    alarmScheduler.reschedule(preferences.settings.first())
                }
                if (_snapshot.value.sessionActive || _snapshot.value.earlyReady || message.date == tonight) {
                    val status = RecordStatus.valueOf(message.status)
                    val kind = if (status == RecordStatus.APPROVED_DELAY) {
                        com.shuileme.app.domain.CompletionKind.APPROVED_DELAY
                    } else if (latestSettings.businessTripMode) {
                        com.shuileme.app.domain.CompletionKind.BUSINESS_TRIP
                    } else {
                        com.shuileme.app.domain.CompletionKind.DUAL_SYNC
                    }
                    _snapshot.value = _snapshot.value.copy(
                        phase = com.shuileme.app.domain.NightPhase.COMPLETED,
                        sessionActive = false,
                        shouldRing = false,
                        completedStatus = status,
                        completionKind = kind,
                        firstReadyDeviceId = message.firstReadyDeviceId ?: _snapshot.value.firstReadyDeviceId,
                    )
                    stopAlarmService()
                }
            }
            is LanMessage.DelayRequest -> {
                dispatch(SyncEvent.IncomingDelayRequest)
                _delayPrompt.value = DelayPrompt(message.nickname, message.minutes)
            }
            is LanMessage.DelayResponse -> {
                if (message.accepted) applyApprovedDelay()
                else dispatch(SyncEvent.DelayDecision(false))
            }
            is LanMessage.HistorySync -> {
                message.records.forEach { dto ->
                    persistRecord(
                        SleepRecord(
                            date = dto.date,
                            status = RecordStatus.valueOf(dto.status),
                            firstReadyDeviceId = dto.firstReadyDeviceId,
                            completedAtEpochMs = dto.completedAtEpochMs,
                        ),
                    )
                }
            }
            is LanMessage.Heartbeat -> Unit
            is LanMessage.SessionStart -> {
                if (latestSettings.isTonightSleepCompleted()) return
                if (!_snapshot.value.sessionActive) {
                    startAlarmSession()
                    if (_snapshot.value.shouldRing) {
                        context.startActivity(
                            Intent(context, com.shuileme.app.alarm.BedtimeAlarmActivity::class.java)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
                        )
                    }
                }
            }
        }
    }

    private suspend fun applyApprovedDelay() {
        dispatch(SyncEvent.DelayDecision(true))
        val date = NightDate.of(LocalDateTime.now()).toString()
        val current = latestSettings.tonightDelayMinutes
        preferences.setTonightDelay(date, current + 30)
        persistRecord(
            SleepRecord(
                date = date,
                status = RecordStatus.APPROVED_DELAY,
                firstReadyDeviceId = _snapshot.value.firstReadyDeviceId,
                completedAtEpochMs = System.currentTimeMillis(),
            ),
        )
        stopAlarmService()
        alarmScheduler.reschedule(preferences.settings.first())
    }

    private fun startTicker() {
        tickJob?.cancel()
        tickJob = scope.launch {
            var last = System.currentTimeMillis()
            while (isActive) {
                delay(50)
                val now = System.currentTimeMillis()
                val delta = now - last
                last = now
                if (_snapshot.value.sessionActive) {
                    val before = _snapshot.value
                    dispatch(SyncEvent.Tick(now, delta))
                    val after = _snapshot.value
                    if (before.sessionActive && !after.sessionActive && after.completedStatus != null) {
                        persistCompletedNight(after, now)
                    }
                }
            }
        }
    }

    private suspend fun maybeFinishEarlyCompletion() {
        val snap = _snapshot.value
        if (snap.phase == com.shuileme.app.domain.NightPhase.COMPLETED && snap.completedStatus != null) {
            persistCompletedNight(snap, System.currentTimeMillis())
        }
    }

    private suspend fun persistCompletedNight(after: SyncSnapshot, now: Long) {
        val date = after.sessionDate.ifBlank { NightDate.of(LocalDateTime.now()).toString() }
        persistRecord(
            SleepRecord(
                date = date,
                status = after.completedStatus ?: return,
                firstReadyDeviceId = after.firstReadyDeviceId,
                completedAtEpochMs = now,
            ),
        )
        preferences.setTonightSleepCompleted(date, true)
        lan.send(
            LanMessage.SleepCompleted(
                date = date,
                status = after.completedStatus.name,
                firstReadyDeviceId = after.firstReadyDeviceId,
                completedAtEpochMs = now,
            ),
        )
        stopAlarmService()
        alarmScheduler.reschedule(preferences.settings.first())
    }

    private fun dispatch(event: SyncEvent) {
        _snapshot.value = SyncStateMachine.reduce(_snapshot.value, event)
    }

    private suspend fun persistRecord(record: SleepRecord) {
        val existing = dao.getByDate(record.date)
        if (existing != null && existing.completedAtEpochMs > record.completedAtEpochMs) return
        dao.upsert(SleepRecordEntity.fromDomain(record))
    }

    private fun currentScheduleMessage(): LanMessage.ScheduleSync {
        val s = latestSettings
        return LanMessage.ScheduleSync(
            brushHour = s.brushHour,
            brushMinute = s.brushMinute,
            bedtimeHour = s.bedtimeHour,
            bedtimeMinute = s.bedtimeMinute,
            alarmEnabled = s.alarmEnabled,
            delayMinutes = s.tonightDelayMinutes,
        )
    }

    private fun stopAlarmService() {
        context.startService(
            Intent(context, AlarmForegroundService::class.java).setAction(AlarmForegroundService.ACTION_STOP),
        )
    }
}
