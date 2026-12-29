package com.shuileme.app.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FlightTakeoff
import androidx.compose.material.icons.outlined.NightsStay
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shuileme.app.data.UserSettings
import com.shuileme.app.lan.DiscoveredPeer
import com.shuileme.app.ui.theme.CardBorder
import com.shuileme.app.ui.theme.CardWhite
import com.shuileme.app.ui.theme.Sky
import com.shuileme.app.ui.theme.SkyBorder
import com.shuileme.app.ui.theme.SkyTint
import com.shuileme.app.ui.theme.TextDark
import com.shuileme.app.ui.theme.Yellow
import com.shuileme.app.ui.theme.YellowTint
import com.shuileme.app.ui.theme.roleColor

@Composable
fun SettingsScreen(
    settings: UserSettings,
    peers: List<DiscoveredPeer>,
    connected: Boolean,
    onPair: (DiscoveredPeer) -> Unit,
    onUnpair: () -> Unit,
    onManualIp: (String) -> Unit,
    onNickname: (String) -> Unit,
    onBrushTime: (Int, Int) -> Unit,
    onBedtime: (Int, Int) -> Unit,
    onRering: (Int) -> Unit,
    onSound: (Boolean) -> Unit,
    onBusinessTrip: (Boolean) -> Unit,
    onDelay: () -> Unit,
) {
    var editingName by remember { mutableStateOf(false) }
    var nameDraft by remember { mutableStateOf(settings.displayLocalName) }
    var editingIp by remember { mutableStateOf(false) }
    var ipDraft by remember { mutableStateOf(settings.partnerLastIp) }
    var pickingBrush by remember { mutableStateOf(false) }
    var pickingBed by remember { mutableStateOf(false) }
    var pickingRering by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
    ) {
        Text("设置", fontSize = 32.sp, fontWeight = FontWeight.Bold, color = TextDark)
        Spacer(Modifier.height(16.dp))
        Card {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BoxAvatar(roleColor(settings.displayLocalName, settings.displayPartnerName))
                Spacer(Modifier.width(6.dp))
                BoxAvatar(roleColor(settings.displayPartnerName, settings.displayLocalName))
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        if (settings.isPaired) "已配对 · ${settings.displayPartnerName}" else "尚未配对",
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = TextDark,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Wifi, contentDescription = null, tint = Sky, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            if (connected) "同 Wi-Fi 局域网直连" else "同 Wi-Fi 局域网直连",
                            fontWeight = FontWeight.Bold,
                            color = TextDark,
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .border(1.dp, SkyBorder, RoundedCornerShape(14.dp))
                    .clickable(onClick = onUnpair)
                    .padding(vertical = 12.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Outlined.Refresh, contentDescription = null, tint = Sky)
                Spacer(Modifier.width(6.dp))
                Text("重新配对", fontWeight = FontWeight.Bold, color = Sky)
            }
            if (!settings.isPaired) {
                Spacer(Modifier.height(12.dp))
                peers.forEach { peer ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "${peer.nickname}  ${peer.ip}",
                            fontWeight = FontWeight.Bold,
                            color = TextDark,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(roleColor(peer.nickname, settings.displayLocalName))
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                        Text(
                            "配对",
                            fontWeight = FontWeight.Bold,
                            color = TextDark,
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(Yellow)
                                .clickable { onPair(peer) }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "手动输入 IP",
                fontWeight = FontWeight.Bold,
                color = Sky,
                modifier = Modifier.clickable { editingIp = true },
            )
        }
        Spacer(Modifier.height(12.dp))
        Card {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable {
                        nameDraft = settings.displayLocalName
                        editingName = true
                    },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Outlined.Person, contentDescription = null, tint = TextDark)
                Spacer(Modifier.width(8.dp))
                Text("本机昵称：${settings.displayLocalName}", fontWeight = FontWeight.Bold, color = TextDark, modifier = Modifier.weight(1f))
                Icon(Icons.Outlined.Edit, contentDescription = null, tint = Sky)
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Chip("我是 蕾", Yellow) { onNickname("蕾") }
                Chip("我是 米", Sky) { onNickname("米") }
            }
        }
        Spacer(Modifier.height(16.dp))
        Text("提醒与闹钟", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = TextDark)
        Spacer(Modifier.height(8.dp))
        Card {
            SettingRow(Icons.Outlined.Alarm, "刷牙提醒", formatHm(settings.brushHour, settings.brushMinute)) { pickingBrush = true }
            SettingRow(Icons.Outlined.NightsStay, "睡觉闹钟", formatHm(settings.bedtimeHour, settings.bedtimeMinute)) { pickingBed = true }
            SettingRow(Icons.Outlined.Schedule, "未确认复响间隔", "${settings.reringIntervalMinutes} 分钟") { pickingRering = true }
            Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Alarm, contentDescription = null, tint = Sky)
                Spacer(Modifier.width(8.dp))
                Text("铃声与震动", fontWeight = FontWeight.Bold, color = TextDark, modifier = Modifier.weight(1f))
                Text(if (settings.soundAndVibrate) "开" else "关", fontWeight = FontWeight.Bold, color = TextDark)
                Spacer(Modifier.width(8.dp))
                Switch(
                    checked = settings.soundAndVibrate,
                    onCheckedChange = onSound,
                    colors = SwitchDefaults.colors(checkedTrackColor = Sky, checkedThumbColor = CardWhite),
                )
            }
            Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.FlightTakeoff, contentDescription = null, tint = Yellow)
                Spacer(Modifier.width(8.dp))
                Text("出差模式", fontWeight = FontWeight.Bold, color = TextDark, modifier = Modifier.weight(1f))
                Text(if (settings.businessTripMode) "开" else "关", fontWeight = FontWeight.Bold, color = TextDark)
                Spacer(Modifier.width(8.dp))
                Switch(
                    checked = settings.businessTripMode,
                    onCheckedChange = onBusinessTrip,
                    colors = SwitchDefaults.colors(checkedTrackColor = Yellow, checkedThumbColor = CardWhite),
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        Card {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onDelay)
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "申请延后 30 分钟",
                    fontWeight = FontWeight.Bold,
                    color = TextDark,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(YellowTint)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                )
                Spacer(Modifier.weight(1f))
                Text("需对方同意", fontWeight = FontWeight.Bold, color = TextDark)
            }
        }
        Spacer(Modifier.height(16.dp))
    }

    if (editingName) {
        AlertDialog(
            onDismissRequest = { editingName = false },
            title = { Text("本机昵称", fontWeight = FontWeight.Bold, color = TextDark) },
            text = {
                BasicTextField(
                    value = nameDraft,
                    onValueChange = { nameDraft = it },
                    textStyle = TextStyle(color = TextDark, fontWeight = FontWeight.Bold, fontSize = 18.sp),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onNickname(nameDraft)
                    editingName = false
                }) { Text("保存", fontWeight = FontWeight.Bold, color = TextDark) }
            },
        )
    }
    if (editingIp) {
        AlertDialog(
            onDismissRequest = { editingIp = false },
            title = { Text("对方 IP", fontWeight = FontWeight.Bold, color = TextDark) },
            text = {
                BasicTextField(
                    value = ipDraft,
                    onValueChange = { ipDraft = it },
                    textStyle = TextStyle(color = TextDark, fontWeight = FontWeight.Bold, fontSize = 18.sp),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onManualIp(ipDraft.trim())
                    editingIp = false
                }) { Text("连接", fontWeight = FontWeight.Bold, color = TextDark) }
            },
        )
    }
    if (pickingBrush) {
        TimePickDialog(settings.brushHour, settings.brushMinute, onDismiss = { pickingBrush = false }) { h, m ->
            onBrushTime(h, m)
            pickingBrush = false
        }
    }
    if (pickingBed) {
        TimePickDialog(settings.bedtimeHour, settings.bedtimeMinute, onDismiss = { pickingBed = false }) { h, m ->
            onBedtime(h, m)
            pickingBed = false
        }
    }
    if (pickingRering) {
        AlertDialog(
            onDismissRequest = { pickingRering = false },
            title = { Text("未确认复响间隔", fontWeight = FontWeight.Bold, color = TextDark) },
            text = {
                Column {
                    listOf(1, 2, 3, 5).forEach { minutes ->
                        Text(
                            "$minutes 分钟",
                            fontWeight = FontWeight.Bold,
                            color = TextDark,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onRering(minutes)
                                    pickingRering = false
                                }
                                .padding(vertical = 10.dp),
                        )
                    }
                }
            },
            confirmButton = {},
        )
    }
}

