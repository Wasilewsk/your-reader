package fyi.quin.yourreader.launcher;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.BatteryManager;
import android.os.Bundle;
import android.view.GestureDetector;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.text.DateFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Home actions: swipe up and down through cards for Home, battery, time, Your Suite, apps,
 * launcher settings, wallpaper, notification dots and the default launcher.
 */
public class HomeActionsActivity extends Activity {
  private static final int WHITE = Color.WHITE;
  private static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;
  private static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;

  private static final class Action {
    final String title;
    final String description;
    final String button;
    final Runnable run;

    Action(String title, String description, String button, Runnable run) {
      this.title = title;
      this.description = description;
      this.button = button;
      this.run = run;
    }
  }

  private LauncherPrefs prefs;
  private LinearLayout content;
  private LinearLayout card;
  private TextView counter;
  private TextView title;
  private TextView description;
  private Button primaryButton;
  private List<Action> actions = new ArrayList<>();
  private int index;
  private GestureDetector gestureDetector;

  @Override
  protected void onCreate(Bundle savedInstanceState) {
    super.onCreate(savedInstanceState);
    prefs = new LauncherPrefs(this);
    prefs.ensureDefaults();

    FrameLayout root = new FrameLayout(this);
    GradientDrawable bg =
        new GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            new int[] {0xFF111114, 0xFF1B1B2A});
    root.setBackground(bg);
    setContentView(root);

    content = new LinearLayout(this);
    content.setOrientation(LinearLayout.VERTICAL);
    root.addView(content, new FrameLayout.LayoutParams(MATCH, MATCH));
    content.setOnApplyWindowInsetsListener(
        (v, insets) -> {
          content.setPadding(0, insets.getSystemWindowInsetTop(), 0, insets.getSystemWindowInsetBottom());
          return insets;
        });

    LinearLayout header = new LinearLayout(this);
    header.setOrientation(LinearLayout.HORIZONTAL);
    header.setGravity(Gravity.CENTER_VERTICAL);
    header.setPadding(dp(12), dp(8), dp(12), dp(4));
    Button close = new Button(this);
    close.setText("Close");
    close.setAllCaps(false);
    close.setTextColor(WHITE);
    close.setBackground(pill(0x33FFFFFF, 22));
    close.setMinWidth(0);
    close.setPadding(dp(16), dp(4), dp(16), dp(4));
    close.setOnClickListener(v -> finish());
    header.addView(close, new LinearLayout.LayoutParams(WRAP, WRAP));
    TextView heading = new TextView(this);
    heading.setText("Home actions");
    heading.setTextColor(WHITE);
    heading.setTextSize(22);
    heading.setTypeface(Typeface.DEFAULT_BOLD);
    heading.setPadding(dp(12), 0, 0, 0);
    header.addView(heading, new LinearLayout.LayoutParams(0, WRAP, 1f));
    content.addView(header, new LinearLayout.LayoutParams(MATCH, WRAP));

    counter = new TextView(this);
    counter.setTextColor(0xCCFFFFFF);
    counter.setTextSize(13);
    counter.setGravity(Gravity.CENTER);
    counter.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
    content.addView(counter, new LinearLayout.LayoutParams(MATCH, WRAP));

    card = new LinearLayout(this);
    card.setOrientation(LinearLayout.VERTICAL);
    card.setGravity(Gravity.CENTER);
    card.setBackground(pill(0xCC202026, 28));
    card.setPadding(dp(24), dp(28), dp(24), dp(28));
    LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(MATCH, 0, 1f);
    cardLp.leftMargin = dp(16);
    cardLp.rightMargin = dp(16);
    cardLp.topMargin = dp(10);
    cardLp.bottomMargin = dp(10);
    content.addView(card, cardLp);

    title = new TextView(this);
    title.setTextColor(WHITE);
    title.setTextSize(28);
    title.setTypeface(Typeface.DEFAULT_BOLD);
    title.setGravity(Gravity.CENTER);
    card.addView(title, new LinearLayout.LayoutParams(MATCH, WRAP));

    description = new TextView(this);
    description.setTextColor(0xE6FFFFFF);
    description.setTextSize(17);
    description.setGravity(Gravity.CENTER);
    description.setLineSpacing(dp(2), 1f);
    LinearLayout.LayoutParams descLp = new LinearLayout.LayoutParams(MATCH, WRAP);
    descLp.topMargin = dp(14);
    card.addView(description, descLp);

