package com.shuileme.app.ui.records

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.People
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shuileme.app.data.UserSettings
import com.shuileme.app.domain.NightDate
import com.shuileme.app.domain.RecordStatus
import com.shuileme.app.domain.RecordsStats
import com.shuileme.app.domain.SleepRecord
import com.shuileme.app.ui.theme.CardBorder
import com.shuileme.app.ui.theme.CardWhite
import com.shuileme.app.ui.theme.Green
import com.shuileme.app.ui.theme.Sky
import com.shuileme.app.ui.theme.SkyTint
import com.shuileme.app.ui.theme.TextDark
import com.shuileme.app.ui.theme.TimeoutGray
import com.shuileme.app.ui.theme.Yellow
import com.shuileme.app.ui.theme.roleColor
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth

@Composable
fun RecordsScreen(settings: UserSettings, records: List<SleepRecord>) {
    var month by remember { mutableStateOf(YearMonth.now()) }
    val night = NightDate.of(LocalDateTime.now())
    val monthly = RecordsStats.monthlySyncCount(records, month)
    val streak = RecordsStats.consecutiveStreak(records, night)
    val tally = RecordsStats.firstReadyTallies(records, settings.localDeviceId, settings.partnerDeviceId)
    val maxTally = maxOf(tally.localCount, tally.partnerCount, 1)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
    ) {
        Text("记录", fontSize = 32.sp, fontWeight = FontWeight.Bold, color = TextDark)
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SummaryCard(
                modifier = Modifier.weight(1f),
                title = "本月同步",
                value = "$monthly 天",
                icon = { Icon(Icons.Outlined.People, contentDescription = null, tint = Sky) },
            )
            SummaryCard(
                modifier = Modifier.weight(1f),
                title = "连续",
                value = "$streak 天",
                icon = { Icon(Icons.Outlined.LocalFireDepartment, contentDescription = null, tint = Yellow) },
            )
        }
        Spacer(Modifier.height(14.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(CardWhite)
                .border(1.dp, CardBorder, RoundedCornerShape(22.dp))
                .padding(16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "${month.year}年${month.monthValue}月",
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp,
                    color = TextDark,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    Icons.Outlined.ChevronLeft,
                    contentDescription = "上月",
                    tint = Sky,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(SkyTint)
                        .clickable { month = month.minusMonths(1) }
                        .padding(4.dp),
                )
                Spacer(Modifier.width(8.dp))
                Icon(
                    Icons.Outlined.ChevronRight,
                    contentDescription = "下月",
                    tint = Sky,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(SkyTint)
                        .clickable { month = month.plusMonths(1) }
                        .padding(4.dp),
                )
            }
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日").forEach {
                    Text(it, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = TextDark, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
                }
            }
            Spacer(Modifier.height(8.dp))
            MonthGrid(month = month, records = records)
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Legend(Green, "同步早睡")
                Legend(Yellow, "批准延后")
                Legend(TimeoutGray, "超时")
            }
        }
        Spacer(Modifier.height(14.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(CardWhite)
                .border(1.dp, CardBorder, RoundedCornerShape(22.dp))
                .padding(16.dp),
        ) {
            Text("先就位次数", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = TextDark)
            Spacer(Modifier.height(12.dp))
            BarRow(
                settings.displayLocalName,
                tally.localCount,
                maxTally,
                roleColor(settings.displayLocalName, settings.displayPartnerName),
            )
            Spacer(Modifier.height(10.dp))
            BarRow(
                settings.displayPartnerName,
                tally.partnerCount,
                maxTally,
                roleColor(settings.displayPartnerName, settings.displayLocalName),
            )
        }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun SummaryCard(modifier: Modifier, title: String, value: String, icon: @Composable () -> Unit) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .background(CardWhite)
            .border(1.dp, CardBorder, RoundedCornerShape(22.dp))
            .padding(16.dp),
    ) {
        Text(title, fontWeight = FontWeight.Bold, color = TextDark)
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(value, fontWeight = FontWeight.Bold, fontSize = 28.sp, color = TextDark, modifier = Modifier.weight(1f))
            icon()
        }
    }
}

@Composable
private fun MonthGrid(month: YearMonth, records: List<SleepRecord>) {
    val first = month.atDay(1)
    val shift = ((first.dayOfWeek.value - DayOfWeek.MONDAY.value) + 7) % 7
    val days = month.lengthOfMonth()
    val cells = shift + days
    val rows = (cells + 6) / 7
    Column {
        repeat(rows) { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                repeat(7) { col ->
                    val index = row * 7 + col
                    val dayNum = index - shift + 1
                    Box(Modifier.weight(1f).padding(vertical = 4.dp), contentAlignment = Alignment.Center) {
                        if (dayNum in 1..days) {
                            val date = month.atDay(dayNum)
                            val status = RecordsStats.statusOn(records, date)
                            val bg = when (status) {
                                RecordStatus.SYNCED -> Green
                                RecordStatus.APPROVED_DELAY -> Yellow
                                RecordStatus.TIMEOUT -> TimeoutGray
                                null -> Color.Transparent
                            }
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(bg)
                                    .then(
                                        if (status == null) Modifier.border(1.dp, CardBorder, CircleShape) else Modifier,
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text("$dayNum", fontWeight = FontWeight.Bold, color = TextDark, fontSize = 13.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Legend(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(4.dp))
        Text(label, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = TextDark)
    }
}

@Composable
private fun BarRow(name: String, count: Int, max: Int, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(name, fontWeight = FontWeight.Bold, color = TextDark, modifier = Modifier.width(48.dp))
        Box(
            modifier = Modifier
                .weight(1f)
                .height(14.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xFFF1F5F9)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(count / max.toFloat())
                    .clip(RoundedCornerShape(8.dp))
                    .background(color),
            )
        }
        Spacer(Modifier.width(8.dp))
        Text("$count 次", fontWeight = FontWeight.Bold, color = TextDark)
    }
}
