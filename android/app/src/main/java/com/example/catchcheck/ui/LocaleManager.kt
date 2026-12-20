package com.example.catchcheck.ui

import android.content.Context
import android.content.SharedPreferences
import android.content.res.Configuration
import android.os.Build
import java.util.Locale

/**
 * Manages in-app language preference.
 *
 * Stores the selected language code in SharedPreferences and applies it
 * by updating the app's Configuration locale. On API 28+ the locale is
 * set per-resources using [android.content.res.Resources.updateConfiguration].
 *
 * Translations are DRAFT quality — see README note.
 */
object LocaleManager {

    private const val PREFS_NAME = "catchcheck_locale"
    private const val KEY_LANG = "language"

    /** Supported language codes. */
    private val SUPPORTED = setOf("en", "ml", "hi")

    private lateinit var prefs: SharedPreferences

    /** Must be called once, before any UI. */
    fun init(context: Context) {
        prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    /** Current language code (defaults to "en"). */
    fun currentCode(): String {
        if (!::prefs.isInitialized) return "en"
        val saved = prefs.getString(KEY_LANG, "en") ?: "en"
        return if (saved in SUPPORTED) saved else "en"
    }

    /** Change language and return the new [Locale]. Stores preference. */
    fun setLanguage(code: String): Locale {
        val lang = if (code in SUPPORTED) code else "en"
        if (::prefs.isInitialized) {
            prefs.edit().putString(KEY_LANG, lang).apply()
        }
        return languageToLocale(lang)
    }

    /** Apply the currently stored locale to [context]'s configuration. */
    fun applyToContext(context: Context): Context {
        val lang = currentCode()
        return wrapContext(context, languageToLocale(lang))
    }

    /** Return the [Locale] for a given language code. */
    fun languageToLocale(code: String): Locale {
        return when (code) {
            "ml" -> Locale.forLanguageTag("ml-IN")
            "hi" -> Locale.forLanguageTag("hi-IN")
            else -> Locale.ENGLISH
        }
    }

    /**
     * Wraps a [Context] so that its resources use the given [locale].
     */
    private fun wrapContext(context: Context, locale: Locale): Context {
        val config = Configuration(context.resources.configuration)
        config.setLocale(locale)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            context.createConfigurationContext(config)
        } else {
            @Suppress("DEPRECATION")
            context.resources.updateConfiguration(config, context.resources.displayMetrics)
            context
        }
    }
}
