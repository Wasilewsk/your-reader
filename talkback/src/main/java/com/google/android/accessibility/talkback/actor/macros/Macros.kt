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

package com.google.android.accessibility.talkback.actor.macros

import android.content.Context
import android.content.SharedPreferences
import com.google.android.accessibility.talkback.R
import com.google.android.accessibility.utils.SharedPreferencesUtils
import java.util.UUID
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/**
 * Macros: named lists of steps that run one after another. A macro can run from a gesture, a
 * keyboard shortcut or its row in the Macros screen. Macros are kept as JSON in the default
 * preferences, so settings backup includes them.
 */
object Macros {
  const val PREF_KEY = "pref_macros_json"
  const val MAX_WAIT_MS = 60_000L
  const val MAX_TAP_TIMEOUT_MS = 30_000L
  const val DEFAULT_TAP_TIMEOUT_MS = 5_000L

  /** The kind of a macro step. The stored key is the enum name. */
  enum class StepType {
    WAIT,
    TAP_ITEM,
    TYPE_TEXT,
    OPEN_APP,
    SYSTEM_COMMAND,
    SPEAK,
    COPY_TEXT,
    VIBRATE,
    SHOW_MESSAGE,
  }

  /** Commands that act on the phone or the focused screen. */
  enum class SystemCommand(val key: String) {
    BACK("back"),
    HOME("home"),
    RECENTS("recents"),
    NOTIFICATIONS("notifications"),
    QUICK_SETTINGS("quick_settings"),
    LOCK_SCREEN("lock_screen"),
    SCROLL_FORWARD("scroll_forward"),
    SCROLL_BACKWARD("scroll_backward");

    companion object {
      @JvmStatic
      fun fromKey(key: String?): SystemCommand? = entries.firstOrNull { it.key == key }
    }
  }

  /**
   * One step of a macro. The fields used depend on [type]:
   * - WAIT: [number] is milliseconds.
   * - TAP_ITEM: [text] is the label, [flag] matches the whole text, [flag2] is a long touch, and
   *   [number] is the timeout in milliseconds.
   * - TYPE_TEXT: [text] is the text, [flag] adds it to the existing text instead of replacing it.
   * - OPEN_APP: [text] is the package name, [secondary] is the app name for showing it.
   * - SYSTEM_COMMAND: [secondary] is the [SystemCommand.key].
   * - SPEAK, COPY_TEXT, SHOW_MESSAGE: [text] is the text.
   * - VIBRATE: [number] is milliseconds.
   */
  data class MacroStep(
    val type: StepType,
    val number: Long = 0L,
    val text: String = "",
    val secondary: String = "",
    val flag: Boolean = false,
    val flag2: Boolean = false,
  )

  data class Macro(val id: String, val name: String, val steps: List<MacroStep>)

  @JvmStatic fun newMacro(name: String): Macro =
    Macro(id = UUID.randomUUID().toString(), name = name, steps = emptyList())

  @JvmStatic fun newStep(type: StepType): MacroStep = MacroStep(type = type)

  @JvmStatic
  fun read(context: Context): MutableList<Macro> {
    val prefs: SharedPreferences = SharedPreferencesUtils.getSharedPreferences(context)
    val json = prefs.getString(PREF_KEY, null) ?: return mutableListOf()
    val out = mutableListOf<Macro>()
    try {
      val array = JSONArray(json)
      for (i in 0 until array.length()) {
        val objectValue = array.optJSONObject(i) ?: continue
        val id = objectValue.optString("id", "").ifEmpty { UUID.randomUUID().toString() }
        val name = objectValue.optString("name", "").ifEmpty { "Macro" }
        val steps = mutableListOf<MacroStep>()
        val stepArray = objectValue.optJSONArray("steps")
        if (stepArray != null) {
          for (j in 0 until stepArray.length()) {
            val stepObject = stepArray.optJSONObject(j) ?: continue
            val type =
              runCatching { StepType.valueOf(stepObject.optString("type")) }.getOrNull() ?: continue
            steps.add(
              MacroStep(
                type = type,
                number = stepObject.optLong("number", 0L),
                text = stepObject.optString("text", ""),
                secondary = stepObject.optString("secondary", ""),
                flag = stepObject.optBoolean("flag", false),
                flag2 = stepObject.optBoolean("flag2", false),
              )
            )
          }
        }
        out.add(Macro(id = id, name = name, steps = steps))
      }
    } catch (e: JSONException) {
      // A broken value is treated as no macros instead of stopping the settings screen.
      return mutableListOf()
    }
    return out
  }

