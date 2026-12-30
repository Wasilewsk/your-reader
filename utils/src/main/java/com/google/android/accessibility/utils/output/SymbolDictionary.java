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

package com.google.android.accessibility.utils.output;

import android.content.Context;
import android.content.SharedPreferences;
import android.text.SpannableStringBuilder;
import androidx.annotation.Nullable;
import com.google.android.accessibility.utils.output.SpeechDictionary.Entry;
import java.util.Collections;
import java.util.List;

/**
 * Settings > Text-to-speech > Symbol dictionary: symbols and symbol sequences replaced in speech.
 * An entry matches its exact text anywhere, with no whole-word rule or regular expression, so a
 * period directly after a word matches. Entries apply in order, each to the text the one before it
 * left, and after the speech dictionary. An entry for one app applies only in that app.
 */
public final class SymbolDictionary {

  public static final String KEY = "pref_symbol_dictionary";

  public static final int MAX_ENTRIES = 500;

  /** An entry that would make the text longer than this is skipped. */
  static final int MAX_RESULT_LENGTH = 100_000;

  private static volatile List<Entry> entries = Collections.emptyList();

  private SymbolDictionary() {}

  public static boolean isEmpty() {
    return entries.isEmpty();
  }

  /** Reads the entries from [prefs]. Call before or after the speech dictionary loads. */
  public static void load(SharedPreferences prefs) {
    setEntries(read(prefs));
  }

  public static List<Entry> read(SharedPreferences prefs) {
    List<Entry> list = SpeechDictionary.fromJson(prefs.getString(KEY, null));
    return list.size() > MAX_ENTRIES ? list.subList(0, MAX_ENTRIES) : list;
  }

  public static void write(SharedPreferences prefs, List<Entry> list) {
    List<Entry> limited = list.size() > MAX_ENTRIES ? list.subList(0, MAX_ENTRIES) : list;
    prefs.edit().putString(KEY, SpeechDictionary.toJson(limited)).apply();
    setEntries(limited);
  }

  private static void setEntries(List<Entry> list) {
    entries = Collections.unmodifiableList(list);
    SpeechControllerImpl.SpeechFilter filter =
        entries.isEmpty() ? null : SymbolDictionary::apply;
    SpeechControllerImpl.setSymbolDictionaryFilter(filter);
  }

  /** For tests: reads from [prefs] without changing the speech filter. */
  public static void loadForTests(SharedPreferences prefs) {
    entries = Collections.unmodifiableList(read(prefs));
  }

  /**
   * Returns [text] with the entries for the current app applied, or null when none changed it.
   */
  @Nullable
  public static CharSequence apply(CharSequence text) {
    List<Entry> current = entries;
    if (current == null || current.isEmpty() || !SpeechDictionary.appliesInCurrentApp()) {
      return null;
    }
    return applyInternal(text, current, SpeechDictionary.currentApp());
  }

  /** For tests: applies [list] in [app]. */
  @Nullable
  public static CharSequence applyForTests(CharSequence text, List<Entry> list, String app) {
    return applyInternal(text, list, app);
  }

  @Nullable
  static CharSequence applyInternal(CharSequence text, List<Entry> list, String app) {
    if (list == null || list.isEmpty() || text == null) {
      return null;
    }
    String currentApp = app == null ? "" : app;
    SpannableStringBuilder builder = null;
    String subject = text.toString();
    for (Entry entry : list) {
      if (entry == null || entry.find.isEmpty()) {
        continue;
      }
      if (!entry.app.isEmpty() && !entry.app.equals(currentApp)) {
        continue;
      }
      String find = entry.find;
      String replace = entry.replace == null ? "" : entry.replace;
      int index = subject.indexOf(find);
      if (index < 0) {
        continue;
      }
      long resultLength =
          subject.length() + ((long) countOccurrences(subject, find)) * (replace.length() - find.length());
      if (resultLength > Math.max(subject.length(), MAX_RESULT_LENGTH)) {
        continue;
      }
      if (builder == null) {
        builder = new SpannableStringBuilder(text);
      }
      while (index >= 0) {
        builder.replace(index, index + find.length(), replace);
        subject = builder.toString();
        index = subject.indexOf(find, index + replace.length());
      }
    }
    return builder;
  }

  private static int countOccurrences(String subject, String find) {
    int count = 0;
    int index = subject.indexOf(find);
    while (index >= 0) {
      count++;
      index = subject.indexOf(find, index + find.length());
    }
    return count;
  }

  /** Reads the entries from [context] preferences and installs them. */
  public static void load(Context context, SharedPreferences prefs) {
    load(prefs);
  }
}
