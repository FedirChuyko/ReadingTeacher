package com.example.readingteacher.data

import android.content.Context
import android.content.res.Configuration
import android.os.LocaleList

/**
 * The app's screens are shown in the language of the alphabet chosen in the settings,
 * whatever the device language is.
 */
object AppLanguage {
    /** [base] with its resources switched to the chosen alphabet's language. */
    fun wrap(base: Context): Context {
        val locale = AppSettings(base).alphabet.locale
        val config = Configuration(base.resources.configuration)
        config.setLocales(LocaleList(locale))
        return base.createConfigurationContext(config)
    }
}
