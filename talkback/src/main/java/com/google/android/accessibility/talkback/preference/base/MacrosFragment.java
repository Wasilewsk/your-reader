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
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.Bundle;
import android.text.InputType;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.Toast;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.preference.Preference;
import androidx.preference.PreferenceScreen;
import com.google.android.accessibility.material.preference.AccessibilitySuitePreference;
import com.google.android.accessibility.talkback.R;
import com.google.android.accessibility.talkback.actor.macros.MacroRunner;
import com.google.android.accessibility.talkback.actor.macros.Macros;
import com.google.android.accessibility.utils.widget.KeyboardSafeEditText;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * Settings > Macros: add, edit, reorder, run and delete macros. Each macro is a named list of steps
 * that runs in order. Tapping a macro opens its steps; tapping a step opens actions to edit it,
 * move it up or down, or delete it.
 */
public class MacrosFragment extends TalkbackBaseFragment {
  private static final String KEY_STATE_MACRO = "macro_editor_current";

  private @Nullable String currentMacroId;

  public MacrosFragment() {
    super(R.xml.macros_preferences);
  }

  @Override
  public CharSequence getTitle() {
    return getText(R.string.title_pref_macros);
  }

  @Override
  public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
    super.onCreatePreferences(savedInstanceState, rootKey);
    if (savedInstanceState != null) {
      currentMacroId = savedInstanceState.getString(KEY_STATE_MACRO);
    }
    rebuild();
  }

  @Override
  public void onSaveInstanceState(Bundle outState) {
    super.onSaveInstanceState(outState);
    if (currentMacroId != null) {
      outState.putString(KEY_STATE_MACRO, currentMacroId);
    }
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
    List<Macros.Macro> macros = new ArrayList<>(Macros.read(context));

    if (currentMacroId == null) {
      buildList(screen, context, macros);
      return;
    }
    Macros.Macro macro = findMacro(macros, currentMacroId);
    if (macro == null) {
      currentMacroId = null;
      buildList(screen, context, macros);
      return;
    }
    buildDetail(screen, context, macros, macro);
  }

  private void buildList(PreferenceScreen screen, Context context, List<Macros.Macro> macros) {
    screen.addPreference(
        row(
            context,
            getString(R.string.macro_add),
            null,
            clicked -> showNameDialog(context, getString(R.string.macro_add_title), "", name -> {
              Macros.Macro macro = Macros.newMacro(name);
              List<Macros.Macro> updated = new ArrayList<>(macros);
              updated.add(macro);
              Macros.write(context, updated);
              currentMacroId = macro.getId();
              rebuild();
            })));
    if (MacroRunner.isRunning()) {
      screen.addPreference(
          row(
              context,
              getString(R.string.macro_stop_running),
              null,
              clicked -> stopRunning(context)));
    }
    if (macros.isEmpty()) {
      screen.addPreference(note(context, getString(R.string.macro_list_empty)));
      return;
    }
    for (Macros.Macro macro : macros) {
      screen.addPreference(
          row(
              context,
              macro.getName(),
              getString(R.string.macro_summary_steps, macro.getSteps().size()),
              clicked -> {
                currentMacroId = macro.getId();
                rebuild();
              }));
    }
  }

  private void buildDetail(
      PreferenceScreen screen,
      Context context,
      List<Macros.Macro> all,
      Macros.Macro macro) {
    screen.addPreference(
        row(
            context,
            getString(R.string.macro_back),
            null,
            clicked -> {
              currentMacroId = null;
              rebuild();
            }));
    screen.addPreference(
        row(
            context,
            getString(R.string.macro_run_now),
            macro.getName(),
            clicked -> {
              MacroRunner.run(context, macro.getId());
              rebuild();
            }));
    screen.addPreference(
        row(
            context,
            getString(R.string.macro_stop_running),
            null,
            clicked -> stopRunning(context)));
    screen.addPreference(
        row(
            context,
            getString(R.string.macro_rename),
            macro.getName(),
            clicked ->
                showNameDialog(
                    context,
                    getString(R.string.macro_rename_title),
                    macro.getName(),
                    name -> {
                      List<Macros.Macro> updated = new ArrayList<>(all);
                      replaceMacro(updated, new Macros.Macro(macro.getId(), name, macro.getSteps()));
                      Macros.write(context, updated);
                      rebuild();
                    })));
    screen.addPreference(
        row(
            context,
            getString(R.string.macro_delete),
            null,
            clicked ->
                new AlertDialog.Builder(context)
                    .setTitle(R.string.macro_delete_title)
                    .setMessage(getString(R.string.macro_delete_message, macro.getName()))
                    .setPositiveButton(
                        R.string.macro_delete_confirm,
                        (dialog, which) -> {
                          List<Macros.Macro> updated = new ArrayList<>(all);
                          removeMacro(updated, macro.getId());
                          Macros.write(context, updated);
                          currentMacroId = null;
                          rebuild();
                        })
                    .setNegativeButton(android.R.string.cancel, null)
                    .show()));
    screen.addPreference(
        row(
            context,
            getString(R.string.macro_add_step),
            null,
            clicked -> chooseStepType(context, step -> {
              List<Macros.Macro> updated = new ArrayList<>(all);
              List<Macros.MacroStep> steps = new ArrayList<>(macro.getSteps());
              steps.add(step);
              replaceMacro(updated, new Macros.Macro(macro.getId(), macro.getName(), steps));
              Macros.write(context, updated);
              rebuild();
            })));

    List<Macros.MacroStep> steps = macro.getSteps();
    if (steps.isEmpty()) {
      screen.addPreference(note(context, getString(R.string.macro_steps_empty)));
      return;
    }
    for (int i = 0; i < steps.size(); i++) {
      final int index = i;
      final Macros.MacroStep step = steps.get(i);
      screen.addPreference(
          row(
              context,
              getString(R.string.macro_step_title, i + 1, Macros.describe(context, step)),
              getString(R.string.macro_step_summary),
              clicked -> showStepActions(context, all, macro, index)));
    }
  }

  private void stopRunning(Context context) {
    if (MacroRunner.isRunning()) {
      MacroRunner.stop();
      Toast.makeText(context, R.string.macro_stopped, Toast.LENGTH_SHORT).show();
    } else {
      Toast.makeText(context, R.string.macro_not_running, Toast.LENGTH_SHORT).show();
    }
    rebuild();
  }

  private void showStepActions(
      Context context,
      List<Macros.Macro> all,
      Macros.Macro macro,
      int index) {
    List<Macros.MacroStep> steps = macro.getSteps();
    if (index < 0 || index >= steps.size()) {
      return;
    }
    String[] actions =
        new String[] {
          getString(R.string.macro_step_edit),
          getString(R.string.macro_step_move_up),
          getString(R.string.macro_step_move_down),
          getString(R.string.macro_step_delete),
        };
    new AlertDialog.Builder(context)
        .setTitle(R.string.macro_step_actions_title)
        .setItems(
            actions,
            (dialog, which) -> {
              if (which == 0) {
                editStep(
                    context,
                    steps.get(index),
                    updatedStep -> {
                      List<Macros.MacroStep> updatedSteps = new ArrayList<>(steps);
                      updatedSteps.set(index, updatedStep);
                      List<Macros.Macro> updatedMacros = new ArrayList<>(all);
                      replaceMacro(
                          updatedMacros,
                          new Macros.Macro(macro.getId(), macro.getName(), updatedSteps));
                      Macros.write(context, updatedMacros);
                      rebuild();
                    });
              } else if (which == 1) {
                if (index > 0) {
                  List<Macros.MacroStep> updatedSteps = new ArrayList<>(steps);
                  Collections.swap(updatedSteps, index, index - 1);
                  saveSteps(context, all, macro, updatedSteps);
                }
              } else if (which == 2) {
                if (index < steps.size() - 1) {
                  List<Macros.MacroStep> updatedSteps = new ArrayList<>(steps);
                  Collections.swap(updatedSteps, index, index + 1);
                  saveSteps(context, all, macro, updatedSteps);
                }
              } else if (which == 3) {
                List<Macros.MacroStep> updatedSteps = new ArrayList<>(steps);
                updatedSteps.remove(index);
                saveSteps(context, all, macro, updatedSteps);
              }
            })
        .setNegativeButton(android.R.string.cancel, null)
        .show();
  }

  private void saveSteps(
      Context context,
      List<Macros.Macro> all,
      Macros.Macro macro,
      List<Macros.MacroStep> steps) {
    List<Macros.Macro> updatedMacros = new ArrayList<>(all);
    replaceMacro(updatedMacros, new Macros.Macro(macro.getId(), macro.getName(), steps));
    Macros.write(context, updatedMacros);
    rebuild();
  }

  private void chooseStepType(Context context, StepCallback callback) {
    Macros.StepType[] types = Macros.StepType.values();
    String[] labels = new String[types.length];
    for (int i = 0; i < types.length; i++) {
      labels[i] = stepTypeLabel(context, types[i]);
    }
    new AlertDialog.Builder(context)
        .setTitle(R.string.macro_add_step)
        .setItems(
            labels,
            (dialog, which) -> createStep(context, types[which], callback))
        .setNegativeButton(android.R.string.cancel, null)
        .show();
  }

  private void editStep(Context context, Macros.MacroStep step, StepCallback callback) {
    switch (step.getType()) {
      case WAIT:
      case VIBRATE:
        showStepNumberDialog(context, step, callback);
        return;
      case TAP_ITEM:
        showTapDialog(context, step, callback);
        return;
      case TYPE_TEXT:
        showTypeDialog(context, step, callback);
        return;
      case OPEN_APP:
        showAppChooser(context, callback);
        return;
      case SYSTEM_COMMAND:
        showCommandChooser(context, callback);
        return;
      case SPEAK:
      case COPY_TEXT:
      case SHOW_MESSAGE:
        showTextContentDialog(context, step, callback);
        return;
    }
  }

  private void createStep(Context context, Macros.StepType type, StepCallback callback) {
    switch (type) {
      case WAIT:
        askNumber(
            context,
            stepTypeLabel(context, type),
            getString(R.string.macro_wait_hint),
            "500",
            1,
            Macros.MAX_WAIT_MS,
            value ->
                callback.onStep(
                    new Macros.MacroStep(type, value, "", "", false, false)));
        return;
      case TAP_ITEM:
        showTapDialog(
            context,
            new Macros.MacroStep(
                type, Macros.DEFAULT_TAP_TIMEOUT_MS, "", "", false, false),
            callback);
        return;
      case TYPE_TEXT:
        showTypeDialog(
            context,
            new Macros.MacroStep(type, 0L, "", "", false, false),
            callback);
        return;
      case OPEN_APP:
        showAppChooser(context, callback);
        return;
      case SYSTEM_COMMAND:
        showCommandChooser(context, callback);
        return;
      case SPEAK:
      case COPY_TEXT:
      case SHOW_MESSAGE:
        showTextContentDialog(
            context,
            new Macros.MacroStep(type, 0L, "", "", false, false),
            callback);
        return;
      case VIBRATE:
        askNumber(
            context,
            stepTypeLabel(context, type),
            getString(R.string.macro_vibrate_hint),
            "300",
            1,
            5000,
            value ->
                callback.onStep(
                    new Macros.MacroStep(type, value, "", "", false, false)));
    }
  }

  private void showStepNumberDialog(
      Context context, Macros.MacroStep step, StepCallback callback) {
    boolean isWait = step.getType() == Macros.StepType.WAIT;
    long max = isWait ? Macros.MAX_WAIT_MS : 5000L;
    long initial = step.getNumber() > 0 ? step.getNumber() : (isWait ? 500L : 300L);
    askNumber(
        context,
        stepTypeLabel(context, step.getType()),
        getString(isWait ? R.string.macro_wait_hint : R.string.macro_vibrate_hint),
        String.valueOf(initial),
        1,
        max,
        value ->
            callback.onStep(
                new Macros.MacroStep(
                    step.getType(), value, "", "", false, false)));
  }

  private void showTapDialog(
      Context context, Macros.MacroStep step, StepCallback callback) {
    KeyboardSafeEditText labelField = createField(context, step.getText(), false);
    labelField.setHint(R.string.macro_label_hint);
    labelField.setContentDescription(getString(R.string.macro_label_hint));
    KeyboardSafeEditText timeoutField =
        createField(
            context,
            String.valueOf(
                step.getNumber() > 0 ? step.getNumber() : Macros.DEFAULT_TAP_TIMEOUT_MS),
            false);
    timeoutField.setInputType(InputType.TYPE_CLASS_NUMBER);
    timeoutField.setHint(R.string.macro_timeout_hint);
    timeoutField.setContentDescription(getString(R.string.macro_timeout_hint));
    CheckBox exact = new CheckBox(context);
    exact.setText(R.string.macro_exact_match);
    exact.setChecked(step.getFlag());
    CheckBox longTouch = new CheckBox(context);
    longTouch.setText(R.string.macro_long_touch);
    longTouch.setChecked(step.getFlag2());
    LinearLayout layout = verticalContainer(context);
    layout.addView(labelField);
    layout.addView(timeoutField);
    layout.addView(exact);
    layout.addView(longTouch);
    AlertDialog dialog =
        new AlertDialog.Builder(context)
            .setTitle(stepTypeLabel(context, step.getType()))
            .setView(layout)
            .setPositiveButton(R.string.macro_save, null)
            .setNegativeButton(android.R.string.cancel, null)
            .create();
    dialog.setOnShowListener(
        ignored ->
            dialog
                .getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(
                    view -> {
                      String label = labelField.getText().toString().trim();
                      if (label.isEmpty()) {
                        Toast.makeText(context, R.string.macro_error_no_label, Toast.LENGTH_SHORT)
                            .show();
                        return;
                      }
                      Long timeout = parseNumber(timeoutField.getText().toString());
                      if (timeout == null
                          || timeout < 1
                          || timeout > Macros.MAX_TAP_TIMEOUT_MS) {
                        showInvalidNumber(
                            context, 1, Macros.MAX_TAP_TIMEOUT_MS);
                        return;
                      }
                      dialog.dismiss();
                      callback.onStep(
                          new Macros.MacroStep(
                              Macros.StepType.TAP_ITEM,
                              timeout,
                              label,
                              "",
                              exact.isChecked(),
                              longTouch.isChecked()));
                    }));
    dialog.show();
    labelField.requestFocus();
  }

  private void showTypeDialog(
      Context context, Macros.MacroStep step, StepCallback callback) {
    KeyboardSafeEditText field = createField(context, step.getText(), true);
    field.setHint(R.string.macro_text_hint);
    field.setContentDescription(getString(R.string.macro_text_hint));
    CheckBox append = new CheckBox(context);
    append.setText(R.string.macro_append_text);
    append.setChecked(step.getFlag());
    LinearLayout layout = verticalContainer(context);
    layout.addView(field);
    layout.addView(append);
    AlertDialog dialog =
        new AlertDialog.Builder(context)
            .setTitle(stepTypeLabel(context, step.getType()))
            .setView(layout)
            .setPositiveButton(R.string.macro_save, null)
            .setNegativeButton(android.R.string.cancel, null)
            .create();
    dialog.setOnShowListener(
        ignored ->
            dialog
                .getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(
                    view -> {
                      String text = field.getText().toString();
                      if (text.isEmpty()) {
                        Toast.makeText(context, R.string.macro_error_empty_text, Toast.LENGTH_SHORT)
                            .show();
                        return;
                      }
                      dialog.dismiss();
                      callback.onStep(
                          new Macros.MacroStep(
                              Macros.StepType.TYPE_TEXT, 0L, text, "", append.isChecked(), false));
                    }));
    dialog.show();
    field.requestFocus();
  }

  private void showTextContentDialog(
      Context context, Macros.MacroStep step, StepCallback callback) {
    KeyboardSafeEditText field = createField(context, step.getText(), true);
    field.setHint(R.string.macro_text_hint);
    field.setContentDescription(getString(R.string.macro_text_hint));
    LinearLayout layout = verticalContainer(context);
    layout.addView(field);
    AlertDialog dialog =
        new AlertDialog.Builder(context)
            .setTitle(stepTypeLabel(context, step.getType()))
            .setView(layout)
            .setPositiveButton(R.string.macro_save, null)
            .setNegativeButton(android.R.string.cancel, null)
            .create();
    dialog.setOnShowListener(
        ignored ->
            dialog
                .getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(
                    view -> {
                      String text = field.getText().toString();
                      if (text.isEmpty()) {
                        Toast.makeText(context, R.string.macro_error_empty_text, Toast.LENGTH_SHORT)
                            .show();
                        return;
                      }
                      dialog.dismiss();
                      callback.onStep(
                          new Macros.MacroStep(
                              step.getType(), 0L, text, "", false, false));
                    }));
    dialog.show();
    field.requestFocus();
  }

  private void showAppChooser(Context context, StepCallback callback) {
    PackageManager pm = context.getPackageManager();
    Intent intent = new Intent(Intent.ACTION_MAIN);
    intent.addCategory(Intent.CATEGORY_LAUNCHER);
    List<ResolveInfo> resolved = new ArrayList<>(pm.queryIntentActivities(intent, 0));
    final List<String> labels = new ArrayList<>();
    final List<String> packages = new ArrayList<>();
    Collections.sort(
        resolved,
        new Comparator<ResolveInfo>() {
          @Override
          public int compare(ResolveInfo a, ResolveInfo b) {
            return String.valueOf(a.loadLabel(pm))
                .compareToIgnoreCase(String.valueOf(b.loadLabel(pm)));
          }
        });
    for (ResolveInfo info : resolved) {
      if (info.activityInfo == null) {
        continue;
      }
      String pkg = info.activityInfo.packageName;
      if (packages.contains(pkg)) {
        continue;
      }
      packages.add(pkg);
      labels.add(String.valueOf(info.loadLabel(pm)));
    }
    if (labels.isEmpty()) {
      Toast.makeText(context, R.string.macro_no_apps, Toast.LENGTH_SHORT).show();
      return;
    }
    new AlertDialog.Builder(context)
        .setTitle(R.string.macro_choose_app)
        .setItems(
            labels.toArray(new String[0]),
            (dialog, which) -> {
              Macros.MacroStep step =
                  new Macros.MacroStep(
                      Macros.StepType.OPEN_APP,
                      0L,
                      packages.get(which),
                      labels.get(which),
                      false,
                      false);
              // Editing an open app step keeps its place; adding a new one appends too.
              callback.onStep(step);
            })
        .setNegativeButton(android.R.string.cancel, null)
        .show();
  }

  private void showCommandChooser(Context context, StepCallback callback) {
    Macros.SystemCommand[] commands = Macros.SystemCommand.values();
    String[] labels = new String[commands.length];
    for (int i = 0; i < commands.length; i++) {
      labels[i] = Macros.commandName(context, commands[i]);
    }
    new AlertDialog.Builder(context)
        .setTitle(R.string.macro_choose_command)
        .setItems(
            labels,
            (dialog, which) ->
                callback.onStep(
                    new Macros.MacroStep(
                        Macros.StepType.SYSTEM_COMMAND,
                        0L,
                        "",
                        commands[which].getKey(),
                        false,
                        false)))
        .setNegativeButton(android.R.string.cancel, null)
        .show();
  }

  private void showNameDialog(
      Context context, String title, String initial, NameCallback callback) {
    KeyboardSafeEditText field = createField(context, initial, false);
    field.setHint(R.string.macro_name_hint);
    field.setContentDescription(getString(R.string.macro_name_hint));
    LinearLayout layout = verticalContainer(context);
    layout.addView(field);
    AlertDialog dialog =
        new AlertDialog.Builder(context)
            .setTitle(title)
            .setView(layout)
            .setPositiveButton(R.string.macro_save, null)
            .setNegativeButton(android.R.string.cancel, null)
            .create();
    dialog.setOnShowListener(
        ignored ->
            dialog
                .getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(
                    view -> {
                      String name = field.getText().toString().trim();
                      if (name.isEmpty()) {
                        Toast.makeText(context, R.string.macro_name_empty, Toast.LENGTH_SHORT)
                            .show();
                        return;
                      }
                      dialog.dismiss();
                      callback.onName(name);
                    }));
    dialog.show();
    field.requestFocus();
  }

  private void askNumber(
      Context context,
      String title,
      String hint,
      String initial,
      long min,
      long max,
      NumberCallback callback) {
    KeyboardSafeEditText field = createField(context, initial, false);
    field.setInputType(InputType.TYPE_CLASS_NUMBER);
    field.setHint(hint);
    field.setContentDescription(hint);
    LinearLayout layout = verticalContainer(context);
    layout.addView(field);
    AlertDialog dialog =
        new AlertDialog.Builder(context)
            .setTitle(title)
            .setView(layout)
            .setPositiveButton(R.string.macro_save, null)
            .setNegativeButton(android.R.string.cancel, null)
            .create();
    dialog.setOnShowListener(
        ignored ->
            dialog
                .getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(
                    view -> {
                      Long value = parseNumber(field.getText().toString());
                      if (value == null || value < min || value > max) {
                        showInvalidNumber(context, min, max);
                        return;
                      }
                      dialog.dismiss();
                      callback.onNumber(value);
                    }));
    dialog.show();
    field.requestFocus();
  }

  private KeyboardSafeEditText createField(Context context, String initial, boolean multiline) {
    KeyboardSafeEditText field = new KeyboardSafeEditText(context);
    if (multiline) {
      field.setInputType(
          InputType.TYPE_CLASS_TEXT
              | InputType.TYPE_TEXT_FLAG_MULTI_LINE
              | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
      field.setSingleLine(false);
      field.setMinLines(2);
      field.setMaxLines(6);
      field.setVerticalScrollBarEnabled(true);
    } else {
      field.setInputType(
          InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
      field.setSingleLine(true);
    }
    field.setText(initial);
    if (initial != null && initial.length() > 0) {
      field.setSelection(initial.length());
    }
    return field;
  }

  private LinearLayout verticalContainer(Context context) {
    LinearLayout layout = new LinearLayout(context);
    layout.setOrientation(LinearLayout.VERTICAL);
    int padding = Math.round(20 * context.getResources().getDisplayMetrics().density);
    layout.setPadding(padding, padding / 2, padding, 0);
    return layout;
  }

  @Nullable
  private Long parseNumber(String value) {
    try {
      long parsed = Long.parseLong(value.trim());
      return parsed < 0 ? null : parsed;
    } catch (NumberFormatException e) {
      return null;
    }
  }

  private void showInvalidNumber(Context context, long min, long max) {
    Toast.makeText(
            context,
            getString(R.string.macro_invalid_number, min, max),
            Toast.LENGTH_SHORT)
        .show();
  }

  private static String stepTypeLabel(Context context, Macros.StepType type) {
    switch (type) {
      case WAIT:
        return context.getString(R.string.macro_type_wait);
      case TAP_ITEM:
        return context.getString(R.string.macro_type_tap);
      case TYPE_TEXT:
        return context.getString(R.string.macro_type_type_text);
      case OPEN_APP:
        return context.getString(R.string.macro_type_open_app);
      case SYSTEM_COMMAND:
        return context.getString(R.string.macro_type_command);
      case SPEAK:
        return context.getString(R.string.macro_type_speak);
      case COPY_TEXT:
        return context.getString(R.string.macro_type_copy);
      case VIBRATE:
        return context.getString(R.string.macro_type_vibrate);
      case SHOW_MESSAGE:
        return context.getString(R.string.macro_type_show_message);
    }
    return "";
  }

  private static Macros.Macro findMacro(List<Macros.Macro> macros, String id) {
    for (Macros.Macro macro : macros) {
      if (macro.getId().equals(id)) {
        return macro;
      }
    }
    return null;
  }

  private static void replaceMacro(List<Macros.Macro> macros, Macros.Macro replacement) {
    for (int i = 0; i < macros.size(); i++) {
      if (macros.get(i).getId().equals(replacement.getId())) {
        macros.set(i, replacement);
        return;
      }
    }
    macros.add(replacement);
  }

  private static void removeMacro(List<Macros.Macro> macros, String id) {
    for (int i = macros.size() - 1; i >= 0; i--) {
      if (macros.get(i).getId().equals(id)) {
        macros.remove(i);
      }
    }
  }

  private AccessibilitySuitePreference row(
      Context context, String title, @Nullable String summary, Click click) {
    AccessibilitySuitePreference preference = new AccessibilitySuitePreference(context);
    preference.setPersistent(false);
    preference.setIconSpaceReserved(false);
    preference.setTitle(title);
    if (summary != null) {
      preference.setSummary(summary);
    }
    preference.setOnPreferenceClickListener(
        p -> {
          click.run(p);
          return true;
        });
    return preference;
  }

  private Preference note(Context context, String text) {
    Preference preference = new Preference(context);
    preference.setPersistent(false);
    preference.setSelectable(false);
    preference.setIconSpaceReserved(false);
    preference.setSummary(text);
    return preference;
  }

  private interface Click {
    void run(Preference preference);
  }

  private interface NameCallback {
    void onName(String name);
  }

  private interface NumberCallback {
    void onNumber(long value);
  }

  private interface StepCallback {
    void onStep(Macros.MacroStep step);
  }
}
