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

package com.google.android.accessibility.utils

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONException

/**
 * A persistent history of texts copied with Your Reader, or saved from the clipboard from its
 * Clipboard history screen. It needs no background clipboard access and no shell permission.
 * Entries are kept newest first, with no duplicate texts, and each text is capped in length.
 */
object ClipboardHistory {
  const val PREFS_NAME = "clipboard_history"
  const val KEY_ENTRIES = "entries"
  const val KEY_MAX = "max_entries"
  const val DEFAULT_MAX = 50
  const val MAX_ALLOWED = 200
  const val MAX_LENGTH = 5_000

  private fun prefs(context: Context): SharedPreferences =
    (context.applicationContext ?: context).getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

  /** How many texts the history keeps. */
  @JvmStatic
  fun maxEntries(context: Context): Int =
    prefs(context).getInt(KEY_MAX, DEFAULT_MAX).coerceIn(1, MAX_ALLOWED)

  /** Sets how many texts the history keeps, and trims the history to that number at once. */
  @JvmStatic
  fun setMaxEntries(context: Context, max: Int) {
    val value = max.coerceIn(1, MAX_ALLOWED)
    val trimmed = entries(context).take(value)
    prefs(context).edit().putInt(KEY_MAX, value).putString(KEY_ENTRIES, toJson(trimmed)).apply()
  }

  /** The texts in the history, newest first. */
  @JvmStatic
  fun entries(context: Context): List<String> = fromJson(prefs(context).getString(KEY_ENTRIES, null))

  /** Adds [text] to the history, newest first. Blank text is ignored. */
  @JvmStatic
  fun record(context: Context, text: CharSequence?) {
    val entry = clean(text) ?: return
    val updated = add(entries(context), entry, maxEntries(context))
    prefs(context).edit().putString(KEY_ENTRIES, toJson(updated)).apply()
  }

  /** Removes the entry at [index], when there is one. */
  @JvmStatic
  fun removeAt(context: Context, index: Int) {
    val list = entries(context).toMutableList()
    if (index < 0 || index >= list.size) return
    list.removeAt(index)
    prefs(context).edit().putString(KEY_ENTRIES, toJson(list)).apply()
  }

  /** Removes all texts from the history. */
  @JvmStatic
  fun clear(context: Context) {
    prefs(context).edit().remove(KEY_ENTRIES).apply()
  }

  /** Copies [text] to the system clipboard and adds it to the history. */
  @JvmStatic
  fun copy(context: Context, text: CharSequence?): Boolean {
    val cleaned = clean(text) ?: return false
    val clipboard =
      (context.applicationContext ?: context).getSystemService(Context.CLIPBOARD_SERVICE)
        as? ClipboardManager ?: return false
    clipboard.setPrimaryClip(ClipData.newPlainText(null, cleaned))
    record(context, cleaned)
    return true
  }

  /** The text on the clipboard, when it has text and this app may read it. */
  @JvmStatic
  fun currentClipboardText(context: Context): String? {
    val clipboard =
      (context.applicationContext ?: context).getSystemService(Context.CLIPBOARD_SERVICE)
        as? ClipboardManager ?: return null
    return try {
      val clip = clipboard.primaryClip ?: return null
      if (clip.itemCount == 0) return null
      val text = clip.getItemAt(0).coerceToText(context)?.toString()
      clean(text)
    } catch (e: RuntimeException) {
      null
    }
  }

  /** Saves the current clipboard text to the history. Returns false when it is empty. */
  @JvmStatic
  fun saveCurrentClipboard(context: Context): Boolean {
    val text = currentClipboardText(context) ?: return false
    record(context, text)
    return true
  }

  /** Adds [text] to [entries], newest first, without duplicates, capped at [max] entries. */
  @JvmStatic
  fun add(entries: List<String>, text: CharSequence?, max: Int): List<String> {
    val entry = clean(text) ?: return entries
    val result = ArrayList<String>(entries.size + 1)
    result.add(entry)
    for (item in entries) {
      if (item != entry && result.size < max) result.add(item)
    }
    return result
  }

  private fun clean(text: CharSequence?): String? {
    if (text == null) return null
    var entry = text.toString().trim()
    if (entry.isEmpty()) return null
    if (entry.length > MAX_LENGTH) {
      // Do not split a surrogate pair.
      val end =
        if (Character.isHighSurrogate(entry[MAX_LENGTH - 1])) MAX_LENGTH - 1 else MAX_LENGTH
      entry = entry.substring(0, end)
    }
    return entry
  }

  @JvmStatic
  fun toJson(list: List<String>): String = JSONArray(list).toString()

  @JvmStatic
  fun fromJson(json: String?): List<String> {
    if (json.isNullOrEmpty()) return emptyList()
    return try {
      val array = JSONArray(json)
      val result = ArrayList<String>(array.length())
      for (i in 0 until array.length()) {
        val item = array.optString(i, "")
        if (item.isNotBlank()) result.add(item)
      }
      result
    } catch (e: JSONException) {
      emptyList()
    }
  }
}