@Composable
private fun Card(content: @Composable () -> Unit) {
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
private fun BoxAvatar(color: Color) {
    BoxCircle(color)
}

@Composable
private fun BoxCircle(color: Color) {
    androidx.compose.foundation.layout.Box(
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(color),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Outlined.Person, contentDescription = null, tint = TextDark, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun Chip(label: String, color: Color, onClick: () -> Unit) {
    Text(
        label,
        fontWeight = FontWeight.Bold,
        color = TextDark,
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(color)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
    )
}

@Composable
private fun SettingRow(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, value: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = Sky)
        Spacer(Modifier.width(8.dp))
        Text(title, fontWeight = FontWeight.Bold, color = TextDark, modifier = Modifier.weight(1f))
        Text(value, fontWeight = FontWeight.Bold, color = TextDark)
        Icon(Icons.Outlined.ChevronRight, contentDescription = null, tint = TextDark)
    }
}

@Composable
private fun TimePickDialog(hour: Int, minute: Int, onDismiss: () -> Unit, onConfirm: (Int, Int) -> Unit) {
    var h by remember { mutableStateOf(hour) }
    var m by remember { mutableStateOf(minute) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(formatHm(h, m), fontWeight = FontWeight.Bold, color = TextDark) },
        text = {
            Column {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("时-", fontWeight = FontWeight.Bold, modifier = Modifier.clickable { h = (h + 23) % 24 }.padding(8.dp), color = TextDark)
                    Text("时+", fontWeight = FontWeight.Bold, modifier = Modifier.clickable { h = (h + 1) % 24 }.padding(8.dp), color = TextDark)
                    Text("分-", fontWeight = FontWeight.Bold, modifier = Modifier.clickable { m = (m + 55) % 60 }.padding(8.dp), color = TextDark)
                    Text("分+", fontWeight = FontWeight.Bold, modifier = Modifier.clickable { m = (m + 5) % 60 }.padding(8.dp), color = TextDark)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(h, m) }) { Text("保存", fontWeight = FontWeight.Bold, color = TextDark) }
        },
    )
}

private fun formatHm(hour: Int, minute: Int): String = "%02d:%02d".format(hour, minute)
