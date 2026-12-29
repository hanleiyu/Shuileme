package com.shuileme.app.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.NightsStay
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shuileme.app.data.UserSettings
import com.shuileme.app.domain.NightDate
import com.shuileme.app.domain.RecordStatus
import com.shuileme.app.domain.RecordsStats
import com.shuileme.app.domain.SleepRecord
import com.shuileme.app.domain.SyncSnapshot
import com.shuileme.app.ui.theme.CardBorder
import com.shuileme.app.ui.theme.CardWhite
import com.shuileme.app.ui.theme.Green
import com.shuileme.app.ui.theme.Sky
import com.shuileme.app.ui.theme.SkyBorder
import com.shuileme.app.ui.theme.SkyTint
import com.shuileme.app.ui.theme.TextDark
import com.shuileme.app.ui.theme.TimeoutGray
import com.shuileme.app.ui.theme.Yellow
import com.shuileme.app.ui.theme.YellowBorder
import com.shuileme.app.ui.theme.YellowTint
import com.shuileme.app.ui.theme.roleColor
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

@Composable
fun HomeScreen(
    settings: UserSettings,
    records: List<SleepRecord>,
    connected: Boolean,
    snapshot: SyncSnapshot,
    onToggleAlarm: (Boolean) -> Unit,
    onPrepare: () -> Unit,
    onCancelReady: () -> Unit,
) {
    val today = LocalDate.now()
    val night = NightDate.of(LocalDateTime.now())
    val streak = RecordsStats.consecutiveStreak(records, night)
    val delay = if (settings.tonightDelayDate == night.toString()) settings.tonightDelayMinutes else 0
    val bedtime = NightDate.plusMinutes(settings.bedtimeHour, settings.bedtimeMinute, delay)
    val partner = settings.displayPartnerName
    val status = when {
        settings.isPaired && connected -> "已连 · $partner"
        settings.isPaired -> "$partner · 离线"
        else -> "未配对"
    }
    val tonight = night.toString()
    val completedTonight = settings.isTonightSleepCompleted() ||
        records.any { it.date == tonight && RecordsStats.isSuccess(it.status) }
    val localReady = !completedTonight && (
        settings.isEarlyReadyTonight() || snapshot.earlyReady || snapshot.localReady
        )
    val partnerReady = settings.isPartnerEarlyReadyTonight() || snapshot.partnerEarlyReady || snapshot.partnerReady

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.NightsStay, contentDescription = null, tint = Sky, modifier = Modifier.size(28.dp))
            Spacer(Modifier.width(8.dp))
            Text("睡了么", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = TextDark, modifier = Modifier.weight(1f))
            Text(
                if (settings.businessTripMode) "出差中 · 单人" else status,
                color = TextDark,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(
                        when {
                            settings.businessTripMode -> Yellow
                            settings.isPaired -> roleColor(partner, settings.displayLocalName)
                            else -> SkyTint
                        },
                    )
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            )
        }
        Spacer(Modifier.height(16.dp))
        CardBlock {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Alarm, contentDescription = null, tint = TextDark)
                Spacer(Modifier.width(8.dp))
                Text("今晚安排", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = TextDark, modifier = Modifier.weight(1f))
                Switch(
                    checked = settings.alarmEnabled,
                    onCheckedChange = onToggleAlarm,
                    colors = SwitchDefaults.colors(checkedTrackColor = Sky, checkedThumbColor = CardWhite),
                )
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TimeTile(
                    modifier = Modifier.weight(1f),
                    title = "刷牙",
                    time = formatHm(settings.brushHour, settings.brushMinute),
                    bg = YellowTint,
                    border = YellowBorder,
                    iconTint = Color(0xFFB45309),
                )
                TimeTile(
                    modifier = Modifier.weight(1f),
                    title = "睡觉",
                    time = formatHm(bedtime.first, bedtime.second),
                    bg = SkyTint,
                    border = SkyBorder,
                    iconTint = Sky,
                    moon = true,
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        CardBlock {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.LocalFireDepartment, contentDescription = null, tint = Yellow)
                Spacer(Modifier.width(6.dp))
                Text("连续同步早睡 $streak 天", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = TextDark, modifier = Modifier.weight(1f))
                Text("本周", fontWeight = FontWeight.Bold, color = Sky)
            }
            Spacer(Modifier.height(12.dp))
            WeekStrip(records = records, today = today)
        }
        Spacer(Modifier.height(16.dp))
        if (completedTonight) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(Green)
                    .padding(vertical = 16.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Outlined.Check, contentDescription = null, tint = TextDark)
                Spacer(Modifier.width(8.dp))
                Text("今晚已入睡", color = TextDark, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            }
        } else if (localReady) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(Green)
                    .padding(vertical = 16.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Outlined.Check, contentDescription = null, tint = TextDark)
                Spacer(Modifier.width(8.dp))
                Text(
                    "已就位 · 等待$partner",
                    color = TextDark,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(CardWhite)
                    .border(1.dp, CardBorder, RoundedCornerShape(18.dp))
                    .clickable(onClick = onCancelReady)
                    .padding(vertical = 14.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("取消就位", color = TextDark, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(Sky)
                    .clickable(onClick = onPrepare)
                    .padding(vertical = 16.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Outlined.DarkMode, contentDescription = null, tint = TextDark)
                Spacer(Modifier.width(8.dp))
                Text("提前准备睡觉", color = TextDark, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            }
            if (partnerReady) {
                Spacer(Modifier.height(10.dp))
                Text(
                    "$partner 已就位",
                    color = TextDark,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                )
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun CardBlock(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(CardWhite)
            .border(1.dp, CardBorder, RoundedCornerShape(22.dp))
            .padding(16.dp),
    ) { content() }
}

@Composable
private fun TimeTile(
    modifier: Modifier,
    title: String,
    time: String,
    bg: Color,
    border: Color,
    iconTint: Color,
    moon: Boolean = false,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(18.dp))
            .padding(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                if (moon) Icons.Outlined.NightsStay else Icons.Outlined.Alarm,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(title, fontWeight = FontWeight.Bold, color = TextDark)
        }
        Spacer(Modifier.height(8.dp))
        Text(time, fontWeight = FontWeight.Bold, fontSize = 32.sp, color = TextDark)
    }
}

@Composable
private fun WeekStrip(records: List<SleepRecord>, today: LocalDate) {
    val monday = today.with(DayOfWeek.MONDAY)
    val labels = listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        labels.forEachIndexed { index, label ->
            Text(label, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = TextDark)
        }
    }
    Spacer(Modifier.height(8.dp))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        (0..6).forEach { offset ->
            val date = monday.plusDays(offset.toLong())
            val status = RecordsStats.statusOn(records, date)
            val bg = when (status) {
                RecordStatus.SYNCED -> Green
                RecordStatus.APPROVED_DELAY -> Yellow
                RecordStatus.TIMEOUT -> TimeoutGray
                null -> CardWhite
            }
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(bg)
                    .border(1.dp, CardBorder, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                if (status == RecordStatus.SYNCED) {
                    Icon(Icons.Outlined.Check, contentDescription = null, tint = TextDark, modifier = Modifier.size(18.dp))
                } else {
                    Text("${date.dayOfMonth}", fontWeight = FontWeight.Bold, color = TextDark, fontSize = 12.sp)
                }
            }
        }
    }
}

private fun formatHm(hour: Int, minute: Int): String {
    return LocalDate.now().atTime(hour, minute).format(DateTimeFormatter.ofPattern("HH:mm"))
}
