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
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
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
 * regular expression. An entry can apply only in one app, only with one speech engine, or both.
 *
 * <p>An entry for one speech engine is used only when that engine says the text, and then in place
 * of the entries for all engines that find the same text. Entries for all engines apply to the
 * whole text before it is spoken; those for one engine, and those for all engines that one
 * replaces, apply later, to each part of the text as the engine that says it gets it.
 */
public final class SpeechDictionary {

  public static final String KEY = "pref_speech_dictionary";

  public static final String ON_KEY = "pref_speech_dictionary_on";

  // Longer speech, such as a whole page being read, is not searched with regular expressions, so
  // that one that takes long on it can't hold up speech.
  private static final int MAX_REGEX_SUBJECT = 5000;

  private static final String KEY_APP = "app";
  private static final String KEY_ENGINE = "engine";

  @Nullable private static volatile List<Entry> entries = Collections.emptyList();

  // The package of the window shown last.
  private static volatile String app = "";

  private static volatile String ownPackage = "";

  // Whether one of the dictionary screens is shown, where Your Reader's own windows are left as
  // they are, so that the entries are read as written.
  private static volatile boolean dictionaryScreenShown = false;

  private SpeechDictionary() {}

  /** One dictionary entry: [find] is said as [replace]. */
  public static final class Entry {
    public final String find;
    public final String replace;
    public final boolean regex;
    public final boolean wholeWord;

    /** The package this entry applies in, or empty for every app. */
    public final String app;

    /** The speech engine package this entry applies with, or empty for every engine. */
    public final String engine;

    private final @Nullable Pattern pattern;

    public Entry(String find, String replace, boolean regex, boolean wholeWord) {
      this(find, replace, regex, wholeWord, "", "");
    }

    public Entry(String find, String replace, boolean regex, boolean wholeWord, String app) {
      this(find, replace, regex, wholeWord, app, "");
    }

    public Entry(
        String find,
        String replace,
        boolean regex,
        boolean wholeWord,
        String app,
        String engine) {
      this.find = find;
      this.replace = replace;
      this.regex = regex;
      this.wholeWord = wholeWord;
      this.app = app == null ? "" : app;
      this.engine = engine == null ? "" : engine;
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
      if (!engine.isEmpty()) {
        json.put(KEY_ENGINE, engine);
      }
      return json;
    }

    public static Entry fromJson(JSONObject json) {
      return new Entry(
          json.optString("find"),
          json.optString("replace"),
          json.optBoolean("regex"),
          json.optBoolean("word", true),
          json.optString(KEY_APP),
          json.optString(KEY_ENGINE));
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
    ownPackage = context.getPackageName();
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
    boolean hasEngineEntries = false;
    for (Entry entry : entries) {
      if (!entry.engine.isEmpty()) {
        hasEngineEntries = true;
        break;
      }
    }
    SpeechControllerImpl.EngineSpeechFilter engineFilter =
        hasEngineEntries ? SpeechDictionary::applyForEngine : null;
    SpeechControllerImpl.setEngineDictionaryFilter(engineFilter);
  }

  /** Turns the dictionary on or off and applies the change to speech at once. */
  public static void setEnabled(SharedPreferences prefs, boolean enabled) {
    prefs.edit().putBoolean(ON_KEY, enabled).apply();
    setEntries(enabled ? read(prefs) : Collections.emptyList());
  }

  /** Notes the app whose window is shown, for the entries of one app. */
  public static void onWindowShown(@Nullable CharSequence packageName) {
    String shown = packageName == null ? "" : packageName.toString();
    if (!shown.equals(app)) {
      app = shown;
    }
  }

  /**
   * Sets whether a speech dictionary screen is shown: true from its onStart, false from its onStop.
   */
  public static void setDictionaryScreenShown(boolean shown) {
    dictionaryScreenShown = shown;
  }

  static boolean appliesInCurrentApp() {
    String current = app;
    return !current.equals(ownPackage) || !dictionaryScreenShown;
  }

  static String currentApp() {
    return app;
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

  /**
   * Returns [text] with the entries for all engines applied, or null when none changed it. Those
   * that an entry for one engine replaces are left for {@link #applyForEngine}.
   */
  @Nullable
  public static CharSequence apply(CharSequence text) {
    List<Entry> current = entries;
    if (current == null || current.isEmpty() || !appliesInCurrentApp()) {
      return null;
    }
    return applyInternal(text, current, app, null);
  }

  /**
   * Returns [text], about to be said by speech engine [engine], with the entries for that engine
   * applied, and the entries for all engines that entries for other engines replace; or null when
   * none changed it.
   */
  @Nullable
  public static CharSequence applyForEngine(CharSequence text, String engine) {
    List<Entry> current = entries;
    if (current == null || current.isEmpty() || !appliesInCurrentApp()) {
      return null;
    }
    return applyInternal(text, current, app, engine);
  }

  /** For tests: applies [list] in [app] with no engine yet. */
  @Nullable
  static CharSequence applyEntries(CharSequence text, List<Entry> list) {
    return applyInternal(text, list, "", null);
  }

  @Nullable
  static CharSequence applyInternal(
      CharSequence text, List<Entry> list, String currentApp, @Nullable String engine) {
    String currentAppName = currentApp == null ? "" : currentApp;
    List<Entry> inApp = new ArrayList<>();
    for (Entry entry : list) {
      if (entry.app.isEmpty() || entry.app.equals(currentAppName)) {
        inApp.add(entry);
      }
    }

    // What the entries for one engine find, so that the entries for all engines that find the same
    // are replaced. Most dictionaries have none.
    Set<String> forSomeEngine = new HashSet<>();
    for (Entry entry : inApp) {
      if (!entry.engine.isEmpty()) {
        forSomeEngine.add(findKey(entry));
      }
    }
    if (engine != null && forSomeEngine.isEmpty()) {
      return null;
    }
    Set<String> forThisEngine = new HashSet<>();
    if (engine != null) {
      for (Entry entry : inApp) {
        if (entry.engine.equals(engine)) {
          forThisEngine.add(findKey(entry));
        }
      }
    }

    List<Entry> used = new ArrayList<>();
    for (Entry entry : inApp) {
      if (engine == null) {
        if (entry.engine.isEmpty()
            && (forSomeEngine.isEmpty() || !forSomeEngine.contains(findKey(entry)))) {
          used.add(entry);
        }
      } else if (entry.engine.isEmpty()) {
        String key = findKey(entry);
        if (forSomeEngine.contains(key) && !forThisEngine.contains(key)) {
          used.add(entry);
        }
      } else if (entry.engine.equals(engine)) {
        used.add(entry);
      }
    }

    SpannableStringBuilder builder = null;
    for (Entry entry : used) {
      if (!entry.isValid()) {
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
        String with = entry.regex ? entry.replace : Matcher.quoteReplacement(entry.replace);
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
