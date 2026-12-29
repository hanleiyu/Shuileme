package com.shuileme.app.ui.theme

import androidx.compose.ui.graphics.Color

fun roleColor(nickname: String, counterpartNickname: String = ""): Color {
    return when (nickname.trim()) {
        "蕾" -> Yellow
        "米" -> Sky
        else -> when (counterpartNickname.trim()) {
            "蕾" -> Sky
            "米" -> Yellow
            else -> Yellow
        }
    }
}