  @JvmStatic
  fun write(context: Context, macros: List<Macro>) {
    val array = JSONArray()
    for (macro in macros) {
      val objectValue = JSONObject()
      objectValue.put("id", macro.id)
      objectValue.put("name", macro.name)
      val stepArray = JSONArray()
      for (step in macro.steps) {
        val stepObject = JSONObject()
        stepObject.put("type", step.type.name)
        stepObject.put("number", step.number)
        stepObject.put("text", step.text)
        stepObject.put("secondary", step.secondary)
        stepObject.put("flag", step.flag)
        stepObject.put("flag2", step.flag2)
        stepArray.put(stepObject)
      }
      objectValue.put("steps", stepArray)
      array.put(objectValue)
    }
    SharedPreferencesUtils.getSharedPreferences(context)
      .edit()
      .putString(PREF_KEY, array.toString())
      .apply()
  }

  /** A short description of a step for the settings screen and error messages. */
  @JvmStatic
  fun describe(context: Context, step: MacroStep): String {
    val text = shorten(step.text, 48)
    return when (step.type) {
      StepType.WAIT ->
        context.getString(R.string.macro_desc_wait, clampWait(step.number))
      StepType.TAP_ITEM -> {
        val pattern =
          if (step.flag2) R.string.macro_desc_long_tap else R.string.macro_desc_tap
        context.getString(pattern, text)
      }
      StepType.TYPE_TEXT ->
        if (step.flag) context.getString(R.string.macro_desc_add_text, text)
        else context.getString(R.string.macro_desc_type, text)
      StepType.OPEN_APP ->
        context.getString(
          R.string.macro_desc_open_app,
          step.secondary.ifEmpty { step.text },
        )
      StepType.SYSTEM_COMMAND -> {
        val command = SystemCommand.fromKey(step.secondary) ?: SystemCommand.BACK
        context.getString(R.string.macro_desc_command, commandName(context, command))
      }
      StepType.SPEAK -> context.getString(R.string.macro_desc_speak, text)
      StepType.COPY_TEXT -> context.getString(R.string.macro_desc_copy, text)
      StepType.VIBRATE -> context.getString(R.string.macro_desc_vibrate, clampVibrate(step.number))
      StepType.SHOW_MESSAGE -> context.getString(R.string.macro_desc_message, text)
    }
  }

  @JvmStatic
  fun commandName(context: Context, command: SystemCommand): String =
    when (command) {
      SystemCommand.BACK -> context.getString(R.string.macro_command_back)
      SystemCommand.HOME -> context.getString(R.string.macro_command_home)
      SystemCommand.RECENTS -> context.getString(R.string.macro_command_recents)
      SystemCommand.NOTIFICATIONS -> context.getString(R.string.macro_command_notifications)
      SystemCommand.QUICK_SETTINGS -> context.getString(R.string.macro_command_quick_settings)
      SystemCommand.LOCK_SCREEN -> context.getString(R.string.macro_command_lock_screen)
      SystemCommand.SCROLL_FORWARD -> context.getString(R.string.macro_command_scroll_forward)
      SystemCommand.SCROLL_BACKWARD -> context.getString(R.string.macro_command_scroll_backward)
    }

  @JvmStatic fun clampWait(value: Long): Long = value.coerceIn(1L, MAX_WAIT_MS)

  @JvmStatic
  fun clampTapTimeout(value: Long): Long =
    if (value <= 0L) DEFAULT_TAP_TIMEOUT_MS else value.coerceIn(1L, MAX_TAP_TIMEOUT_MS)

  @JvmStatic fun clampVibrate(value: Long): Long = value.coerceIn(1L, 5_000L)

  private fun shorten(value: String, max: Int): String {
    val oneLine = value.replace('\n', ' ').trim()
    return if (oneLine.length <= max) oneLine else oneLine.substring(0, max) + "\u2026"
  }
}
