package com.yg.quickrec

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class QualityPreset(val labelRes: Int, val width: Int, val height: Int, val fps: Int, val mbps: Int) {
    SPACE(R.string.preset_space, 1280, 720, 30, 2),
    BALANCED(R.string.preset_balanced, 1920, 1080, 60, 5),
    HIGH(R.string.preset_high, 1920, 1080, 60, 10),
    CUSTOM(R.string.preset_custom, 1920, 1080, 60, 5)
}

data class AppSettings(
    val preset: QualityPreset = QualityPreset.BALANCED,
    val customBitrate: Int = 5,
    val hevc: Boolean = true,
    val recordAudio: Boolean = true,
    val segment: Boolean = true,
    val appLock: Boolean = true,
    val vibration: Boolean = true,
    val language: String = "system",
    val shortcutDnd: Boolean = false,
    val shortcutIcon: Int = 0,
    val shortcutName: String = "",
    val mainIcon: Int = 0,
    val showToggleIcon: Boolean = true,
    val customWidth: Int = 1920,
    val customHeight: Int = 1080,
    val customFps: Int = 60
)

data class RecorderConfig(
    val width: Int,
    val height: Int,
    val fps: Int,
    val bitrateMbps: Int,
    val hevc: Boolean,
    val recordAudio: Boolean,
    val segment: Boolean
)

class SettingsStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("quickrec", Context.MODE_PRIVATE)
    private val _settings = MutableStateFlow(load())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    fun snapshot(): AppSettings = _settings.value

    private fun load(): AppSettings = AppSettings(
        preset = runCatching { QualityPreset.valueOf(prefs.getString("preset", QualityPreset.BALANCED.name)!!) }.getOrDefault(QualityPreset.BALANCED),
        customBitrate = prefs.getInt("customBitrate", 5).coerceIn(2, 20),
        hevc = prefs.getBoolean("hevc", true),
        recordAudio = prefs.getBoolean("recordAudio", true),
        segment = prefs.getBoolean("segment", true),
        appLock = prefs.getBoolean("appLock", true),
        vibration = prefs.getBoolean("vibration", true),
        language = prefs.getString("language", "system") ?: "system",
        shortcutDnd = prefs.getBoolean("shortcutDnd", false),
        shortcutIcon = prefs.getInt("shortcutIcon", 0),
        shortcutName = prefs.getString("shortcutName", "") ?: "",
        mainIcon = prefs.getInt("mainIcon", 0).coerceIn(0, 7),
        showToggleIcon = prefs.getBoolean("showToggleIcon", true),
        customWidth = prefs.getInt("customWidth", 1920),
        customHeight = prefs.getInt("customHeight", 1080),
        customFps = prefs.getInt("customFps", 60)
    )

    private fun save(s: AppSettings) {
        prefs.edit()
            .putString("preset", s.preset.name)
            .putInt("customBitrate", s.customBitrate)
            .putBoolean("hevc", s.hevc)
            .putBoolean("recordAudio", s.recordAudio)
            .putBoolean("segment", s.segment)
            .putBoolean("appLock", s.appLock)
            .putBoolean("vibration", s.vibration)
            .putString("language", s.language)
            .putBoolean("shortcutDnd", s.shortcutDnd)
            .putInt("shortcutIcon", s.shortcutIcon)
            .putString("shortcutName", s.shortcutName)
            .putInt("mainIcon", s.mainIcon)
            .putBoolean("showToggleIcon", s.showToggleIcon)
            .putInt("customWidth", s.customWidth)
            .putInt("customHeight", s.customHeight)
            .putInt("customFps", s.customFps)
            .apply()
    }

    fun update(transform: (AppSettings) -> AppSettings) {
        val n = transform(_settings.value)
        _settings.value = n
        save(n)
    }

    fun recorderConfig(): RecorderConfig {
        val s = _settings.value
        val bitrate = if (s.preset == QualityPreset.CUSTOM) s.customBitrate else s.preset.mbps
        return if (s.preset == QualityPreset.CUSTOM) {
            RecorderConfig(s.customWidth, s.customHeight, s.customFps, bitrate, s.hevc, s.recordAudio, s.segment)
        } else {
            RecorderConfig(s.preset.width, s.preset.height, s.preset.fps, bitrate, s.hevc, s.recordAudio, s.segment)
        }
    }
}
