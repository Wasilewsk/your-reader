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
import android.os.Handler
import android.os.Looper
import android.text.SpannableString
import android.text.Spanned
import android.text.style.LocaleSpan
import com.android.volley.DefaultRetryPolicy
import com.android.volley.Request
import com.android.volley.RequestQueue
import com.android.volley.toolbox.JsonObjectRequest
import com.android.volley.toolbox.StringRequest
import com.android.volley.toolbox.Volley
import com.google.android.accessibility.talkback.BuildConfig
import com.google.android.accessibility.talkback.R
import com.google.android.accessibility.talkback.TalkBackService
import com.google.android.accessibility.talkback.actor.gemini.AiProvider
import com.google.android.accessibility.talkback.actor.gemini.AiService
import com.google.android.accessibility.talkback.actor.gemini.GeminiApiKey
import com.google.android.accessibility.talkback.actor.gemini.GeminiModel
import com.google.android.accessibility.talkback.utils.ClipboardUtils
import com.google.android.accessibility.utils.Performance.EventId
import com.google.android.accessibility.utils.SharedPreferencesUtils
import com.google.android.accessibility.utils.SpannableUtils
import com.google.android.accessibility.utils.output.FeedbackItem
import com.google.android.accessibility.utils.output.SpeechController
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import java.net.URLEncoder
import java.util.Locale
import org.json.JSONArray
import org.json.JSONObject

/**
 * Translate last spoken phrase: translates the last spoken text with the chosen service and speaks
 * the result. All services are free services, using the user's own API key where one is needed.
 */
class TranslationManager(private val service: TalkBackService) {
  private val prefs: SharedPreferences = SharedPreferencesUtils.getSharedPreferences(service)
  private val mainHandler = Handler(Looper.getMainLooper())
  private val requestQueue: RequestQueue by lazy { Volley.newRequestQueue(service) }

  private var lastOriginal: String? = null
  private var lastSpoken: String? = null
  private var requestId = 0

  /** Translates the last spoken phrase, or the original of the last translation. */
  fun translateLastSpokenPhrase(eventId: EventId): Boolean {
    val last = service.speechController.getLastUtterance()
    val spokenText =
      last?.aggregateText?.let { SpannableUtils.getCopyableText(it).toString().trim() }.orEmpty()
    val source =
      if (spokenText.isNotEmpty() && spokenText == lastSpoken && lastOriginal != null) {
        lastOriginal.orEmpty()
      } else {
        spokenText
      }
    if (source.isEmpty()) {
      speakStatus(service.getString(R.string.translation_nothing), eventId)
      return false
    }
    val currentRequest = ++requestId
    translate(source) { result ->
      if (currentRequest != requestId) return@translate
      mainHandler.post {
        if (result.error == null && result.text != null) {
          speakTranslation(source, result.text.orEmpty(), result.detectedSource, eventId)
        } else {
          speakStatus(
            service.getString(R.string.translation_failed, result.error.orEmpty()),
            eventId,
          )
        }
      }
    }
    return true
  }

  fun shutdown() {
    requestId++
  }

  private data class Result(
    val text: String? = null,
    val detectedSource: String? = null,
    val error: String? = null,
  )

  private fun translate(text: String, done: (Result) -> Unit) {
    val target = TranslationSettings.target(prefs)
    val source = TranslationSettings.source(prefs).let { if (it == TranslationSettings.DETECT) null else it }
    when (TranslationSettings.service(prefs)) {
      TranslationService.ON_DEVICE -> translateOnDevice(text, source, target, done)
      TranslationService.AI -> translateAi(text, source, target, done)
      TranslationService.DEEPL -> translateDeepl(text, source, target, done)
      TranslationService.LIBRETRANSLATE -> translateLibre(text, source, target, done)
    }
  }

  private fun translateOnDevice(text: String, source: String?, target: String, done: (Result) -> Unit) {
    // ML Kit needs both languages. When the source is detected, use English (or Spanish when
    // translating into English); the user can choose another source in Translation settings.
    val sourceCode = source ?: if (target == "en") "es" else "en"
    val targetLanguage = TranslateLanguage.fromLanguageTag(target)
    val sourceLanguage = TranslateLanguage.fromLanguageTag(sourceCode)
    if (targetLanguage == null || sourceLanguage == null || sourceCode == target) {
      done(Result(error = service.getString(R.string.translation_unsupported_language, target)))
      return
    }
    val options =
      TranslatorOptions.Builder()
        .setSourceLanguage(sourceLanguage)
        .setTargetLanguage(targetLanguage)
        .build()
    val translator = Translation.getClient(options)
    translator
      .downloadModelIfNeeded()
      .addOnSuccessListener {
        translator
          .translate(text)
          .addOnSuccessListener { translated -> done(Result(text = translated)) }
          .addOnFailureListener { error ->
            done(Result(error = error.localizedMessage ?: service.getString(R.string.translation_failed_generic)))
          }
          .addOnCompleteListener { translator.close() }
      }
      .addOnFailureListener { error ->
        translator.close()
        done(
          Result(
            error =
              service.getString(
                R.string.translation_model_download_failed,
                TranslationSettings.languageName(target),
              ),
          )
        )
      }
  }

