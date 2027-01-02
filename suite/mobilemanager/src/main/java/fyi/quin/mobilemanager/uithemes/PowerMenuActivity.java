package fyi.quin.mobilemanager.uithemes;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import fyi.quin.suite.common.Ui;

/**
 * A custom power menu that follows the selected UI theme. Restart and Power off act on the real
 * device, so they require two confirmations. Only test those actions in an emulator.
 */
public class PowerMenuActivity extends Activity {
  private static final int WP_ACCENT = 0xFF1BA1E2;
  private static final int UBUNTU_ORANGE = 0xFFE95420;

  private String theme;
  private TextView status;
  private LinearLayout root;

  @Override
  protected void onCreate(Bundle savedInstanceState) {
    super.onCreate(savedInstanceState);
    theme = UiPrefs.powerTheme(this);
    build();
  }

  private GradientDrawable rounded(int color, int radiusDp) {
    GradientDrawable drawable = new GradientDrawable();
    drawable.setColor(color);
    drawable.setCornerRadius(Ui.dp(this, radiusDp));
    return drawable;
  }

  private void build() {
    int background = 0xFF000000;
    if (UiPrefs.THEME_ONE_UI.equals(theme)) {
      background = 0xFF1B1B1D;
    } else if (UiPrefs.THEME_UBUNTU_TOUCH.equals(theme)) {
      background = 0xFF2C2C2C;
    }
    ScrollView scroll = new ScrollView(this);
    scroll.setFillViewport(true);
    root = new LinearLayout(this);
    root.setOrientation(LinearLayout.VERTICAL);
    root.setBackgroundColor(background);
    int padding = Ui.dp(this, 20);
    root.setPadding(padding, padding, padding, padding + Ui.dp(this, 8));
    scroll.addView(
        root,
        new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    setContentView(scroll);

    TextView title = new TextView(this);
    title.setText("Power");
    title.setTextColor(
        UiPrefs.THEME_WINDOWS_PHONE.equals(theme) ? WP_ACCENT : 0xFFFFFFFF);
    title.setTextSize(24);
    title.setPadding(0, 0, 0, Ui.dp(this, 8));
    root.addView(title);

    if (UiPrefs.THEME_UBUNTU_TOUCH.equals(theme)) {
      View accent = new android.view.View(this);
      accent.setBackgroundColor(UBUNTU_ORANGE);
      root.addView(
          accent,
          new LinearLayout.LayoutParams(
              ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 4)));
    }

    TextView warning = new TextView(this);
    warning.setText(
        "Warning: these actions act on your real phone. Test Restart phone and Power off phone only in an emulator.");
    warning.setTextColor(0xFFFFCC66);
    warning.setTextSize(14);
    warning.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 12));
    root.addView(warning);

    status = Ui.status(this);
    status.setTextColor(0xFFEEEEEE);
    root.addView(status);

    if (UiPrefs.THEME_SYSTEM.equals(theme)) {
      addAction("Open system power menu", () -> openSystemPowerMenu());
      addAction("Cancel", this::finish);
      return;
    }

    if (UiPrefs.THEME_ONE_UI.equals(theme)) {
      LinearLayout panel = new LinearLayout(this);
      panel.setOrientation(LinearLayout.VERTICAL);
      panel.setBackground(rounded(0xFF2A2A2C, 26));
      int panelPadding = Ui.dp(this, 16);
      panel.setPadding(panelPadding, panelPadding, panelPadding, panelPadding);
      root.addView(panel);
      addActionTo(panel, "Screenshot", () -> runShellAndReport(new String[] {"input", "keyevent", "120"}, "Screenshot requested."));
      addActionTo(panel, "Lock screen", () -> runShellAndReport(new String[] {"input", "keyevent", "26"}, "Screen locked."));
      addActionTo(panel, "Open system power menu", () -> openSystemPowerMenu());
      addActionTo(panel, "Restart phone", () -> confirmRestart());
      addActionTo(panel, "Power off phone", () -> confirmPowerOff());
      addActionTo(panel, "Cancel", this::finish);
      return;
    }

    addAction("Screenshot", () -> runShellAndReport(new String[] {"input", "keyevent", "120"}, "Screenshot requested."));
    addAction("Lock screen", () -> runShellAndReport(new String[] {"input", "keyevent", "26"}, "Screen locked."));
    addAction("Open system power menu", () -> openSystemPowerMenu());
    addAction("Restart phone", () -> confirmRestart());
    addAction("Power off phone", () -> confirmPowerOff());
    addAction("Cancel", this::finish);
  }

  private int buttonColor() {
    if (UiPrefs.THEME_ONE_UI.equals(theme)) {
      return 0xFF3A3A3C;
    }
    if (UiPrefs.THEME_UBUNTU_TOUCH.equals(theme)) {
      return 0xFF3B3B3B;
    }
    return 0xFF202020;
  }

  private int buttonTextColor() {
    if (UiPrefs.THEME_WINDOWS_PHONE.equals(theme)) {
      return WP_ACCENT;
    }
    if (UiPrefs.THEME_UBUNTU_TOUCH.equals(theme)) {
      return 0xFFFFFFFF;
    }
    return 0xFFFFFFFF;
  }

  private void addAction(String label, Runnable action) {
    addActionTo(root, label, action);
  }

  private void addActionTo(LinearLayout parent, String label, Runnable action) {
    Button button = new Button(this);
    button.setText(label);
    button.setContentDescription(label);
    button.setAllCaps(false);
    button.setTextColor(buttonTextColor());
    int radius = UiPrefs.THEME_ONE_UI.equals(theme) ? 18 : UiPrefs.THEME_UBUNTU_TOUCH.equals(theme) ? 6 : 0;
    button.setBackground(rounded(buttonColor(), radius));
    button.setGravity(Gravity.CENTER_VERTICAL);
    button.setPadding(Ui.dp(this, 16), Ui.dp(this, 10), Ui.dp(this, 16), Ui.dp(this, 10));
    button.setOnClickListener(v -> action.run());
    LinearLayout.LayoutParams params =
        new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    params.bottomMargin = Ui.dp(this, 8);
    parent.addView(button, params);
  }

  private void openSystemPowerMenu() {
    if (!UiTasks.hasPermission()) {
      say("Grant Shizuku access first.");
      return;
    }
    hideAndFinishOnResult(() -> runShellAndReport(new String[] {"input", "keyevent", "--longpress", "26"}, "Opened the system power menu."));
  }

  private void hideAndFinishOnResult(Runnable action) {
    action.run();
  }

  private void confirmRestart() {
    new AlertDialog.Builder(this)
        .setTitle("Restart this phone?")
        .setMessage(
            "This restarts the real device. Test it only in an emulator. Continue to the second confirmation?")
        .setPositiveButton("Continue", (dialog, which) -> confirmRestartAgain())
        .setNegativeButton("Cancel", null)
        .show();
  }

  private void confirmRestartAgain() {
    new AlertDialog.Builder(this)
        .setTitle("Confirm restart")
        .setMessage("Restart the phone now? All apps close and the phone reboots.")
        .setPositiveButton(
            "Restart now",
            (dialog, which) ->
                runShellAndReport(new String[] {"svc", "power", "reboot"}, "Restarting the phone."))
        .setNegativeButton("Cancel", null)
        .show();
  }

  private void confirmPowerOff() {
    new AlertDialog.Builder(this)
        .setTitle("Power off this phone?")
        .setMessage(
            "This turns off the real device. Test it only in an emulator. Continue to the second confirmation?")
        .setPositiveButton("Continue", (dialog, which) -> confirmPowerOffAgain())
        .setNegativeButton("Cancel", null)
        .show();
  }

  private void confirmPowerOffAgain() {
    new AlertDialog.Builder(this)
        .setTitle("Confirm power off")
        .setMessage("Turn the phone off now? All apps close.")
        .setPositiveButton(
            "Power off now",
            (dialog, which) ->
                runShellAndReport(
                    new String[] {"svc", "power", "shutdown"}, "Turning the phone off."))
        .setNegativeButton("Cancel", null)
        .show();
  }

  private void runShellAndReport(String[] command, String successMessage) {
    if (!UiTasks.hasPermission()) {
      say("Grant Shizuku access first.");
      return;
    }
    say("Working");
    new Thread(
            () -> {
              boolean ok = UiTasks.runShell(getApplicationContext(), command);
              runOnUiThread(
                  () -> {
                    if (isFinishing() || isDestroyed()) {
                      return;
                    }
                    if (ok) {
                      say(successMessage);
                    } else {
                      say("The action did not run. Check that Shizuku is running and allowed.");
                    }
                  });
            })
        .start();
  }

  private void say(String message) {
    status.setText(message);
    status.announceForAccessibility(message);
  }
}
