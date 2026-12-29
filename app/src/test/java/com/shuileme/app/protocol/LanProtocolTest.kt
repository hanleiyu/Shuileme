package com.shuileme.app.protocol

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class LanProtocolTest {
    @Test
    fun hello_roundTrip() {
        val original = LanMessage.Hello(deviceId = "abc", nickname = "蕾")
        val decoded = LanProtocol.decode(LanProtocol.encode(original))
        assertThat(decoded).isEqualTo(original)
        assertThat(LanProtocol.encode(original)).contains("\"type\":\"HELLO\"")
    }

    @Test
    fun pairRequestAndAccept_roundTrip() {
        val request = LanMessage.PairRequest("id-1", "蕾")
        val accept = LanMessage.PairAccept("id-2", "米")
        assertThat(LanProtocol.decode(LanProtocol.encode(request))).isEqualTo(request)
        assertThat(LanProtocol.decode(LanProtocol.encode(accept))).isEqualTo(accept)
    }

    @Test
    fun scheduleSync_roundTrip() {
        val msg = LanMessage.ScheduleSync(
            brushHour = 23,
            brushMinute = 30,
            bedtimeHour = 0,
            bedtimeMinute = 0,
            alarmEnabled = true,
            delayMinutes = 30,
        )
        assertThat(LanProtocol.decode(LanProtocol.encode(msg))).isEqualTo(msg)
    }

    @Test
    fun readyHoldCompletedDelayHistory_roundTrip() {
        val ready = LanMessage.ReadyState("id-1", true, "2026-12-29")
        val hold = LanMessage.HoldState("id-1", true, "2026-12-29")
        val done = LanMessage.SleepCompleted("2026-12-29", "SYNCED", "id-1", 123L)
        val delayReq = LanMessage.DelayRequest("id-1", "蕾", 30)
        val delayRes = LanMessage.DelayResponse(true, 30)
        val history = LanMessage.HistorySync(
            listOf(HistoryRecordDto("2026-12-29", "SYNCED", "id-1", 123L)),
        )
        listOf(ready, hold, done, delayReq, delayRes, history).forEach { msg ->
            assertThat(LanProtocol.decode(LanProtocol.encode(msg))).isEqualTo(msg)
        }
    }

    @Test
    fun heartbeatAndSessionStart_roundTrip() {
        val beat = LanMessage.Heartbeat(99L, "id-1")
        val start = LanMessage.SessionStart("2026-12-29", "id-1")
        assertThat(LanProtocol.decode(LanProtocol.encode(beat))).isEqualTo(beat)
        assertThat(LanProtocol.decode(LanProtocol.encode(start))).isEqualTo(start)
    }

    @Test
    fun beacon_roundTrip_andRejectsForeignApps() {
        val beacon = DiscoveryBeacon(deviceId = "id-1", nickname = "米")
        val decoded = LanProtocol.decodeBeacon(LanProtocol.encodeBeacon(beacon))
        assertThat(decoded).isEqualTo(beacon)
        assertThat(LanProtocol.decodeBeacon("""{"app":"other","deviceId":"x","nickname":"y","tcpPort":1}""")).isNull()
    }

    @Test
    fun tieBreak_smallerDeviceIdIsClient() {
        assertThat(LanProtocol.localIsClient("aaa", "bbb")).isTrue()
        assertThat(LanProtocol.localIsClient("bbb", "aaa")).isFalse()
    }

    @Test
    fun decode_ignoresUnknownKeys() {
        val decoded = LanProtocol.decode(
            """{"type":"HELLO","deviceId":"abc","nickname":"蕾","protocol":1,"extra":true}""",
        )
        assertThat(decoded).isEqualTo(LanMessage.Hello("abc", "蕾", 1))
    }
}
