package fyi.quin.yourreader.launcher;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

/** Settings for the Your Reader launcher. */
public class LauncherSettingsActivity extends Activity {
  private static final int WHITE = Color.WHITE;
  private static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;
  private static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;

  private LauncherPrefs prefs;
  private LinearLayout content;
  private TextView defaultStatus;
  private TextView notifStatus;

  private interface IntValue {
    int get();

    void set(int value);
  }

  @Override
  protected void onCreate(Bundle savedInstanceState) {
    super.onCreate(savedInstanceState);
    prefs = new LauncherPrefs(this);
    prefs.ensureDefaults();

    FrameLayout root = new FrameLayout(this);
    root.setBackgroundColor(0xFF111114);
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
    Button back = new Button(this);
    back.setText("Back");
    back.setAllCaps(false);
    back.setTextColor(WHITE);
    back.setBackground(pill(0x33FFFFFF, 22));
    back.setMinWidth(0);
    back.setPadding(dp(16), dp(4), dp(16), dp(4));
    back.setOnClickListener(v -> finish());
    header.addView(back, new LinearLayout.LayoutParams(WRAP, WRAP));
    TextView title = new TextView(this);
    title.setText("Launcher settings");
    title.setTextColor(WHITE);
    title.setTextSize(22);
    title.setTypeface(Typeface.DEFAULT_BOLD);
    title.setPadding(dp(12), 0, 0, 0);
    header.addView(title, new LinearLayout.LayoutParams(0, WRAP, 1f));
    content.addView(header, new LinearLayout.LayoutParams(MATCH, WRAP));

    ScrollView scroll = new ScrollView(this);
    scroll.setFillViewport(true);
    LinearLayout list = new LinearLayout(this);
    list.setOrientation(LinearLayout.VERTICAL);
    list.setPadding(dp(16), dp(4), dp(16), dp(28));
    scroll.addView(list, new ScrollView.LayoutParams(MATCH, WRAP));
    content.addView(scroll, new LinearLayout.LayoutParams(MATCH, 0, 1f));

    // Default launcher
    section(list, "Default launcher");
    defaultStatus = body(list, "");
    Button setDefault = button(list, "Set as default launcher");
    setDefault.setOnClickListener(v -> LauncherUtil.requestDefaultLauncher(this));

    // Home screen
    section(list, "Home screen");
    addToggle(list, "Your Suite page", "Show the Your Suite page before your home pages.", prefs.getSuitePage(), on -> {
      prefs.setSuitePage(on);
    });
    addStepper(
        list,
        "Home pages",
        "Number of home pages after the Your Suite page.",
        new IntValue() {
          @Override
          public int get() {
            return prefs.getHomePages();
          }

          @Override
          public void set(int value) {
            prefs.setHomePages(value);
          }
        },
        1,
        9,
        "pages",
        null);
    addToggle(list, "App labels", "Show app names under home icons.", prefs.getLabels(), on -> {
      prefs.setLabels(on);
    });
    final String[] iconNames = {"Small", "Medium", "Large"};
    final int[] iconSizes = {44, 56, 68};
    addStepper(
        list,
        "Icon size",
        "Size of app icons on the home screen.",
        new IntValue() {
          @Override
          public int get() {
            int size = prefs.getIconSizeDp();
            if (size <= 48) {
              return 0;
            }
            if (size <= 60) {
              return 1;
            }
            return 2;
          }

          @Override
          public void set(int value) {
            prefs.setIconSizeDp(iconSizes[Math.max(0, Math.min(2, value))]);
          }
        },
        0,
        2,
        "",
        iconNames);
    addStepper(
        list,
        "Grid columns",
        "Apps in each row.",
        new IntValue() {
          @Override
          public int get() {
            return prefs.getColumns();
          }

          @Override
          public void set(int value) {
            prefs.setColumns(value);
          }
        },
        3,
        5,
        "columns",
        null);
    addStepper(
        list,
        "Grid rows",
        "Rows on each home page. This sets how many apps fit on a page.",
        new IntValue() {
          @Override
          public int get() {
            return prefs.getRows();
          }

          @Override
          public void set(int value) {
            prefs.setRows(value);
          }
        },
        3,
        6,
        "rows",
        null);

    // Dock
    section(list, "Dock");
    addToggle(list, "Show dock", "Show the dock above the Apps button.", prefs.getDockEnabled(), on -> {
      prefs.setDockEnabled(on);
    });
    addStepper(
        list,
        "Dock icons",
        "How many apps the dock can hold. Long press a dock app to move or remove it.",
        new IntValue() {
          @Override
          public int get() {
            return prefs.getDockMax();
          }

          @Override
          public void set(int value) {
            prefs.setDockMax(value);
          }
        },
        2,
        6,
        "icons",
        null);

    // At a glance
    section(list, "At a glance and notification dots");
    addToggle(list, "Show time", "Show the clock at the top of Home.", prefs.getShowClock(), on -> {
      prefs.setShowClock(on);
    });
    addToggle(list, "Show date", "Show the date at the top of Home.", prefs.getShowDate(), on -> {
      prefs.setShowDate(on);
    });
    addToggle(list, "Show battery", "Show the battery level at the top of Home.", prefs.getShowBattery(), on -> {
      prefs.setShowBattery(on);
    });
    addToggle(
        list,
        "Show notifications",
        "Show the notification count at the top of Home.",
        prefs.getShowNotifications(),
        on -> {
          prefs.setShowNotifications(on);
        });
    addToggle(
        list,
        "Notification dots",
        "Show a dot and count on apps that have notifications. Needs notification access.",
        prefs.getDots(),
        on -> {
          prefs.setDots(on);
          if (on && !NotificationDotsService.isEnabled(this)) {
            LauncherUtil.openNotificationAccess(this);
          }
        });
    notifStatus = body(list, "");
    Button notifAccess = button(list, "Open notification access");
    notifAccess.setOnClickListener(v -> LauncherUtil.openNotificationAccess(this));

    // Wallpaper and shortcuts
    section(list, "Wallpaper and shortcuts");
    Button wallpaper = button(list, "Change wallpaper");
    wallpaper.setOnClickListener(v -> LauncherUtil.changeWallpaper(this));
    Button actions = button(list, "Open Home actions");
    actions.setOnClickListener(
        v -> startActivity(new android.content.Intent(this, HomeActionsActivity.class)));
    Button apps = button(list, "Open app list");
    apps.setOnClickListener(
        v -> startActivity(new android.content.Intent(this, AppListActivity.class)));

    // Reset
    section(list, "Reset");
    Button reset = button(list, "Reset launcher");
    reset.setOnClickListener(
        v ->
            new AlertDialog.Builder(this)
                .setTitle("Reset launcher")
                .setMessage("Reset pages, dock, icons and layout to the default layout?")
                .setPositiveButton(
                    "Reset",
                    (d, w) -> {
                      prefs.reset();
                      say("Launcher reset.");
                      finish();
                    })
                .setNegativeButton("Cancel", null)
                .show());
  }

