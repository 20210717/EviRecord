package com.yg.quickrec

import android.content.Context
import android.content.Intent
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat

object ShortcutHelper {
    const val ID = "evirecord_toggle"
    const val ACTION_TOGGLE = "com.yg.quickrec.action.TOGGLE"

    val presetIcons = intArrayOf(
        R.drawable.ic_preset_settings,
        R.drawable.ic_preset_calendar,
        R.drawable.ic_preset_clock,
        R.drawable.ic_preset_calculator,
        R.drawable.ic_preset_weather,
        R.drawable.ic_preset_files,
        R.drawable.ic_preset_notes,
        R.drawable.ic_preset_update
    )

    val presetNames = intArrayOf(
        R.string.preset_settings_name,
        R.string.preset_calendar_name,
        R.string.preset_clock_name,
        R.string.preset_calculator_name,
        R.string.preset_weather_name,
        R.string.preset_files_name,
        R.string.preset_notes_name,
        R.string.preset_update_name
    )

    fun label(context: Context, name: String, iconIndex: Int): String {
        val idx = iconIndex.coerceIn(0, presetIcons.size - 1)
        return name.trim().ifEmpty { LocaleHelper.wrap(context).getString(presetNames[idx]) }
    }

    fun build(context: Context, name: String, iconIndex: Int): ShortcutInfoCompat {
        val idx = iconIndex.coerceIn(0, presetIcons.size - 1)
        val label = label(context, name, idx)
        val intent = Intent(context, ShortcutActionActivity::class.java)
            .setAction(ACTION_TOGGLE)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        return ShortcutInfoCompat.Builder(context, ID)
            .setShortLabel(label)
            .setLongLabel(label)
            .setIcon(IconCompat.createWithResource(context, presetIcons[idx]))
            .setIntent(intent)
            .build()
    }

    fun pin(context: Context, name: String, iconIndex: Int): Boolean {
        if (!ShortcutManagerCompat.isRequestPinShortcutSupported(context)) return false
        val sc = build(context, name, iconIndex)
        try {
            ShortcutManagerCompat.updateShortcuts(context, listOf(sc))
        } catch (_: Exception) {
        }
        return try {
            ShortcutManagerCompat.requestPinShortcut(context, sc, null)
        } catch (_: Exception) {
            false
        }
    }

    fun update(context: Context, name: String, iconIndex: Int): Boolean {
        return try {
            ShortcutManagerCompat.updateShortcuts(context, listOf(build(context, name, iconIndex)))
            true
        } catch (_: Exception) {
            false
        }
    }
}
