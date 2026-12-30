package com.yg.quickrec.ui

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import android.util.Size
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yg.quickrec.AliasHelper
import com.yg.quickrec.AppSettings
import com.yg.quickrec.CameraCapabilities
import com.yg.quickrec.DndHelper
import com.yg.quickrec.QualityPreset
import com.yg.quickrec.R
import com.yg.quickrec.RecStatus
import com.yg.quickrec.RecorderState
import com.yg.quickrec.SettingsStore
import com.yg.quickrec.ShortcutHelper
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(settings: AppSettings, store: SettingsStore, onBack: () -> Unit) {
    val dark = isSystemInDarkTheme()
    val textColor = if (dark) Color.White else Color(0xFF0E1422)
    val sub = textColor.copy(alpha = 0.6f)
    val ctx = LocalContext.current
    val activity = ctx as? Activity
    val caps = remember { CameraCapabilities.load(ctx) }
    val recStatus by RecorderState.status.collectAsState()
    val recordingActive = recStatus == RecStatus.RECORDING || recStatus == RecStatus.STARTING || recStatus == RecStatus.STOPPING
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = null, tint = textColor) }
            Text(stringResource(R.string.settings_title), color = textColor, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        }
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            GlassCard(Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.caps_section), color = textColor, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(6.dp))
                if (caps == null) {
                    Text(stringResource(R.string.caps_unavailable), color = sub, fontSize = 12.sp)
                } else {
                    Text(stringResource(R.string.caps_sizes, caps.sizes.size, caps.aeMax), color = sub, fontSize = 12.sp)
                    Spacer(Modifier.height(4.dp))
                    Text(caps.sizes.take(6).joinToString("  ") { "${it.width}×${it.height}" }, color = sub, fontSize = 11.sp)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        stringResource(R.string.caps_encoders) + ": " +
                            (if (caps.h264 != null) stringResource(R.string.cap_h264_supported) else stringResource(R.string.cap_h264_unsupported)) + "  " +
                            (if (caps.hevc != null) stringResource(R.string.cap_hevc_supported) else stringResource(R.string.cap_hevc_unsupported)),
                        color = sub, fontSize = 12.sp
                    )
                    val r264 = caps.bitrateRangeMbps(false)
                    val r265 = caps.bitrateRangeMbps(true)
                    Text(stringResource(R.string.caps_bitrate) + ": H.264 ${r264.first}–${r264.last} Mbps / HEVC ${r265.first}–${r265.last} Mbps", color = sub, fontSize = 12.sp)
                    Spacer(Modifier.height(4.dp))
                    Text(stringResource(R.string.caps_fps_note), color = sub, fontSize = 11.sp)
                }
            }
            GlassCard(Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.quality_section), color = textColor, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(6.dp))
                QualityPreset.values().forEach { p ->
                    val maxFps: Int = caps?.let { c ->
                        if (c.hasSize(p.width, p.height)) c.maxFps(Size(p.width, p.height)) else 0
                    } ?: -1
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                            .clickable { store.update { it.copy(preset = p) } }
                            .padding(vertical = 10.dp, horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(p.labelRes), color = textColor, fontSize = 14.sp)
                            if (caps != null && p != QualityPreset.CUSTOM && (maxFps == 0 || maxFps < p.fps)) {
                                val eff = if (maxFps <= 0) 30 else maxFps
                                Text("· " + stringResource(R.string.preset_fallback_note, eff), color = sub, fontSize = 11.sp)
                            }
                        }
                        if (settings.preset == p) Icon(Icons.Filled.Check, contentDescription = null, tint = Accent)
                    }
                }
                if (settings.preset == QualityPreset.CUSTOM) {
                    Spacer(Modifier.height(8.dp))
                    val preferred = listOf(Size(3840, 2160), Size(1920, 1080), Size(1280, 720), Size(2560, 1440), Size(3840, 1644), Size(3280, 1856), Size(3264, 1836), Size(2560, 1920))
                    val available = caps?.sizes ?: listOf(Size(1920, 1080), Size(1280, 720))
                    val ordered = (preferred.filter { p -> available.any { it.width == p.width && it.height == p.height } } + available).distinctBy { it.width to it.height }
                    val sizeOptions = (ordered.take(8) + Size(settings.customWidth, settings.customHeight)).distinctBy { it.width to it.height }
                    Text(stringResource(R.string.custom_size), color = textColor, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(6.dp))
                    sizeOptions.chunked(2).forEach { rowSizes ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            rowSizes.forEach { sz ->
                                val selected = sz.width == settings.customWidth && sz.height == settings.customHeight
                                ChoiceChip("${sz.width}×${sz.height}", selected, Modifier.weight(1f)) {
                                    val cap = caps?.maxFps(sz) ?: settings.customFps
                                    store.update { it.copy(customWidth = sz.width, customHeight = sz.height, customFps = minOf(it.customFps, cap)) }
                                }
                            }
                            if (rowSizes.size == 1) Spacer(Modifier.weight(1f))
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                    val selSize = Size(settings.customWidth, settings.customHeight)
                    val maxFps = caps?.maxFps(selSize) ?: 60
                    val fpsOptions = (listOf(24, 30, 60).filter { it <= maxFps }.ifEmpty { listOf(30) } + settings.customFps).distinct().sorted()
                    Text(stringResource(R.string.custom_fps), color = textColor, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(6.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        fpsOptions.forEach { f ->
                            ChoiceChip("$f fps", settings.customFps == f, Modifier.weight(1f)) {
                                store.update { it.copy(customFps = f) }
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    val range = caps?.bitrateRangeMbps(settings.hevc) ?: 1..20
                    val bitrate = settings.customBitrate.coerceIn(range.first, range.last)
                    Text(stringResource(R.string.custom_bitrate_range, bitrate, range.first, range.last), color = sub, fontSize = 13.sp)
                    Slider(
                        value = bitrate.toFloat(),
                        onValueChange = { v -> store.update { it.copy(customBitrate = v.roundToInt().coerceIn(range.first, range.last)) } },
                        valueRange = range.first.toFloat()..range.last.toFloat(),
                        steps = (range.last - range.first - 1).coerceAtLeast(0)
                    )
                }
                Text(stringResource(R.string.quality_note), color = sub, fontSize = 12.sp)
            }
            GlassCard(Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.encoder_section), color = textColor, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    ChoiceChip(stringResource(R.string.enc_hevc_chip), settings.hevc, Modifier.weight(1f)) { store.update { it.copy(hevc = true) } }
                    ChoiceChip(stringResource(R.string.enc_h264_chip), !settings.hevc, Modifier.weight(1f)) { store.update { it.copy(hevc = false) } }
                }
            }
            GlassCard(Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.record_section), color = textColor, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(6.dp))
                SwitchRow(stringResource(R.string.sw_audio), stringResource(R.string.sw_audio_desc), settings.recordAudio) { v -> store.update { it.copy(recordAudio = v) } }
                SwitchRow(stringResource(R.string.sw_segment), stringResource(R.string.sw_segment_desc), settings.segment) { v -> store.update { it.copy(segment = v) } }
                SwitchRow(stringResource(R.string.sw_vibrate), stringResource(R.string.sw_vibrate_desc), settings.vibration) { v -> store.update { it.copy(vibration = v) } }
            }
            GlassCard(Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.security_section), color = textColor, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(6.dp))
                SwitchRow(stringResource(R.string.sw_lock), stringResource(R.string.sw_lock_desc), settings.appLock) { v -> store.update { it.copy(appLock = v) } }
            }
            GlassCard(Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.lang_section), color = textColor, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ChoiceChip(stringResource(R.string.lang_system), settings.language == "system", Modifier.weight(1f)) {
                        store.update { it.copy(language = "system") }
                        activity?.recreate()
                    }
                    ChoiceChip(stringResource(R.string.lang_zh), settings.language == "zh", Modifier.weight(1f)) {
                        store.update { it.copy(language = "zh") }
                        activity?.recreate()
                    }
                    ChoiceChip(stringResource(R.string.lang_en), settings.language == "en", Modifier.weight(1f)) {
                        store.update { it.copy(language = "en") }
                        activity?.recreate()
                    }
                }
            }
            GlassCard(Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.shortcut_section), color = textColor, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(6.dp))
                Text(stringResource(R.string.shortcut_desc), color = sub, fontSize = 12.sp)
                Spacer(Modifier.height(12.dp))
                SwitchRow(stringResource(R.string.toggle_icon_show), stringResource(R.string.toggle_icon_show_desc), settings.showToggleIcon) { v ->
                    store.update { it.copy(showToggleIcon = v) }
                    AliasHelper.setToggleEnabled(ctx, v, settings.shortcutIcon)
                }
                Spacer(Modifier.height(4.dp))
                Text(stringResource(R.string.icon_toggle), color = textColor, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(8.dp))
                PresetGrid(selected = settings.shortcutIcon, textColor = textColor) { i ->
                    if (recordingActive) {
                        Toast.makeText(ctx, ctx.getString(R.string.alias_recording_blocked), Toast.LENGTH_SHORT).show()
                    } else {
                        store.update { it.copy(shortcutIcon = i) }
                        AliasHelper.setToggleEnabled(ctx, settings.showToggleIcon, i)
                        Toast.makeText(ctx, ctx.getString(R.string.alias_switched), Toast.LENGTH_SHORT).show()
                    }
                }
                Spacer(Modifier.height(6.dp))
                SwitchRow(stringResource(R.string.shortcut_dnd), stringResource(R.string.shortcut_dnd_desc), settings.shortcutDnd) { v ->
                    if (v && !DndHelper.isGranted(ctx)) {
                        Toast.makeText(ctx, ctx.getString(R.string.shortcut_dnd_denied), Toast.LENGTH_LONG).show()
                        try {
                            ctx.startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        } catch (_: Exception) {
                        }
                    } else {
                        store.update { it.copy(shortcutDnd = v) }
                    }
                }
                if (settings.shortcutDnd && !DndHelper.isGranted(ctx)) {
                    Box(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Accent.copy(alpha = 0.16f))
                            .clickable {
                                try {
                                    ctx.startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                } catch (_: Exception) {
                                }
                            }.padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) { Text(stringResource(R.string.shortcut_dnd_grant), color = textColor, fontSize = 13.sp) }
                }
            }
            GlassCard(Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.keepalive_section), color = textColor, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                Text(stringResource(R.string.keepalive_desc), color = sub, fontSize = 13.sp)
                Spacer(Modifier.height(12.dp))
                Box(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Accent.copy(alpha = 0.18f))
                        .clickable {
                            try {
                                val pm = ctx.getSystemService(PowerManager::class.java)
                                if (pm != null && !pm.isIgnoringBatteryOptimizations(ctx.packageName)) {
                                    val i = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
                                    i.data = Uri.parse("package:${ctx.packageName}")
                                    ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                } else {
                                    ctx.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                }
                            } catch (_: Exception) {
                                try {
                                    ctx.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                } catch (_: Exception) {
                                }
                            }
                        }.padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) { Text(stringResource(R.string.keepalive_ignore), color = textColor, fontSize = 14.sp, fontWeight = FontWeight.Medium) }
            }
            GlassCard(Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.storage_section), color = textColor, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(6.dp))
                Text(stringResource(R.string.storage_desc), color = sub, fontSize = 13.sp)
                Text(stringResource(R.string.storage_path), color = sub, fontSize = 12.sp)
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun PresetGrid(selected: Int, textColor: Color, onClick: (Int) -> Unit) {
    for (row in 0 until 2) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            for (col in 0 until 4) {
                val i = row * 4 + col
                val isSelected = selected == i
                Box(
                    Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(18.dp))
                        .background(if (isSelected) Accent.copy(alpha = 0.18f) else Color.Transparent)
                        .border(2.dp, if (isSelected) Accent else Color.Transparent, RoundedCornerShape(18.dp))
                        .clickable { onClick(i) },
                    contentAlignment = Alignment.Center
                ) {
                    Image(painter = painterResource(ShortcutHelper.presetIcons[i]), contentDescription = null, modifier = Modifier.size(56.dp))
                }
            }
        }
        Spacer(Modifier.height(10.dp))
    }
}

@Composable
private fun ChoiceChip(label: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val dark = isSystemInDarkTheme()
    val textColor = if (dark) Color.White else Color(0xFF0E1422)
    Box(
        modifier.clip(RoundedCornerShape(16.dp))
            .background(if (selected) Accent else Color.White.copy(alpha = if (dark) 0.10f else 0.55f))
            .border(1.dp, if (selected) Color.White.copy(alpha = 0.5f) else Color.White.copy(alpha = if (dark) 0.18f else 0.8f), RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) { Text(label, color = if (selected) Color.White else textColor, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
}

@Composable
private fun SwitchRow(title: String, desc: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val dark = isSystemInDarkTheme()
    val textColor = if (dark) Color.White else Color(0xFF0E1422)
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, color = textColor, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(desc, color = textColor.copy(alpha = 0.55f), fontSize = 12.sp)
        }
        Spacer(Modifier.width(10.dp))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
