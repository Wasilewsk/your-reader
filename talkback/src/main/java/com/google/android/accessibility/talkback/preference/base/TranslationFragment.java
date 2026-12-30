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

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.widget.FrameLayout;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.preference.Preference;
import androidx.preference.PreferenceScreen;
import com.google.android.accessibility.material.preference.AccessibilitySuitePreference;
import com.google.android.accessibility.material.preference.AccessibilitySuiteSwitchPreference;
import com.google.android.accessibility.talkback.R;
import com.google.android.accessibility.talkback.actor.gemini.AiService;
import com.google.android.accessibility.talkback.actor.translation.TranslationService;
import com.google.android.accessibility.talkback.actor.translation.TranslationSettings;
import com.google.android.accessibility.utils.SharedPreferencesUtils;
import com.google.android.accessibility.utils.widget.KeyboardSafeEditText;
import java.util.ArrayList;
import java.util.List;

/** Settings > Translation: free translation services with the user's own API key. */
public class TranslationFragment extends TalkbackBaseFragment {

  private static final String KEY_SERVICE = "translation_service";
  private static final String KEY_SOURCE = "translation_source";
  private static final String KEY_TARGET = "translation_target";
  private static final String KEY_SAY_SOURCE = "translation_say_source";
  private static final String KEY_COPY = "translation_copy";
  private static final String KEY_TARGET_VOICE = "translation_target_voice";
  private static final String KEY_DEEPL = "translation_deepl_key";
  private static final String KEY_LIBRE_ADDRESS = "translation_libretranslate_address";
  private static final String KEY_LIBRE_KEY = "translation_libretranslate_key";

  private static final String DEEPL_KEY_URL = "https://www.deepl.com/your-account/keys";

  private SharedPreferences prefs;

  public TranslationFragment() {
    super(R.xml.translation_preferences);
  }

  @Override
  public CharSequence getTitle() {
    return getText(R.string.title_pref_translation);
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
    for (int i = screen.getPreferenceCount() - 1; i >= 0; i--) {
      screen.removePreference(screen.getPreference(i));
    }

    TranslationService service = TranslationSettings.service(prefs);

    screen.addPreference(
        row(
            getString(R.string.title_pref_translation_service),
            getString(service.getLabel()),
            clicked -> chooseService()));
    screen.addPreference(
        row(
            getString(R.string.title_pref_translation_source),
            sourceLabel(),
            clicked -> chooseLanguage(true)));
    screen.addPreference(
        row(
            getString(R.string.title_pref_translation_target),
            TranslationSettings.languageName(TranslationSettings.target(prefs)),
            clicked -> chooseLanguage(false)));

    if (service == TranslationService.ON_DEVICE) {
      screen.addPreference(
          note(getString(R.string.translation_on_device_note)));
    } else if (service == TranslationService.AI) {
      screen.addPreference(note(getString(R.string.translation_ai_note)));
    } else if (service == TranslationService.DEEPL) {
      screen.addPreference(
          row(
              getString(R.string.translation_deepl_key),
              TranslationSettings.deeplKey(prefs).isEmpty()
                  ? getString(R.string.translation_key_not_set)
                  : getString(R.string.translation_key_set),
              clicked ->
                  askKey(
                      DEEPL_KEY_URL,
                      TranslationSettings.deeplKey(prefs),
                      TranslationSettings::setDeeplKey)));
    } else if (service == TranslationService.LIBRETRANSLATE) {
      screen.addPreference(
          row(
              getString(R.string.translation_libretranslate_address),
              TranslationSettings.libretranslateAddress(prefs),
              clicked ->
                  askText(
                      getString(R.string.translation_libretranslate_address),
                      TranslationSettings.libretranslateAddress(prefs),
                      InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI,
                      (ignoredPrefs, value) -> {
                        if (!value.isEmpty() && !AiService.INSTANCE.isValidAddress(value)) {
                          showToast(getString(R.string.translation_address_invalid));
                        } else {
                          TranslationSettings.setLibretranslateAddress(prefs, value);
                          rebuild();
                        }
                      })));
      screen.addPreference(
          row(
              getString(R.string.translation_libretranslate_key),
              TranslationSettings.libretranslateKey(prefs).isEmpty()
                  ? getString(R.string.translation_key_not_set)
                  : getString(R.string.translation_key_set),
              clicked ->
                  askKey(
                      "https://portal.libretranslate.com",
                      TranslationSettings.libretranslateKey(prefs),
                      TranslationSettings::setLibretranslateKey)));
    }

    screen.addPreference(
        switchRow(
            KEY_SAY_SOURCE,
            getString(R.string.title_pref_translation_say_source),
            TranslationSettings.saySource(prefs),
            TranslationSettings::setSaySource));
    screen.addPreference(
        switchRow(
            KEY_COPY,
            getString(R.string.title_pref_translation_copy),
            TranslationSettings.copy(prefs),
            TranslationSettings::setCopy));
    screen.addPreference(
        switchRow(
            KEY_TARGET_VOICE,
            getString(R.string.title_pref_translation_target_voice),
            TranslationSettings.targetVoice(prefs),
            TranslationSettings::setTargetVoice));
  }

