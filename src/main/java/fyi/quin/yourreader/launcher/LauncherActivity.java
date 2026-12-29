package fyi.quin.yourreader.launcher;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.WallpaperManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.text.DateFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Your Reader home screen. It can be set as the default launcher, has iOS-style paging, a dock,
 * a Your Suite page, a customizable at-a-glance area, and a Home actions menu.
 */
public class LauncherActivity extends Activity {
  private static final int WHITE = Color.WHITE;

  private LauncherPrefs prefs;
  private RootLayout root;
  private LinearLayout content;
  private LinearLayout topBar;
  private LinearLayout atGlanceCard;
  private TextView timeText;
  private TextView dateText;
  private TextView batteryText;
  private TextView notifText;
  private SnapPager pager;
  private LinearLayout dotsRow;
  private TextView pageLabel;
  private LinearLayout dockRow;
  private Button appsButton;
  private final Handler handler = new Handler(Looper.getMainLooper());
  private Runnable ticker;
  private BroadcastReceiver dotsReceiver;

  @Override
  protected void onCreate(Bundle savedInstanceState) {
    super.onCreate(savedInstanceState);
    prefs = new LauncherPrefs(this);
    prefs.ensureDefaults();

    root = new RootLayout(this);
    root.setListener(this::openAppList);
    setContentView(root);

    Drawable wallpaper = null;
    try {
      wallpaper = WallpaperManager.getInstance(this).getDrawable();
    } catch (Exception ignored) {
      // Use the default gradient.
    }
    if (wallpaper != null) {
      root.setBackground(wallpaper);
    } else {
      GradientDrawable bg =
          new GradientDrawable(
              GradientDrawable.Orientation.TL_BR,
              new int[] {0xFF0B1020, 0xFF1B1230, 0xFF2A1A3D});
      root.setBackground(bg);
    }
    View scrim = new View(this);
    scrim.setBackgroundColor(0x3D000000);
    root.addView(
        scrim, new FrameLayout.LayoutParams(MATCH, MATCH));

    content = new LinearLayout(this);
    content.setOrientation(LinearLayout.VERTICAL);
    root.addView(content, new FrameLayout.LayoutParams(MATCH, MATCH));
    content.setOnApplyWindowInsetsListener(
        (v, insets) -> {
          content.setPadding(0, insets.getSystemWindowInsetTop(), 0, insets.getSystemWindowInsetBottom());
          return insets;
        });

    buildTopBar();
    content.addView(topBar, new LinearLayout.LayoutParams(MATCH, WRAP));

    pager = new SnapPager(this);
    pager.setPageWidth(getResources().getDisplayMetrics().widthPixels);
    content.addView(pager, new LinearLayout.LayoutParams(MATCH, 0, 1f));
    pager.setOnPageChangedListener(this::onPageChanged);

    LinearLayout indicator = new LinearLayout(this);
    indicator.setOrientation(LinearLayout.VERTICAL);
    indicator.setGravity(Gravity.CENTER_HORIZONTAL);
    indicator.setPadding(0, dp(4), 0, dp(4));
    dotsRow = new LinearLayout(this);
    dotsRow.setOrientation(LinearLayout.HORIZONTAL);
    dotsRow.setGravity(Gravity.CENTER);
    indicator.addView(dotsRow, new LinearLayout.LayoutParams(WRAP, WRAP));
    pageLabel = new TextView(this);
    pageLabel.setTextColor(WHITE);
    pageLabel.setTextSize(13);
    pageLabel.setShadowLayer(3, 0, 1, 0xAA000000);
    pageLabel.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
    indicator.addView(pageLabel, new LinearLayout.LayoutParams(WRAP, WRAP));
    content.addView(indicator, new LinearLayout.LayoutParams(MATCH, WRAP));

    dockRow = new LinearLayout(this);
    dockRow.setOrientation(LinearLayout.HORIZONTAL);
    dockRow.setGravity(Gravity.CENTER);
    dockRow.setBackground(pill(0x4D000000, 28));
    dockRow.setPadding(dp(8), dp(6), dp(8), dp(6));
    LinearLayout.LayoutParams dockLp =
        new LinearLayout.LayoutParams(MATCH, WRAP);
    dockLp.leftMargin = dp(14);
    dockLp.rightMargin = dp(14);
    dockLp.bottomMargin = dp(4);
    content.addView(dockRow, dockLp);

    LinearLayout bottomBar = new LinearLayout(this);
    bottomBar.setOrientation(LinearLayout.HORIZONTAL);
    bottomBar.setGravity(Gravity.CENTER);
    bottomBar.setPadding(0, dp(4), 0, dp(8));
    appsButton = new Button(this);
    appsButton.setText("Apps");
    appsButton.setAllCaps(false);
    appsButton.setTextSize(16);
    appsButton.setTextColor(WHITE);
    appsButton.setBackground(pill(0x73000000, 26));
    appsButton.setPadding(dp(26), dp(8), dp(26), dp(8));
    appsButton.setMinWidth(0);
    appsButton.setMinHeight(dp(44));
    appsButton.setContentDescription("Open app list. You can also swipe up with two fingers.");
    appsButton.setOnClickListener(v -> openAppList());
    bottomBar.addView(appsButton, new LinearLayout.LayoutParams(WRAP, WRAP));
    content.addView(bottomBar, new LinearLayout.LayoutParams(MATCH, WRAP));

    dotsReceiver =
        new BroadcastReceiver() {
          @Override
          public void onReceive(Context context, Intent intent) {
            if (!isFinishing()) {
              updateAtAGlance();
              rebuildPages();
              rebuildDock();
            }
          }
        };
    IntentFilter filter = new IntentFilter(NotificationDotsService.ACTION_DOTS_UPDATED);
    if (Build.VERSION.SDK_INT >= 33) {
      registerReceiver(dotsReceiver, filter, Context.RECEIVER_NOT_EXPORTED);
    } else {
      registerReceiver(dotsReceiver, filter);
    }
    ticker =
        new Runnable() {
          @Override
          public void run() {
            updateAtAGlance();
            handler.postDelayed(this, 15000);
          }
        };
  }

