package com.trackly.app.util

import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Build
import android.os.LocaleList
import com.trackly.app.model.AppLanguage
import java.util.Locale

object AppLocaleHelper {
  private const val PREFS_NAME = "trackly_locale_boot"
  private const val KEY_LANGUAGE = "app_language"

  fun saveBootLanguage(context: Context, language: AppLanguage) {
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
      .edit()
      .putString(KEY_LANGUAGE, language.name)
      .apply()
  }

  fun readBootLanguage(context: Context): AppLanguage {
    val saved = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
      .getString(KEY_LANGUAGE, AppLanguage.SYSTEM.name)
      ?: AppLanguage.SYSTEM.name
    return AppLanguage.fromName(saved)
  }

  fun applySystemPerAppLocale(context: Context, language: AppLanguage) {
    saveBootLanguage(context, language)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      val lm = context.getSystemService(LocaleManager::class.java) ?: return
      val desired = if (language.tag.isBlank()) {
        LocaleList.getEmptyLocaleList()
      } else {
        LocaleList.forLanguageTags(language.tag)
      }
      if (lm.applicationLocales != desired) {
        lm.applicationLocales = desired
      }
    }
  }

  fun resolveEffectiveLocale(language: AppLanguage): Locale {
    return when (language) {
      AppLanguage.SPANISH -> Locale.forLanguageTag("es")
      AppLanguage.ENGLISH -> Locale.forLanguageTag("en")
      AppLanguage.SYSTEM -> {
        val sysLocales = Resources.getSystem().configuration.locales
        if (!sysLocales.isEmpty) sysLocales.get(0) else Locale.getDefault()
      }
    }
  }

  fun effectiveLanguageCode(language: AppLanguage): String {
    val locale = resolveEffectiveLocale(language)
    return if (locale.language.equals("es", ignoreCase = true)) "es" else "en"
  }

  fun localizedContext(base: Context, language: AppLanguage): Context {
    val targetLocale = resolveEffectiveLocale(language)
    val config = Configuration(base.resources.configuration)
    config.setLocales(LocaleList(targetLocale))
    config.setLayoutDirection(targetLocale)
    return base.createConfigurationContext(config)
  }
}
