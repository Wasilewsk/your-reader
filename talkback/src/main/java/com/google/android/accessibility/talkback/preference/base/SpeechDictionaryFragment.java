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

package com.google.android.accessibility.talkback.preference.base;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.Bundle;
import android.text.InputType;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Toast;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.preference.Preference;
import androidx.preference.PreferenceScreen;
import com.google.android.accessibility.talkback.R;
import com.google.android.accessibility.utils.SharedPreferencesUtils;
import com.google.android.accessibility.utils.output.FailoverTextToSpeech;
import com.google.android.accessibility.utils.output.SpeechDictionary;
import com.google.android.accessibility.utils.output.SpeechDictionary.Entry;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Settings > Text-to-speech > Speech dictionary: entries that change how words and symbols are
 * spoken. Tapping an entry edits it; the edit dialog can delete it too.
 */
public class SpeechDictionaryFragment extends TalkbackBaseFragment {

  private static final String ADD_KEY = "pref_speech_dictionary_add";

  private SharedPreferences prefs;

  public SpeechDictionaryFragment() {
    super(R.xml.speech_dictionary_preferences);
  }

  @Override
  public void onStart() {
    super.onStart();
    SpeechDictionary.setDictionaryScreenShown(true);
  }

  @Override
  public void onStop() {
    SpeechDictionary.setDictionaryScreenShown(false);
    super.onStop();
  }

  @Override
  public CharSequence getTitle() {
    return getText(R.string.title_pref_speech_dictionary);
  }

