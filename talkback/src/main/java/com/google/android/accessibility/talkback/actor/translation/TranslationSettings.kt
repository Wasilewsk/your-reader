/*
 * Copyright 2026 Your Reader contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.google.android.accessibility.talkback.actor.translation

import android.content.SharedPreferences
import androidx.annotation.StringRes
import com.google.android.accessibility.talkback.R
import java.util.Locale

/** The services that Translate last spoken phrase can use. Each free service uses the user's own key. */
enum class TranslationService(val id: String, @StringRes val label: Int) {
  ON_DEVICE("on_device", R.string.translation_service_on_device),
  AI("ai", R.string.translation_service_ai),
  DEEPL("deepl", R.string.translation_service_deepl),
  LIBRETRANSLATE("libretranslate", R.string.translation_service_libretranslate),
  ;

  companion object {
    fun of(id: String?): TranslationService? = entries.firstOrNull { it.id == id }
  }
}

/** Translation settings kept in Your Reader's shared preferences. */
object TranslationSettings {
  const val PREF_SERVICE = "pref_translation_service"
  const val PREF_SOURCE = "pref_translation_source"
  const val PREF_TARGET = "pref_translation_target"
  const val PREF_SAY_SOURCE = "pref_translation_say_source"
  const val PREF_COPY = "pref_translation_copy"
  const val PREF_TARGET_VOICE = "pref_translation_target_voice"
  const val PREF_DEEPL_KEY = "pref_translation_deepl_api_key"
  const val PREF_LIBRETRANSLATE_ADDRESS = "pref_translation_libretranslate_address"
  const val PREF_LIBRETRANSLATE_KEY = "pref_translation_libretranslate_api_key"

  const val DETECT = "auto"
  const val LIBRETRANSLATE_DEFAULT_ADDRESS = "https://libretranslate.com"

  /** Language codes offered in the translation settings. */
  @JvmStatic
  val LANGUAGES: List<String> =
    listOf(
      "af", "ar", "be", "bg", "bn", "ca", "cs", "cy", "da", "de", "el", "en", "eo", "es", "et",
      "fa", "fi", "fr", "ga", "gl", "gu", "he", "hi", "hr", "ht", "hu", "id", "is", "it", "ja",
      "jw", "kn", "ko", "lt", "lv", "mk", "mr", "ms", "mt", "nl", "no", "pl", "pt", "ro", "ru",
      "sk", "sl", "sq", "sv", "sw", "ta", "te", "th", "tl", "tr", "uk", "ur", "vi", "zh",
    )

  /** The device language if it is in the list, or English. */
  @JvmStatic
  fun deviceLanguage(): String {
    val tag = Locale.getDefault().language.lowercase(Locale.ROOT)
    return if (tag in LANGUAGES) tag else "en"
  }

  @JvmStatic
  fun languageName(code: String): String {
    if (code == DETECT || code.isEmpty()) return code
    return Locale.forLanguageTag(code).getDisplayName(Locale.getDefault()).ifEmpty { code }
  }

  @JvmStatic
  fun service(prefs: SharedPreferences): TranslationService =
    TranslationService.of(prefs.getString(PREF_SERVICE, null)) ?: TranslationService.ON_DEVICE

  @JvmStatic
  fun setService(prefs: SharedPreferences, service: TranslationService) {
    prefs.edit().putString(PREF_SERVICE, service.id).apply()
  }

  @JvmStatic
  fun source(prefs: SharedPreferences): String {
    val code = prefs.getString(PREF_SOURCE, DETECT)?.trim().orEmpty()
    return if (code.isEmpty() || code == DETECT) DETECT else code
  }

  @JvmStatic
  fun setSource(prefs: SharedPreferences, code: String?) {
    prefs.edit().apply {
      if (code.isNullOrEmpty() || code == DETECT) putString(PREF_SOURCE, DETECT)
      else putString(PREF_SOURCE, code)
    }.apply()
  }

  @JvmStatic
  fun target(prefs: SharedPreferences): String {
    val code = prefs.getString(PREF_TARGET, null)?.trim().orEmpty()
    return if (code.isEmpty() || code == "device") deviceLanguage() else code
  }

  @JvmStatic
  fun setTarget(prefs: SharedPreferences, code: String?) {
    if (code.isNullOrEmpty()) prefs.edit().remove(PREF_TARGET).apply()
    else prefs.edit().putString(PREF_TARGET, code).apply()
  }

  @JvmStatic
  fun saySource(prefs: SharedPreferences): Boolean =
    prefs.getBoolean(PREF_SAY_SOURCE, false)

  @JvmStatic
  fun setSaySource(prefs: SharedPreferences, value: Boolean) {
    prefs.edit().putBoolean(PREF_SAY_SOURCE, value).apply()
  }

  @JvmStatic
  fun copy(prefs: SharedPreferences): Boolean = prefs.getBoolean(PREF_COPY, false)

  @JvmStatic
  fun setCopy(prefs: SharedPreferences, value: Boolean) {
    prefs.edit().putBoolean(PREF_COPY, value).apply()
  }

  @JvmStatic
  fun targetVoice(prefs: SharedPreferences): Boolean =
    prefs.getBoolean(PREF_TARGET_VOICE, true)

  @JvmStatic
  fun setTargetVoice(prefs: SharedPreferences, value: Boolean) {
    prefs.edit().putBoolean(PREF_TARGET_VOICE, value).apply()
  }

  @JvmStatic
  fun deeplKey(prefs: SharedPreferences): String =
    prefs.getString(PREF_DEEPL_KEY, null)?.trim().orEmpty()

  @JvmStatic
  fun setDeeplKey(prefs: SharedPreferences, key: String) {
    val cleaned = key.trim()
    prefs.edit().apply {
      if (cleaned.isEmpty()) remove(PREF_DEEPL_KEY) else putString(PREF_DEEPL_KEY, cleaned)
    }.apply()
  }

  @JvmStatic
  fun libretranslateAddress(prefs: SharedPreferences): String =
    prefs.getString(PREF_LIBRETRANSLATE_ADDRESS, null)?.trim().orEmpty()
      .ifEmpty { LIBRETRANSLATE_DEFAULT_ADDRESS }

  @JvmStatic
  fun setLibretranslateAddress(prefs: SharedPreferences, address: String) {
    val cleaned = address.trim()
    prefs.edit().apply {
      if (cleaned.isEmpty() || cleaned == LIBRETRANSLATE_DEFAULT_ADDRESS) {
        remove(PREF_LIBRETRANSLATE_ADDRESS)
      } else {
        putString(PREF_LIBRETRANSLATE_ADDRESS, cleaned)
      }
    }.apply()
  }

  @JvmStatic
  fun libretranslateKey(prefs: SharedPreferences): String =
    prefs.getString(PREF_LIBRETRANSLATE_KEY, null)?.trim().orEmpty()

  @JvmStatic
  fun setLibretranslateKey(prefs: SharedPreferences, key: String) {
    val cleaned = key.trim()
    prefs.edit().apply {
      if (cleaned.isEmpty()) remove(PREF_LIBRETRANSLATE_KEY) else putString(PREF_LIBRETRANSLATE_KEY, cleaned)
    }.apply()
  }
}
