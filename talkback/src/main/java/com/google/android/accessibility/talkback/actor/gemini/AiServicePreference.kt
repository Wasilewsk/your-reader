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

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.text.InputType
import android.widget.LinearLayout
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.preference.Preference
import androidx.preference.PreferenceFragmentCompat
import com.google.android.accessibility.talkback.R
import com.google.android.accessibility.utils.SharedPreferencesUtils
import com.google.android.accessibility.utils.widget.KeyboardSafeEditText

/** The "AI service" preference in Automatic descriptions settings. */
object AiServicePreference {
  const val PREF_KEY = "pref_ai_service"

  /** Sets up the preference, if the [fragment] has it. */
  @JvmStatic
  fun setUp(fragment: PreferenceFragmentCompat) {
    val preference = fragment.findPreference<Preference>(PREF_KEY) ?: return
    updateSummary(preference)
    preference.setOnPreferenceClickListener {
      chooseProvider(fragment, preference)
      true
    }
  }

  private fun updateSummary(preference: Preference) {
    val context = preference.context
    val prefs = SharedPreferencesUtils.getSharedPreferences(context)
    val active = AiProvider.active(prefs)
    preference.summary =
      when {
        active == AiProvider.GEMINI && active.isReady(prefs) ->
          context.getString(R.string.summary_pref_ai_service_gemini)
        active == AiProvider.GEMINI ->
          context.getString(R.string.summary_pref_ai_service_gemini_not_set)
        active.isReady(prefs) ->
          context.getString(
            R.string.summary_pref_ai_service_set,
            "${context.getString(active.label)}: ${active.model(prefs)}",
          )
        else ->
          context.getString(
            R.string.summary_pref_ai_service_not_ready,
            context.getString(active.label),
          )
      }
  }

  private fun chooseProvider(fragment: PreferenceFragmentCompat, preference: Preference) {
    val context = fragment.requireContext()
    val prefs = SharedPreferencesUtils.getSharedPreferences(context)
    val active = AiProvider.active(prefs)
    val providers = AiProvider.entries
    val labels =
      providers
        .map { provider ->
          val state =
            when {
              provider == active && provider.isReady(prefs) ->
                context.getString(R.string.ai_provider_in_use)
              provider.isReady(prefs) -> context.getString(R.string.ai_provider_set_up)
              else -> context.getString(R.string.ai_provider_not_set_up)
            }
          "${context.getString(provider.label)} ($state)"
        }
        .toTypedArray()
    val checked = providers.indexOf(active).coerceAtLeast(0)
    AlertDialog.Builder(context)
      .setTitle(R.string.ai_provider_choose_title)
      .setSingleChoiceItems(labels, checked) { dialog, which ->
        dialog.dismiss()
        val provider = providers[which]
        if (provider == AiProvider.GEMINI) {
          AiProvider.setActive(prefs, provider)
          updateSummary(preference)
          GeminiApiKeyPreference.refresh(fragment)
          Toast.makeText(context, R.string.ai_provider_gemini_uses_key, Toast.LENGTH_LONG).show()
        } else {
          editProvider(fragment, preference, provider)
        }
      }
      .setNegativeButton(android.R.string.cancel, null)
      .show()
  }

  private fun editProvider(
    fragment: PreferenceFragmentCompat,
    preference: Preference,
    provider: AiProvider,
  ) {
    val context = fragment.requireContext()
    val prefs = SharedPreferencesUtils.getSharedPreferences(context)
    fun field(hint: Int, value: String, inputType: Int) =
      KeyboardSafeEditText(context).apply {
        this.inputType = inputType
        isSingleLine = true
        setHint(hint)
        setText(value)
      }
    val address =
      if (provider == AiProvider.OTHER) {
        field(
          R.string.ai_service_address_hint,
          provider.address(prefs),
          InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI,
        )
      } else {
        null
      }
    val model =
      field(
        R.string.ai_service_model_hint,
        provider.model(prefs).ifEmpty { provider.defaultModel },
        InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS,
      )
    val apiKey =
      field(
        R.string.ai_service_api_key_hint,
        provider.key(prefs),
        InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD,
      )
    val padding = (24 * context.resources.displayMetrics.density).toInt()
    val container =
      LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(padding, 0, padding, 0)
        address?.let(::addView)
        addView(model)
        addView(apiKey)
      }
    val dialog =
      AlertDialog.Builder(context)
        .setTitle(context.getString(R.string.ai_provider_settings_title, context.getString(provider.label)))
        .setMessage(
          if (provider == AiProvider.OTHER) {
            context.getString(R.string.ai_service_dialog_message)
          } else {
            context.getString(R.string.ai_provider_settings_message, context.getString(provider.label))
          }
        )
        .setView(container)
        .setPositiveButton(R.string.gemini_api_key_save, null)
        .setNegativeButton(android.R.string.cancel, null)
        .apply {
          if (provider.keyUrl.isNotEmpty()) {
            setNeutralButton(R.string.ai_provider_get_key, null)
          }
        }
        .create()
    dialog.setOnShowListener {
      dialog.getButton(AlertDialog.BUTTON_POSITIVE)?.setOnClickListener {
        val newAddress =
          address?.text?.toString()?.trim().orEmpty().ifEmpty { provider.defaultAddress }
        if (newAddress.isNotEmpty() && !AiService.isValidAddress(newAddress)) {
          Toast.makeText(context, R.string.ai_service_address_invalid, Toast.LENGTH_LONG).show()
          return@setOnClickListener
        }
        if (provider == AiProvider.OTHER) provider.setAddress(prefs, newAddress)
        provider.setModel(prefs, model.text?.toString().orEmpty())
        provider.setKey(prefs, apiKey.text?.toString().orEmpty())
        AiProvider.setActive(prefs, provider)
        updateSummary(preference)
        GeminiApiKeyPreference.refresh(fragment)
        dialog.dismiss()
      }
      if (provider.keyUrl.isNotEmpty()) {
        dialog.getButton(AlertDialog.BUTTON_NEUTRAL)?.setOnClickListener {
          try {
            fragment.startActivity(
              Intent(Intent.ACTION_VIEW, Uri.parse(provider.keyUrl))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
          } catch (e: ActivityNotFoundException) {
            // No browser. The message still names the service.
          }
        }
      }
    }
    dialog.show()
    (address ?: model).requestFocus()
  }
}