  private fun translateAi(text: String, source: String?, target: String, done: (Result) -> Unit) {
    val provider = AiProvider.active(prefs)
    val targetName = TranslationSettings.languageName(target)
    val prompt =
      buildString {
        append("Translate the following text")
        if (source != null) append(" from ${TranslationSettings.languageName(source)}")
        append(" to $targetName. Reply with only the translation and no other text.\n\n")
        append(text)
      }
    if (provider == AiProvider.GEMINI) {
      val key = GeminiApiKey.effectiveKey(prefs, BuildConfig.GEMINI_API_KEY)
      if (key.isEmpty()) {
        done(Result(error = service.getString(R.string.translation_ai_key_missing)))
        return
      }
      val model = GeminiModel.effectiveModel(prefs, BuildConfig.GEMINI_MODEL)
      val url =
        "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=" +
          URLEncoder.encode(key, "UTF-8")
      val body =
        JSONObject().put(
          "contents",
          JSONArray().put(
            JSONObject().put(
              "parts",
              JSONArray().put(JSONObject().put("text", prompt)),
            )
          ),
        )
      enqueueJson(
        Request.Method.POST,
        url,
        body,
        emptyMap(),
      ) { json ->
        val answer =
          json.optJSONArray("candidates")
            ?.optJSONObject(0)
            ?.optJSONObject("content")
            ?.optJSONArray("parts")
            ?.optJSONObject(0)
            ?.optString("text")
            ?.trim()
            .orEmpty()
        if (answer.isEmpty()) done(Result(error = failureText(json)))
        else done(Result(text = answer, detectedSource = source))
      }
      return
    }
    val address = provider.address(prefs)
    val key = provider.key(prefs)
    val model = provider.model(prefs)
    if (!AiService.isValidAddress(address) || key.isEmpty() || model.isEmpty()) {
      done(Result(error = service.getString(R.string.translation_ai_not_set_up)))
      return
    }
    val body =
      JSONObject()
        .put("model", model)
        .put(
          "messages",
          JSONArray().put(
            JSONObject().put("role", "user").put("content", prompt)
          ),
        )
    enqueueJson(
      Request.Method.POST,
      AiService.chatUrl(address),
      body,
      mapOf("Authorization" to "Bearer $key"),
    ) { json ->
      val answer =
        json.optJSONArray("choices")
          ?.optJSONObject(0)
          ?.optJSONObject("message")
          ?.optString("content")
          ?.trim()
          .orEmpty()
      if (answer.isEmpty()) done(Result(error = failureText(json)))
      else done(Result(text = answer, detectedSource = source))
    }
  }

  private fun translateDeepl(text: String, source: String?, target: String, done: (Result) -> Unit) {
    val key = TranslationSettings.deeplKey(prefs)
    if (key.isEmpty()) {
      done(Result(error = service.getString(R.string.translation_deepl_key_missing)))
      return
    }
    val url =
      if (key.endsWith(":fx")) "https://api-free.deepl.com/v2/translate"
      else "https://api.deepl.com/v2/translate"
    val body =
      buildString {
        append("text=").append(URLEncoder.encode(text, "UTF-8"))
        append("&target_lang=").append(URLEncoder.encode(target.uppercase(Locale.ROOT), "UTF-8"))
        if (source != null) append("&source_lang=").append(URLEncoder.encode(source.uppercase(Locale.ROOT), "UTF-8"))
      }
    val request =
      object : StringRequest(
        Request.Method.POST,
        url,
        { response ->
          try {
            val json = JSONObject(response)
            val translation = json.getJSONArray("translations").getJSONObject(0)
            done(
              Result(
                text = translation.getString("text"),
                detectedSource = translation.optString("detected_source_language").lowercase(Locale.ROOT).ifEmpty { null },
              )
            )
          } catch (e: Exception) {
            done(Result(error = e.localizedMessage ?: service.getString(R.string.translation_failed_generic)))
          }
        },
        { error -> done(Result(error = error.localizedMessage ?: service.getString(R.string.translation_network_error))) },
      ) {
        override fun getBody(): ByteArray = body.toByteArray(Charsets.UTF_8)
        override fun getBodyContentType(): String = "application/x-www-form-urlencoded; charset=UTF-8"
        override fun getHeaders(): MutableMap<String, String> =
          mutableMapOf("Authorization" to "DeepL-Auth-Key $key")
      }
    addRequest(request)
  }