  @Override
  protected void onResume() {
    super.onResume();
    handler.removeCallbacks(ticker);
    handler.post(ticker);
    updateAtAGlance();
    rebuildPages();
    rebuildDock();
  }

  @Override
  protected void onPause() {
    handler.removeCallbacks(ticker);
    super.onPause();
  }

  @Override
  protected void onDestroy() {
    handler.removeCallbacks(ticker);
    try {
      unregisterReceiver(dotsReceiver);
    } catch (Exception ignored) {
      // Not registered.
    }
    super.onDestroy();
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

  private GradientDrawable circle(int color, int sizeDp) {
    GradientDrawable g = new GradientDrawable();
    g.setShape(GradientDrawable.OVAL);
    g.setColor(color);
    g.setSize(dp(sizeDp), dp(sizeDp));
    return g;
  }

  private static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;
  private static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;

  // Top bar and at a glance
  private boolean isLandscape() {
    return getResources().getConfiguration().orientation
        == android.content.res.Configuration.ORIENTATION_LANDSCAPE;
  }

  private void buildTopBar() {
    boolean landscape = isLandscape();
    topBar = new LinearLayout(this);
    topBar.setOrientation(landscape ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
    topBar.setGravity(landscape ? Gravity.CENTER_VERTICAL : Gravity.TOP);
    topBar.setPadding(dp(14), dp(8), dp(14), 0);

    LinearLayout row = new LinearLayout(this);
    row.setOrientation(LinearLayout.HORIZONTAL);
    row.setGravity(Gravity.CENTER_VERTICAL);
    Button homeButton = new Button(this);
    homeButton.setText("Home");
    homeButton.setAllCaps(false);
    homeButton.setTextSize(15);
    homeButton.setTextColor(WHITE);
    homeButton.setBackground(pill(0x73000000, 22));
    homeButton.setPadding(dp(18), dp(4), dp(18), dp(4));
    homeButton.setMinWidth(0);
    homeButton.setMinHeight(dp(40));
    homeButton.setContentDescription(
        "Home actions. Opens Home menu with battery, time, launcher settings and more.");
    homeButton.setOnClickListener(
        v -> startActivity(new Intent(this, HomeActionsActivity.class)));
    row.addView(homeButton, new LinearLayout.LayoutParams(WRAP, WRAP));
    topBar.addView(
        row,
        landscape
            ? new LinearLayout.LayoutParams(WRAP, WRAP)
            : new LinearLayout.LayoutParams(MATCH, WRAP));

    atGlanceCard = new LinearLayout(this);
    atGlanceCard.setOrientation(LinearLayout.HORIZONTAL);
    atGlanceCard.setGravity(Gravity.CENTER_VERTICAL);
    atGlanceCard.setBackground(pill(0x66000000, 22));
    atGlanceCard.setPadding(dp(14), dp(10), dp(14), dp(10));
    LinearLayout.LayoutParams cardLp =
        landscape
            ? new LinearLayout.LayoutParams(0, WRAP, 1f)
            : new LinearLayout.LayoutParams(MATCH, WRAP);
    if (landscape) {
      cardLp.leftMargin = dp(8);
    } else {
      cardLp.topMargin = dp(8);
    }
    topBar.addView(atGlanceCard, cardLp);

    LinearLayout left = new LinearLayout(this);
    left.setOrientation(LinearLayout.VERTICAL);
    timeText = new TextView(this);
    timeText.setTextColor(WHITE);
    timeText.setTextSize(30);
    timeText.setTypeface(Typeface.DEFAULT_BOLD);
    timeText.setShadowLayer(3, 0, 1, 0xAA000000);
    left.addView(timeText, new LinearLayout.LayoutParams(WRAP, WRAP));
    dateText = new TextView(this);
    dateText.setTextColor(WHITE);
    dateText.setTextSize(13);
    dateText.setShadowLayer(3, 0, 1, 0xAA000000);
    left.addView(dateText, new LinearLayout.LayoutParams(WRAP, WRAP));
    atGlanceCard.addView(left, new LinearLayout.LayoutParams(0, WRAP, 1f));

    LinearLayout right = new LinearLayout(this);
    right.setOrientation(LinearLayout.VERTICAL);
    right.setGravity(Gravity.END);
    batteryText = new TextView(this);
    batteryText.setTextColor(WHITE);
    batteryText.setTextSize(15);
    batteryText.setTypeface(Typeface.DEFAULT_BOLD);
    batteryText.setShadowLayer(3, 0, 1, 0xAA000000);
    batteryText.setGravity(Gravity.END);
    right.addView(batteryText, new LinearLayout.LayoutParams(WRAP, WRAP));
    notifText = new TextView(this);
    notifText.setTextColor(WHITE);
    notifText.setTextSize(13);
    notifText.setShadowLayer(3, 0, 1, 0xAA000000);
    notifText.setGravity(Gravity.END);
    right.addView(notifText, new LinearLayout.LayoutParams(WRAP, WRAP));
    atGlanceCard.addView(right, new LinearLayout.LayoutParams(WRAP, WRAP));
  }

  private void updateAtAGlance() {
    if (timeText == null) {
      return;
    }
    Date now = new Date();
    String timePattern =
        android.text.format.DateFormat.is24HourFormat(this) ? "HH:mm" : "h:mm a";
    String time = new SimpleDateFormat(timePattern, Locale.getDefault()).format(now);
    String date = DateFormat.getDateInstance(DateFormat.FULL, Locale.getDefault()).format(now);
    timeText.setText(time);
    timeText.setContentDescription("Time " + time);
    timeText.setVisibility(prefs.getShowClock() ? View.VISIBLE : View.GONE);
    dateText.setText(date);
    dateText.setContentDescription("Date " + date);
    dateText.setVisibility(prefs.getShowDate() ? View.VISIBLE : View.GONE);

    int percent = -1;
    boolean charging = false;
    try {
      Intent battery =
          registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
      if (battery != null) {
        int level = battery.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
        int scale = battery.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
        if (level >= 0 && scale > 0) {
          percent = Math.round(level * 100f / scale);
        }
        int status = battery.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
        charging =
            status == BatteryManager.BATTERY_STATUS_CHARGING
                || status == BatteryManager.BATTERY_STATUS_FULL;
      }
    } catch (Exception ignored) {
      // Battery is not available.
    }
    if (percent < 0) {
      try {
        BatteryManager bm = (BatteryManager) getSystemService(BATTERY_SERVICE);
        if (bm != null) {
          percent = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
        }
      } catch (Exception ignored) {
        // Battery is not available.
      }
    }
    String batteryLabel = percent < 0 ? "Battery" : "Battery " + percent + "%";
    String batteryDesc =
        percent < 0
            ? "Battery level is not available"
            : "Battery " + percent + " percent" + (charging ? ", charging" : "");
    batteryText.setText(batteryLabel + (charging ? " ⚡" : ""));
    batteryText.setContentDescription(batteryDesc);
    batteryText.setVisibility(prefs.getShowBattery() ? View.VISIBLE : View.GONE);

    int notes = NotificationDotsService.totalCount(this);
    boolean dotsOn = prefs.getDots();
    boolean listener = NotificationDotsService.isEnabled(this);
    String noteText;
    String noteDesc;
    if (!dotsOn) {
      noteText = "Dots off";
      noteDesc = "Notification dots are off. Open Home actions, then Launcher settings to turn them on.";
    } else if (!listener) {
      noteText = "Dots off";
      noteDesc = "Notification access is off. Open Home actions, then Notification dots to turn it on.";
    } else if (notes == 0) {
      noteText = "No notifications";
      noteDesc = "No notifications";
    } else {
      noteText = notes + (notes == 1 ? " notification" : " notifications");
      noteDesc = noteText;
    }
    notifText.setText(noteText);
    notifText.setContentDescription(noteDesc);
    notifText.setVisibility(prefs.getShowNotifications() ? View.VISIBLE : View.GONE);

    boolean leftVisible =
        prefs.getShowClock() || prefs.getShowDate();
    boolean rightVisible =
        prefs.getShowBattery() || prefs.getShowNotifications();
    atGlanceCard.setVisibility(leftVisible || rightVisible ? View.VISIBLE : View.GONE);
    notifText.setOnClickListener(
        v -> {
          if (prefs.getDots() && !NotificationDotsService.isEnabled(this)) {
            LauncherUtil.openNotificationAccess(this);
          }
        });
  }

  // Pages
  private void rebuildPages() {
    int width = getResources().getDisplayMetrics().widthPixels;
    pager.setPageWidth(width);
    int keep =
        pager.getPageCount() > 0 ? pager.getCurrentPage() : prefs.getLastPage();
    List<View> pages = new ArrayList<>();
    if (prefs.getSuitePage()) {
      pages.add(buildSuitePage());
    }
    for (int p = 0; p < prefs.getHomePages(); p++) {
      pages.add(buildHomePage(p));
    }
    if (pages.isEmpty()) {
      pages.add(buildHomePage(0));
    }
    pager.setPages(pages);
    int page = Math.max(0, Math.min(pages.size() - 1, keep));
    pager.goToPage(page, false);
    updateIndicator(page, pages.size());
  }

  private int suitePageOffset() {
    return prefs.getSuitePage() ? 1 : 0;
  }

  private void onPageChanged(int page, int total) {
    updateIndicator(page, total);
    prefs.setLastPage(page);
  }

  private void updateIndicator(int page, int total) {
    if (dotsRow == null) {
      return;
    }
    dotsRow.removeAllViews();
    for (int i = 0; i < total; i++) {
      final int target = i;
      View dot = new View(this);
      int size = i == page ? 10 : 7;
      dot.setBackground(circle(i == page ? WHITE : 0x88FFFFFF, size));
      dot.setClickable(true);
      dot.setFocusable(true);
      dot.setContentDescription("Page " + (i + 1) + " of " + total);
      LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(size), dp(size));
      lp.leftMargin = dp(4);
      lp.rightMargin = dp(4);
      lp.topMargin = dp(4);
      lp.bottomMargin = dp(4);
      dot.setOnClickListener(v -> pager.goToPage(target, true));
      dotsRow.addView(dot, lp);
    }
    String label = "Page " + (page + 1) + " of " + total;
    if (label.contentEquals(pageLabel.getText() == null ? "" : pageLabel.getText())) {
      return;
    }
    pageLabel.setText(label);
    pageLabel.setContentDescription(label);
  }

  private View buildHomePage(int pageIndex) {
    ScrollView scroll = new ScrollView(this);
    scroll.setFillViewport(true);
    LinearLayout col = new LinearLayout(this);
    col.setOrientation(LinearLayout.VERTICAL);
    col.setPadding(dp(12), dp(4), dp(12), dp(16));

    TextView header = new TextView(this);
    header.setText("Home " + (pageIndex + 1));
    header.setTextColor(0xB3FFFFFF);
    header.setTextSize(13);
    header.setGravity(Gravity.CENTER);
    header.setPadding(0, dp(2), 0, dp(2));
    col.addView(header, new LinearLayout.LayoutParams(MATCH, WRAP));

    List<View> cells = new ArrayList<>();
    List<String> keys = prefs.getPageApps(pageIndex);
    boolean showLabels = prefs.getLabels();
    int iconSize = prefs.getIconSizeDp();
    int columns = prefs.getColumns();
    for (String key : keys) {
      final String appKey = key;
      LauncherApps.AppInfo app = LauncherApps.find(this, key);
      if (app == null) {
        continue;
      }
      int badge =
          prefs.getDots()
              ? NotificationDotsService.countForPackage(this, app.packageName)
              : 0;
      View cell =
          makeAppCell(
              LauncherApps.icon(this, app),
              app.label,
              iconSize,
              showLabels,
              badge,
              v -> openApp(appKey),
              v -> {
                showAppMenu(pageIndex, appKey);
                return true;
              });
      cells.add(cell);
    }
    cells.add(makeAddCell(pageIndex));
    addGrid(col, cells, columns);
    scroll.addView(col, new ScrollView.LayoutParams(MATCH, WRAP));
    return scroll;
  }

  private View buildSuitePage() {
    ScrollView scroll = new ScrollView(this);
    scroll.setFillViewport(true);
    LinearLayout col = new LinearLayout(this);
    col.setOrientation(LinearLayout.VERTICAL);
    col.setPadding(dp(16), dp(8), dp(16), dp(20));

    TextView heading = new TextView(this);
    heading.setText("Your Suite");
    heading.setTextColor(WHITE);
    heading.setTextSize(26);
    heading.setTypeface(Typeface.DEFAULT_BOLD);
    heading.setShadowLayer(4, 0, 1, 0xCC000000);
    col.addView(heading, new LinearLayout.LayoutParams(MATCH, WRAP));

    TextView intro = new TextView(this);
    intro.setText(
        "Apps for Your Reader are here. Tap Your Suite to download them or open them. Each app installs on its own.");
    intro.setTextColor(WHITE);
    intro.setTextSize(14);
    intro.setShadowLayer(3, 0, 1, 0xAA000000);
    LinearLayout.LayoutParams introLp = new LinearLayout.LayoutParams(MATCH, WRAP);
    introLp.topMargin = dp(4);
    col.addView(intro, introLp);

    Button suiteButton = new Button(this);
    suiteButton.setText("Your Suite");
    suiteButton.setAllCaps(false);
    suiteButton.setTextSize(17);
    suiteButton.setTextColor(WHITE);
    suiteButton.setBackground(pill(0x99000000, 24));
    suiteButton.setPadding(dp(18), dp(10), dp(18), dp(10));
    suiteButton.setContentDescription("Your Suite. Opens all Your Suite apps.");
    suiteButton.setOnClickListener(v -> LauncherUtil.openSuite(this));
    LinearLayout.LayoutParams suiteLp = new LinearLayout.LayoutParams(MATCH, WRAP);
    suiteLp.topMargin = dp(12);
    col.addView(suiteButton, suiteLp);

    List<fyi.quin.yourreader.suite.SuiteActivity.App> installed = new ArrayList<>();
    for (fyi.quin.yourreader.suite.SuiteActivity.App app :
        fyi.quin.yourreader.suite.SuiteActivity.APPS) {
      if (fyi.quin.yourreader.suite.SuiteActivity.isSuiteAppInstalled(this, app)) {
        installed.add(app);
      }
    }
    boolean showLabels = prefs.getLabels();
    int columns = prefs.getColumns();
    if (installed.isEmpty()) {
      TextView empty = new TextView(this);
      empty.setText("No apps are installed yet.");
      empty.setTextColor(WHITE);
      empty.setTextSize(15);
      empty.setShadowLayer(3, 0, 1, 0xAA000000);
      LinearLayout.LayoutParams emptyLp = new LinearLayout.LayoutParams(MATCH, WRAP);
      emptyLp.topMargin = dp(14);
      col.addView(empty, emptyLp);
    } else {
      List<View> cells = new ArrayList<>();
      for (final fyi.quin.yourreader.suite.SuiteActivity.App app : installed) {
        Drawable icon;
        try {
          icon = getPackageManager().getApplicationIcon(app.packageName);
        } catch (Exception e) {
          icon = getPackageManager().getDefaultActivityIcon();
        }
        int badge =
            prefs.getDots()
                ? NotificationDotsService.countForPackage(this, app.packageName)
                : 0;
        View cell =
            makeAppCell(
                icon,
                app.name,
                prefs.getIconSizeDp(),
                showLabels,
                badge,
                v -> fyi.quin.yourreader.suite.SuiteActivity.launchSuiteApp(this, app),
                v -> {
                  showSuiteAppMenu(app);
                  return true;
                });
        cells.add(cell);
      }
      LinearLayout grid = new LinearLayout(this);
      grid.setOrientation(LinearLayout.VERTICAL);
      addGrid(grid, cells, columns);
      LinearLayout.LayoutParams gridLp = new LinearLayout.LayoutParams(MATCH, WRAP);
      gridLp.topMargin = dp(8);
      col.addView(grid, gridLp);
    }
    scroll.addView(col, new ScrollView.LayoutParams(MATCH, WRAP));
    return scroll;
  }

  private void addGrid(LinearLayout parent, List<View> cells, int columns) {
    int cols = Math.max(1, columns);
    LinearLayout row = null;
    for (int i = 0; i < cells.size(); i++) {
      if (i % cols == 0) {
        row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(MATCH, WRAP);
        rlp.topMargin = dp(10);
        parent.addView(row, rlp);
      }
      LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, WRAP, 1f);
      lp.leftMargin = dp(2);
      lp.rightMargin = dp(2);
      row.addView(cells.get(i), lp);
    }
  }