  private String sourceLabel() {
    String source = TranslationSettings.source(prefs);
    return source.equals(TranslationSettings.DETECT)
        ? getString(R.string.translation_detect_language)
        : TranslationSettings.languageName(source);
  }

  private interface Click {
    void run(Preference preference);
  }

  private interface BooleanSetter {
    void set(SharedPreferences prefs, boolean value);
  }

  private interface StringSetter {
    void set(SharedPreferences prefs, String value);
  }

  private Preference row(String title, String summary, Click click) {
    AccessibilitySuitePreference preference = new AccessibilitySuitePreference(requireContext());
    preference.setPersistent(false);
    preference.setIconSpaceReserved(false);
    preference.setTitle(title);
    preference.setSummary(summary);
    preference.setOnPreferenceClickListener(
        p -> {
          click.run(p);
          return true;
        });
    return preference;
  }

  private Preference note(String text) {
    Preference preference = new Preference(requireContext());
    preference.setPersistent(false);
    preference.setSelectable(false);
    preference.setIconSpaceReserved(false);
    preference.setSummary(text);
    return preference;
  }

  private Preference switchRow(
      String key, String title, boolean checked, BooleanSetter setter) {
    AccessibilitySuiteSwitchPreference preference =
        new AccessibilitySuiteSwitchPreference(requireContext());
    preference.setKey(key);
    preference.setTitle(title);
    preference.setIconSpaceReserved(false);
    preference.setChecked(checked);
    preference.setPersistent(false);
    preference.setOnPreferenceChangeListener(
        (p, newValue) -> {
          boolean value = Boolean.TRUE.equals(newValue);
          setter.set(prefs, value);
          return true;
        });
    return preference;
  }

  private void chooseService() {
    TranslationService[] services = TranslationService.values();
    String[] labels = new String[services.length];
    int checked = 0;
    TranslationService current = TranslationSettings.service(prefs);
    for (int i = 0; i < services.length; i++) {
      labels[i] = getString(services[i].getLabel());
      if (services[i] == current) {
        checked = i;
      }
    }
    new AlertDialog.Builder(requireContext())
        .setTitle(R.string.title_pref_translation_service)
        .setSingleChoiceItems(
            labels,
            checked,
            (dialog, which) -> {
              TranslationSettings.setService(prefs, services[which]);
              dialog.dismiss();
              rebuild();
            })
        .setNegativeButton(android.R.string.cancel, null)
        .show();
  }

  private void chooseLanguage(boolean source) {
    List<String> codes = new ArrayList<>();
    List<String> labels = new ArrayList<>();
    if (source) {
      codes.add(TranslationSettings.DETECT);
      labels.add(getString(R.string.translation_detect_language));
    }
    for (String code : TranslationSettings.getLANGUAGES()) {
      codes.add(code);
      labels.add(TranslationSettings.languageName(code));
    }
    String current =
        source ? TranslationSettings.source(prefs) : TranslationSettings.target(prefs);
    int checked = Math.max(0, codes.indexOf(current));
    new AlertDialog.Builder(requireContext())
        .setTitle(
            source
                ? R.string.title_pref_translation_source
                : R.string.title_pref_translation_target)
        .setSingleChoiceItems(
            labels.toArray(new String[0]),
            checked,
            (dialog, which) -> {
              String code = codes.get(which);
              if (source) {
                TranslationSettings.setSource(prefs, code);
              } else {
                TranslationSettings.setTarget(prefs, code);
              }
              dialog.dismiss();
              rebuild();
            })
        .setNegativeButton(android.R.string.cancel, null)
        .show();
  }

  private void askKey(String keyUrl, String current, StringSetter setter) {
    askText(
        getString(R.string.translation_api_key),
        current,
        InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD,
        (ignoredPrefs, value) -> {
          setter.set(prefs, value);
          rebuild();
        },
        keyUrl);
  }

  private void askText(String title, String current, int inputType, StringSetter setter) {
    askText(title, current, inputType, setter, null);
  }

  private void askText(
      String title,
      String current,
      int inputType,
      StringSetter setter,
      @Nullable String keyUrl) {
    Context context = requireContext();
    KeyboardSafeEditText field = new KeyboardSafeEditText(context);
    field.setInputType(inputType);
    field.setSingleLine(true);
    field.setText(current);
    int padding = Math.round(24 * context.getResources().getDisplayMetrics().density);
    FrameLayout container = new FrameLayout(context);
    container.setPadding(padding, 0, padding, 0);
    container.addView(field);
    AlertDialog.Builder builder =
        new AlertDialog.Builder(context)
            .setTitle(title)
            .setView(container)
            .setPositiveButton(
                R.string.translation_save,
                (dialog, which) -> setter.set(prefs, field.getText().toString().trim()))
            .setNegativeButton(android.R.string.cancel, null);
    if (keyUrl != null) {
      builder.setNeutralButton(
          R.string.translation_get_key,
          (dialog, which) -> {
            try {
              startActivity(
                  new Intent(Intent.ACTION_VIEW, Uri.parse(keyUrl))
                      .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            } catch (ActivityNotFoundException e) {
              // No browser.
            }
          });
    }
    builder.show();
    field.requestFocus();
  }

  private void showToast(String message) {
    android.widget.Toast.makeText(requireContext(), message, android.widget.Toast.LENGTH_LONG).show();
  }
}
