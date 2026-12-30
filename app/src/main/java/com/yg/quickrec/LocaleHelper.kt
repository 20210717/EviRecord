package com.yg.quickrec

import android.content.Context
import android.content.res.Configuration
import java.util.Locale

object LocaleHelper {
    fun wrap(base: Context): Context {
        val lang = base.applicationContext.getSharedPreferences("quickrec", Context.MODE_PRIVATE)
            .getString("language", "system") ?: "system"
        if (lang == "system") return base
        val locale = if (lang == "zh") Locale.SIMPLIFIED_CHINESE else Locale.ENGLISH
        Locale.setDefault(locale)
        val config = Configuration(base.resources.configuration)
        config.setLocale(locale)
        return base.createConfigurationContext(config)
    }
}