  private View makeAppCell(
      Drawable icon,
      String label,
      int iconSizeDp,
      boolean showLabel,
      int badge,
      View.OnClickListener click,
      View.OnLongClickListener longClick) {
    LinearLayout cell = new LinearLayout(this);
    cell.setOrientation(LinearLayout.VERTICAL);
    cell.setGravity(Gravity.CENTER_HORIZONTAL);
    cell.setClickable(true);
    cell.setFocusable(true);
    cell.setPadding(dp(2), dp(4), dp(2), dp(4));

    String desc = label;
    if (badge > 0) {
      desc = label + ", " + badge + (badge == 1 ? " notification" : " notifications");
    }
    cell.setContentDescription(desc);
    cell.setOnClickListener(click);
    if (longClick != null) {
      cell.setOnLongClickListener(longClick);
    }

    FrameLayout wrap = new FrameLayout(this);
    int px = dp(iconSizeDp);
    wrap.setLayoutParams(new LinearLayout.LayoutParams(px, px));
    ImageView image = new ImageView(this);
    image.setImageDrawable(icon);
    image.setScaleType(ImageView.ScaleType.FIT_CENTER);
    wrap.addView(image, new FrameLayout.LayoutParams(MATCH, MATCH));
    if (badge > 0) {
      View dot = new View(this);
      dot.setBackground(circle(0xFFFF453A, 11));
      FrameLayout.LayoutParams dlp = new FrameLayout.LayoutParams(dp(11), dp(11));
      dlp.gravity = Gravity.END | Gravity.TOP;
      dlp.topMargin = dp(2);
      dlp.rightMargin = dp(1);
      wrap.addView(dot, dlp);
    }
    cell.addView(wrap);

    if (showLabel) {
      TextView tv = new TextView(this);
      tv.setText(label);
      tv.setTextColor(WHITE);
      tv.setTextSize(12);
      tv.setGravity(Gravity.CENTER);
      tv.setMaxLines(1);
      tv.setEllipsize(TextUtils.TruncateAt.END);
      tv.setShadowLayer(3, 0, 1, 0xAA000000);
      LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(MATCH, WRAP);
      lp.topMargin = dp(2);
      cell.addView(tv, lp);
    }
    return cell;
  }

