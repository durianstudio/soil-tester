package com.soiltester

import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Build
import android.os.LocaleList
import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import java.util.Locale

/**
 * App language and string lookup for code that has no Compose context
 * (models, the inbox, notifications, snackbars).
 *
 * The language is "system" (follow the phone), "en" or "fil", saved in the same
 * prefs file as everything else. Screens use `stringResource`; the activity is
 * wrapped with [wrap] so those pick up the chosen language too.
 */
object L10n {
    const val SYSTEM = "system"
    const val ENGLISH = "en"
    const val FILIPINO = "fil"

    private const val PREFS = "soil_tester_prefs"
    private const val KEY = "language"

    private var res: Resources? = null

    fun language(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, SYSTEM) ?: SYSTEM

    fun setLanguage(context: Context, lang: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, lang).commit()
        init(context.applicationContext)
    }

    /** Called from Application.onCreate and after the language changes. */
    fun init(app: Context) {
        res = wrap(app).resources
    }

    /** [base] with the chosen language applied; unchanged when following the system. */
    fun wrap(base: Context): Context {
        val lang = language(base)
        val locale = if (lang == SYSTEM) {
            val c = base.resources.configuration
            if (Build.VERSION.SDK_INT >= 24) c.locales[0] else @Suppress("DEPRECATION") c.locale
        } else Locale.forLanguageTag(lang)
        Locale.setDefault(locale) // date formats ("12 Okt") follow the app language
        if (lang == SYSTEM) return base
        val config = Configuration(base.resources.configuration)
        config.setLocale(locale)
        if (Build.VERSION.SDK_INT >= 24) config.setLocales(LocaleList(locale))
        return base.createConfigurationContext(config)
    }

    private fun r(): Resources = res ?: Resources.getSystem()

    fun s(@StringRes id: Int): String = r().getString(id)
    fun s(@StringRes id: Int, vararg args: Any): String = r().getString(id, *args)
    fun p(@PluralsRes id: Int, count: Int, vararg args: Any): String =
        r().getQuantityString(id, count, *(if (args.isEmpty()) arrayOf<Any>(count) else args))
}
