package com.xflasher.app

import android.app.LocaleManager
import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import android.os.LocaleList
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat

object Lang {
    private const val KEY = "app_language"
    private const val IMPORTED = "app_language_imported"
    val tags = listOf("en", "id", "pt-BR")
    val names = arrayOf("English", "Bahasa Indonesia", "Português (Brasil)")
    private lateinit var prefs: SharedPreferences
    private lateinit var resources: android.content.res.Resources

    // AppCompat applies pre-33 locales while attaching the Activity's base context.
    fun restore(base: Context) {
        prefs = base.getSharedPreferences("xflasher_prefs", Context.MODE_PRIVATE)
        val tag = prefs.getString(KEY, null)?.takeIf { it in tags }
        if (Build.VERSION.SDK_INT < 33) {
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tag ?: "en"))
        } else if (!prefs.getBoolean(IMPORTED, false)) {
            val manager = base.getSystemService(LocaleManager::class.java)
            if (manager.applicationLocales.isEmpty && tag != null) {
                manager.applicationLocales = LocaleList.forLanguageTags(tag)
            }
            prefs.edit().putBoolean(IMPORTED, true).apply()
        }
    }

    fun init(context: Context) {
        resources = context.resources
        // Also honor changes made in Android's per-app language settings.
        val tag = when (resources.configuration.locales[0].language) {
            "id", "in" -> "id"
            "pt" -> "pt-BR"
            else -> "en"
        }
        prefs.edit().putString(KEY, tag).apply()
    }

    fun getLanguage(): String = prefs.getString(KEY, "en") ?: "en"
    fun displayName(): String = names[tags.indexOf(getLanguage()).coerceAtLeast(0)]
    fun shortName(): String = getLanguage().substringBefore('-').uppercase()

    fun setLanguage(lang: String) {
        if (lang !in tags) return
        prefs.edit().putString(KEY, lang).apply()
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(lang))
    }

    // Non-UI diagnostics share the same locale as the hosting Activity.
    fun string(id: Int, vararg args: Any): String =
        if (args.isEmpty()) resources.getString(id) else resources.getString(id, *args)

    fun isIndo(): Boolean = getLanguage() == "id"
    fun t(en: String, id: String): String = if (isIndo()) id else en
}
