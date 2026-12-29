package com.shuileme.app.alarm

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.shuileme.app.MainActivity
import com.shuileme.app.ShuilemeApp
import com.shuileme.app.ui.alarm.AlarmScreen
import com.shuileme.app.ui.theme.ShuilemeTheme

class BedtimeAlarmActivity : ComponentActivity() {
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
        val snap = app.container.syncEngine.snapshot.value
        if (!snap.sessionActive && snap.phase != com.shuileme.app.domain.NightPhase.COMPLETED &&
            snap.phase != com.shuileme.app.domain.NightPhase.DELAY_APPROVED
        ) {
            app.container.syncEngine.startAlarmSession()
        }
        setContent {
            val snap by app.container.syncEngine.snapshot.collectAsState()
            val settings by app.container.syncEngine.settings.collectAsState()
            val records by app.container.syncEngine.records.collectAsState()
            val delayPrompt by app.container.syncEngine.delayPrompt.collectAsState()
            ShuilemeTheme {
                AlarmScreen(
                    snapshot = snap,
                    settings = settings,
                    records = records,
                    delayPrompt = delayPrompt,
                    onHoldDown = { app.container.syncEngine.holdDown() },
                    onHoldUp = { app.container.syncEngine.holdUp() },
                    onDelay = { app.container.syncEngine.requestDelay() },
                    onDelayDecision = { app.container.syncEngine.respondDelay(it) },
                    onFinished = {
                        app.container.syncEngine.acknowledgeCompletion()
                        startActivity(
                            Intent(this, MainActivity::class.java)
                                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
                        )
                        finish()
                    },
                )
            }
        }
    }
}
