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

package com.google.android.accessibility.talkback.actor.gemini

import android.content.SharedPreferences
import androidx.annotation.StringRes
import com.google.android.accessibility.talkback.BuildConfig
import com.google.android.accessibility.talkback.R

/**
 * The AI services that Describe image and Describe screen can use, each with the user's own API key.
 * Gemini is asked through its own API; the others through their OpenAI-compatible chat API at
 * [defaultAddress]. Each service keeps its own key and model, so switching keeps both. Your Reader
 * has no paid AI service.
 */
enum class AiProvider(
  val id: String,
  @StringRes val label: Int,
  /** The service's OpenAI-compatible API, or empty for Gemini and for an address the user enters. */
  val defaultAddress: String,
  /** Where to get an API key, or empty. */
  val keyUrl: String,
  val defaultModel: String = "",
) {
  GEMINI("gemini", R.string.ai_provider_gemini, "", GeminiApiKey.GET_KEY_URL),
  CLAUDE(
    "claude",
    R.string.ai_provider_claude,
    "https://api.anthropic.com/v1",
    "https://console.anthropic.com/settings/keys",
    "claude-sonnet-4-20250514",
  ),
  OPENAI(
    "openai",
    R.string.ai_provider_openai,
    "https://api.openai.com/v1",
    "https://platform.openai.com/api-keys",
    "gpt-4o-mini",
  ),
  MISTRAL(
    "mistral",
    R.string.ai_provider_mistral,
    "https://api.mistral.ai/v1",
    "https://console.mistral.ai/api-keys",
    "mistral-small-latest",
  ),
  GROQ(
    "groq",
    R.string.ai_provider_groq,
    "https://api.groq.com/openai/v1",
    "https://console.groq.com/keys",
    "llama-3.3-70b-versatile",
  ),
  OPENROUTER(
    "openrouter",
    R.string.ai_provider_openrouter,
    "https://openrouter.ai/api/v1",
    "https://openrouter.ai/settings/keys",
    "google/gemma-3-27b-it",
  ),
  OLLAMA(
    "ollama",
    R.string.ai_provider_ollama,
    "https://ollama.com/v1",
    "https://ollama.com/settings/keys",
    "",
  ),
  QWEN(
    "qwen",
    R.string.ai_provider_qwen,
    "https://dashscope.aliyuncs.com/compatible-mode/v1",
    "https://bailian.console.aliyun.com/?tab=model#/api-key",
    "qwen-vl-plus",
  ),
  ZHIPU(
    "zhipu",
    R.string.ai_provider_zhipu,
    "https://open.bigmodel.cn/api/paas/v4",
    "https://open.bigmodel.cn/usercenter/apikeys",
    "glm-4v-flash",
  ),
  BAICHUAN(
    "baichuan",
    R.string.ai_provider_baichuan,
    "https://api.baichuan-ai.com/v1",
    "https://platform.baichuan-ai.com/console/apikey",
    "",
  ),
  DEEPSEEK(
    "deepseek",
    R.string.ai_provider_deepseek,
    "https://api.deepseek.com/v1",
    "https://platform.deepseek.com/api_keys",
    "deepseek-chat",
  ),
  KIMI(
    "kimi",
    R.string.ai_provider_kimi,
    "https://api.moonshot.cn/v1",
    "https://platform.moonshot.cn/console/api-keys",
    "moonshot-v1-8k-vision-preview",
  ),
  HUNYUAN(
    "hunyuan",
    R.string.ai_provider_hunyuan,
    "https://api.hunyuan.cloud.tencent.com/v1",
    "https://console.cloud.tencent.com/hunyuan/api-key",
    "",
  ),
  SILICONFLOW(
    "siliconflow",
    R.string.ai_provider_siliconflow,
    "https://api.siliconflow.cn/v1",
    "https://cloud.siliconflow.cn/account/ak",
    "",
  ),
  OTHER("other", R.string.ai_provider_other, "", "", ""),
  ;

  // "api_key" in the name keeps it out of settings backups, as the Gemini key is.
  val keyPref: String
    get() = "pref_ai_${id}_api_key"

  val modelPref: String
    get() = "pref_ai_${id}_model"

  fun key(prefs: SharedPreferences): String =
    when (this) {
      GEMINI -> GeminiApiKey.userKey(prefs)
      else -> GeminiApiKey.clean(prefs.getString(keyPref, null))
    }

  fun setKey(prefs: SharedPreferences, key: String) {
    if (this == GEMINI) {
      GeminiApiKey.setUserKey(prefs, key)
    } else {
      val cleaned = GeminiApiKey.clean(key)
      prefs.edit().apply {
        if (cleaned.isEmpty()) remove(keyPref) else putString(keyPref, cleaned)
      }.apply()
    }
  }

  fun model(prefs: SharedPreferences): String =
    prefs.getString(modelPref, null)?.trim().orEmpty()

  fun setModel(prefs: SharedPreferences, model: String) {
    val trimmed = model.trim()
    prefs.edit().apply {
      if (trimmed.isEmpty()) remove(modelPref) else putString(modelPref, trimmed)
    }.apply()
  }

  fun address(prefs: SharedPreferences): String =
    if (this == OTHER) prefs.getString(PREF_OTHER_ADDRESS, null)?.trim().orEmpty()
    else defaultAddress

  fun setAddress(prefs: SharedPreferences, address: String) {
    if (this != OTHER) return
    val trimmed = address.trim()
    prefs.edit().apply {
      if (trimmed.isEmpty()) remove(PREF_OTHER_ADDRESS) else putString(PREF_OTHER_ADDRESS, trimmed)
    }.apply()
  }

  enum class Missing {
    ADDRESS,
    API_KEY,
    MODEL,
  }

  /** The first thing this service still needs before it can be used, or null when ready. */
  fun missing(prefs: SharedPreferences): Missing? {
    if (this == GEMINI) {
      return if (GeminiApiKey.effectiveKey(prefs, BuildConfig.GEMINI_API_KEY).isEmpty()) {
        Missing.API_KEY
      } else {
        null
      }
    }
    return when {
      !AiService.isValidAddress(address(prefs)) -> Missing.ADDRESS
      key(prefs).isEmpty() -> Missing.API_KEY
      model(prefs).isEmpty() -> Missing.MODEL
      else -> null
    }
  }

  fun isReady(prefs: SharedPreferences): Boolean = missing(prefs) == null

  companion object {
    const val PREF_ACTIVE = "pref_ai_provider"
    const val PREF_OTHER_ADDRESS = "pref_ai_other_address"

    fun of(id: String?): AiProvider? = entries.firstOrNull { it.id == id }

    /** The service in use. A service that is no longer ready gives way to one that is. */
    @JvmStatic
    fun active(prefs: SharedPreferences): AiProvider {
      migrate(prefs)
      val chosen = of(prefs.getString(PREF_ACTIVE, null)) ?: GEMINI
      if (chosen == GEMINI || chosen.isReady(prefs)) {
        return chosen
      }
      return entries.firstOrNull { it != GEMINI && it != chosen && it.isReady(prefs) } ?: chosen
    }

    fun setActive(prefs: SharedPreferences, provider: AiProvider) {
      prefs.edit().putString(PREF_ACTIVE, provider.id).apply()
    }

    private fun migrate(prefs: SharedPreferences) {
      if (prefs.contains(PREF_ACTIVE)) return
      val address = prefs.getString(AiService.PREF_ADDRESS, null)?.trim().orEmpty()
      val model = prefs.getString(AiService.PREF_MODEL, null)?.trim().orEmpty()
      val key = prefs.getString(AiService.PREF_API_KEY, null)?.trim().orEmpty()
      if (address.isEmpty() && model.isEmpty() && key.isEmpty()) return
      val provider =
        if (address.isEmpty()) {
          GEMINI
        } else {
          entries.firstOrNull {
            it != GEMINI && it.defaultAddress.isNotEmpty() && sameService(address, it.defaultAddress)
          } ?: OTHER
        }
      if (provider != GEMINI) {
        if (provider == OTHER) provider.setAddress(prefs, address)
        if (model.isNotEmpty()) provider.setModel(prefs, model)
        if (key.isNotEmpty()) provider.setKey(prefs, key)
      }
      setActive(prefs, provider)
      prefs.edit().apply {
        remove(AiService.PREF_ADDRESS)
        remove(AiService.PREF_MODEL)
        remove(AiService.PREF_API_KEY)
      }.apply()
    }

    fun sameService(address: String, known: String): Boolean =
      address.trimEnd('/').removeSuffix("/chat/completions").equals(known, ignoreCase = true)
  }
}