  private View makeAddCell(final int pageIndex) {
    LinearLayout cell = new LinearLayout(this);
    cell.setOrientation(LinearLayout.VERTICAL);
    cell.setGravity(Gravity.CENTER_HORIZONTAL);
    cell.setClickable(true);
    cell.setFocusable(true);
    cell.setPadding(dp(2), dp(4), dp(2), dp(4));
    cell.setContentDescription("Add app to home page " + (pageIndex + 1));

    FrameLayout wrap = new FrameLayout(this);
    int px = dp(prefs.getIconSizeDp());
    wrap.setLayoutParams(new LinearLayout.LayoutParams(px, px));
    GradientDrawable bg = pill(0x44000000, 18);
    wrap.setBackground(bg);
    TextView plus = new TextView(this);
    plus.setText("+");
    plus.setTextColor(WHITE);
    plus.setTextSize(30);
    plus.setGravity(Gravity.CENTER);
    wrap.addView(plus, new FrameLayout.LayoutParams(MATCH, MATCH));
    cell.addView(wrap);

    TextView tv = new TextView(this);
    tv.setText("Add app");
    tv.setTextColor(WHITE);
    tv.setTextSize(12);
    tv.setGravity(Gravity.CENTER);
    tv.setShadowLayer(3, 0, 1, 0xAA000000);
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(MATCH, WRAP);
    lp.topMargin = dp(2);
    cell.addView(tv, lp);

    cell.setOnClickListener(v -> showAddAppDialog(pageIndex));
    return cell;
  }

