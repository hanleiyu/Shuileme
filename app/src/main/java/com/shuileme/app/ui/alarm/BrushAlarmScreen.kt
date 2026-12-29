package com.shuileme.app.ui.alarm

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shuileme.app.ui.theme.NightBg
import com.shuileme.app.ui.theme.NightBorder
import com.shuileme.app.ui.theme.NightCard
import com.shuileme.app.ui.theme.TextDark
import com.shuileme.app.ui.theme.White
import com.shuileme.app.ui.theme.Yellow

@Composable
fun BrushAlarmScreen(
    timeText: String,
    onBrushNow: () -> Unit,
    onSnooze: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(NightBg)
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(timeText, color = White, fontWeight = FontWeight.Bold, fontSize = 72.sp)
        Spacer(Modifier.height(12.dp))
        Text(
            "刷牙提醒",
            color = TextDark,
            fontWeight = FontWeight.Bold,
            fontSize = 18.sp,
            modifier = Modifier
                .clip(RoundedCornerShape(16.dp))
                .background(Yellow)
                .padding(horizontal = 14.dp, vertical = 6.dp),
        )
        Spacer(Modifier.height(20.dp))
        Text("刷牙时间到", color = White, fontWeight = FontWeight.Bold, fontSize = 32.sp)
        Spacer(Modifier.height(8.dp))
        Text("准备洗漱睡觉啦", color = White, fontWeight = FontWeight.Bold, fontSize = 22.sp)
        Spacer(Modifier.height(36.dp))
        Text(
            "去刷牙",
            color = TextDark,
            fontWeight = FontWeight.Bold,
            fontSize = 22.sp,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(Yellow)
                .clickable(onClick = onBrushNow)
                .padding(vertical = 16.dp),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
        Spacer(Modifier.height(12.dp))
        Text(
            "5 分钟后再响",
            color = White,
            fontWeight = FontWeight.Bold,
            fontSize = 18.sp,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(NightCard)
                .border(1.dp, NightBorder, RoundedCornerShape(18.dp))
                .clickable(onClick = onSnooze)
                .padding(vertical = 16.dp),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
    }
}
