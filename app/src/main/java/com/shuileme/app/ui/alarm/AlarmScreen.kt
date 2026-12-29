package com.shuileme.app.ui.alarm

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.Image
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.NightsStay
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.painterResource
import com.shuileme.app.R
import com.shuileme.app.domain.CompletionKind
import com.shuileme.app.domain.GoodnightCopy
import com.shuileme.app.domain.GoodnightPillIcon
import com.shuileme.app.domain.NightDate
import com.shuileme.app.domain.SleepRecord
import java.time.LocalDateTime
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shuileme.app.DelayPrompt
import com.shuileme.app.data.UserSettings
import com.shuileme.app.domain.NightPhase
import com.shuileme.app.domain.SyncSnapshot
import com.shuileme.app.ui.theme.GreenNight
import com.shuileme.app.ui.theme.NightBg
import com.shuileme.app.ui.theme.NightBorder
import com.shuileme.app.ui.theme.NightCard
import com.shuileme.app.ui.theme.Sky
import com.shuileme.app.ui.theme.TextDark
import com.shuileme.app.ui.theme.White
import com.shuileme.app.ui.theme.Yellow
import com.shuileme.app.ui.theme.roleColor
import java.time.LocalTime
import java.time.format.DateTimeFormatter

@Composable
fun AlarmScreen(
    snapshot: SyncSnapshot,
    settings: UserSettings,
    records: List<SleepRecord>,
    delayPrompt: DelayPrompt?,
    onHoldDown: () -> Unit,
    onHoldUp: () -> Unit,
    onDelay: () -> Unit,
    onDelayDecision: (Boolean) -> Unit,
    onFinished: () -> Unit,
) {
    val time = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"))
    val bothHolding = snapshot.phase == NightPhase.BOTH_HOLDING
    val completed = snapshot.phase == NightPhase.COMPLETED || snapshot.phase == NightPhase.DELAY_APPROVED
    val tripMode = snapshot.businessTripMode || settings.businessTripMode
    val unpaired = settings.partnerDeviceId.isBlank()
    val partnerOffline = !unpaired && !snapshot.partnerOnline
    val blocked = !tripMode && (unpaired || partnerOffline)
    val soloHolding = tripMode && snapshot.localHolding

    if (completed) {
        GoodnightScreen(
            snapshot = snapshot,
            settings = settings,
            records = records,
            completedAtHm = remember(snapshot.phase, snapshot.completionKind) {
                LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"))
            },
            onHome = onFinished,
        )
        delayPrompt?.let { prompt ->
            AlertDialog(
                onDismissRequest = { },
                title = { Text("${prompt.nickname} 申请延后 ${prompt.minutes} 分钟", fontWeight = FontWeight.Bold, color = TextDark) },
                confirmButton = { TextButton(onClick = { onDelayDecision(true) }) { Text("同意", fontWeight = FontWeight.Bold, color = TextDark) } },
                dismissButton = { TextButton(onClick = { onDelayDecision(false) }) { Text("拒绝", fontWeight = FontWeight.Bold, color = TextDark) } },
            )
        }
        return
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(NightBg)
            .padding(20.dp),
    ) {
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("睡了么", color = White, fontWeight = FontWeight.Bold, fontSize = 20.sp, modifier = Modifier.weight(1f))
                if (tripMode) {
                    Text(
                        "出差模式 · 单人",
                        color = TextDark,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(Yellow)
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                } else if (snapshot.localReady && snapshot.partnerReady) {
                    Text(
                        "已连接",
                        color = TextDark,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(GreenNight)
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                } else {
                    Text(time, color = White, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.height(18.dp))
            if (tripMode) {
                Text(time, color = White, fontWeight = FontWeight.Bold, fontSize = 64.sp)
                Spacer(Modifier.height(8.dp))
                Text(
                    if (snapshot.localReady) "本机已静音" else "睡觉时间到",
                    color = TextDark,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (snapshot.localReady) GreenNight else Yellow)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                )
                Spacer(Modifier.height(28.dp))
                HoldRing(
                    progress = snapshot.holdProgress,
                    centerPrimary = if (soloHolding) {
                        String.format("%.1fs", snapshot.remainingHoldSeconds)
                    } else {
                        "独自长按 3 秒"
                    },
                    centerSecondary = if (soloHolding) "继续按住" else "我已就位 · 长按 3 秒",
                    onHoldDown = onHoldDown,
                    onHoldUp = onHoldUp,
                    fill = Sky,
                )
            } else if (bothHolding) {
                Icon(Icons.Outlined.People, contentDescription = null, tint = Sky, modifier = Modifier.size(36.dp))
                Spacer(Modifier.height(8.dp))
                Text("双方已同时按住", color = White, fontWeight = FontWeight.Bold, fontSize = 26.sp)
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    HoldBadge(
                        "${settings.displayLocalName} · 按住中",
                        roleColor(settings.displayLocalName, settings.displayPartnerName),
                    )
                    HoldBadge(
                        "${settings.displayPartnerName} · 按住中",
                        roleColor(settings.displayPartnerName, settings.displayLocalName),
                    )
                }
                Spacer(Modifier.height(28.dp))
                HoldRing(
                    progress = snapshot.holdProgress,
                    centerPrimary = String.format("%.1fs", snapshot.remainingHoldSeconds),
                    centerSecondary = "继续按住",
                    onHoldDown = onHoldDown,
                    onHoldUp = onHoldUp,
                    fill = Sky,
                )
            } else {
                Text(time, color = White, fontWeight = FontWeight.Bold, fontSize = 64.sp)
                Spacer(Modifier.height(8.dp))
                Text(
                    when {
                        unpaired -> "尚未配对 · 请先在设置中配对"
                        partnerOffline -> "对方离线 · 等待连入同一 Wi-Fi"
                        snapshot.localReady -> "等待对方确认"
                        else -> "睡觉时间到"
                    },
                    color = TextDark,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(Yellow)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                )
                Spacer(Modifier.height(18.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatusCard(
                        modifier = Modifier.weight(1f),
                        name = settings.displayLocalName,
                        role = roleColor(settings.displayLocalName, settings.displayPartnerName),
                        ready = snapshot.localReady,
                        footer = if (snapshot.localReady) "本机已静音" else "每 ${settings.reringIntervalMinutes} 分钟响铃",
                    )
                    StatusCard(
                        modifier = Modifier.weight(1f),
                        name = settings.displayPartnerName,
                        role = roleColor(settings.displayPartnerName, settings.displayLocalName),
                        ready = snapshot.partnerReady,
                        footer = if (snapshot.partnerReady) "对方已静音" else "每 ${settings.reringIntervalMinutes} 分钟响铃",
                    )
                }
                Spacer(Modifier.height(28.dp))
                HoldRing(
                    progress = if (blocked) 0f else snapshot.holdProgress,
                    centerPrimary = when {
                        unpaired -> "尚未配对"
                        partnerOffline -> "对方离线"
                        else -> "我已就位"
                    },
                    centerSecondary = if (blocked) "等待对方后才能同步结束" else "双方同时长按 3 秒",
                    onHoldDown = onHoldDown,
                    onHoldUp = onHoldUp,
                    fill = Sky,
                )
            }
            Spacer(Modifier.weight(1f))
            if (!tripMode) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(NightCard)
                        .border(1.dp, NightBorder, RoundedCornerShape(18.dp))
                        .clickable(onClick = onDelay)
                        .padding(vertical = 14.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Outlined.Schedule, contentDescription = null, tint = White)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "申请延后 30 分钟",
                        color = White,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.pointerInput(Unit) {
                            awaitEachGesture {
                                awaitFirstDown()
                                val up = waitForUpOrCancellation()
                                if (up != null) onDelay()
                            }
                        },
                    )
                }
            }
        }
    }

    delayPrompt?.let { prompt ->
        AlertDialog(
            onDismissRequest = { },
            title = { Text("${prompt.nickname} 申请延后 ${prompt.minutes} 分钟", fontWeight = FontWeight.Bold, color = TextDark) },
            confirmButton = { TextButton(onClick = { onDelayDecision(true) }) { Text("同意", fontWeight = FontWeight.Bold, color = TextDark) } },
            dismissButton = { TextButton(onClick = { onDelayDecision(false) }) { Text("拒绝", fontWeight = FontWeight.Bold, color = TextDark) } },
        )
    }
}

