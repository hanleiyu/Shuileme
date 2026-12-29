package com.shuileme.app.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val ShuilemeTypography = Typography(
    displayLarge = TextStyle(fontWeight = FontWeight.Bold, fontSize = 56.sp, color = TextDark),
    headlineLarge = TextStyle(fontWeight = FontWeight.Bold, fontSize = 32.sp, color = TextDark),
    headlineMedium = TextStyle(fontWeight = FontWeight.Bold, fontSize = 24.sp, color = TextDark),
    titleLarge = TextStyle(fontWeight = FontWeight.Bold, fontSize = 22.sp, color = TextDark),
    titleMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 18.sp, color = TextDark),
    bodyLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 16.sp, color = TextDark),
    bodyMedium = TextStyle(fontWeight = FontWeight.Medium, fontSize = 14.sp, color = TextDark),
    labelLarge = TextStyle(fontWeight = FontWeight.Bold, fontSize = 16.sp, color = TextDark),
)