  private void rebuildDock() {
    if (dockRow == null) {
      return;
    }
    dockRow.removeAllViews();
    if (!prefs.getDockEnabled()) {
      dockRow.setVisibility(View.GONE);
      return;
    }
    List<String> dock = prefs.getDock();
    int max = prefs.getDockMax();
    List<View> cells = new ArrayList<>();
    boolean showDot = prefs.getDots();
    int shown = 0;
    for (int i = 0; i < dock.size() && shown < max; i++) {
      final int dockIndex = i;
      final String key = dock.get(i);
      LauncherApps.AppInfo app = LauncherApps.find(this, key);
      if (app == null) {
        continue;
      }
      int badge =
          showDot ? NotificationDotsService.countForPackage(this, app.packageName) : 0;
      View cell =
          makeAppCell(
              LauncherApps.icon(this, app),
              app.label,
              isLandscape() ? 42 : 52,
              false,
              badge,
              v -> openApp(key),
              v -> {
                showDockMenu(dockIndex, key);
                return true;
              });
      cells.add(cell);
      shown++;
    }
    if (cells.isEmpty()) {
      dockRow.setVisibility(View.GONE);
      return;
    }
    dockRow.setVisibility(View.VISIBLE);
    for (View cell : cells) {
      dockRow.addView(cell, new LinearLayout.LayoutParams(0, WRAP, 1f));
    }
  }

