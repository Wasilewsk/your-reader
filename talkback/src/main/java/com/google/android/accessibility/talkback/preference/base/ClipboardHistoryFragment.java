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

import android.content.Context;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Toast;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.preference.Preference;
import androidx.preference.PreferenceScreen;
import androidx.preference.PreferenceViewHolder;
import com.google.android.accessibility.talkback.R;
import com.google.android.accessibility.utils.ClipboardHistory;
import java.util.List;

/**
 * Clipboard history: texts copied with Your Reader, newest first. Tapping an entry copies it;
 * touching and holding an entry deletes it. The current clipboard can be saved while this screen
 * has focus.
 */
public class ClipboardHistoryFragment extends TalkbackBaseFragment {

  private static final int TITLE_LENGTH = 500;

  public ClipboardHistoryFragment() {
    super(R.xml.clipboard_history_preferences);
  }

  @Override
  public CharSequence getTitle() {
    return getText(R.string.title_pref_clipboard_history);
  }

  @Override
  public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
    super.onCreatePreferences(savedInstanceState, rootKey);
    rebuild();
  }

  @Override
  public void onResume() {
    super.onResume();
    rebuild();
  }

  private void rebuild() {
    PreferenceScreen screen = getPreferenceScreen();
    if (screen == null) {
      return;
    }
    for (int i = screen.getPreferenceCount() - 1; i >= 0; i--) {
      screen.removePreference(screen.getPreference(i));
    }

    Context context = requireContext();
    List<String> entries = ClipboardHistory.entries(context);
    if (entries.isEmpty()) {
      Preference empty = new Preference(context);
      empty.setPersistent(false);
      empty.setSelectable(false);
      empty.setIconSpaceReserved(false);
      empty.setTitle(R.string.clipboard_history_empty);
      screen.addPreference(empty);
    } else {
      for (int i = 0; i < entries.size(); i++) {
        final int index = i;
        final String text = entries.get(i);
        Preference row = new EntryPreference(context, index, text);
        screen.addPreference(row);
      }
    }

    Preference save = new Preference(context);
    save.setKey("pref_clipboard_history_save_current");
    save.setPersistent(false);
    save.setIconSpaceReserved(false);
    save.setTitle(R.string.clipboard_history_save_current);
    save.setSummary(R.string.clipboard_history_save_current_summary);
    save.setOnPreferenceClickListener(
        clicked -> {
          boolean saved = ClipboardHistory.saveCurrentClipboard(context);
          Toast.makeText(
                  context,
                  saved
                      ? R.string.clipboard_history_saved_current
                      : R.string.clipboard_history_clipboard_empty,
                  Toast.LENGTH_SHORT)
              .show();
          if (saved) {
            rebuild();
          }
          return true;
        });
    screen.addPreference(save);

    int max = ClipboardHistory.maxEntries(context);
    Preference limit = new Preference(context);
    limit.setKey("pref_clipboard_history_max");
    limit.setPersistent(false);
    limit.setIconSpaceReserved(false);
    limit.setTitle(R.string.clipboard_history_max_title);
    limit.setSummary(getString(R.string.clipboard_history_max_summary, max));
    limit.setOnPreferenceClickListener(
        clicked -> {
          showMaxDialog(context);
          return true;
        });
    screen.addPreference(limit);

    if (!entries.isEmpty()) {
      Preference clear = new Preference(context);
      clear.setKey("pref_clipboard_history_clear");
      clear.setPersistent(false);
      clear.setIconSpaceReserved(false);
      clear.setTitle(R.string.clipboard_history_clear);
      clear.setOnPreferenceClickListener(
          clicked -> {
            confirmClear(context, entries.size());
            return true;
          });
      screen.addPreference(clear);
    }
  }

  private class EntryPreference extends Preference {
    private final int index;
    private final String text;

    EntryPreference(Context context, int index, String text) {
      super(context);
      this.index = index;
      this.text = text;
      setPersistent(false);
      setIconSpaceReserved(false);
      boolean shortened = text.length() > TITLE_LENGTH;
      setTitle(shortened ? text.substring(0, TITLE_LENGTH) + "\u2026" : text);
      setSummary(R.string.clipboard_history_entry_summary);
      setOnPreferenceClickListener(
          clicked -> {
            if (ClipboardHistory.copy(requireContext(), text)) {
              Toast.makeText(requireContext(), R.string.clipboard_history_copied, Toast.LENGTH_SHORT)
                  .show();
              rebuild();
            }
            return true;
          });
    }

    @Override
    public void onBindViewHolder(PreferenceViewHolder holder) {
      super.onBindViewHolder(holder);
      holder.itemView.setLongClickable(true);
      holder.itemView.setOnLongClickListener(
          v -> {
            confirmDelete(index, text);
            return true;
          });
    }
  }

  private void confirmDelete(int index, String text) {
    Context context = requireContext();
    new AlertDialog.Builder(context)
        .setTitle(R.string.clipboard_history_delete_title)
        .setMessage(text)
        .setPositiveButton(
            R.string.clipboard_history_delete,
            (dialog, which) -> {
              ClipboardHistory.removeAt(context, index);
              rebuild();
            })
        .setNegativeButton(android.R.string.cancel, null)
        .show();
  }

  private void showMaxDialog(Context context) {
    int padding = Math.round(24 * context.getResources().getDisplayMetrics().density);
    EditText field = new EditText(context);
    field.setInputType(InputType.TYPE_CLASS_NUMBER);
    field.setSingleLine(true);
    field.setText(String.valueOf(ClipboardHistory.maxEntries(context)));
    field.setHint(R.string.clipboard_history_max_hint);
    LinearLayout layout = new LinearLayout(context);
    layout.setOrientation(LinearLayout.VERTICAL);
    layout.setPadding(padding, padding / 2, padding, padding / 2);
    layout.addView(field);
    AlertDialog.Builder builder =
        new AlertDialog.Builder(context)
            .setTitle(R.string.clipboard_history_max_title)
            .setView(layout)
            .setPositiveButton(android.R.string.ok, null)
            .setNegativeButton(android.R.string.cancel, null);
    AlertDialog dialog = builder.create();
    dialog.setOnShowListener(
        ignored ->
            dialog
                .getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(
                    view -> {
                      int value;
                      try {
                        value = Integer.parseInt(field.getText().toString().trim());
                      } catch (NumberFormatException e) {
                        Toast.makeText(
                                context, R.string.clipboard_history_max_invalid, Toast.LENGTH_SHORT)
                            .show();
                        return;
                      }
                      if (value < 1 || value > ClipboardHistory.MAX_ALLOWED) {
                        Toast.makeText(
                                context, R.string.clipboard_history_max_invalid, Toast.LENGTH_SHORT)
                            .show();
                        return;
                      }
                      ClipboardHistory.setMaxEntries(context, value);
                      dialog.dismiss();
                      rebuild();
                    }));
    dialog.show();
    field.requestFocus();
  }

  private void confirmClear(Context context, int count) {
    new AlertDialog.Builder(context)
        .setTitle(R.string.clipboard_history_clear_title)
        .setMessage(getString(R.string.clipboard_history_clear_message, count))
        .setPositiveButton(
            R.string.clipboard_history_clear,
            (dialog, which) -> {
              ClipboardHistory.clear(context);
              rebuild();
            })
        .setNegativeButton(android.R.string.cancel, null)
        .show();
  }
}
