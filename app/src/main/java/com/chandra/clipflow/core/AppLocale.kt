package com.chandra.clipflow.core

import android.content.Context
import android.content.res.Configuration
import java.util.Locale

/**
 * In-app language choice (English, Hindi, Telugu, Kannada, Tamil, Malayalam).
 *
 * Stored in plain SharedPreferences (not DataStore) because it must be read synchronously in
 * `attachBaseContext`, before any coroutine can run. Each Activity/Service wraps its base context with [wrap];
 * changing the language then just recreates the Activity.
 * An empty tag means "follow the system language".
 */
object AppLocale {
    data class Option(val tag: String, val nativeName: String)

    /** Names are shown in their own script so people can find their language whatever the current one is. */
    val options = listOf(
        Option("en", "English"),
        Option("hi", "हिन्दी"),
        Option("te", "తెలుగు"),
        Option("kn", "ಕನ್ನಡ"),
        Option("ta", "தமிழ்"),
        Option("ml", "മലയാളം"),
    )

    private const val PREFS = "locale"
    private const val KEY = "tag"

    fun saved(ctx: Context): String = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, "") ?: ""

    fun save(ctx: Context, tag: String) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, tag).apply()
    }

    /** Returns [base] unchanged for "system", otherwise a context whose resources use the chosen language. */
    fun wrap(base: Context): Context {
        val tag = saved(base)
        if (tag.isEmpty()) return base
        val locale = Locale.forLanguageTag(tag)
        Locale.setDefault(locale)
        val cfg = Configuration(base.resources.configuration)
        cfg.setLocale(locale)
        return base.createConfigurationContext(cfg)
    }
}