  // App actions
  private void openApp(String key) {
    if (!LauncherApps.launch(this, key)) {
      LauncherUtil.toast(this, "Could not open the app.");
    }
  }

  private void openAppList() {
    startActivity(new Intent(this, AppListActivity.class));
  }

  private void showAddAppDialog(final int pageIndex) {
    final List<LauncherApps.AppInfo> apps = LauncherApps.loadApps(this);
    if (apps.isEmpty()) {
      LauncherUtil.announce(root, "No apps found.");
      return;
    }
    String[] labels = new String[apps.size()];
    for (int i = 0; i < apps.size(); i++) {
      labels[i] = apps.get(i).label;
    }
    new AlertDialog.Builder(this)
        .setTitle("Add app to page " + (pageIndex + 1))
        .setItems(labels, (dialog, which) -> addAppToPage(pageIndex, apps.get(which)))
        .setNegativeButton("Cancel", null)
        .show();
  }

  private void addAppToPage(int pageIndex, LauncherApps.AppInfo app) {
    List<String> keys = prefs.getPageApps(pageIndex);
    if (keys.contains(app.key)) {
      say(app.label + " is already on this page.");
      return;
    }
    int capacity = prefs.getColumns() * prefs.getRows();
    if (keys.size() >= capacity) {
      say("This page is full. Remove an app or change the grid in launcher settings.");
      return;
    }
    keys.add(app.key);
    prefs.savePageApps(pageIndex, keys);
    rebuildPages();
    say(app.label + " added.");
  }

