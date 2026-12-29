package com.shuileme.app.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

private val Context.dataStore by preferencesDataStore(name = "shuileme_prefs")

data class UserSettings(
    val localDeviceId: String = "",
    val localNickname: String = "",
    val partnerDeviceId: String = "",
    val partnerNickname: String = "",
    val partnerLastIp: String = "",
    val onboardingDone: Boolean = false,
    val brushHour: Int = 23,
    val brushMinute: Int = 30,
    val bedtimeHour: Int = 0,
    val bedtimeMinute: Int = 0,
    val alarmEnabled: Boolean = true,
    val reringIntervalMinutes: Int = 1,
    val soundAndVibrate: Boolean = true,
    val tonightDelayMinutes: Int = 0,
    val tonightDelayDate: String = "",
    val businessTripMode: Boolean = false,
    val nightStateDate: String = "",
    val localEarlyReady: Boolean = false,
    val partnerEarlyReady: Boolean = false,
    val tonightSleepCompleted: Boolean = false,
) {
    val isPaired: Boolean get() = partnerDeviceId.isNotBlank()

    fun isEarlyReadyTonight(now: java.time.LocalDateTime = java.time.LocalDateTime.now()): Boolean {
        return nightStateDate == com.shuileme.app.domain.NightDate.of(now).toString() && localEarlyReady
    }

    fun isPartnerEarlyReadyTonight(now: java.time.LocalDateTime = java.time.LocalDateTime.now()): Boolean {
        return nightStateDate == com.shuileme.app.domain.NightDate.of(now).toString() && partnerEarlyReady
    }

    fun isTonightSleepCompleted(now: java.time.LocalDateTime = java.time.LocalDateTime.now()): Boolean {
        return nightStateDate == com.shuileme.app.domain.NightDate.of(now).toString() && tonightSleepCompleted
    }

    fun skipTonightBrush(now: java.time.LocalDateTime = java.time.LocalDateTime.now()): Boolean {
        return isEarlyReadyTonight(now) || isTonightSleepCompleted(now)
    }

    fun skipTonightBedtime(now: java.time.LocalDateTime = java.time.LocalDateTime.now()): Boolean {
        return isTonightSleepCompleted(now)
    }
    val displayLocalName: String get() = localNickname.ifBlank { "蕾" }
    val displayPartnerName: String
        get() = partnerNickname.ifBlank {
            if (displayLocalName == "蕾") "米" else if (displayLocalName == "米") "蕾" else "米"
        }
}

class UserPreferences(private val context: Context) {
    val settings: Flow<UserSettings> = context.dataStore.data.map { prefs ->
        UserSettings(
            localDeviceId = prefs[KEY_DEVICE_ID].orEmpty(),
            localNickname = prefs[KEY_NICKNAME].orEmpty(),
            partnerDeviceId = prefs[KEY_PARTNER_ID].orEmpty(),
            partnerNickname = prefs[KEY_PARTNER_NICK].orEmpty(),
            partnerLastIp = prefs[KEY_PARTNER_IP].orEmpty(),
            onboardingDone = prefs[KEY_ONBOARDING] ?: false,
            brushHour = prefs[KEY_BRUSH_HOUR] ?: 23,
            brushMinute = prefs[KEY_BRUSH_MINUTE] ?: 30,
            bedtimeHour = prefs[KEY_BED_HOUR] ?: 0,
            bedtimeMinute = prefs[KEY_BED_MINUTE] ?: 0,
            alarmEnabled = prefs[KEY_ALARM_ENABLED] ?: true,
            reringIntervalMinutes = prefs[KEY_RERING] ?: 1,
            soundAndVibrate = prefs[KEY_SOUND] ?: true,
            tonightDelayMinutes = prefs[KEY_DELAY_MIN] ?: 0,
            tonightDelayDate = prefs[KEY_DELAY_DATE].orEmpty(),
            businessTripMode = prefs[KEY_TRIP] ?: false,
            nightStateDate = prefs[KEY_NIGHT_STATE_DATE].orEmpty(),
            localEarlyReady = prefs[KEY_LOCAL_EARLY] ?: false,
            partnerEarlyReady = prefs[KEY_PARTNER_EARLY] ?: false,
            tonightSleepCompleted = prefs[KEY_TONIGHT_DONE] ?: false,
        )
    }

    suspend fun ensureDeviceId(): String {
        var id = ""
        context.dataStore.edit { prefs ->
            val existing = prefs[KEY_DEVICE_ID]
            if (existing.isNullOrBlank()) {
                val created = UUID.randomUUID().toString()
                prefs[KEY_DEVICE_ID] = created
                id = created
            } else {
                id = existing
            }
        }
        return id
    }

    suspend fun completeOnboarding(nickname: String) {
        context.dataStore.edit { prefs ->
            prefs[KEY_NICKNAME] = nickname.trim().ifBlank { "蕾" }
            prefs[KEY_ONBOARDING] = true
        }
    }

    suspend fun setNickname(nickname: String) {
        context.dataStore.edit { prefs ->
            prefs[KEY_NICKNAME] = nickname.trim().ifBlank { "蕾" }
        }
    }

    suspend fun savePairing(partnerDeviceId: String, partnerNickname: String, partnerIp: String) {
        context.dataStore.edit { prefs ->
            prefs[KEY_PARTNER_ID] = partnerDeviceId
            prefs[KEY_PARTNER_NICK] = partnerNickname
            if (partnerIp.isNotBlank()) prefs[KEY_PARTNER_IP] = partnerIp
        }
    }

