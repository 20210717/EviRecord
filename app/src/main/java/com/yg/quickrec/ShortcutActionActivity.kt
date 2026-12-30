package com.yg.quickrec

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.Toast
import androidx.core.content.ContextCompat

class ShortcutActionActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val store = SettingsStore(this)
        val s = store.snapshot()
        val loc = LocaleHelper.wrap(this)
        val status = RecorderState.status.value
        if (status == RecStatus.RECORDING || status == RecStatus.STARTING) {
            try {
                startService(Intent(this, QuickRecService::class.java).setAction(QuickRecService.ACTION_STOP))
            } catch (_: Exception) {
            }
        } else {
            val missing = mutableListOf<String>()
            if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) missing.add(Manifest.permission.CAMERA)
            if (s.recordAudio && checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) missing.add(Manifest.permission.RECORD_AUDIO)
            if (missing.isNotEmpty()) {
                Toast.makeText(loc, loc.getString(R.string.toast_perm_shortcut), Toast.LENGTH_LONG).show()
                try {
                    startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                } catch (_: Exception) {
                }
            } else {
                if (s.shortcutDnd) {
                    val ok = DndHelper.apply(this)
                    if (!ok) Toast.makeText(loc, loc.getString(R.string.toast_dnd_denied), Toast.LENGTH_SHORT).show()
                }
                try {
                    ContextCompat.startForegroundService(this, Intent(this, QuickRecService::class.java).setAction(QuickRecService.ACTION_START))
                } catch (_: Exception) {
                }
            }
        }
        finish()
    }
}
