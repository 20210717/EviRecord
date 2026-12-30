package com.yg.quickrec.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yg.quickrec.AppSettings
import com.yg.quickrec.QualityPreset
import com.yg.quickrec.R
import com.yg.quickrec.RecStatus
import java.util.Locale

@Composable
fun HomeScreen(
    settings: AppSettings,
    status: RecStatus,
    elapsed: Long,
    segmentFallback: Boolean,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenRecordings: () -> Unit
) {
    val dark = isSystemInDarkTheme()
    val textColor = if (dark) Color.White else Color(0xFF0E1422)
    val subColor = textColor.copy(alpha = 0.62f)
    val recording = status == RecStatus.RECORDING
    val busy = status == RecStatus.STARTING || status == RecStatus.STOPPING
    val statusText = when (status) {
        RecStatus.IDLE -> stringResource(R.string.status_idle)
        RecStatus.STARTING -> stringResource(R.string.status_starting)
        RecStatus.RECORDING -> stringResource(R.string.status_recording, formatElapsed(elapsed))
        RecStatus.STOPPING -> stringResource(R.string.status_stopping)
        RecStatus.ERROR -> stringResource(R.string.status_error)
    }
    GlassBackground {
        BoxWithConstraints(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            val landscape = maxWidth > maxHeight
            val cw = maxWidth
            val ch = maxHeight
            if (landscape) {
                Box(Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 8.dp), contentAlignment = Alignment.Center) {
                    Row(
                        Modifier.fillMaxHeight().widthIn(max = 980.dp).fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(24.dp)
                    ) {
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(stringResource(R.string.app_name), color = textColor, fontSize = 26.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Spacer(Modifier.height(2.dp))
                            Text(stringResource(R.string.home_tagline), color = subColor, fontSize = 12.sp, maxLines = 1)
                            Spacer(Modifier.height(10.dp))
                            StatusPill(statusText, recording, textColor, dark)
                            Spacer(Modifier.height(12.dp))
                            val btn = minOf(ch * 0.40f, cw * 0.20f).coerceIn(92.dp, 150.dp)
                            RecordButton(btn, recording, busy, onStart, onStop)
                            Spacer(Modifier.height(8.dp))
                            Text(if (recording) stringResource(R.string.tap_stop) else stringResource(R.string.tap_start), color = subColor, fontSize = 12.sp)
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            InfoCard(settings, segmentFallback, textColor, subColor, Modifier.fillMaxWidth())
                            NavRow(textColor, onOpenRecordings, onOpenSettings, Modifier.fillMaxWidth())
                            Text(stringResource(R.string.home_hint), color = subColor, fontSize = 11.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                        }
                    }
                }
            } else {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(
                        Modifier.fillMaxHeight().widthIn(max = 520.dp).fillMaxWidth().padding(horizontal = 22.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Spacer(Modifier.height(6.dp))
                        Text(stringResource(R.string.app_name), color = textColor, fontSize = 26.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Spacer(Modifier.height(2.dp))
                        Text(stringResource(R.string.home_tagline), color = subColor, fontSize = 12.sp, maxLines = 1)
                        Spacer(Modifier.height(12.dp))
                        StatusPill(statusText, recording, textColor, dark)
                        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                            val btn = minOf(cw * 0.40f, ch * 0.26f).coerceIn(112.dp, 168.dp)
                            RecordButton(btn, recording, busy, onStart, onStop)
                        }
                        InfoCard(settings, segmentFallback, textColor, subColor, Modifier.fillMaxWidth())
                        Spacer(Modifier.height(12.dp))
                        NavRow(textColor, onOpenRecordings, onOpenSettings, Modifier.fillMaxWidth())
                        Spacer(Modifier.height(8.dp))
                        Text(stringResource(R.string.home_hint), color = subColor, fontSize = 11.sp, textAlign = TextAlign.Center, maxLines = 2, modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(4.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusPill(text: String, recording: Boolean, textColor: Color, dark: Boolean) {
    Box(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(if (dark) Color.White.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.6f))
            .border(1.dp, Color.White.copy(alpha = if (dark) 0.18f else 0.8f), RoundedCornerShape(50))
            .padding(horizontal = 14.dp, vertical = 6.dp)
    ) {
        Text(text, color = if (recording) Accent else textColor, fontSize = 12.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun RecordButton(size: Dp, recording: Boolean, busy: Boolean, onStart: () -> Unit, onStop: () -> Unit) {
    val infinite = rememberInfiniteTransition(label = "pulse")
    val pulse by infinite.animateFloat(
        initialValue = 1f,
        targetValue = 1.18f,
        animationSpec = infiniteRepeatable(tween(1300, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "pulseValue"
    )
    Box(Modifier.size(size + 40.dp), contentAlignment = Alignment.Center) {
        if (recording) {
            Box(
                Modifier
                    .size(size + 14.dp)
                    .graphicsLayer {
                        scaleX = pulse
                        scaleY = pulse
                        alpha = 0.22f
                    }
                    .clip(CircleShape)
                    .background(Accent)
            )
        }
        Box(
            Modifier
                .size(size)
                .shadow(22.dp, CircleShape, ambientColor = Accent.copy(alpha = 0.55f), spotColor = Accent.copy(alpha = 0.55f))
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(Accent, Accent2)))
                .border(2.dp, Color.White.copy(alpha = 0.45f), CircleShape)
                .clickable(enabled = !busy) { if (recording) onStop() else onStart() },
            contentAlignment = Alignment.Center
        ) {
            if (recording) {
                Box(Modifier.size(size * 0.30f).clip(RoundedCornerShape(10.dp)).background(Color.White))
            } else {
                Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(size * 0.46f))
            }
        }
    }
}

@Composable
private fun InfoCard(settings: AppSettings, segmentFallback: Boolean, textColor: Color, subColor: Color, modifier: Modifier = Modifier) {
    GlassCard(modifier, corner = 24.dp, contentPadding = 16.dp) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MiniStat(Modifier.weight(1f), stringResource(R.string.info_quality), presetSummary(settings), textColor, subColor)
            MiniStat(Modifier.weight(1f), stringResource(R.string.info_codec), if (settings.hevc) "HEVC" else "H.264", textColor, subColor)
            MiniStat(Modifier.weight(1f), stringResource(R.string.info_audio), if (settings.recordAudio) stringResource(R.string.audio_mic_short) else stringResource(R.string.audio_muted), textColor, subColor)
        }
        Spacer(Modifier.height(10.dp))
        val seg = when {
            !settings.segment -> stringResource(R.string.segment_off)
            segmentFallback -> stringResource(R.string.segment_fallback)
            else -> stringResource(R.string.segment_on)
        }
        Text(stringResource(R.string.info_segment) + " · " + seg, color = subColor, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(3.dp))
        Text(stringResource(R.string.info_location) + " · " + stringResource(R.string.location_short), color = subColor, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun MiniStat(modifier: Modifier, label: String, value: String, textColor: Color, subColor: Color) {
    Column(modifier) {
        Text(label, color = subColor, fontSize = 11.sp, maxLines = 1)
        Spacer(Modifier.height(2.dp))
        Text(value, color = textColor, fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 2, lineHeight = 14.sp, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun NavRow(textColor: Color, onOpenRecordings: () -> Unit, onOpenSettings: () -> Unit, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        GlassCard(Modifier.weight(1f), corner = 20.dp, contentPadding = 14.dp, onClick = onOpenRecordings) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.List, contentDescription = null, tint = textColor, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.nav_recordings), color = textColor, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        GlassCard(Modifier.weight(1f), corner = 20.dp, contentPadding = 14.dp, onClick = onOpenSettings) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Settings, contentDescription = null, tint = textColor, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.nav_settings), color = textColor, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun presetSummary(s: AppSettings): String {
    val mbps = if (s.preset == QualityPreset.CUSTOM) s.customBitrate else s.preset.mbps
    if (s.preset == QualityPreset.CUSTOM) return "${s.customHeight}p${s.customFps} · $mbps Mbps"
    val res = stringResource(if (s.preset == QualityPreset.SPACE) R.string.res_720p30 else R.string.res_1080p60)
    return "$res · $mbps Mbps"
}

fun formatElapsed(sec: Long): String {
    val h = sec / 3600
    val m = (sec % 3600) / 60
    val s = sec % 60
    return String.format(Locale.US, "%02d:%02d:%02d", h, m, s)
}
