package com.shuileme.app

import android.content.Context
import com.shuileme.app.alarm.AlarmScheduler
import com.shuileme.app.alarm.BrushAlarmController
import com.shuileme.app.data.ShuilemeDatabase
import com.shuileme.app.data.UserPreferences
import com.shuileme.app.lan.LanCoordinator

class AppContainer(context: Context) {
    val preferences = UserPreferences(context)
    val database = ShuilemeDatabase.create(context)
    val lan = LanCoordinator(context)
    val alarmScheduler = AlarmScheduler(context)
    val brushAlarm = BrushAlarmController(context, alarmScheduler)
    val syncEngine = SyncEngine(
        context = context,
        preferences = preferences,
        dao = database.sleepRecordDao(),
        lan = lan,
        alarmScheduler = alarmScheduler,
    )
}
