/*
 * Copyright 2026 Your Reader contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License"); you may not
 * use this file except in compliance with the License. You may obtain a copy of
 * the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS, WITHOUT
 * WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the
 * License for the specific language governing permissions and limitations under
 * the License.
 */

package com.google.android.accessibility.utils.output;

import android.content.Context;
import android.content.SharedPreferences;
import android.text.SpannableStringBuilder;
import android.text.TextUtils;
import androidx.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Settings > Text-to-speech > Speech dictionary: text that Your Reader says differently, such as
 * a word as another word, or a symbol as a space.
 *
 * <p>Entries apply in order, each to the text the one before it left. The replaced text keeps the
 * spans of the text around it, such as its language. An entry can match whole words only, or be a
 * regular expression. Entries for one app are stored but only apply when the app is known.
 */
public final class SpeechDictionary {

  public static final String KEY = "pref_speech_dictionary";

  public static final String ON_KEY = "pref_speech_dictionary_on";

  // Longer speech, such as a whole page being read, is not searched with regular expressions, so
  // that one that takes long on it can't hold up speech.
  private static final int MAX_REGEX_SUBJECT = 5000;

  private static final String KEY_APP = "app";

  @Nullable private static volatile List<Entry> entries = Collections.emptyList();

  private SpeechDictionary() {}

  /** One dictionary entry: [find] is said as [replace]. */
  public static final class Entry {
    public final String find;
    public final String replace;
    public final boolean regex;
    public final boolean wholeWord;
    public final String app;
    private final @Nullable Pattern pattern;

    public Entry(String find, String replace, boolean regex, boolean wholeWord) {
      this(find, replace, regex, wholeWord, "");
    }

    public Entry(String find, String replace, boolean regex, boolean wholeWord, String app) {
      this.find = find;
      this.replace = replace;
      this.regex = regex;
      this.wholeWord = wholeWord;
      this.app = app == null ? "" : app;
      this.pattern = buildPattern(find, regex, wholeWord);
    }

    /** Whether [find] is a usable match. */
    public boolean isValid() {
      return !find.isEmpty() && pattern != null;
    }

    public JSONObject toJson() throws JSONException {
      JSONObject json =
          new JSONObject()
              .put("find", find)
              .put("replace", replace)
              .put("regex", regex)
              .put("word", wholeWord);
      if (!app.isEmpty()) {
        json.put(KEY_APP, app);
      }
      return json;
    }

    public static Entry fromJson(JSONObject json) {
      return new Entry(
          json.optString("find"),
          json.optString("replace"),
          json.optBoolean("regex"),
          json.optBoolean("word", true),
          json.optString(KEY_APP));
    }
  }

  private static @Nullable Pattern buildPattern(String find, boolean regex, boolean wholeWord) {
    if (find.isEmpty()) {
      return null;
    }
    int flags = regex ? 0 : Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE;
    try {
      if (regex) {
        return Pattern.compile(find);
      }
      if (wholeWord) {
        return Pattern.compile(
            "(?<![\\p{L}\\p{N}])" + Pattern.quote(find) + "(?![\\p{L}\\p{N}])", flags);
      }
      return Pattern.compile(Pattern.quote(find), flags);
    } catch (PatternSyntaxException e) {
      return null;
    }
  }

  /** Reads the dictionary and applies it to speech. */
  public static void load(Context context, SharedPreferences prefs) {
    load(prefs);
  }

  /** Reads the dictionary and applies it to speech. */
  public static void load(SharedPreferences prefs) {
    boolean on = prefs.getBoolean(ON_KEY, true);
    setEntries(on ? read(prefs) : Collections.emptyList());
  }

  private static void setEntries(List<Entry> list) {
    entries = Collections.unmodifiableList(list);
    SpeechControllerImpl.SpeechFilter filter =
        entries.isEmpty() ? null : SpeechDictionary::apply;
    SpeechControllerImpl.setDictionaryFilter(filter);
  }

