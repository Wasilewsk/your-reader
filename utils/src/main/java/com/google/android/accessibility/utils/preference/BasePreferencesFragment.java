/*
 * Copyright (C) 2021 The Android Open Source Project
 * Copyright 2026 Your Reader contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.google.android.accessibility.utils.preference;

import android.app.ActionBar;
import android.content.Context;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.LinearLayout;
import androidx.fragment.app.FragmentActivity;
import androidx.preference.Preference;
import androidx.preference.PreferenceGroup;
import androidx.preference.PreferenceFragmentCompat;
import androidx.preference.PreferenceScreen;
import androidx.recyclerview.widget.RecyclerView;
import com.google.android.accessibility.utils.PreferenceSettingsUtils;
import com.google.android.accessibility.utils.R;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.checkerframework.checker.nullness.qual.Nullable;

/**
 * Fragment that holds the preference user interface controls.
 *
 * <p>Every settings screen gets a search field at the top, which filters that screen's rows by
 * title, summary and key as the user types. The field is a view above the list, not a preference,
 * so screens that rebuild their preferences keep it.
 */
public abstract class BasePreferencesFragment extends PreferenceFragmentCompat {
  private static final long SEARCH_DELAY_MS = 150;

  /** The visible state of each row before the current search changed it. */
  private final Map<Preference, Boolean> originalVisibility = new IdentityHashMap<>();

  private final Handler handler = new Handler(Looper.getMainLooper());
  private final Runnable filterRunnable = () -> applyFilter(/* announce= */ true);
  private @Nullable EditText searchField;
  private RecyclerView.Adapter<?> observedAdapter;
  private String searchQuery = "";
  private boolean applyingFilter;

  private final RecyclerView.AdapterDataObserver adapterObserver =
      new RecyclerView.AdapterDataObserver() {
        @Override
        public void onChanged() {
          scheduleReapply();
        }

        @Override
        public void onItemRangeChanged(int positionStart, int itemCount) {
          scheduleReapply();
        }

        @Override
        public void onItemRangeInserted(int positionStart, int itemCount) {
          scheduleReapply();
        }

        @Override
        public void onItemRangeRemoved(int positionStart, int itemCount) {
          scheduleReapply();
        }

        @Override
        public void onItemRangeMoved(int fromPosition, int toPosition, int itemCount) {
          scheduleReapply();
        }
      };

  /**
   * Gets the title which the fragment likes to show on app bar. The child class must implement this
   * function.
   *
   * @return The title of the fragment will show on app bar.
   */
  protected abstract CharSequence getTitle();

  /**
   * This function is used to get the sub title which the fragment likes to show on app bar. The
   * child class implements this function and will show sub title on app bar. If the child class
   * doesn't implement this function, sub title will not show anything.
   *
   * @return The sub title of the fragment.
   */
  protected abstract @Nullable CharSequence getSubTitle();

  /**
   * Gets the res id of XML to create the fragment
   *
   * @return The res id of XML.
   */
  protected abstract int getXmlResId();

  @Override
  public void onViewCreated(View view, @Nullable Bundle savedInstanceState) {
    super.onViewCreated(view, savedInstanceState);
    attachSearchField(view);
    observeAdapter();
    if (!searchQuery.trim().isEmpty()) {
      // The query is kept across a view recreation, such as returning from a subscreen.
      view.post(
          () -> {
            applyFilter(/* announce= */ false);
            if (searchField != null) {
              searchField.setSelection(searchField.getText().length());
            }
          });
    }
  }

  @Override
  public void onResume() {
    super.onResume();

    FragmentActivity activity = getActivity();
    activity.setTitle(getTitle());

    @Nullable CharSequence subTitle = getSubTitle();
    if (subTitle != null) {
      ActionBar actionBar = activity.getActionBar();
      if (actionBar != null) {
        actionBar.setSubtitle(subTitle);
      }
    }
    // Rows can be rebuilt in onResume by screens such as the dictionaries.
    if (!searchQuery.trim().isEmpty()) {
      applyFilter(/* announce= */ false);
    }
  }