  @Override
  public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
    super.onCreatePreferences(savedInstanceState, rootKey);
    prefs = SharedPreferencesUtils.getSharedPreferences(requireContext());
    rebuild();
  }

  @Override
  public void onResume() {
    super.onResume();
    rebuild();
  }

  private void rebuild() {
    PreferenceScreen screen = getPreferenceScreen();
    if (screen == null || prefs == null) {
      return;
    }
    Preference add = findPreference(ADD_KEY);
    for (int i = screen.getPreferenceCount() - 1; i >= 0; i--) {
      screen.removePreference(screen.getPreference(i));
    }

    List<Entry> entries = SpeechDictionary.read(prefs);
    // Newest entries first, and the Add button stays last.
    for (int i = entries.size() - 1; i >= 0; i--) {
      final int index = i;
      final Entry entry = entries.get(i);
      Preference preference = new Preference(requireContext());
      preference.setPersistent(false);
      preference.setIconSpaceReserved(false);
      preference.setTitle(entryTitle(entry));
      preference.setSummary(entrySummary(entry));
      preference.setOnPreferenceClickListener(
          clicked -> {
            showEntryDialog(index, entry);
            return true;
          });
      screen.addPreference(preference);
    }

    if (add == null) {
      add = new Preference(requireContext());
      add.setKey(ADD_KEY);
      add.setTitle(R.string.speech_dictionary_add);
      add.setPersistent(false);
    }
    add.setIconSpaceReserved(false);
    add.setOnPreferenceClickListener(
        clicked -> {
          showEntryDialog(-1, null);
          return true;
        });
    screen.addPreference(add);
  }

  private String entryTitle(Entry entry) {
    String find = quoteForDisplay(entry.find);
    if (entry.replace.isEmpty()) {
      return getString(R.string.speech_dictionary_not_said, find);
    }
    return find + " \u2192 " + quoteForDisplay(entry.replace);
  }

  private static String quoteForDisplay(String text) {
    return "\u201C" + text + "\u201D";
  }

  private String entrySummary(Entry entry) {
    String summary =
        getString(
            entry.regex
                ? R.string.speech_dictionary_entry_summary_regex
                : entry.wholeWord
                    ? R.string.speech_dictionary_entry_summary_words
                    : R.string.speech_dictionary_entry_summary_text);
    if (!entry.app.isEmpty()) {
      summary +=
          ", "
              + getString(
                  R.string.speech_dictionary_only_in_app,
                  appLabel(requireContext(), entry.app));
    }
    if (!entry.engine.isEmpty()) {
      summary +=
          ", "
              + getString(
                  R.string.speech_dictionary_only_with_engine,
                  FailoverTextToSpeech.getEngineDisplayName(requireContext(), entry.engine));
    }
    return summary;
  }

  private static String appLabel(Context context, String packageName) {
    if (packageName.isEmpty()) {
      return context.getString(R.string.speech_dictionary_all_apps);
    }
    try {
      PackageManager pm = context.getPackageManager();
      ApplicationInfo info = pm.getApplicationInfo(packageName, 0);
      CharSequence label = info.loadLabel(pm);
      if (label != null && label.length() > 0) {
        return label.toString();
      }
    } catch (PackageManager.NameNotFoundException e) {
      // The app is gone. Show its package name.
    }
    return packageName;
  }

  private static final class Choice {
    final String value;
    final String label;

    Choice(String value, String label) {
      this.value = value;
      this.label = label;
    }
  }

  private List<Choice> appChoices(List<Entry> entries) {
    Context context = requireContext();
    Map<String, String> labels = new LinkedHashMap<>();
    PackageManager pm = context.getPackageManager();
    Intent launcher = new Intent(Intent.ACTION_MAIN);
    launcher.addCategory(Intent.CATEGORY_LAUNCHER);
    for (ResolveInfo info : pm.queryIntentActivities(launcher, 0)) {
      String pkg = info.activityInfo.packageName;
      if (!labels.containsKey(pkg)) {
        CharSequence label = info.loadLabel(pm);
        labels.put(pkg, label == null || label.length() == 0 ? pkg : label.toString());
      }
    }
    for (Entry entry : entries) {
      if (!entry.app.isEmpty() && !labels.containsKey(entry.app)) {
        labels.put(entry.app, appLabel(context, entry.app));
      }
    }
    List<Choice> choices = new ArrayList<>();
    choices.add(new Choice("", context.getString(R.string.speech_dictionary_all_apps)));
    for (Map.Entry<String, String> item : labels.entrySet()) {
      choices.add(new Choice(item.getKey(), item.getValue()));
    }
    choices.subList(1, choices.size()).sort(
        Comparator.comparing(choice -> choice.label.toLowerCase()));
    return choices;
  }

  private List<Choice> engineChoices(List<Entry> entries, String selected) {
    Context context = requireContext();
    List<Choice> choices = new ArrayList<>();
    choices.add(new Choice("", context.getString(R.string.speech_dictionary_all_engines)));
    List<String> engines =
        FailoverTextToSpeech.getInstalledTtsEngines(context.getPackageManager());
    if (!selected.isEmpty() && !engines.contains(selected)) {
      engines.add(selected);
    }
    for (Entry entry : entries) {
      if (!entry.engine.isEmpty() && !engines.contains(entry.engine)) {
        engines.add(entry.engine);
      }
    }
    for (String engine : engines) {
      choices.add(
          new Choice(engine, FailoverTextToSpeech.getEngineDisplayName(context, engine)));
    }
    return choices;
  }

  private void choose(
      Context context,
      String title,
      String prefix,
      List<Choice> choices,
      String selected,
      Button button) {
    int checked = 0;
    for (int i = 0; i < choices.size(); i++) {
      if (choices.get(i).value.equals(selected)) {
        checked = i;
        break;
      }
    }
    String[] labels = new String[choices.size()];
    for (int i = 0; i < choices.size(); i++) {
      labels[i] = choices.get(i).label;
    }
    new AlertDialog.Builder(context)
        .setTitle(title)
        .setSingleChoiceItems(
            labels,
            checked,
            (dialog, which) -> {
              Choice choice = choices.get(which);
              button.setTag(choice.value);
              button.setText(prefix + ": " + choice.label);
              dialog.dismiss();
            })
        .setNegativeButton(android.R.string.cancel, null)
        .show();
  }

  private void showEntryDialog(int index, @Nullable Entry existing) {
    Context context = requireContext();
    int padding = Math.round(24 * context.getResources().getDisplayMetrics().density);

    LinearLayout layout = new LinearLayout(context);
    layout.setOrientation(LinearLayout.VERTICAL);
    layout.setPadding(padding, padding / 2, padding, padding / 2);

    EditText find = new EditText(context);
    find.setHint(R.string.speech_dictionary_find);
    find.setInputType(InputType.TYPE_CLASS_TEXT);
    find.setSingleLine(true);
    layout.addView(
        find,
        new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

    EditText replace = new EditText(context);
    replace.setHint(R.string.speech_dictionary_replace);
    replace.setInputType(InputType.TYPE_CLASS_TEXT);
    replace.setSingleLine(true);
    layout.addView(
        replace,
        new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

    CheckBox wholeWord = new CheckBox(context);
    wholeWord.setText(R.string.speech_dictionary_whole_word);
    layout.addView(wholeWord);

    CheckBox regex = new CheckBox(context);
    regex.setText(R.string.speech_dictionary_regex);
    layout.addView(regex);

    if (existing != null) {
      find.setText(existing.find);
      replace.setText(existing.replace);
      wholeWord.setChecked(existing.wholeWord);
      regex.setChecked(existing.regex);
    } else {
      wholeWord.setChecked(true);
    }

    regex.setOnCheckedChangeListener(
        (button, checked) -> {
          if (checked) {
            wholeWord.setChecked(false);
          }
        });
    wholeWord.setOnCheckedChangeListener(
        (button, checked) -> {
          if (checked) {
            regex.setChecked(false);
          }
        });

    List<Entry> currentEntries = SpeechDictionary.read(prefs);
    String initialApp = existing == null ? "" : existing.app;
    String initialEngine = existing == null ? "" : existing.engine;
    String appPrefix = context.getString(R.string.speech_dictionary_app);
    String enginePrefix = context.getString(R.string.speech_dictionary_engine);

    Button appButton = new Button(context);
    appButton.setTag(initialApp);
    appButton.setText(appPrefix + ": " + appLabel(context, initialApp));
    appButton.setOnClickListener(
        clicked -> {
          String selected = appButton.getTag() == null ? "" : appButton.getTag().toString();
          choose(
              context,
              appPrefix,
              appPrefix,
              appChoices(SpeechDictionary.read(prefs)),
              selected,
              appButton);
        });
    layout.addView(appButton);

    Button engineButton = new Button(context);
    engineButton.setTag(initialEngine);
    engineButton.setText(
        enginePrefix
            + ": "
            + (initialEngine.isEmpty()
                ? context.getString(R.string.speech_dictionary_all_engines)
                : FailoverTextToSpeech.getEngineDisplayName(context, initialEngine)));
    engineButton.setOnClickListener(
        clicked -> {
          String selected =
              engineButton.getTag() == null ? "" : engineButton.getTag().toString();
          choose(
              context,
              enginePrefix,
              enginePrefix,
              engineChoices(SpeechDictionary.read(prefs), selected),
              selected,
              engineButton);
        });
    layout.addView(engineButton);

    AlertDialog.Builder builder =
        new AlertDialog.Builder(context)
            .setTitle(
                existing == null
                    ? R.string.speech_dictionary_add_title
                    : R.string.speech_dictionary_edit_title)
            .setView(layout)
            .setPositiveButton(android.R.string.ok, null)
            .setNegativeButton(android.R.string.cancel, null);
    if (existing != null) {
      builder.setNeutralButton(R.string.speech_dictionary_delete, null);
    }

    AlertDialog dialog = builder.create();
    dialog.setOnShowListener(
        ignored -> {
          dialog
              .getButton(AlertDialog.BUTTON_POSITIVE)
              .setOnClickListener(
                  view -> {
                    String findText = find.getText().toString();
                    String replaceText = replace.getText().toString();
                    String app =
                        appButton.getTag() == null ? "" : appButton.getTag().toString();
                    String engine =
                        engineButton.getTag() == null ? "" : engineButton.getTag().toString();
                    Entry updated =
                        new Entry(
                            findText,
                            replaceText,
                            regex.isChecked(),
                            wholeWord.isChecked(),
                            app,
                            engine);
                    if (findText.isEmpty()) {
                      Toast.makeText(context, R.string.speech_dictionary_find_empty, Toast.LENGTH_SHORT)
                          .show();
                      return;
                    }
                    if (!updated.isValid()) {
                      Toast.makeText(context, R.string.speech_dictionary_bad_regex, Toast.LENGTH_SHORT)
                          .show();
                      return;
                    }
                    List<Entry> entries = new ArrayList<>(SpeechDictionary.read(prefs));
                    String key = SpeechDictionary.findKey(updated);
                    for (int i = 0; i < entries.size(); i++) {
                      if (i != index
                          && entries.get(i).app.equals(updated.app)
                          && entries.get(i).engine.equals(updated.engine)
                          && SpeechDictionary.findKey(entries.get(i)).equals(key)) {
                        Toast.makeText(
                                context,
                                R.string.speech_dictionary_entry_exists,
                                Toast.LENGTH_SHORT)
                            .show();
                        return;
                      }
                    }
                    if (index >= 0 && index < entries.size()) {
                      entries.set(index, updated);
                    } else {
                      entries.add(updated);
                    }
                    SpeechDictionary.write(prefs, entries);
                    dialog.dismiss();
                    rebuild();
                  });
          if (existing != null) {
            dialog
                .getButton(AlertDialog.BUTTON_NEUTRAL)
                .setOnClickListener(
                    view -> {
                      List<Entry> entries = new ArrayList<>(SpeechDictionary.read(prefs));
                      if (index >= 0 && index < entries.size()) {
                        entries.remove(index);
                      }
                      SpeechDictionary.write(prefs, entries);
                      dialog.dismiss();
                      rebuild();
                    });
          }
        });
    dialog.show();
  }
}
