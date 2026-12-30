package com.yg.quickrec.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
fun GlassBackground(content: @Composable BoxScope.() -> Unit) {
    val dark = isSystemInDarkTheme()
    val bg = if (dark) {
        Brush.linearGradient(listOf(Color(0xFF070B14), Color(0xFF0E1730), Color(0xFF1A1230)))
    } else {
        Brush.linearGradient(listOf(Color(0xFFEAF1FF), Color(0xFFF7F1FF), Color(0xFFE6F8FF)))
    }
    Box(Modifier.fillMaxSize().background(bg)) {
        Canvas(Modifier.fillMaxSize()) {
            val min = size.minDimension
            val c1 = Offset(size.width * 0.15f, size.height * 0.12f)
            val c2 = Offset(size.width * 0.95f, size.height * 0.42f)
            val c3 = Offset(size.width * 0.2f, size.height * 0.92f)
            drawCircle(Brush.radialGradient(listOf(Color(0x66FF5A5F), Color.Transparent), center = c1, radius = min * 0.55f), radius = min * 0.55f, center = c1)
            drawCircle(Brush.radialGradient(listOf(Color(0x667C9CFF), Color.Transparent), center = c2, radius = min * 0.6f), radius = min * 0.6f, center = c2)
            drawCircle(Brush.radialGradient(listOf(Color(0x5500E0C8), Color.Transparent), center = c3, radius = min * 0.5f), radius = min * 0.5f, center = c3)
        }
        content()
    }
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    corner: Dp = 28.dp,
    contentPadding: Dp = 20.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val dark = isSystemInDarkTheme()
    val shape = RoundedCornerShape(corner)
    val bg = if (dark) {
        Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.11f), Color.White.copy(alpha = 0.04f)))
    } else {
        Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.78f), Color.White.copy(alpha = 0.48f)))
    }
    val borderBrush = Brush.linearGradient(
        listOf(Color.White.copy(alpha = if (dark) 0.45f else 0.95f), Color.White.copy(alpha = 0.08f))
    )
    var m = modifier
        .shadow(18.dp, shape, ambientColor = Color.Black.copy(alpha = 0.22f), spotColor = Color.Black.copy(alpha = 0.22f))
        .clip(shape)
        .background(bg)
        .border(1.dp, borderBrush, shape)
    if (onClick != null) m = m.clickable(onClick = onClick)
    Column(m.padding(contentPadding), content = content)
}
