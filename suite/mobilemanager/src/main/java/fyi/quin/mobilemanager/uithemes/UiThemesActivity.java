package fyi.quin.mobilemanager.uithemes;

import android.accessibilityservice.AccessibilityServiceInfo;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.view.accessibility.AccessibilityManager;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;
import fyi.quin.suite.common.Ui;
import java.util.List;
import rikka.shizuku.Shizuku;

/**
 * Settings for the visual UI themes: the custom app switcher and power menu. It also shows whether
 * Shizuku is running and lets the user allow it.
 */
public class UiThemesActivity extends Activity {
  private TextView status;
  private TextView shizukuStatus;
  private Button grantButton;
  private Button appThemeButton;
  private Button powerThemeButton;
  private Switch interceptSwitch;
  private TextView serviceStatus;
  private Button accessibilityButton;
  private boolean updatingSwitch;
  private Shizuku.OnRequestPermissionResultListener permissionListener;

  @Override
  protected void onCreate(Bundle savedInstanceState) {
    super.onCreate(savedInstanceState);
    LinearLayout root = Ui.screen(this, "UI themes");

    status = Ui.status(this);
    root.addView(status);

    // Shizuku
    root.addView(Ui.section(this, "Shizuku"));
    root.addView(
        Ui.text(
            this,
            "UI themes uses Shizuku to read recent apps, switch apps, close apps and run power menu commands as the shell user. It does not change SystemUI files."));
    shizukuStatus = Ui.text(this, "");
    root.addView(shizukuStatus);
    grantButton = Ui.button(this, "Grant Shizuku access", v -> grantShizuku());
    root.addView(grantButton);
    root.addView(
        Ui.button(
            this,
            "Open Shizuku app",
            v -> {
              if (!UiTasks.openShizukuApp(this)) {
                say("Shizuku is not installed.");
              }
            }));
    root.addView(
        Ui.button(
            this,
            "Refresh Shizuku status",
            v -> {
              refresh();
              say(shizukuSummary());
            }));

    // App switcher
    root.addView(Ui.section(this, "App switcher"));
    root.addView(
        Ui.text(
            this,
            "The app switcher is a custom screen with recent app cards or tiles. Choose the style below, then open it now or use the accessibility service to replace the Recents button."));
    appThemeButton = Ui.button(this, "", v -> chooseAppTheme());
    root.addView(appThemeButton);

    interceptSwitch = new Switch(this);
    interceptSwitch.setText("Use this app switcher for the Recents button");
    interceptSwitch.setContentDescription("Use this app switcher for the Recents button");
    interceptSwitch.setOnCheckedChangeListener(
        (buttonView, isChecked) -> {
          if (updatingSwitch) {
            return;
          }
          UiPrefs.setInterceptRecents(this, isChecked);
          if (isChecked) {
            if (isThemeServiceEnabled()) {
              say("Recents interception is on. Press Recents to open the app switcher.");
            } else {
              say(
                  "Recents interception is on, but the accessibility service is off. Turn it on below.");
            }
          } else {
            say("Recents interception is off.");
          }
          refresh();
        });
    root.addView(interceptSwitch);

    serviceStatus = Ui.text(this, "");
    root.addView(serviceStatus);
    accessibilityButton =
        Ui.button(
            this,
            "Enable UI themes accessibility service",
            v -> openAccessibilitySettings());
    root.addView(accessibilityButton);
    root.addView(
        Ui.button(
            this,
            "Open app switcher now",
            v -> {
              String theme = UiPrefs.appTheme(this);
              if (UiPrefs.THEME_SYSTEM.equals(theme)) {
                say("Choose Windows Phone, One UI or Ubuntu Touch first.");
                return;
              }
              try {
                startActivity(new Intent(this, SwitcherActivity.class));
              } catch (Throwable t) {
                say("Could not open the app switcher.");
              }
            }));

    // Power menu
    root.addView(Ui.section(this, "Power menu"));
    root.addView(
        Ui.text(
            this,
            "Warning: the custom power menu acts on the real phone. Test Restart phone and Power off phone only in an emulator. Both ask for confirmation twice before they run."));
    root.addView(
        Ui.text(
            this,
            "The power menu is a custom screen with the selected style. It does not change the SystemUI power menu."));
    powerThemeButton = Ui.button(this, "", v -> choosePowerTheme());
    root.addView(powerThemeButton);
    root.addView(
        Ui.button(
            this,
            "Open power menu now",
            v -> {
              try {
                startActivity(new Intent(this, PowerMenuActivity.class));
              } catch (Throwable t) {
                say("Could not open the power menu.");
              }
            }));

    permissionListener =
        (requestCode, grantResult) -> runOnUiThread(this::refresh);
    try {
      Shizuku.addRequestPermissionResultListener(permissionListener);
    } catch (Throwable ignored) {
      // Shizuku is not available.
    }
    refresh();
  }

  @Override
  protected void onResume() {
    super.onResume();
    refresh();
  }

  @Override
  protected void onDestroy() {
    super.onDestroy();
    if (permissionListener != null) {
      try {
        Shizuku.removeRequestPermissionResultListener(permissionListener);
      } catch (Throwable ignored) {
        // Nothing to remove.
      }
    }
  }

