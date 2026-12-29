package com.shuileme.app.ui.onboarding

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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shuileme.app.ui.theme.CardBorder
import com.shuileme.app.ui.theme.CardWhite
import com.shuileme.app.ui.theme.DayBg
import com.shuileme.app.ui.theme.Sky
import com.shuileme.app.ui.theme.TextDark
import com.shuileme.app.ui.theme.Yellow

@Composable
fun OnboardingScreen(onPicked: (String) -> Unit) {
    var custom by remember { mutableStateOf("") }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DayBg)
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("睡了么", fontSize = 36.sp, fontWeight = FontWeight.Bold, color = TextDark)
        Spacer(Modifier.height(28.dp))
        RoleButton("我是 蕾", Yellow) { onPicked("蕾") }
        Spacer(Modifier.height(12.dp))
        RoleButton("我是 米", Sky) { onPicked("米") }
        Spacer(Modifier.height(20.dp))
        BasicTextField(
            value = custom,
            onValueChange = { custom = it },
            textStyle = TextStyle(color = TextDark, fontSize = 18.sp, fontWeight = FontWeight.Bold),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(CardWhite)
                .border(1.dp, CardBorder, RoundedCornerShape(16.dp))
                .padding(16.dp),
            decorationBox = { inner ->
                if (custom.isBlank()) {
                    Text("自定义昵称", color = TextDark, fontWeight = FontWeight.Bold)
                }
                inner()
            },
        )
        Spacer(Modifier.height(12.dp))
        RoleButton("使用自定义昵称", CardWhite) {
            if (custom.isNotBlank()) onPicked(custom.trim())
        }
    }
}

@Composable
private fun RoleButton(label: String, color: androidx.compose.ui.graphics.Color, onClick: () -> Unit) {
    Text(
        text = label,
        color = TextDark,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(color)
            .border(1.dp, CardBorder, RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 16.dp),
        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
    )
}