    primaryButton = new Button(this);
    primaryButton.setAllCaps(false);
    primaryButton.setTextSize(16);
    primaryButton.setTextColor(0xFF111114);
    primaryButton.setBackground(pill(0xFFE6E6F0, 24));
    primaryButton.setPadding(dp(20), dp(10), dp(20), dp(10));
    LinearLayout.LayoutParams btnLp = new LinearLayout.LayoutParams(WRAP, WRAP);
    btnLp.topMargin = dp(24);
    card.addView(primaryButton, btnLp);

    LinearLayout nav = new LinearLayout(this);
    nav.setOrientation(LinearLayout.HORIZONTAL);
    nav.setGravity(Gravity.CENTER);
    nav.setPadding(dp(12), dp(4), dp(12), dp(12));
    Button prev = new Button(this);
    prev.setText("Previous");
    prev.setAllCaps(false);
    prev.setTextColor(WHITE);
    prev.setBackground(pill(0x33FFFFFF, 22));
    prev.setContentDescription("Previous action. Swipe down.");
    prev.setOnClickListener(v -> go(-1));
    nav.addView(prev, new LinearLayout.LayoutParams(0, WRAP, 1f));
    View gap = new View(this);
    nav.addView(gap, new LinearLayout.LayoutParams(dp(10), dp(1)));
    Button next = new Button(this);
    next.setText("Next");
    next.setAllCaps(false);
    next.setTextColor(WHITE);
    next.setBackground(pill(0x33FFFFFF, 22));
    next.setContentDescription("Next action. Swipe up.");
    next.setOnClickListener(v -> go(1));
    nav.addView(next, new LinearLayout.LayoutParams(0, WRAP, 1f));
    content.addView(nav, new LinearLayout.LayoutParams(MATCH, WRAP));

