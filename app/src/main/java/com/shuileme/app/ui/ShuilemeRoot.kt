package com.shuileme.app.ui

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import com.shuileme.app.ShuilemeApp
import com.shuileme.app.alarm.BedtimeAlarmActivity
import com.shuileme.app.data.UserSettings
import com.shuileme.app.ui.home.HomeScreen
import com.shuileme.app.ui.onboarding.OnboardingScreen
import com.shuileme.app.ui.records.RecordsScreen
import com.shuileme.app.ui.settings.SettingsScreen
import com.shuileme.app.ui.theme.CardWhite
import com.shuileme.app.ui.theme.DayBg
import com.shuileme.app.ui.theme.Sky
import com.shuileme.app.domain.NightPhase
import com.shuileme.app.ui.theme.TextDark
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Composable
fun ShuilemeRoot(app: ShuilemeApp, settings: UserSettings) {
    val engine = app.container.syncEngine
    val records by engine.records.collectAsState()
    val peers by app.container.lan.peers.collectAsState()
    val connected by app.container.lan.connected.collectAsState()
    val pairPrompt by engine.pairPrompt.collectAsState()
    val delayPrompt by engine.delayPrompt.collectAsState()
    val snapshot by engine.snapshot.collectAsState()
    val context = LocalContext.current
    var tab by remember { mutableIntStateOf(0) }
    var launchedGoodnight by remember { mutableStateOf(false) }

    LaunchedEffect(snapshot.phase, snapshot.completionKind) {
        if (snapshot.phase == NightPhase.COMPLETED && snapshot.completionKind != com.shuileme.app.domain.CompletionKind.NONE) {
            if (!launchedGoodnight) {
                launchedGoodnight = true
                context.startActivity(
                    Intent(context, BedtimeAlarmActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }
        } else {
            launchedGoodnight = false
        }
    }

    if (!settings.onboardingDone) {
        OnboardingScreen(
            onPicked = { nickname ->
                CoroutineScope(Dispatchers.IO).launch {
                    app.container.preferences.completeOnboarding(nickname)
                }
            },
        )
        return
    }

    Scaffold(
        containerColor = DayBg,
        bottomBar = {
            NavigationBar(containerColor = CardWhite) {
                val items = listOf(
                    Triple("今天", Icons.Outlined.Home, 0),
                    Triple("记录", Icons.Outlined.CalendarMonth, 1),
                    Triple("设置", Icons.Outlined.Settings, 2),
                )
                items.forEach { (label, icon, index) ->
                    NavigationBarItem(
                        selected = tab == index,
                        onClick = { tab = index },
                        icon = { Icon(icon, contentDescription = label) },
                        label = { Text(label, fontWeight = FontWeight.Bold) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Sky,
                            selectedTextColor = TextDark,
                            unselectedIconColor = TextDark,
                            unselectedTextColor = TextDark,
                            indicatorColor = Color(0xFFEFF6FF),
                        ),
                    )
                }
            }
        },
    ) { padding ->
        Box(
            Modifier
                .fillMaxSize()
                .background(DayBg)
                .padding(padding),
        ) {
            when (tab) {
                0 -> HomeScreen(
                    settings = settings,
                    records = records,
                    connected = connected,
                    snapshot = snapshot,
                    onToggleAlarm = { enabled ->
                        CoroutineScope(Dispatchers.IO).launch {
                            engine.persistLocalSchedule(alarmEnabled = enabled)
                        }
                    },
                    onPrepare = {
                        if (!settings.isPaired && !settings.businessTripMode) {
                            tab = 2
                        } else {
                            engine.prepareEarly()
                        }
                    },
                    onCancelReady = { engine.cancelEarlyReady() },
                )
                1 -> RecordsScreen(settings = settings, records = records)
                else -> SettingsScreen(
                    settings = settings,
                    peers = peers.filter { it.deviceId != settings.localDeviceId },
                    connected = connected,
                    onPair = { peer -> engine.requestPair(peer.deviceId, peer.nickname, peer.ip) },
                    onUnpair = { engine.unpair() },
                    onManualIp = { engine.connectManualIp(it) },
                    onNickname = { name ->
                        CoroutineScope(Dispatchers.IO).launch {
                            app.container.preferences.setNickname(name)
                        }
                    },
                    onBrushTime = { h, m ->
                        CoroutineScope(Dispatchers.IO).launch { engine.persistLocalSchedule(brushHour = h, brushMinute = m) }
                    },
                    onBedtime = { h, m ->
                        CoroutineScope(Dispatchers.IO).launch { engine.persistLocalSchedule(bedtimeHour = h, bedtimeMinute = m) }
                    },
                    onRering = { minutes ->
                        CoroutineScope(Dispatchers.IO).launch {
                            app.container.preferences.setReringInterval(minutes)
                        }
                    },
                    onSound = { enabled ->
                        CoroutineScope(Dispatchers.IO).launch {
                            app.container.preferences.setSoundAndVibrate(enabled)
                        }
                    },
                    onBusinessTrip = { enabled ->
                        CoroutineScope(Dispatchers.IO).launch {
                            app.container.preferences.setBusinessTripMode(enabled)
                        }
                    },
                    onDelay = { engine.requestDelay() },
                )
            }
        }
    }

    pairPrompt?.let { prompt ->
        AlertDialog(
            onDismissRequest = { engine.rejectPair() },
            title = { Text("${prompt.nickname} 请求配对", fontWeight = FontWeight.Bold, color = TextDark) },
            confirmButton = {
                TextButton(onClick = { engine.acceptPair() }) {
                    Text("接受", fontWeight = FontWeight.Bold, color = TextDark)
                }
            },
            dismissButton = {
                TextButton(onClick = { engine.rejectPair() }) {
                    Text("拒绝", fontWeight = FontWeight.Bold, color = TextDark)
                }
            },
        )
    }

    delayPrompt?.let { prompt ->
        AlertDialog(
            onDismissRequest = { },
            title = { Text("${prompt.nickname} 申请延后 ${prompt.minutes} 分钟", fontWeight = FontWeight.Bold, color = TextDark) },
            confirmButton = {
                TextButton(onClick = { engine.respondDelay(true) }) {
                    Text("同意", fontWeight = FontWeight.Bold, color = TextDark)
                }
            },
            dismissButton = {
                TextButton(onClick = { engine.respondDelay(false) }) {
                    Text("拒绝", fontWeight = FontWeight.Bold, color = TextDark)
                }
            },
        )
    }
}
