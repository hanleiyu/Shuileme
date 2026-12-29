package com.shuileme.app.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.shuileme.app.data.UserSettings
import com.shuileme.app.domain.BrushAlarmPlanner
import com.shuileme.app.domain.NightDate
import java.time.LocalDateTime
import java.time.ZoneId

class AlarmScheduler(private val context: Context) {
    private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    fun reschedule(settings: UserSettings) {
        cancelDaily()
        if (!settings.alarmEnabled) return
        val now = LocalDateTime.now()
        val delay = if (settings.tonightDelayDate == NightDate.of(now).toString()) {
            settings.tonightDelayMinutes
        } else {
            0
        }
        val bedtime = NightDate.plusMinutes(settings.bedtimeHour, settings.bedtimeMinute, delay)
        BrushAlarmPlanner.daily(
            now,
            settings.brushHour,
            settings.brushMinute,
            settings.alarmEnabled,
            skipTonight = settings.skipTonightBrush(now),
        )?.let { plan ->
            scheduleAlarmClock(
                triggerAt = plan.triggerAt,
                operation = brushIntent(),
                show = brushShowIntent(),
            )
        }
        if (!settings.skipTonightBedtime(now)) {
            scheduleBedtime(bedtime.first, bedtime.second, now)
        } else {
            scheduleBedtime(
                bedtime.first,
                bedtime.second,
                now,
                skipTonight = true,
            )
        }
    }

    fun scheduleBrushSnooze(triggerAtEpochMs: Long) {
        val show = brushShowIntent()
        alarmManager.setAlarmClock(
            AlarmManager.AlarmClockInfo(triggerAtEpochMs, show),
            brushSnoozeIntent(),
        )
    }

    fun cancelBrushSnooze() {
        alarmManager.cancel(brushSnoozeIntent())
    }

    fun cancelAll() {
        cancelDaily()
        cancelBrushSnooze()
    }

    private fun cancelDaily() {
        alarmManager.cancel(brushIntent())
        alarmManager.cancel(bedtimeIntent())
    }

    private fun scheduleBedtime(hour: Int, minute: Int, now: LocalDateTime, skipTonight: Boolean = false) {
        val trigger = NightDate.nextTriggerSkippingTonight(now, hour, minute, skipTonight)
        scheduleAlarmClock(trigger, bedtimeIntent(), bedtimeShowIntent())
    }

    private fun scheduleAlarmClock(triggerAt: LocalDateTime, operation: PendingIntent, show: PendingIntent) {
        val millis = triggerAt.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        alarmManager.setAlarmClock(AlarmManager.AlarmClockInfo(millis, show), operation)
    }

    private fun brushShowIntent(): PendingIntent {
        return PendingIntent.getActivity(
            context,
            11,
            Intent(context, BrushAlarmActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            pendingFlags(),
        )
    }

    private fun bedtimeShowIntent(): PendingIntent {
        return PendingIntent.getActivity(
            context,
            12,
            Intent(context, BedtimeAlarmActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            pendingFlags(),
        )
    }

    private fun brushIntent(): PendingIntent {
        val intent = Intent(context, BrushReminderReceiver::class.java).setAction(ACTION_BRUSH)
        return PendingIntent.getBroadcast(context, 21, intent, pendingFlags())
    }

    private fun brushSnoozeIntent(): PendingIntent {
        val intent = Intent(context, BrushReminderReceiver::class.java).setAction(ACTION_BRUSH_SNOOZE)
        return PendingIntent.getBroadcast(context, 23, intent, pendingFlags())
    }

    private fun bedtimeIntent(): PendingIntent {
        val intent = Intent(context, BedtimeAlarmReceiver::class.java).setAction(ACTION_BEDTIME)
        return PendingIntent.getBroadcast(context, 22, intent, pendingFlags())
    }

    private fun pendingFlags(): Int {
        return PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    }

    companion object {
        const val ACTION_BRUSH = "com.shuileme.app.BRUSH_REMINDER"
        const val ACTION_BRUSH_SNOOZE = "com.shuileme.app.BRUSH_SNOOZE"
        const val ACTION_BEDTIME = "com.shuileme.app.BEDTIME_ALARM"
    }
}
