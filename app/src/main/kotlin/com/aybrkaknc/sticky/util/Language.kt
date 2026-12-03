package com.aybrkaknc.sticky.util

import android.app.Activity
import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import androidx.annotation.StringRes
import com.aybrkaknc.sticky.R
import java.util.Locale

enum class Language(val tag: String?, @StringRes val nameRes: Int) {
    SYSTEM(null, R.string.language_system),
    ENGLISH("en", R.string.language_english),
    TURKISH("tr", R.string.language_turkish)
}

/**
 * Per-app language. Android 13+ stores it in the system [LocaleManager], older versions keep it in
 * a private preference file and apply it from [wrap].
 */
object LanguageManager {
    private const val PREFS = "language"
    private const val KEY = "tag"

    private val isAtLeastTiramisu get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    fun wrap(base: Context): Context {
        if (isAtLeastTiramisu) return base

        val tag = base.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)
            ?: return base
        val configuration = Configuration(base.resources.configuration)
        configuration.setLocale(Locale.forLanguageTag(tag))
        return base.createConfigurationContext(configuration)
    }

    fun current(context: Context): Language {
        val tag = if (isAtLeastTiramisu) {
            context.getSystemService(LocaleManager::class.java).applicationLocales
                .takeIf { !it.isEmpty }?.get(0)?.language
        } else {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)
        }
        return Language.entries.firstOrNull { it.tag != null && it.tag == tag } ?: Language.SYSTEM
    }

    fun set(activity: Activity, language: Language) {
        if (isAtLeastTiramisu) {
            activity.getSystemService(LocaleManager::class.java).applicationLocales =
                LocaleList.forLanguageTags(language.tag.orEmpty())
        } else {
            activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .apply { if (language.tag == null) remove(KEY) else putString(KEY, language.tag) }
                .apply()
            activity.recreate()
        }
    }
}
