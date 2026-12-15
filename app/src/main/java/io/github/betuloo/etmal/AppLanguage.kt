// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.betuloo.etmal

import android.app.LocaleManager
import android.content.Context
import android.os.Build
import android.os.LocaleList
import java.util.Locale

/**
 * Language of the app, chosen on the start page: "" = follow the system, otherwise a language tag ("en", "de").
 * Android 13+ has per-app languages built in (also reachable in the system settings), so the choice is handed to
 * the system. Older versions store it here and apply it to every context the app draws with (see [wrap]).
 */
object AppLanguage {
    /** Choices in display order: system default, then the app's languages. */
    val TAGS = listOf("", "en", "de")

    private const val FILE = "app_language"
    private const val KEY = "tag"

    private val hasSystemSupport get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    fun current(context: Context): String =
        if (hasSystemSupport) {
            context.getSystemService(LocaleManager::class.java).applicationLocales.toLanguageTags()
                .substringBefore(',').substringBefore('-')
        } else {
            context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString(KEY, "") ?: ""
        }

    /** Sets the language. Android 13+ restarts the visible activities by itself; older versions need recreate(). */
    fun set(context: Context, tag: String) {
        if (hasSystemSupport) {
            context.getSystemService(LocaleManager::class.java).applicationLocales =
                if (tag.isEmpty()) LocaleList.getEmptyLocaleList() else LocaleList.forLanguageTags(tag)
        } else {
            context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putString(KEY, tag).apply()
        }
    }

    /** Context in the chosen language. Up to Android 12 for a stored choice; otherwise the context itself. */
    fun wrap(context: Context): Context {
        if (hasSystemSupport) return context
        val tag = context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString(KEY, "") ?: ""
        if (tag.isEmpty()) return context
        val config = android.content.res.Configuration(context.resources.configuration)
        config.setLocales(LocaleList(Locale.forLanguageTag(tag)))
        return context.createConfigurationContext(config)
    }

    /** Locale for formatting and sorting: the one the context's resources use. */
    fun locale(context: Context): Locale = context.resources.configuration.locales[0]

    /**
     * Locale for dates: the phone's own setting, not the app language. Date formats depend on the region
     * (en-GB 15/12, en-US 12/15, de 15.12.), and the app language only says "en" or "de".
     * On Android 13+ the process configuration (even Resources.getSystem()) carries the per-app language,
     * so the phone's setting must come from LocaleManager.systemLocales.
     */
    fun dateLocale(context: Context): Locale {
        if (hasSystemSupport) {
            val system = context.getSystemService(LocaleManager::class.java).systemLocales
            if (!system.isEmpty) return system[0]
        }
        return android.content.res.Resources.getSystem().configuration.locales[0]
    }

    /** Name of a choice in its own language, so it can be found whatever language is active. */
    fun label(context: Context, tag: String): String =
        if (tag.isEmpty()) context.getString(R.string.language_system)
        else Locale.forLanguageTag(tag).let { it.getDisplayLanguage(it).replaceFirstChar { c -> c.titlecase(it) } }
}
