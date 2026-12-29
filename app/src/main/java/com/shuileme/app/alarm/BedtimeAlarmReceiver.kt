package com.shuileme.app.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.shuileme.app.ShuilemeApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class BedtimeAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val pending = goAsync()
        val app = context.applicationContext as ShuilemeApp
        CoroutineScope(Dispatchers.Main).launch {
            try {
                val settings = app.container.preferences.settings.first()
                if (settings.alarmEnabled && !settings.skipTonightBedtime()) {
                    app.container.syncEngine.startAlarmSession(settings)
                    if (app.container.syncEngine.snapshot.value.shouldRing) {
                        ContextCompat.startForegroundService(
                            context,
                            Intent(context, AlarmForegroundService::class.java).setAction(AlarmForegroundService.ACTION_START),
                        )
                        val activity = Intent(context, BedtimeAlarmActivity::class.java).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                        }
                        context.startActivity(activity)
                    }
                }
                app.container.alarmScheduler.reschedule(settings)
            } finally {
                pending.finish()
            }
        }
    }
}
