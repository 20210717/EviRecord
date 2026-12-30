package com.yg.quickrec.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Accent = Color(0xFFFF5A5F)
val Accent2 = Color(0xFFFF8A5B)
val CoolBlue = Color(0xFF7C9CFF)

@Composable
fun QuickRecTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val scheme = if (dark) {
        darkColorScheme(
            primary = Accent,
            onPrimary = Color.White,
            secondary = CoolBlue,
            background = Color(0xFF070B14),
            surface = Color(0xFF101828),
            onBackground = Color.White,
            onSurface = Color.White
        )
    } else {
        lightColorScheme(
            primary = Accent,
            onPrimary = Color.White,
            secondary = Color(0xFF4F6BFF),
            background = Color(0xFFF2F5FF),
            surface = Color.White,
            onBackground = Color(0xFF0E1422),
            onSurface = Color(0xFF0E1422)
        )
    }
    MaterialTheme(colorScheme = scheme, content = content)
}