  @Override
  public void onDestroyView() {
    handler.removeCallbacks(filterRunnable);
    if (observedAdapter != null) {
      try {
        observedAdapter.unregisterAdapterDataObserver(adapterObserver);
      } catch (IllegalStateException ignored) {
        // Already gone with the adapter.
      }
      observedAdapter = null;
    }
    searchField = null;
    super.onDestroyView();
  }

  @Override
  public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
    PreferenceSettingsUtils.addPreferencesFromResource(this, getXmlResId());
  }

  /** Puts input focus in the search field and shows the keyboard. */
  public void focusSearchField() {
    EditText field = searchField;
    if (field == null) {
      return;
    }
    field.requestFocus();
    field.setSelection(field.getText().length());
    InputMethodManager inputMethodManager =
        (InputMethodManager) field.getContext().getSystemService(Context.INPUT_METHOD_SERVICE);
    if (inputMethodManager != null) {
      inputMethodManager.showSoftInput(field, InputMethodManager.SHOW_IMPLICIT);
    }
  }

  private void attachSearchField(View root) {
    View listContainer = root.findViewById(android.R.id.list_container);
    if (listContainer == null || !(listContainer.getParent() instanceof LinearLayout)) {
      return;
    }
    Context context = getContext();
    if (context == null) {
      return;
    }
    LinearLayout container = (LinearLayout) listContainer.getParent();
    // If the view is created again for the same fragment, do not add a second field.
    if (searchField != null && searchField.getParent() == container) {
      return;
    }
    int padding = Math.round(16 * context.getResources().getDisplayMetrics().density);
    int smallPadding = Math.round(8 * context.getResources().getDisplayMetrics().density);
    EditText field = new EditText(context);
    field.setHint(R.string.settings_search_hint);
    field.setSingleLine(true);
    field.setInputType(
        InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
    field.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
    field.setPadding(padding, smallPadding, padding, smallPadding);
    field.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
    field.setText(searchQuery);
    field.setSelection(field.getText().length());
    LinearLayout.LayoutParams params =
        new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
    container.addView(field, 0, params);
    field.addTextChangedListener(
        new TextWatcher() {
          @Override
          public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

          @Override
          public void onTextChanged(CharSequence s, int start, int before, int count) {}

          @Override
          public void afterTextChanged(Editable s) {
            searchQuery = s == null ? "" : s.toString();
            handler.removeCallbacks(filterRunnable);
            if (searchQuery.trim().isEmpty()) {
              applyFilter(/* announce= */ false);
            } else {
              handler.postDelayed(filterRunnable, SEARCH_DELAY_MS);
            }
          }
        });
    searchField = field;
  }

  private void observeAdapter() {
    RecyclerView listView = getListView();
    RecyclerView.Adapter<?> adapter = listView == null ? null : listView.getAdapter();
    if (adapter == null || adapter == observedAdapter) {
      return;
    }
    if (observedAdapter != null) {
      try {
        observedAdapter.unregisterAdapterDataObserver(adapterObserver);
      } catch (IllegalStateException ignored) {
        // Already gone.
      }
    }
    observedAdapter = adapter;
    adapter.registerAdapterDataObserver(adapterObserver);
  }

  private void scheduleReapply() {
    if (applyingFilter) {
      return;
    }
    View view = getView();
    if (view == null) {
      return;
    }
    // Preference changes are often sent in the middle of a screen's own rebuild. Filter after it.
    view.post(
        () -> {
          if (applyingFilter || searchQuery.trim().isEmpty()) {
            return;
          }
          applyFilter(/* announce= */ false);
        });
  }

  private void applyFilter(boolean announce) {
    PreferenceScreen root = getPreferenceScreen();
    EditText field = searchField;
    if (root == null || field == null || applyingFilter) {
      return;
    }
    applyingFilter = true;
    try {
      String trimmed = searchQuery.trim();
      int count = 0;
      if (trimmed.isEmpty()) {
        restoreVisibility(root);
        originalVisibility.clear();
      } else {
        String[] split = trimmed.toLowerCase(Locale.getDefault()).split("\\s+");
        List<String> words = new ArrayList<>();
        for (String word : split) {
          if (!word.isEmpty()) {
            words.add(word);
          }
        }
        if (matches(root, words)) {
          showAll(root);
        } else {
          filterGroup(root, words);
        }
        count = countVisibleLeaves(root);
      }
      if (announce && !trimmed.isEmpty()) {
        field.announceForAccessibility(
            getString(R.string.settings_search_results, count));
      }
    } finally {
      applyingFilter = false;
    }
  }

  /** Shows each row as it was before the search, including rows hidden by its own screen. */
  private void restoreVisibility(PreferenceGroup group) {
    for (int i = 0; i < group.getPreferenceCount(); i++) {
      Preference preference = group.getPreference(i);
      Boolean original = originalVisibility.get(preference);
      if (original != null) {
        preference.setVisible(original);
      }
      if (preference instanceof PreferenceGroup) {
        restoreVisibility((PreferenceGroup) preference);
      }
    }
  }

  private void showAll(PreferenceGroup group) {
    for (int i = 0; i < group.getPreferenceCount(); i++) {
      Preference preference = group.getPreference(i);
      boolean original = originalVisible(preference);
      preference.setVisible(original);
      if (preference instanceof PreferenceGroup) {
        showAll((PreferenceGroup) preference);
      }
    }
  }

  /**
   * Hides the rows of [group] that do not match [words], and hides groups with no matching row.
   * Returns whether anything in the group is shown.
   */
  private boolean filterGroup(PreferenceGroup group, List<String> words) {
    boolean any = false;
    for (int i = 0; i < group.getPreferenceCount(); i++) {
      Preference preference = group.getPreference(i);
      boolean original = originalVisible(preference);
      if (preference instanceof PreferenceGroup) {
        PreferenceGroup childGroup = (PreferenceGroup) preference;
        if (!original) {
          preference.setVisible(false);
          continue;
        }
        if (matches(preference, words)) {
          preference.setVisible(true);
          showAll(childGroup);
          any |= hasVisibleLeaf(childGroup);
        } else {
          boolean childAny = filterGroup(childGroup, words);
          preference.setVisible(childAny);
          any |= childAny;
        }
      } else {
        boolean match = original && matches(preference, words);
        preference.setVisible(match);
        any |= match;
      }
    }
    return any;
  }

  private boolean hasVisibleLeaf(PreferenceGroup group) {
    for (int i = 0; i < group.getPreferenceCount(); i++) {
      Preference preference = group.getPreference(i);
      if (!preference.isVisible()) {
        continue;
      }
      if (preference instanceof PreferenceGroup) {
        if (hasVisibleLeaf((PreferenceGroup) preference)) {
          return true;
        }
      } else {
        return true;
      }
    }
    return false;
  }

  private int countVisibleLeaves(PreferenceGroup group) {
    int count = 0;
    for (int i = 0; i < group.getPreferenceCount(); i++) {
      Preference preference = group.getPreference(i);
      if (!preference.isVisible()) {
        continue;
      }
      if (preference instanceof PreferenceGroup) {
        count += countVisibleLeaves((PreferenceGroup) preference);
      } else {
        count++;
      }
    }
    return count;
  }

  private boolean originalVisible(Preference preference) {
    Boolean original = originalVisibility.get(preference);
    if (original == null) {
      original = preference.isVisible();
      originalVisibility.put(preference, original);
    }
    return original;
  }

  private static boolean matches(Preference preference, List<String> words) {
    StringBuilder text = new StringBuilder();
    CharSequence title = preference.getTitle();
    if (title != null) {
      text.append(title).append(' ');
    }
    CharSequence summary = preference.getSummary();
    if (summary != null) {
      text.append(summary).append(' ');
    }
    CharSequence key = preference.getKey();
    if (key != null) {
      text.append(key);
    }
    String haystack = text.toString().toLowerCase(Locale.getDefault());
    for (String word : words) {
      if (!haystack.contains(word)) {
        return false;
      }
    }
    return true;
  }
}
