package com.shuileme.app.alarm

import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.shuileme.app.ShuilemeApp
import com.shuileme.app.domain.BrushPhase
import com.shuileme.app.ui.alarm.BrushAlarmScreen
import com.shuileme.app.ui.theme.ShuilemeTheme
import java.time.LocalTime
import java.time.format.DateTimeFormatter

class BrushAlarmActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON,
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val app = application as ShuilemeApp
        if (!app.container.brushAlarm.isRinging()) {
            app.container.brushAlarm.onFired(app.container.syncEngine.latestSettings.soundAndVibrate)
        }
        setContent {
            val state by app.container.brushAlarm.state.collectAsState()
            val timeText = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"))
            ShuilemeTheme {
                BrushAlarmScreen(
                    timeText = timeText,
                    onBrushNow = {
                        app.container.brushAlarm.dismiss()
                        finish()
                    },
                    onSnooze = {
                        app.container.brushAlarm.snooze()
                        finish()
                    },
                )
            }
            LaunchedEffect(state.phase) {
                if (state.phase == BrushPhase.DISMISSED || state.phase == BrushPhase.SNOOZED) {
                    finish()
                }
            }
        }
    }
}
