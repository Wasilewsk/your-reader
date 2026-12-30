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

package com.google.android.accessibility.talkback.preference.base;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.os.Bundle;
import android.widget.Toast;
import androidx.appcompat.app.AlertDialog;
import androidx.preference.Preference;
import androidx.preference.PreferenceScreen;
import com.google.android.accessibility.talkback.R;
import com.google.android.accessibility.utils.ClipboardHistory;
import com.google.android.accessibility.utils.output.SpeechHistory;
import java.util.List;

/**
 * Settings > Text-to-speech > Speech history: the texts Your Reader spoke lately, newest first.
 * Recording pauses while this screen is shown. Each entry can be copied or shown whole.
 */
public class SpeechHistoryFragment extends TalkbackBaseFragment {

  private static final String CLEAR_KEY = "pref_speech_history_clear";
  private static final int TITLE_LENGTH = 500;

  public SpeechHistoryFragment() {
    super(R.xml.speech_history_preferences);
  }

  @Override
  public CharSequence getTitle() {
    return getText(R.string.title_pref_speech_history);
  }

  @Override
  public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
    super.onCreatePreferences(savedInstanceState, rootKey);
    rebuild();
  }

  @Override
  public void onResume() {
    super.onResume();
    SpeechHistory.setPaused(true);
    rebuild();
  }

  @Override
  public void onPause() {
    SpeechHistory.setPaused(false);
    super.onPause();
  }

  private void rebuild() {
    PreferenceScreen screen = getPreferenceScreen();
    if (screen == null) {
      return;
    }
    for (int i = screen.getPreferenceCount() - 1; i >= 0; i--) {
      screen.removePreference(screen.getPreference(i));
    }

    List<String> entries = SpeechHistory.entries();
    if (entries.isEmpty()) {
      Preference empty = new Preference(requireContext());
      empty.setPersistent(false);
      empty.setSelectable(false);
      empty.setIconSpaceReserved(false);
      empty.setTitle(R.string.speech_history_empty);
      screen.addPreference(empty);
      return;
    }

    for (String text : entries) {
      boolean shortened = text.length() > TITLE_LENGTH;
      String title = shortened ? text.substring(0, TITLE_LENGTH) + "\u2026" : text;
      Preference row = new Preference(requireContext());
      row.setPersistent(false);
      row.setIconSpaceReserved(false);
      row.setTitle(title);
      row.setOnPreferenceClickListener(
          clicked -> {
            showEntry(text);
            return true;
          });
      screen.addPreference(row);
    }

    Preference clear = new Preference(requireContext());
    clear.setKey(CLEAR_KEY);
    clear.setPersistent(false);
    clear.setIconSpaceReserved(false);
    clear.setTitle(R.string.speech_history_clear);
    clear.setOnPreferenceClickListener(
        clicked -> {
          confirmClear(entries.size());
          return true;
        });
    screen.addPreference(clear);
  }

  private void showEntry(String text) {
    new AlertDialog.Builder(requireContext())
        .setTitle(R.string.title_pref_speech_history)
        .setMessage(text)
        .setPositiveButton(
            R.string.speech_history_copy,
            (dialog, which) -> copy(requireContext(), text))
        .setNegativeButton(android.R.string.cancel, null)
        .show();
  }

  private void confirmClear(int count) {
    new AlertDialog.Builder(requireContext())
        .setTitle(R.string.speech_history_clear_title)
        .setMessage(getString(R.string.speech_history_clear_message, count))
        .setPositiveButton(
            R.string.speech_history_clear,
            (dialog, which) -> {
              SpeechHistory.clear();
              rebuild();
            })
        .setNegativeButton(android.R.string.cancel, null)
        .show();
  }

  private static void copy(Context context, String text) {
    ClipboardManager clipboard =
        (ClipboardManager) context.getSystemService(Context.CLIPBOARD_SERVICE);
    if (clipboard != null) {
      clipboard.setPrimaryClip(ClipData.newPlainText(context.getString(R.string.title_pref_speech_history), text));
      ClipboardHistory.record(context, text);
    }
    Toast.makeText(context, R.string.speech_history_copied, Toast.LENGTH_SHORT).show();
  }
}