  private void say(String message) {
    LauncherUtil.toast(this, message);
    LauncherUtil.announce(root, message);
  }

  private void showAppMenu(final int pageIndex, final String key) {
    LauncherApps.AppInfo app = LauncherApps.find(this, key);
    if (app == null) {
      return;
    }
    final List<String> labels = new ArrayList<>();
    final List<Runnable> actions = new ArrayList<>();
    labels.add("Open");
    actions.add(() -> openApp(key));
    final int pages = prefs.getHomePages();
    if (pageIndex + 1 < pages) {
      labels.add("Move to next page");
      actions.add(
          () -> {
            List<String> from = prefs.getPageApps(pageIndex);
            from.remove(key);
            prefs.savePageApps(pageIndex, from);
            List<String> to = prefs.getPageApps(pageIndex + 1);
            if (!to.contains(key)) {
              to.add(key);
            }
            prefs.savePageApps(pageIndex + 1, to);
            rebuildPages();
            say(app.label + " moved to page " + (pageIndex + 2) + ".");
          });
    }
    if (pageIndex > 0) {
      labels.add("Move to previous page");
      actions.add(
          () -> {
            List<String> from = prefs.getPageApps(pageIndex);
            from.remove(key);
            prefs.savePageApps(pageIndex, from);
            List<String> to = prefs.getPageApps(pageIndex - 1);
            if (!to.contains(key)) {
              to.add(key);
            }
            prefs.savePageApps(pageIndex - 1, to);
            rebuildPages();
            say(app.label + " moved to page " + pageIndex + ".");
          });
    }
    labels.add("Move up");
    actions.add(
        () -> {
          List<String> keys = prefs.getPageApps(pageIndex);
          int i = keys.indexOf(key);
          if (i > 0) {
            keys.remove(i);
            keys.add(i - 1, key);
            prefs.savePageApps(pageIndex, keys);
            rebuildPages();
          }
        });
    labels.add("Move down");
    actions.add(
        () -> {
          List<String> keys = prefs.getPageApps(pageIndex);
          int i = keys.indexOf(key);
          if (i >= 0 && i < keys.size() - 1) {
            keys.remove(i);
            keys.add(i + 1, key);
            prefs.savePageApps(pageIndex, keys);
            rebuildPages();
          }
        });
    if (prefs.getDockEnabled()) {
      labels.add("Add to dock");
      actions.add(
          () -> {
            List<String> dock = prefs.getDock();
            if (dock.contains(key)) {
              say(app.label + " is already in the dock.");
            } else if (dock.size() >= prefs.getDockMax()) {
              say("The dock is full. Remove an app from the dock first.");
            } else {
              dock.add(key);
              prefs.saveDock(dock);
              rebuildDock();
              say(app.label + " added to the dock.");
            }
          });
    }
    labels.add("Remove from home");
    actions.add(
        () -> {
          List<String> keys = prefs.getPageApps(pageIndex);
          keys.remove(key);
          prefs.savePageApps(pageIndex, keys);
          rebuildPages();
          say(app.label + " removed from home.");
        });
    labels.add("App info");
    actions.add(() -> LauncherUtil.openAppDetails(this, app.packageName));

    new AlertDialog.Builder(this)
        .setTitle(app.label)
        .setItems(labels.toArray(new String[0]), (dialog, which) -> actions.get(which).run())
        .setNegativeButton("Cancel", null)
        .show();
  }

