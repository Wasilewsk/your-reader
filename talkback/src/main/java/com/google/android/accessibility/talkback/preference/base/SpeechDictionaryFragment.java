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
import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.view.ViewGroup;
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
import com.google.android.accessibility.utils.output.SpeechDictionary;
import com.google.android.accessibility.utils.output.SpeechDictionary.Entry;
import java.util.ArrayList;
import java.util.List;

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
    if (entry.regex) {
      return getString(R.string.speech_dictionary_entry_summary_regex);
    }
    return getString(
        entry.wholeWord
            ? R.string.speech_dictionary_entry_summary_words
            : R.string.speech_dictionary_entry_summary_text);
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
                    Entry updated =
                        new Entry(
                            findText, replaceText, regex.isChecked(), wholeWord.isChecked());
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