  private void refresh() {
    shizukuStatus.setText(shizukuSummary());
    grantButton.setEnabled(!UiTasks.hasPermission());
    if (UiTasks.hasPermission()) {
      grantButton.setText("Shizuku access granted");
      grantButton.setContentDescription("Shizuku access granted");
    } else if (UiTasks.isShizukuRunning()) {
      grantButton.setText("Grant Shizuku access");
      grantButton.setContentDescription("Grant Shizuku access");
    } else {
      grantButton.setText("Start Shizuku, then grant access");
      grantButton.setContentDescription("Start Shizuku, then grant access");
    }
    String appTheme = UiPrefs.appTheme(this);
    String appLabel = UiPrefs.labelFor(UiPrefs.APP_THEMES, UiPrefs.APP_THEME_LABELS, appTheme);
    appThemeButton.setText("App switcher theme: " + appLabel);
    appThemeButton.setContentDescription("App switcher theme: " + appLabel);

    String powerTheme = UiPrefs.powerTheme(this);
    String powerLabel =
        UiPrefs.labelFor(UiPrefs.POWER_THEMES, UiPrefs.POWER_THEME_LABELS, powerTheme);
    powerThemeButton.setText("Power menu theme: " + powerLabel);
    powerThemeButton.setContentDescription("Power menu theme: " + powerLabel);

    updatingSwitch = true;
    interceptSwitch.setChecked(UiPrefs.interceptRecents(this));
    updatingSwitch = false;
    interceptSwitch.setEnabled(!UiPrefs.THEME_SYSTEM.equals(appTheme) || UiPrefs.interceptRecents(this));

    boolean serviceEnabled = isThemeServiceEnabled();
    if (serviceEnabled) {
      serviceStatus.setText("Accessibility service: on. Pressing Recents opens this app switcher.");
      serviceStatus.setContentDescription(
          "Accessibility service: on. Pressing Recents opens this app switcher.");
      accessibilityButton.setText("Open UI themes accessibility settings");
      accessibilityButton.setContentDescription("Open UI themes accessibility settings");
    } else {
      serviceStatus.setText(
          "Accessibility service: off. Turn it on in Accessibility settings to replace the Recents button.");
      serviceStatus.setContentDescription(
          "Accessibility service: off. Turn it on in Accessibility settings to replace the Recents button.");
      accessibilityButton.setText("Enable UI themes accessibility service");
      accessibilityButton.setContentDescription("Enable UI themes accessibility service");
    }
  }

  private boolean isThemeServiceEnabled() {
    try {
      AccessibilityManager manager =
          (AccessibilityManager) getSystemService(ACCESSIBILITY_SERVICE);
      if (manager == null) {
        return false;
      }
      List<AccessibilityServiceInfo> services =
          manager.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK);
      if (services != null) {
        for (AccessibilityServiceInfo info : services) {
          if (info.getResolveInfo() != null
              && info.getResolveInfo().serviceInfo != null
              && getPackageName().equals(info.getResolveInfo().serviceInfo.packageName)
              && UiThemeService.class.getName().equals(info.getResolveInfo().serviceInfo.name)) {
            return true;
          }
        }
      }
    } catch (Throwable ignored) {
      // Treat unknown state as off.
    }
    return false;
  }

  private String shizukuSummary() {
    if (UiTasks.hasPermission()) {
      return "Shizuku: running and allowed.";
    }
    if (UiTasks.isShizukuRunning()) {
      return "Shizuku: running. Permission is not granted yet.";
    }
    return "Shizuku: not running. Open the Shizuku app and start it first.";
  }

  private void grantShizuku() {
    if (!UiTasks.isShizukuRunning()) {
      if (!UiTasks.openShizukuApp(this)) {
        say("Shizuku is not installed.");
      } else {
        say("Started the Shizuku app. Start Shizuku, then come back and grant access.");
      }
      return;
    }
    if (UiTasks.hasPermission()) {
      say("Shizuku access is already granted.");
      return;
    }
    UiTasks.requestPermission(1);
    say("Answer the Shizuku permission request.");
  }

  private void chooseAppTheme() {
    String current = UiPrefs.appTheme(this);
    int checked = UiPrefs.indexOf(UiPrefs.APP_THEMES, current);
    new AlertDialog.Builder(this)
        .setTitle("App switcher theme")
        .setSingleChoiceItems(
            UiPrefs.APP_THEME_LABELS,
            checked,
            (dialog, which) -> {
              String selected = UiPrefs.APP_THEMES[which];
              UiPrefs.setAppTheme(this, selected);
              if (UiPrefs.THEME_SYSTEM.equals(selected)) {
                UiPrefs.setInterceptRecents(this, false);
              }
              dialog.dismiss();
              refresh();
              say("App switcher theme set to " + UiPrefs.APP_THEME_LABELS[which]);
            })
        .setNegativeButton("Cancel", null)
        .show();
  }

  private void choosePowerTheme() {
    String current = UiPrefs.powerTheme(this);
    int checked = UiPrefs.indexOf(UiPrefs.POWER_THEMES, current);
    new AlertDialog.Builder(this)
        .setTitle("Power menu theme")
        .setSingleChoiceItems(
            UiPrefs.POWER_THEME_LABELS,
            checked,
            (dialog, which) -> {
              UiPrefs.setPowerTheme(this, UiPrefs.POWER_THEMES[which]);
              dialog.dismiss();
              refresh();
              say("Power menu theme set to " + UiPrefs.POWER_THEME_LABELS[which]);
            })
        .setNegativeButton("Cancel", null)
        .show();
  }

  private void openAccessibilitySettings() {
    try {
      startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
      say("Turn on Mobile Manager UI themes in Accessibility.");
    } catch (Throwable t) {
      say("Could not open Accessibility settings.");
    }
  }

  private void say(String message) {
    status.setText(message);
    status.announceForAccessibility(message);
  }
}
