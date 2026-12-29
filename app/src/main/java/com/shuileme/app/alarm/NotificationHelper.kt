package com.shuileme.app.alarm

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import com.shuileme.app.MainActivity
import com.shuileme.app.R

object NotificationHelper {
    const val CHANNEL_BRUSH = "brush_alarm"
    const val CHANNEL_ALARM = "bedtime_alarm"
    const val CHANNEL_LAN = "lan_sync"
    const val ID_BRUSH = 1001
    const val ID_ALARM = 1002
    const val ID_LAN = 1003

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java)
        val alarmSound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
        val alarmAttrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_BRUSH, context.getString(R.string.channel_brush), NotificationManager.IMPORTANCE_HIGH).apply {
                description = context.getString(R.string.brush_notice)
                setSound(alarmSound, alarmAttrs)
                enableVibration(true)
                setBypassDnd(true)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            },
        )
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ALARM, context.getString(R.string.channel_alarm), NotificationManager.IMPORTANCE_HIGH).apply {
                description = context.getString(R.string.alarm_notice)
                setSound(alarmSound, alarmAttrs)
                enableVibration(true)
                setBypassDnd(true)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            },
        )
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_LAN, context.getString(R.string.channel_lan), NotificationManager.IMPORTANCE_LOW),
        )
    }

    fun brushAlarmNotification(context: Context): Notification {
        ensureChannels(context)
        val fullScreen = PendingIntent.getActivity(
            context,
            31,
            Intent(context, BrushAlarmActivity::class.java).addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP,
            ),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(context, CHANNEL_BRUSH)
            .setSmallIcon(R.drawable.ic_stat_moon)
            .setContentTitle(context.getString(R.string.brush_notice_title))
            .setContentText(context.getString(R.string.brush_notice))
            .setContentIntent(fullScreen)
            .setFullScreenIntent(fullScreen, true)
            .setOngoing(true)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .build()
    }

    fun alarmNotification(context: Context): Notification {
        ensureChannels(context)
        val fullScreen = PendingIntent.getActivity(
            context,
            32,
            Intent(context, BedtimeAlarmActivity::class.java).addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP,
            ),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(context, CHANNEL_ALARM)
            .setSmallIcon(R.drawable.ic_stat_moon)
            .setContentTitle(context.getString(R.string.alarm_notice_title))
            .setContentText(context.getString(R.string.alarm_notice))
            .setContentIntent(fullScreen)
            .setFullScreenIntent(fullScreen, true)
            .setOngoing(true)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .build()
    }

    fun lanNotification(context: Context, text: String): Notification {
        ensureChannels(context)
        val launch = PendingIntent.getActivity(
            context,
            33,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(context, CHANNEL_LAN)
            .setSmallIcon(R.drawable.ic_stat_moon)
            .setContentTitle(context.getString(R.string.app_name))
            .setContentText(text)
            .setContentIntent(launch)
            .setOngoing(true)
            .build()
    }
}
