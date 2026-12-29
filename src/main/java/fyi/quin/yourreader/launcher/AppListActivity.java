package fyi.quin.yourreader.launcher;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;

/** The app list, opened from the Apps button, a two-finger swipe up, or the Home actions menu. */
public class AppListActivity extends Activity {
  private static final int WHITE = Color.WHITE;
  private static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;
  private static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;

  private LauncherPrefs prefs;
  private List<LauncherApps.AppInfo> allApps = new ArrayList<>();
  private EditText search;
  private LinearLayout grid;
  private LinearLayout content;

  @Override
  protected void onCreate(Bundle savedInstanceState) {
    super.onCreate(savedInstanceState);
    prefs = new LauncherPrefs(this);
    prefs.ensureDefaults();

    FrameLayout root = new FrameLayout(this);
    GradientDrawable bg =
        new GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            new int[] {0xFF111114, 0xFF1A1A22});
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
    Button home = new Button(this);
    home.setText("Home");
    home.setAllCaps(false);
    home.setTextColor(WHITE);
    home.setBackground(pill(0x33FFFFFF, 22));
    home.setMinWidth(0);
    home.setPadding(dp(16), dp(4), dp(16), dp(4));
    home.setContentDescription("Back to Home");
    home.setOnClickListener(v -> finish());
    header.addView(home, new LinearLayout.LayoutParams(WRAP, WRAP));

    TextView title = new TextView(this);
    title.setText("Apps");
    title.setTextColor(WHITE);
    title.setTextSize(24);
    title.setTypeface(Typeface.DEFAULT_BOLD);
    title.setPadding(dp(12), 0, 0, 0);
    header.addView(title, new LinearLayout.LayoutParams(0, WRAP, 1f));

    Button settings = new Button(this);
    settings.setText("Launcher settings");
    settings.setAllCaps(false);
    settings.setTextSize(13);
    settings.setTextColor(WHITE);
    settings.setBackground(pill(0x33FFFFFF, 22));
    settings.setMinWidth(0);
    settings.setPadding(dp(12), dp(4), dp(12), dp(4));
    settings.setOnClickListener(
        v -> startActivity(new android.content.Intent(this, LauncherSettingsActivity.class)));
    header.addView(settings, new LinearLayout.LayoutParams(WRAP, WRAP));
    content.addView(header, new LinearLayout.LayoutParams(MATCH, WRAP));

    search = new EditText(this);
    search.setHint("Search apps");
    search.setHintTextColor(0xB3FFFFFF);
    search.setTextColor(WHITE);
    search.setTextSize(16);
    search.setSingleLine(true);
    search.setBackground(pill(0x33FFFFFF, 24));
    search.setPadding(dp(16), dp(10), dp(16), dp(10));
    search.setContentDescription("Search apps");
    LinearLayout.LayoutParams searchLp = new LinearLayout.LayoutParams(MATCH, WRAP);
    searchLp.leftMargin = dp(14);
    searchLp.rightMargin = dp(14);
    searchLp.topMargin = dp(4);
    content.addView(search, searchLp);
    search.addTextChangedListener(
        new TextWatcher() {
          @Override
          public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

          @Override
          public void onTextChanged(CharSequence s, int start, int before, int count) {}

          @Override
          public void afterTextChanged(Editable s) {
            render(s == null ? "" : s.toString());
          }
        });