@Composable
private fun GoodnightScreen(
    snapshot: SyncSnapshot,
    settings: UserSettings,
    records: List<SleepRecord>,
    completedAtHm: String,
    onHome: () -> Unit,
) {
    val night = NightDate.of(LocalDateTime.now())
    val delayMinutes = if (settings.tonightDelayDate == night.toString()) {
        settings.tonightDelayMinutes.coerceAtLeast(30)
    } else if (snapshot.completionKind == CompletionKind.APPROVED_DELAY || snapshot.phase == NightPhase.DELAY_APPROVED) {
        30
    } else {
        0
    }
    val newBedtime = NightDate.plusMinutes(settings.bedtimeHour, settings.bedtimeMinute, delayMinutes)
    val newBedtimeHm = "%02d:%02d".format(newBedtime.first, newBedtime.second)
    val kind = when {
        snapshot.completionKind != CompletionKind.NONE -> snapshot.completionKind
        snapshot.phase == NightPhase.DELAY_APPROVED -> CompletionKind.APPROVED_DELAY
        else -> CompletionKind.DUAL_SYNC
    }
    val display = GoodnightCopy.of(
        kind = kind,
        localNickname = settings.displayLocalName,
        partnerNickname = settings.displayPartnerName,
        timeHm = completedAtHm,
        streakDays = GoodnightCopy.streakIncludingTonight(records, night),
        newBedtimeHm = newBedtimeHm,
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(NightBg),
    ) {
        Canvas(Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x33FBBF24), Color(0x00141B2D)),
                    center = Offset(size.width / 2f, size.height * 0.38f),
                    radius = size.minDimension * 0.42f,
                ),
                radius = size.minDimension * 0.42f,
                center = Offset(size.width / 2f, size.height * 0.38f),
            )
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("睡了么", color = White, fontWeight = FontWeight.Bold, fontSize = 22.sp)
            Spacer(Modifier.weight(1f))
            Image(
                painter = painterResource(R.drawable.ic_moon_sparkles),
                contentDescription = null,
                modifier = Modifier.size(196.dp),
            )
            Spacer(Modifier.height(28.dp))
            Text(display.headline, color = White, fontWeight = FontWeight.Bold, fontSize = 28.sp)
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(NightCard)
                    .border(1.dp, NightBorder, RoundedCornerShape(20.dp))
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                when (display.icon) {
                    GoodnightPillIcon.CHECK -> Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = GreenNight, modifier = Modifier.size(18.dp))
                    GoodnightPillIcon.CLOCK -> Icon(Icons.Outlined.Schedule, contentDescription = null, tint = Yellow, modifier = Modifier.size(18.dp))
                    GoodnightPillIcon.MOON -> Icon(Icons.Outlined.NightsStay, contentDescription = null, tint = Yellow, modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.width(8.dp))
                Text(display.pill, color = White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            }
            Spacer(Modifier.weight(1f))
            Text(
                "回到首页",
                color = White,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(NightCard)
                    .border(1.dp, NightBorder, RoundedCornerShape(22.dp))
                    .clickable(onClick = onHome)
                    .padding(vertical = 16.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
        }
    }
}

