package com.yg.quickrec

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager

object AliasHelper {
    private const val COUNT = 8

    fun apply(context: Context, role: String, index: Int) {
        val pm = context.packageManager
        val pkg = context.packageName
        for (i in 0 until COUNT) {
            val cn = ComponentName(pkg, "$pkg.${role}$i")
            val state = if (i == index) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            try {
                pm.setComponentEnabledSetting(cn, state, PackageManager.DONT_KILL_APP)
            } catch (_: Exception) {
            }
        }
    }

    fun setToggleEnabled(context: Context, enabled: Boolean, index: Int) {
        val pm = context.packageManager
        val pkg = context.packageName
        for (i in 0 until COUNT) {
            val cn = ComponentName(pkg, "$pkg.ToggleAlias$i")
            val state = if (enabled && i == index) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            try {
                pm.setComponentEnabledSetting(cn, state, PackageManager.DONT_KILL_APP)
            } catch (_: Exception) {
            }
        }
    }

    fun applyToggle(context: Context, index: Int) = setToggleEnabled(context, true, index)
}
