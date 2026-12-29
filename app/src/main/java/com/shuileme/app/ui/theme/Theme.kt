package com.shuileme.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val LightColors = lightColorScheme(
    primary = Sky,
    onPrimary = TextDark,
    secondary = Yellow,
    onSecondary = TextDark,
    background = DayBg,
    onBackground = TextDark,
    surface = CardWhite,
    onSurface = TextDark,
    outline = CardBorder,
)

@Composable
fun ShuilemeTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LightColors,
        typography = ShuilemeTypography,
        content = content,
    )
}