@Composable
private fun HoldBadge(text: String, color: Color) {
    Text(
        text,
        color = TextDark,
        fontWeight = FontWeight.Bold,
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(color)
            .padding(horizontal = 10.dp, vertical = 8.dp),
    )
}

@Composable
private fun StatusCard(modifier: Modifier, name: String, role: Color, ready: Boolean, footer: String) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(NightCard)
            .border(1.dp, if (ready) GreenNight else Yellow, RoundedCornerShape(18.dp))
            .padding(12.dp),
    ) {
        Text(
            name,
            color = TextDark,
            fontWeight = FontWeight.Bold,
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(role)
                .padding(horizontal = 8.dp, vertical = 2.dp),
        )
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                if (ready) Icons.Outlined.CheckCircle else Icons.Outlined.Warning,
                contentDescription = null,
                tint = if (ready) GreenNight else Yellow,
            )
            Spacer(Modifier.width(6.dp))
            Text(if (ready) "已就位" else "未确认", color = White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        }
        Spacer(Modifier.height(8.dp))
        Text(
            footer,
            color = TextDark,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(if (ready) GreenNight else Yellow)
                .padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun HoldRing(
    progress: Float,
    centerPrimary: String,
    centerSecondary: String,
    onHoldDown: () -> Unit,
    onHoldUp: () -> Unit,
    fill: Color,
) {
    Box(
        modifier = Modifier
            .size(230.dp)
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown()
                    onHoldDown()
                    waitForUpOrCancellation()
                    onHoldUp()
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 14.dp.toPx()
            val arcSize = Size(size.width - stroke, size.height - stroke)
            val topLeft = Offset(stroke / 2, stroke / 2)
            drawArc(
                color = NightBorder,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
            val sweep = 360f * progress.coerceIn(0f, 1f)
            drawArc(
                color = GreenNight,
                startAngle = -90f,
                sweepAngle = sweep * 0.62f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
            drawArc(
                color = Yellow,
                startAngle = -90f + sweep * 0.62f,
                sweepAngle = sweep * 0.38f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
        }
        Box(
            modifier = Modifier
                .size(176.dp)
                .clip(CircleShape)
                .background(fill),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(centerPrimary, color = TextDark, fontWeight = FontWeight.Bold, fontSize = 28.sp)
                Text(centerSecondary, color = TextDark, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }
        }
    }
}
