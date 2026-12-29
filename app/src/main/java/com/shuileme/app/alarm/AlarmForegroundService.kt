package com.shuileme.app.alarm

import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import com.shuileme.app.ShuilemeApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class AlarmForegroundService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var watchJob: Job? = null
    private lateinit var ringer: AlarmRinger
    private var lastGeneration = -1
    private var mode: String = MODE_BEDTIME

    override fun onCreate() {
        super.onCreate()
        ringer = AlarmRinger(this)
        NotificationHelper.ensureChannels(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action
        if (action == ACTION_STOP || action == ACTION_STOP_BRUSH) {
            if (action == ACTION_STOP_BRUSH && mode != MODE_BRUSH) {
                return START_STICKY
            }
            ringer.stop()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        mode = if (action == ACTION_START_BRUSH) MODE_BRUSH else MODE_BEDTIME
        val notification = if (mode == MODE_BRUSH) {
            NotificationHelper.brushAlarmNotification(this)
        } else {
            NotificationHelper.alarmNotification(this)
        }
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(
                if (mode == MODE_BRUSH) NotificationHelper.ID_BRUSH else NotificationHelper.ID_ALARM,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE or
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK,
            )
        } else if (Build.VERSION.SDK_INT >= 29) {
            startForeground(
                if (mode == MODE_BRUSH) NotificationHelper.ID_BRUSH else NotificationHelper.ID_ALARM,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK,
            )
        } else {
            startForeground(
                if (mode == MODE_BRUSH) NotificationHelper.ID_BRUSH else NotificationHelper.ID_ALARM,
                notification,
            )
        }

        val app = application as ShuilemeApp
        watchJob?.cancel()
        watchJob = scope.launch {
            if (mode == MODE_BRUSH) {
                app.container.brushAlarm.state.collectLatest { brush ->
                    val settings = app.container.syncEngine.latestSettings
                    if (!brush.ringing) {
                        ringer.stop()
                        stopForeground(STOP_FOREGROUND_REMOVE)
                        stopSelf()
                        return@collectLatest
                    }
                    ringer.start(settings.soundAndVibrate && brush.playSound)
                }
            } else {
                app.container.syncEngine.snapshot.collectLatest { snap ->
                    val settings = app.container.syncEngine.latestSettings
                    if (!snap.sessionActive || snap.phase.name == "COMPLETED" || snap.phase.name == "DELAY_APPROVED") {
                        ringer.stop()
                        stopForeground(STOP_FOREGROUND_REMOVE)
                        stopSelf()
                        return@collectLatest
                    }
                    if (snap.shouldRing) {
                        if (snap.ringGeneration != lastGeneration) {
                            ringer.stop()
                            lastGeneration = snap.ringGeneration
                        }
                        ringer.start(settings.soundAndVibrate)
                    } else {
                        ringer.stop()
                    }
                }
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        watchJob?.cancel()
        ringer.stop()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_START = "com.shuileme.app.ALARM_START"
        const val ACTION_STOP = "com.shuileme.app.ALARM_STOP"
        const val ACTION_START_BRUSH = "com.shuileme.app.BRUSH_ALARM_START"
        const val ACTION_STOP_BRUSH = "com.shuileme.app.BRUSH_ALARM_STOP"
        private const val MODE_BEDTIME = "bedtime"
        private const val MODE_BRUSH = "brush"
    }
}