  /** Turns the dictionary on or off and applies the change to speech at once. */
  public static void setEnabled(SharedPreferences prefs, boolean enabled) {
    prefs.edit().putBoolean(ON_KEY, enabled).apply();
    setEntries(enabled ? read(prefs) : Collections.emptyList());
  }

  /** Reads the entries saved in [prefs]. */
  public static List<Entry> read(SharedPreferences prefs) {
    return fromJson(prefs.getString(KEY, null));
  }

  /** Saves [list] to [prefs] and applies it to speech at once. */
  public static void write(SharedPreferences prefs, List<Entry> list) {
    prefs.edit().putString(KEY, toJson(list)).apply();
    load(prefs);
  }

  /** Returns [text] with the entries applied, or null when none changed it. */
  @Nullable
  public static CharSequence apply(CharSequence text) {
    List<Entry> current = entries;
    if (current == null || current.isEmpty()) {
      return null;
    }
    return applyEntries(text, current);
  }

  @Nullable
  static CharSequence applyEntries(CharSequence text, List<Entry> list) {
    SpannableStringBuilder builder = null;
    for (Entry entry : list) {
      if (!entry.isValid() || !entry.app.isEmpty()) {
        continue;
      }
      CharSequence current = builder == null ? text : builder;
      if (entry.regex && current.length() > MAX_REGEX_SUBJECT) {
        continue;
      }
      List<Change> changes = matches(current.toString(), entry);
      if (changes.isEmpty()) {
        continue;
      }
      if (builder == null) {
        builder = new SpannableStringBuilder(text);
      }
      for (int i = changes.size() - 1; i >= 0; i--) {
        Change change = changes.get(i);
        builder.replace(change.start, change.end, change.text);
      }
    }
    return builder;
  }

  private static final class Change {
    final int start;
    final int end;
    final String text;

    Change(int start, int end, String text) {
      this.start = start;
      this.end = end;
      this.text = text;
    }
  }

  private static List<Change> matches(String subject, Entry entry) {
    Pattern pattern = entry.pattern;
    if (pattern == null) {
      return Collections.emptyList();
    }
    Matcher matcher = pattern.matcher(subject);
    List<Change> changes = new ArrayList<>();
    int appended = 0;
    try {
      while (matcher.find()) {
        if (matcher.start() == matcher.end()) {
          // An empty match would add text without moving forward.
          continue;
        }
        String with =
            entry.regex ? entry.replace : Matcher.quoteReplacement(entry.replace);
        StringBuffer buffer = new StringBuffer();
        matcher.appendReplacement(buffer, with);
        changes.add(
            new Change(matcher.start(), matcher.end(), buffer.substring(matcher.start() - appended)));
        appended = matcher.end();
      }
    } catch (RuntimeException e) {
      // A replacement that names a group the expression doesn't have.
      return Collections.emptyList();
    }
    return changes;
  }

  /** Reads entries from their saved JSON. */
  public static List<Entry> fromJson(@Nullable String json) {
    if (TextUtils.isEmpty(json)) {
      return new ArrayList<>();
    }
    List<Entry> list = new ArrayList<>();
    try {
      JSONArray array = new JSONArray(json);
      for (int i = 0; i < array.length(); i++) {
        JSONObject item = array.optJSONObject(i);
        if (item != null) {
          Entry entry = Entry.fromJson(item);
          if (!entry.find.isEmpty()) {
            list.add(entry);
          }
        }
      }
    } catch (JSONException e) {
      return new ArrayList<>();
    }
    return list;
  }

  /** Writes entries as JSON. */
  public static String toJson(List<Entry> list) {
    JSONArray array = new JSONArray();
    for (Entry entry : list) {
      try {
        array.put(entry.toJson());
      } catch (JSONException e) {
        // A string value can't fail to encode.
      }
    }
    return array.toString();
  }

  /** What [entry] finds: its regular expression as written, or its text in any case. */
  public static String findKey(Entry entry) {
    return entry.regex
        ? "regex:" + entry.find
        : "text:" + entry.find.toLowerCase(Locale.ROOT);
  }
}