    gestureDetector =
        new GestureDetector(
            this,
            new GestureDetector.SimpleOnGestureListener() {
              @Override
              public boolean onDown(MotionEvent e) {
                return true;
              }

              @Override
              public boolean onFling(MotionEvent e1, MotionEvent e2, float vx, float vy) {
                if (e1 == null || e2 == null) {
                  return false;
                }
                float dy = e1.getY() - e2.getY();
                float dx = Math.abs(e1.getX() - e2.getX());
                if (Math.abs(dy) > dp(70) && Math.abs(dy) > dx) {
                  go(dy > 0 ? 1 : -1);
                  return true;
                }
                return false;
              }
            });
  }

  @Override
  protected void onResume() {
    super.onResume();
    showCard(index);
  }

  @Override
  public boolean dispatchTouchEvent(MotionEvent ev) {
    boolean handled = super.dispatchTouchEvent(ev);
    if (gestureDetector != null) {
      gestureDetector.onTouchEvent(ev);
    }
    return handled;
  }

  private int dp(int value) {
    return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
  }

  private GradientDrawable pill(int color, int radiusDp) {
    GradientDrawable g = new GradientDrawable();
    g.setShape(GradientDrawable.RECTANGLE);
    g.setColor(color);
    g.setCornerRadius(dp(radiusDp));
    return g;
  }

  private void go(int delta) {
    if (actions.isEmpty()) {
      return;
    }
    int next = (index + delta + actions.size()) % actions.size();
    index = next;
    showCard(index);
  }

  private String timeAndDate() {
    Date now = new Date();
    String timePattern =
        android.text.format.DateFormat.is24HourFormat(this) ? "HH:mm" : "h:mm a";
    String time = new SimpleDateFormat(timePattern, Locale.getDefault()).format(now);
    String date = DateFormat.getDateInstance(DateFormat.FULL, Locale.getDefault()).format(now);
    return time + " on " + date;
  }

  private String batteryLine() {
    int percent = -1;
    boolean charging = false;
    try {
      Intent b = registerReceiver(null, new android.content.IntentFilter(Intent.ACTION_BATTERY_CHANGED));
      if (b != null) {
        int level = b.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
        int scale = b.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
        if (level >= 0 && scale > 0) {
          percent = Math.round(level * 100f / scale);
        }
        int status = b.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
        charging =
            status == BatteryManager.BATTERY_STATUS_CHARGING
                || status == BatteryManager.BATTERY_STATUS_FULL;
      }
    } catch (Exception ignored) {
      // Not available.
    }
    if (percent < 0) {
      return "Battery level is not available.";
    }
    return "Battery is at " + percent + " percent" + (charging ? " and charging." : ".");
  }

  private boolean isDefault() {
    return LauncherUtil.isDefaultLauncher(this);
  }

  private List<Action> buildActions() {
    final LauncherPrefs p = prefs;
    List<Action> list = new ArrayList<>();
    list.add(
        new Action(
            "Home",
            timeAndDate() + " " + batteryLine(),
            "Go to Home",
            this::finish));
    list.add(
        new Action(
            "Battery",
            batteryLine(),
            "Open Your Battery",
            () -> {
              if (!LauncherUtil.openSuiteApp(this, "fyi.quin.yourbattery")) {
                LauncherUtil.toast(this, "Not installed. Opening Your Suite.");
                LauncherUtil.openSuite(this);
              }
            }));
    list.add(
        new Action(
            "Time",
            timeAndDate() + " Use Your Alarms and Timers or Talking Clock for alarms, timers and spoken time.",
            "Open Your Alarms and Timers",
            () -> {
              if (!LauncherUtil.openSuiteApp(this, "fyi.quin.youralarms")) {
                LauncherUtil.toast(this, "Not installed. Opening Your Suite.");
                LauncherUtil.openSuite(this);
              }
            }));
    int installed = 0;
    for (fyi.quin.yourreader.suite.SuiteActivity.App app :
        fyi.quin.yourreader.suite.SuiteActivity.APPS) {
      if (fyi.quin.yourreader.suite.SuiteActivity.isSuiteAppInstalled(this, app)) {
        installed++;
      }
    }
    list.add(
        new Action(
            "Your Suite",
            installed
                + " of "
                + fyi.quin.yourreader.suite.SuiteActivity.APPS.length
                + " suite apps are installed. Open Your Suite to download or open apps.",
            "Open Your Suite",
            () -> LauncherUtil.openSuite(this)));
    list.add(
        new Action(
            "Apps",
            "All installed apps in alphabetical order. Long press an app to add it to Home or the dock.",
            "Open app list",
            () -> startActivity(new Intent(this, AppListActivity.class))));
    list.add(
        new Action(
            "Launcher settings",
            "Change home pages, grid, icon size, labels, dock, at a glance, notification dots, wallpaper and the default launcher.",
            "Open launcher settings",
            () -> startActivity(new Intent(this, LauncherSettingsActivity.class))));
    list.add(
        new Action(
            "Wallpaper",
            "Choose a picture for your Home screen background.",
            "Change wallpaper",
            () -> LauncherUtil.changeWallpaper(this)));
    boolean notifOn = p.getDots();
    boolean notifAccess = NotificationDotsService.isEnabled(this);
    list.add(
        new Action(
            "Notification dots",
            "Dots are " + (notifOn ? "on" : "off") + ". Notification access is " + (notifAccess ? "on" : "off") + ". Allow access so dots and the notification count work.",
            "Open notification access",
            () -> LauncherUtil.openNotificationAccess(this)));
    list.add(
        new Action(
            "Default launcher",
            isDefault()
                ? "Your Reader is your default Home app."
                : "Your Reader is not your default Home app yet. Set it so Home opens this launcher.",
            "Set Your Reader as default launcher",
            () -> LauncherUtil.requestDefaultLauncher(this)));
    return list;
  }

  private void showCard(int wanted) {
    actions = buildActions();
    if (actions.isEmpty()) {
      return;
    }
    index = Math.max(0, Math.min(actions.size() - 1, wanted));
    final Action a = actions.get(index);
    counter.setText("Action " + (index + 1) + " of " + actions.size());
    title.setText(a.title);
    description.setText(a.description);
    primaryButton.setText(a.button);
    primaryButton.setContentDescription(a.button);
    primaryButton.setOnClickListener(null);
    primaryButtonListener = a.run;
    primaryButton.setOnClickListener(v -> primaryButtonListener.run());
    card.setContentDescription(a.title + ". " + a.description);
    card.announceForAccessibility(a.title + ". " + a.description);
  }

  private Runnable primaryButtonListener = () -> {};
}
