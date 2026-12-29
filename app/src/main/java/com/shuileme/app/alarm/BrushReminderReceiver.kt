package com.shuileme.app.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.shuileme.app.ShuilemeApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class BrushReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val pending = goAsync()
        val app = context.applicationContext as ShuilemeApp
        CoroutineScope(Dispatchers.Main).launch {
            try {
                val settings = app.container.preferences.settings.first()
                if (settings.alarmEnabled && !settings.skipTonightBrush()) {
                    app.container.brushAlarm.onFired(settings.soundAndVibrate)
                    context.startActivity(
                        Intent(context, BrushAlarmActivity::class.java).addFlags(
                            Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP,
                        ),
                    )
                }
                if (intent?.action != AlarmScheduler.ACTION_BRUSH_SNOOZE) {
                    app.container.alarmScheduler.reschedule(settings)
                }
            } finally {
                pending.finish()
            }
        }
    }
}
