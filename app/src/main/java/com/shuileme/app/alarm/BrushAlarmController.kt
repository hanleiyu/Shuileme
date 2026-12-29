package com.shuileme.app.alarm

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.shuileme.app.domain.BrushAlarmSession
import com.shuileme.app.domain.BrushAlarmState
import com.shuileme.app.domain.BrushPhase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

class BrushAlarmController(
    private val context: Context,
    private val scheduler: AlarmScheduler,
) {
    private val _state = MutableStateFlow(BrushAlarmState())
    val state: StateFlow<BrushAlarmState> = _state

    fun onFired(soundAndVibrate: Boolean) {
        _state.value = BrushAlarmSession.fire(System.currentTimeMillis(), soundAndVibrate)
        ContextCompat.startForegroundService(
            context,
            Intent(context, AlarmForegroundService::class.java).setAction(AlarmForegroundService.ACTION_START_BRUSH),
        )
    }

    fun dismiss() {
        _state.value = BrushAlarmSession.dismiss(_state.value)
        scheduler.cancelBrushSnooze()
        stopService()
    }

    fun snooze() {
        val now = System.currentTimeMillis()
        _state.value = BrushAlarmSession.snooze(_state.value, now)
        scheduler.scheduleBrushSnooze(now + 5 * 60_000L)
        stopService()
    }

    fun isRinging(): Boolean = _state.value.phase == BrushPhase.RINGING

    private fun stopService() {
        context.startService(
            Intent(context, AlarmForegroundService::class.java).setAction(AlarmForegroundService.ACTION_STOP_BRUSH),
        )
    }
}