  @Override
  protected void onResume() {
    super.onResume();
    if (defaultStatus != null) {
      boolean isDefault = LauncherUtil.isDefaultLauncher(this);
      defaultStatus.setText(
          isDefault
              ? "Your Reader is your default Home app."
              : "Your Reader is not your default Home app yet.");
    }
    if (notifStatus != null) {
      boolean enabled = NotificationDotsService.isEnabled(this);
      notifStatus.setText(
          enabled
              ? "Notification access is on. Dots show notification counts."
              : "Notification access is off. Dots stay hidden until you allow it.");
    }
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

  private void section(LinearLayout parent, String text) {
    TextView tv = new TextView(this);
    tv.setText(text);
    tv.setTextColor(0xFF8AB4F8);
    tv.setTextSize(14);
    tv.setTypeface(Typeface.DEFAULT_BOLD);
    tv.setAccessibilityHeading(true);
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(MATCH, WRAP);
    lp.topMargin = dp(20);
    lp.bottomMargin = dp(4);
    parent.addView(tv, lp);
    View line = new View(this);
    line.setBackgroundColor(0x22FFFFFF);
    parent.addView(line, new LinearLayout.LayoutParams(MATCH, dp(1)));
  }

  private TextView body(LinearLayout parent, String text) {
    TextView tv = new TextView(this);
    tv.setText(text);
    tv.setTextColor(0xCCFFFFFF);
    tv.setTextSize(14);
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(MATCH, WRAP);
    lp.topMargin = dp(6);
    lp.bottomMargin = dp(4);
    parent.addView(tv, lp);
    return tv;
  }

  private Button button(LinearLayout parent, String text) {
    Button b = new Button(this);
    b.setText(text);
    b.setAllCaps(false);
    b.setTextColor(WHITE);
    b.setTextSize(15);
    b.setBackground(pill(0x33FFFFFF, 22));
    b.setPadding(dp(16), dp(4), dp(16), dp(4));
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(MATCH, WRAP);
    lp.topMargin = dp(6);
    lp.bottomMargin = dp(4);
    parent.addView(b, lp);
    return b;
  }

  private interface BoolSetter {
    void set(boolean value);
  }

  private void addToggle(
      LinearLayout parent, String title, String hint, boolean checked, BoolSetter setter) {
    LinearLayout row = new LinearLayout(this);
    row.setOrientation(LinearLayout.HORIZONTAL);
    row.setGravity(Gravity.CENTER_VERTICAL);
    row.setPadding(0, dp(8), 0, dp(8));
    LinearLayout col = new LinearLayout(this);
    col.setOrientation(LinearLayout.VERTICAL);
    TextView t = new TextView(this);
    t.setText(title);
    t.setTextColor(WHITE);
    t.setTextSize(16);
    col.addView(t, new LinearLayout.LayoutParams(MATCH, WRAP));
    TextView h = new TextView(this);
    h.setText(hint);
    h.setTextColor(0xB3FFFFFF);
    h.setTextSize(13);
    col.addView(h, new LinearLayout.LayoutParams(MATCH, WRAP));
    row.addView(col, new LinearLayout.LayoutParams(0, WRAP, 1f));
    Switch sw = new Switch(this);
    sw.setChecked(checked);
    sw.setContentDescription(title);
    sw.setOnCheckedChangeListener((b, isChecked) -> setter.set(isChecked));
    row.addView(sw, new LinearLayout.LayoutParams(WRAP, WRAP));
    parent.addView(row, new LinearLayout.LayoutParams(MATCH, WRAP));
  }

  private void addStepper(
      LinearLayout parent,
      String title,
      String hint,
      final IntValue value,
      final int min,
      final int max,
      final String suffix,
      final String[] names) {
    LinearLayout row = new LinearLayout(this);
    row.setOrientation(LinearLayout.HORIZONTAL);
    row.setGravity(Gravity.CENTER_VERTICAL);
    row.setPadding(0, dp(8), 0, dp(8));
    LinearLayout col = new LinearLayout(this);
    col.setOrientation(LinearLayout.VERTICAL);
    TextView t = new TextView(this);
    t.setText(title);
    t.setTextColor(WHITE);
    t.setTextSize(16);
    col.addView(t, new LinearLayout.LayoutParams(MATCH, WRAP));
    TextView h = new TextView(this);
    h.setText(hint);
    h.setTextColor(0xB3FFFFFF);
    h.setTextSize(13);
    col.addView(h, new LinearLayout.LayoutParams(MATCH, WRAP));
    row.addView(col, new LinearLayout.LayoutParams(0, WRAP, 1f));

    final TextView valueText = new TextView(this);
    valueText.setTextColor(WHITE);
    valueText.setTextSize(15);
    valueText.setMinWidth(dp(58));
    valueText.setGravity(Gravity.CENTER);
    valueText.setContentDescription(title + " value");
    valueText.setText(formatValue(value.get(), suffix, names));

    Button minus = smallButton("−", title + " decrease");
    Button plus = smallButton("+", title + " increase");
    minus.setOnClickListener(
        v -> {
          int next = Math.max(min, value.get() - 1);
          value.set(next);
          valueText.setText(formatValue(value.get(), suffix, names));
          valueText.setContentDescription(title + " " + valueText.getText());
          say(title + " " + valueText.getText());
        });
    plus.setOnClickListener(
        v -> {
          int next = Math.min(max, value.get() + 1);
          value.set(next);
          valueText.setText(formatValue(value.get(), suffix, names));
          valueText.setContentDescription(title + " " + valueText.getText());
          say(title + " " + valueText.getText());
        });
    row.addView(minus, new LinearLayout.LayoutParams(dp(44), dp(44)));
    row.addView(valueText, new LinearLayout.LayoutParams(dp(58), WRAP));
    row.addView(plus, new LinearLayout.LayoutParams(dp(44), dp(44)));
    parent.addView(row, new LinearLayout.LayoutParams(MATCH, WRAP));
  }

  private String formatValue(int value, String suffix, String[] names) {
    if (names != null && value >= 0 && value < names.length) {
      return names[value];
    }
    return suffix.isEmpty() ? String.valueOf(value) : value + " " + suffix;
  }

  private Button smallButton(String text, String description) {
    Button b = new Button(this);
    b.setText(text);
    b.setTextColor(WHITE);
    b.setTextSize(20);
    b.setBackground(pill(0x33FFFFFF, 20));
    b.setMinWidth(0);
    b.setMinHeight(0);
    b.setPadding(0, 0, 0, 0);
    b.setContentDescription(description);
    return b;
  }

  private void say(String message) {
    LauncherUtil.toast(this, message);
    LauncherUtil.announce(content, message);
  }
}