    suspend fun updatePartnerIp(ip: String) {
        if (ip.isBlank()) return
        context.dataStore.edit { prefs -> prefs[KEY_PARTNER_IP] = ip }
    }

    suspend fun updatePartnerNickname(nickname: String) {
        if (nickname.isBlank()) return
        context.dataStore.edit { prefs -> prefs[KEY_PARTNER_NICK] = nickname }
    }

    suspend fun clearPairing() {
        context.dataStore.edit { prefs ->
            prefs.remove(KEY_PARTNER_ID)
            prefs.remove(KEY_PARTNER_NICK)
            prefs.remove(KEY_PARTNER_IP)
        }
    }

    suspend fun setBrushTime(hour: Int, minute: Int) {
        context.dataStore.edit { prefs ->
            prefs[KEY_BRUSH_HOUR] = hour
            prefs[KEY_BRUSH_MINUTE] = minute
        }
    }

    suspend fun setBedtime(hour: Int, minute: Int) {
        context.dataStore.edit { prefs ->
            prefs[KEY_BED_HOUR] = hour
            prefs[KEY_BED_MINUTE] = minute
        }
    }

    suspend fun setAlarmEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs -> prefs[KEY_ALARM_ENABLED] = enabled }
    }

    suspend fun setReringInterval(minutes: Int) {
        context.dataStore.edit { prefs -> prefs[KEY_RERING] = minutes }
    }

    suspend fun setSoundAndVibrate(enabled: Boolean) {
        context.dataStore.edit { prefs -> prefs[KEY_SOUND] = enabled }
    }

    suspend fun setTonightDelay(date: String, minutes: Int) {
        context.dataStore.edit { prefs ->
            prefs[KEY_DELAY_DATE] = date
            prefs[KEY_DELAY_MIN] = minutes
        }
    }

    suspend fun setBusinessTripMode(enabled: Boolean) {
        context.dataStore.edit { prefs -> prefs[KEY_TRIP] = enabled }
    }

    suspend fun setLocalEarlyReady(nightDate: String, ready: Boolean) {
        context.dataStore.edit { prefs ->
            val sameNight = prefs[KEY_NIGHT_STATE_DATE] == nightDate
            prefs[KEY_NIGHT_STATE_DATE] = nightDate
            prefs[KEY_LOCAL_EARLY] = ready
            if (!sameNight) {
                prefs[KEY_PARTNER_EARLY] = false
                prefs[KEY_TONIGHT_DONE] = false
            }
        }
    }

    suspend fun setPartnerEarlyReady(nightDate: String, ready: Boolean) {
        context.dataStore.edit { prefs ->
            val sameNight = prefs[KEY_NIGHT_STATE_DATE] == nightDate
            prefs[KEY_NIGHT_STATE_DATE] = nightDate
            prefs[KEY_PARTNER_EARLY] = ready
            if (!sameNight) {
                prefs[KEY_LOCAL_EARLY] = false
                prefs[KEY_TONIGHT_DONE] = false
            }
        }
    }

    suspend fun setTonightSleepCompleted(nightDate: String, completed: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[KEY_NIGHT_STATE_DATE] = nightDate
            prefs[KEY_TONIGHT_DONE] = completed
        }
    }

    suspend fun clearTonightDelay() {
        context.dataStore.edit { prefs ->
            prefs[KEY_DELAY_DATE] = ""
            prefs[KEY_DELAY_MIN] = 0
        }
    }

    companion object {
        private val KEY_DEVICE_ID = stringPreferencesKey("localDeviceId")
        private val KEY_NICKNAME = stringPreferencesKey("localNickname")
        private val KEY_PARTNER_ID = stringPreferencesKey("partnerDeviceId")
        private val KEY_PARTNER_NICK = stringPreferencesKey("partnerNickname")
        private val KEY_PARTNER_IP = stringPreferencesKey("partnerLastIp")
        private val KEY_ONBOARDING = booleanPreferencesKey("onboardingDone")
        private val KEY_BRUSH_HOUR = intPreferencesKey("brushHour")
        private val KEY_BRUSH_MINUTE = intPreferencesKey("brushMinute")
        private val KEY_BED_HOUR = intPreferencesKey("bedtimeHour")
        private val KEY_BED_MINUTE = intPreferencesKey("bedtimeMinute")
        private val KEY_ALARM_ENABLED = booleanPreferencesKey("alarmEnabled")
        private val KEY_RERING = intPreferencesKey("reringIntervalMinutes")
        private val KEY_SOUND = booleanPreferencesKey("soundAndVibrate")
        private val KEY_DELAY_MIN = intPreferencesKey("tonightDelayMinutes")
        private val KEY_DELAY_DATE = stringPreferencesKey("tonightDelayDate")
        private val KEY_TRIP = booleanPreferencesKey("businessTripMode")
        private val KEY_NIGHT_STATE_DATE = stringPreferencesKey("nightStateDate")
        private val KEY_LOCAL_EARLY = booleanPreferencesKey("localEarlyReady")
        private val KEY_PARTNER_EARLY = booleanPreferencesKey("partnerEarlyReady")
        private val KEY_TONIGHT_DONE = booleanPreferencesKey("tonightSleepCompleted")
    }
}
