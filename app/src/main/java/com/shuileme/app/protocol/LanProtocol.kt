package com.shuileme.app.protocol

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class HistoryRecordDto(
    val date: String,
    val status: String,
    val firstReadyDeviceId: String? = null,
    val completedAtEpochMs: Long = 0L,
)

@Serializable
sealed class LanMessage {
    @Serializable
    @SerialName("HELLO")
    data class Hello(
        val deviceId: String,
        val nickname: String,
        val protocol: Int = 1,
    ) : LanMessage()

    @Serializable
    @SerialName("PAIR_REQUEST")
    data class PairRequest(
        val deviceId: String,
        val nickname: String,
    ) : LanMessage()

    @Serializable
    @SerialName("PAIR_ACCEPT")
    data class PairAccept(
        val deviceId: String,
        val nickname: String,
    ) : LanMessage()

    @Serializable
    @SerialName("PAIR_REJECT")
    data class PairReject(
        val deviceId: String,
    ) : LanMessage()

    @Serializable
    @SerialName("SCHEDULE_SYNC")
    data class ScheduleSync(
        val brushHour: Int,
        val brushMinute: Int,
        val bedtimeHour: Int,
        val bedtimeMinute: Int,
        val alarmEnabled: Boolean,
        val delayMinutes: Int = 0,
    ) : LanMessage()

    @Serializable
    @SerialName("READY_STATE")
    data class ReadyState(
        val deviceId: String,
        val ready: Boolean,
        val sessionDate: String,
    ) : LanMessage()

    @Serializable
    @SerialName("HOLD_STATE")
    data class HoldState(
        val deviceId: String,
        val holding: Boolean,
        val sessionDate: String,
    ) : LanMessage()

    @Serializable
    @SerialName("SLEEP_COMPLETED")
    data class SleepCompleted(
        val date: String,
        val status: String,
        val firstReadyDeviceId: String? = null,
        val completedAtEpochMs: Long,
    ) : LanMessage()

    @Serializable
    @SerialName("DELAY_REQUEST")
    data class DelayRequest(
        val deviceId: String,
        val nickname: String,
        val minutes: Int = 30,
    ) : LanMessage()

    @Serializable
    @SerialName("DELAY_RESPONSE")
    data class DelayResponse(
        val accepted: Boolean,
        val minutes: Int = 30,
    ) : LanMessage()

    @Serializable
    @SerialName("HISTORY_SYNC")
    data class HistorySync(
        val records: List<HistoryRecordDto>,
    ) : LanMessage()

    @Serializable
    @SerialName("HEARTBEAT")
    data class Heartbeat(
        val ts: Long,
        val deviceId: String,
    ) : LanMessage()

    @Serializable
    @SerialName("SESSION_START")
    data class SessionStart(
        val sessionDate: String,
        val deviceId: String,
    ) : LanMessage()
}

@Serializable
data class DiscoveryBeacon(
    val app: String = "shuileme",
    val deviceId: String,
    val nickname: String,
    val tcpPort: Int = LanProtocol.TCP_PORT,
)

object LanProtocol {
    const val UDP_PORT = 47821
    const val TCP_PORT = 47822
    const val NSD_TYPE = "_shuileme._tcp."
    const val HEARTBEAT_MS = 3_000L
    const val BEACON_MS = 2_000L

    val json = Json {
        classDiscriminator = "type"
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = false
    }

    fun encode(message: LanMessage): String = json.encodeToString(LanMessage.serializer(), message)

    fun decode(line: String): LanMessage = json.decodeFromString(LanMessage.serializer(), line.trim())

    fun encodeBeacon(beacon: DiscoveryBeacon): String =
        json.encodeToString(DiscoveryBeacon.serializer(), beacon)

    fun decodeBeacon(raw: String): DiscoveryBeacon? {
        return runCatching {
            json.decodeFromString(DiscoveryBeacon.serializer(), raw.trim())
        }.getOrNull()?.takeIf { it.app == "shuileme" && it.deviceId.isNotBlank() }
    }

    fun localIsClient(localDeviceId: String, partnerDeviceId: String): Boolean {
        return localDeviceId < partnerDeviceId
    }
}