  private void showSuiteAppMenu(final fyi.quin.yourreader.suite.SuiteActivity.App app) {
    String[] items = {"Open", "App info"};
    new AlertDialog.Builder(this)
        .setTitle(app.name)
        .setItems(
            items,
            (dialog, which) -> {
              if (which == 0) {
                fyi.quin.yourreader.suite.SuiteActivity.launchSuiteApp(this, app);
              } else {
                LauncherUtil.openAppDetails(this, app.packageName);
              }
            })
        .setNegativeButton("Cancel", null)
        .show();
  }

  private void showDockMenu(final int index, final String key) {
    LauncherApps.AppInfo app = LauncherApps.find(this, key);
    if (app == null) {
      return;
    }
    final List<String> labels = new ArrayList<>();
    final List<Runnable> actions = new ArrayList<>();
    labels.add("Open");
    actions.add(() -> openApp(key));
    final List<String> dock = prefs.getDock();
    if (index > 0) {
      labels.add("Move left");
      actions.add(
          () -> {
            List<String> list = prefs.getDock();
            int i = list.indexOf(key);
            if (i > 0) {
              list.remove(i);
              list.add(i - 1, key);
              prefs.saveDock(list);
              rebuildDock();
            }
          });
    }
    if (index < dock.size() - 1) {
      labels.add("Move right");
      actions.add(
          () -> {
            List<String> list = prefs.getDock();
            int i = list.indexOf(key);
            if (i >= 0 && i < list.size() - 1) {
              list.remove(i);
              list.add(i + 1, key);
              prefs.saveDock(list);
              rebuildDock();
            }
          });
    }
    labels.add("Remove from dock");
    actions.add(
        () -> {
          List<String> list = prefs.getDock();
          list.remove(key);
          prefs.saveDock(list);
          rebuildDock();
          say(app.label + " removed from the dock.");
        });
    labels.add("App info");
    actions.add(() -> LauncherUtil.openAppDetails(this, app.packageName));

    new AlertDialog.Builder(this)
        .setTitle(app.label)
        .setItems(labels.toArray(new String[0]), (dialog, which) -> actions.get(which).run())
        .setNegativeButton("Cancel", null)
        .show();
  }

  /** Root layout that detects a two-finger swipe up to open the app list. */
  private static class RootLayout extends FrameLayout {
    interface Listener {
      void onTwoFingerSwipeUp();
    }

    private Listener listener;
    private boolean tracking;
    private float startY;
    private float startX;

    RootLayout(Context context) {
      super(context);
    }

    void setListener(Listener listener) {
      this.listener = listener;
    }

    private float averageY(MotionEvent ev) {
      float sum = 0;
      int count = Math.min(2, ev.getPointerCount());
      for (int i = 0; i < count; i++) {
        sum += ev.getY(i);
      }
      return sum / Math.max(1, count);
    }

    private float averageX(MotionEvent ev) {
      float sum = 0;
      int count = Math.min(2, ev.getPointerCount());
      for (int i = 0; i < count; i++) {
        sum += ev.getX(i);
      }
      return sum / Math.max(1, count);
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
      int action = ev.getActionMasked();
      if (ev.getPointerCount() >= 2) {
        if (action == MotionEvent.ACTION_POINTER_DOWN
            || action == MotionEvent.ACTION_DOWN
            || !tracking) {
          tracking = true;
          startY = averageY(ev);
          startX = averageX(ev);
        } else if (action == MotionEvent.ACTION_MOVE && tracking) {
          float dy = startY - averageY(ev);
          float dx = Math.abs(averageX(ev) - startX);
          float threshold = 80 * getResources().getDisplayMetrics().density;
          if (dy > threshold && dy > dx * 1.5f) {
            tracking = false;
            if (listener != null) {
              listener.onTwoFingerSwipeUp();
            }
          }
        }
      } else if (action == MotionEvent.ACTION_UP
          || action == MotionEvent.ACTION_CANCEL
          || action == MotionEvent.ACTION_POINTER_UP) {
        tracking = false;
      }
      return super.dispatchTouchEvent(ev);
    }
  }
}
