package com.shuileme.app.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.shuileme.app.ShuilemeApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val pending = goAsync()
        val app = context.applicationContext as ShuilemeApp
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val settings = app.container.preferences.settings.first()
                app.container.alarmScheduler.reschedule(settings)
            } finally {
                pending.finish()
            }
        }
    }
}