    ScrollView scroll = new ScrollView(this);
    scroll.setFillViewport(true);
    grid = new LinearLayout(this);
    grid.setOrientation(LinearLayout.VERTICAL);
    grid.setPadding(dp(10), dp(4), dp(10), dp(20));
    scroll.addView(grid, new ScrollView.LayoutParams(MATCH, WRAP));
    content.addView(scroll, new LinearLayout.LayoutParams(MATCH, 0, 1f));
  }

  @Override
  protected void onResume() {
    super.onResume();
    allApps = LauncherApps.loadApps(this);
    render(search == null || search.getText() == null ? "" : search.getText().toString());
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

  private void render(String query) {
    grid.removeAllViews();
    String q = query == null ? "" : query.trim().toLowerCase();
    List<View> cells = new ArrayList<>();
    boolean showLabels = prefs.getLabels();
    int iconSize = prefs.getIconSizeDp();
    boolean dots = prefs.getDots();
    for (final LauncherApps.AppInfo app : allApps) {
      if (!q.isEmpty() && !app.label.toLowerCase().contains(q)) {
        continue;
      }
      int badge =
          dots ? NotificationDotsService.countForPackage(this, app.packageName) : 0;
      View cell =
          makeAppCell(
              LauncherApps.icon(this, app),
              app.label,
              iconSize,
              showLabels,
              badge,
              v -> {
                if (!LauncherApps.launch(this, app.key)) {
                  LauncherUtil.toast(this, "Could not open " + app.label + ".");
                }
              },
              v -> {
                showAppMenu(app);
                return true;
              });
      cells.add(cell);
    }
    if (cells.isEmpty()) {
      TextView empty = new TextView(this);
      empty.setText("No apps found.");
      empty.setTextColor(WHITE);
      empty.setTextSize(16);
      empty.setGravity(Gravity.CENTER);
      empty.setPadding(0, dp(40), 0, dp(40));
      grid.addView(empty, new LinearLayout.LayoutParams(MATCH, WRAP));
      return;
    }
    addGrid(grid, cells, prefs.getColumns());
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
    cell.setOnLongClickListener(longClick);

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
      tv.setEllipsize(android.text.TextUtils.TruncateAt.END);
      LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(MATCH, WRAP);
      lp.topMargin = dp(2);
      cell.addView(tv, lp);
    }
    return cell;
  }

  private void showAppMenu(final LauncherApps.AppInfo app) {
    String[] items = {"Open", "Add to home", "Add to dock", "App info"};
    new AlertDialog.Builder(this)
        .setTitle(app.label)
        .setItems(
            items,
            (dialog, which) -> {
              if (which == 0) {
                if (!LauncherApps.launch(this, app.key)) {
                  LauncherUtil.toast(this, "Could not open " + app.label + ".");
                }
              } else if (which == 1) {
                choosePageFor(app);
              } else if (which == 2) {
                addToDock(app);
              } else {
                LauncherUtil.openAppDetails(this, app.packageName);
              }
            })
        .setNegativeButton("Cancel", null)
        .show();
  }

  private void choosePageFor(final LauncherApps.AppInfo app) {
    int pages = prefs.getHomePages();
    String[] labels = new String[pages + 1];
    for (int i = 0; i < pages; i++) {
      labels[i] = "Home page " + (i + 1);
    }
    labels[pages] = "New page";
    new AlertDialog.Builder(this)
        .setTitle("Add " + app.label + " to")
        .setItems(
            labels,
            (dialog, which) -> {
              int preferred = which == pages ? pages : which;
              int added = prefs.addAppToHome(app.key, preferred);
              if (added == -2) {
                say(app.label + " is already on a home page.");
              } else if (added < 0) {
                say("All home pages are full.");
              } else if (which == pages) {
                say(app.label + " added to a new home page.");
              } else {
                say(app.label + " added to home page " + (added + 1) + ".");
              }
            })
        .setNegativeButton("Cancel", null)
        .show();
  }

  private void addToDock(final LauncherApps.AppInfo app) {
    if (!prefs.getDockEnabled()) {
      say("The dock is off. Turn it on in launcher settings.");
      return;
    }
    List<String> dock = prefs.getDock();
    if (dock.contains(app.key)) {
      say(app.label + " is already in the dock.");
      return;
    }
    if (dock.size() >= prefs.getDockMax()) {
      say("The dock is full. Remove an app from the dock first.");
      return;
    }
    dock.add(app.key);
    prefs.saveDock(dock);
    say(app.label + " added to the dock.");
  }

  private void say(String message) {
    LauncherUtil.toast(this, message);
    LauncherUtil.announce(content, message);
  }
}