  private fun translateLibre(text: String, source: String?, target: String, done: (Result) -> Unit) {
    val address = TranslationSettings.libretranslateAddress(prefs).trimEnd('/')
    if (!AiService.isValidAddress(address)) {
      done(Result(error = service.getString(R.string.translation_address_invalid)))
      return
    }
    val body =
      JSONObject()
        .put("q", text)
        .put("source", source ?: "auto")
        .put("target", target)
        .put("format", "text")
    val key = TranslationSettings.libretranslateKey(prefs)
    if (key.isNotEmpty()) body.put("api_key", key)
    enqueueJson(Request.Method.POST, "$address/translate", body, emptyMap()) { json ->
      val answer = json.optString("translatedText").trim()
      if (answer.isEmpty()) done(Result(error = failureText(json)))
      else {
        val detected =
          json.optJSONObject("detectedLanguage")?.optString("language")?.takeIf { it.isNotEmpty() }
        done(Result(text = answer, detectedSource = detected))
      }
    }
  }

  private fun enqueueJson(
    method: Int,
    url: String,
    body: JSONObject,
    headers: Map<String, String>,
    onResponse: (JSONObject) -> Unit,
  ) {
    val request =
      object : JsonObjectRequest(method, url, body, { response -> onResponse(response) }, { error ->
        onResponse(JSONObject().put("error", error.localizedMessage ?: service.getString(R.string.translation_network_error)))
      }) {
        override fun getHeaders(): MutableMap<String, String> =
          HashMap(super.getHeaders()).apply { putAll(headers) }
      }
    addRequest(request)
  }

  private fun addRequest(request: Request<*>) {
    request.retryPolicy =
      DefaultRetryPolicy(45_000, 0, DefaultRetryPolicy.DEFAULT_BACKOFF_MULT)
    requestQueue.add(request)
  }

  private fun failureText(json: JSONObject): String =
    json.optString("error").ifEmpty { service.getString(R.string.translation_failed_generic) }

  private fun speakTranslation(
    original: String,
    translated: String,
    detectedSource: String?,
    eventId: EventId,
  ) {
    val target = TranslationSettings.target(prefs)
    val source = TranslationSettings.source(prefs).let { if (it == TranslationSettings.DETECT) detectedSource else it }
    if (source != null && source.equals(target, ignoreCase = true) && original.trim() == translated.trim()) {
      speakStatus(service.getString(R.string.translation_already_in, TranslationSettings.languageName(target)), eventId)
      return
    }
    val speech = StringBuilder()
    if (TranslationSettings.saySource(prefs) && !source.isNullOrEmpty()) {
      speech.append(service.getString(R.string.translation_from, TranslationSettings.languageName(source))).append(' ')
    }
    speech.append(translated)
    val spanned = SpannableString(speech.toString())
    if (TranslationSettings.targetVoice(prefs)) {
      spanned.setSpan(
        LocaleSpan(Locale.forLanguageTag(target)),
        0,
        spanned.length,
        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
      )
    }
    lastOriginal = original
    lastSpoken = speech.toString()
    if (TranslationSettings.copy(prefs)) {
      ClipboardUtils.copyToClipboard(service, translated)
    }
    service.speechController.speak(
      spanned,
      eventId,
      SpeechController.SpeakOptions.create()
        .setQueueMode(SpeechController.QUEUE_MODE_INTERRUPT)
        .setFlags(FeedbackItem.FLAG_FORCE_FEEDBACK_ALL),
    )
  }

  private fun speakStatus(text: String, eventId: EventId) {
    service.speechController.speak(
      text,
      eventId,
      SpeechController.SpeakOptions.create()
        .setQueueMode(SpeechController.QUEUE_MODE_INTERRUPT)
        .setFlags(FeedbackItem.FLAG_NO_HISTORY or FeedbackItem.FLAG_FORCE_FEEDBACK_ALL),
    )
  }
}
