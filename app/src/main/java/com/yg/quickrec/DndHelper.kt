package com.yg.quickrec

import android.app.NotificationManager
import android.content.Context

object DndHelper {
    private const val PREFS = "quickrec_dnd"

    fun isGranted(ctx: Context): Boolean {
        return try {
            ctx.getSystemService(NotificationManager::class.java).isNotificationPolicyAccessGranted
        } catch (_: Exception) {
            false
        }
    }

    fun apply(ctx: Context): Boolean {
        return try {
            val nm = ctx.getSystemService(NotificationManager::class.java)
            if (!nm.isNotificationPolicyAccessGranted) return false
            val p = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            if (p.getBoolean("applied", false)) return true
            val prev = nm.currentInterruptionFilter
            p.edit().putBoolean("applied", true).putInt("prev", prev).apply()
            nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_NONE)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun restore(ctx: Context) {
        try {
            val p = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            if (!p.getBoolean("applied", false)) return
            val prev = p.getInt("prev", NotificationManager.INTERRUPTION_FILTER_ALL)
            val nm = ctx.getSystemService(NotificationManager::class.java)
            if (nm.isNotificationPolicyAccessGranted) nm.setInterruptionFilter(prev)
            p.edit().putBoolean("applied", false).remove("prev").apply()
        } catch (_: Exception) {
        }
    }
}
