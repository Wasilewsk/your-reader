package fyi.quin.mobilemanager.uithemes;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.Insets;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import fyi.quin.suite.common.Ui;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import rikka.shizuku.Shizuku;

/**
 * The theme-aware recent apps screen. It reads tasks and snapshots as the shell user through
 * Shizuku and shows one of three layouts: Windows Phone cards, a One UI vertical stack, or an
 * Ubuntu Touch tile grid.
 */
public class SwitcherActivity extends Activity {
  private static final int WINDOWS_PHONE_ACCENT = 0xFF1BA1E2;
  private static final int UBUNTU_ORANGE = 0xFFE95420;

  private static volatile SwitcherActivity instance;

  private final Handler main = new Handler(Looper.getMainLooper());
  private final ExecutorService io = Executors.newSingleThreadExecutor();
  private final LruCache<Integer, Bitmap> thumbnails = new LruCache<>(12);
  private final Map<Integer, ImageView> imageViews = new HashMap<>();

  private FrameLayout rootFrame;
  private String theme = UiPrefs.THEME_ONE_UI;
  private List<UiTasks.Task> tasks = new ArrayList<>();
  private boolean loading;
  private Shizuku.OnRequestPermissionResultListener permissionListener;

  static boolean isVisibleInstance() {
    SwitcherActivity activity = instance;
    return activity != null && !activity.isFinishing() && !activity.isDestroyed();
  }

  static void reloadVisibleInstance() {
    SwitcherActivity activity = instance;
    if (activity != null) {
      activity.runOnUiThread(activity::reload);
    }
  }

  @Override
  protected void onCreate(Bundle savedInstanceState) {
    super.onCreate(savedInstanceState);
    instance = this;
    theme = UiPrefs.appTheme(this);
    if (UiPrefs.THEME_SYSTEM.equals(theme)) {
      theme = UiPrefs.THEME_ONE_UI;
    }
    rootFrame = new FrameLayout(this);
    rootFrame.setOnApplyWindowInsetsListener(
        (view, insets) -> {
          if (Build.VERSION.SDK_INT >= 30) {
            Insets bars = insets.getInsets(WindowInsets.Type.systemBars());
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom);
          } else {
            view.setPadding(
                insets.getSystemWindowInsetLeft(),
                insets.getSystemWindowInsetTop(),
                insets.getSystemWindowInsetRight(),
                insets.getSystemWindowInsetBottom());
          }
          return insets;
        });
    setContentView(rootFrame);
    permissionListener =
        (requestCode, grantResult) -> {
          if (grantResult == PackageManager.PERMISSION_GRANTED) {
            main.post(this::reload);
          }
        };
    try {
      Shizuku.addRequestPermissionResultListener(permissionListener);
    } catch (Throwable ignored) {
      // Shizuku is not installed or not available.
    }
    reload();
  }

  @Override
  protected void onNewIntent(Intent intent) {
    super.onNewIntent(intent);
    setIntent(intent);
    reload();
  }

  @Override
  protected void onStop() {
    super.onStop();
    if (!isChangingConfigurations()) {
      finish();
    }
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
    io.shutdownNow();
    if (instance == this) {
      instance = null;
    }
  }

  private int backgroundForTheme() {
    switch (theme) {
      case UiPrefs.THEME_WINDOWS_PHONE:
        return 0xFF000000;
      case UiPrefs.THEME_UBUNTU_TOUCH:
        return 0xFF2C2C2C;
      case UiPrefs.THEME_ONE_UI:
      default:
        return 0xEE0B0B0D;
    }
  }

  private int cornerForTheme() {
    switch (theme) {
      case UiPrefs.THEME_WINDOWS_PHONE:
        return 0;
      case UiPrefs.THEME_UBUNTU_TOUCH:
        return 8;
      case UiPrefs.THEME_ONE_UI:
      default:
        return 24;
    }
  }

  private GradientDrawable rounded(int color, int cornerDp) {
    GradientDrawable drawable = new GradientDrawable();
    drawable.setColor(color);
    drawable.setCornerRadius(Ui.dp(this, cornerDp));
    return drawable;
  }

  private Button styledButton(String text, int background, int textColor) {
    Button button = new Button(this);
    button.setText(text);
    button.setContentDescription(text);
    button.setAllCaps(false);
    button.setTextColor(textColor);
    button.setBackground(rounded(background, cornerForTheme()));
    button.setPadding(Ui.dp(this, 12), Ui.dp(this, 6), Ui.dp(this, 12), Ui.dp(this, 6));
    return button;
  }

  private TextView titleView(String text, int color) {
    TextView view = new TextView(this);
    view.setText(text);
    view.setTextColor(color);
    view.setTextSize(20);
    view.setGravity(Gravity.CENTER_VERTICAL);
    view.setPadding(0, 0, Ui.dp(this, 8), 0);
    return view;
  }

  private void reload() {
    if (loading) {
      return;
    }
    if (!UiTasks.hasPermission()) {
      showShizukuNeeded(
          UiTasks.isShizukuRunning()
              ? "UI themes needs Shizuku permission to read recent apps."
              : "Shizuku is not running. Start Shizuku, then grant access to UI themes.");
      return;
    }
    loading = true;
    showLoading();
    io.execute(
        () -> {
          List<UiTasks.Task> loaded = null;
          String error = null;
          try {
            loaded = UiTasks.recentTasks(getApplicationContext());
          } catch (Throwable t) {
            error = t.getMessage() == null ? t.toString() : t.getMessage();
          }
          final List<UiTasks.Task> result = loaded;
          final String failure = error;
          main.post(
              () -> {
                loading = false;
                if (isFinishing() || isDestroyed()) {
                  return;
                }
                if (failure != null) {
                  showShizukuNeeded("Could not read recent apps: " + failure);
                  return;
                }
                tasks = result == null ? new ArrayList<>() : result;
                render();
                loadSnapshots();
              });
        });
  }

  private void showLoading() {
    rootFrame.removeAllViews();
    rootFrame.setBackgroundColor(backgroundForTheme());
    TextView message = new TextView(this);
    message.setText("Loading recent apps");
    message.setTextColor(0xFFFFFFFF);
    message.setTextSize(18);
    message.setGravity(Gravity.CENTER);
    message.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
    rootFrame.addView(
        message,
        new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
  }

  private void showShizukuNeeded(String messageText) {
    rootFrame.removeAllViews();
    rootFrame.setBackgroundColor(backgroundForTheme());
    LinearLayout page = new LinearLayout(this);
    page.setOrientation(LinearLayout.VERTICAL);
    page.setPadding(Ui.dp(this, 24), Ui.dp(this, 24), Ui.dp(this, 24), Ui.dp(this, 24));
    page.setGravity(Gravity.CENTER_VERTICAL);
    rootFrame.addView(
        page,
        new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

    TextView title =
        titleView(themeTitle(), theme == UiPrefs.THEME_WINDOWS_PHONE ? WINDOWS_PHONE_ACCENT : 0xFFFFFFFF);
    page.addView(title);
    TextView message = new TextView(this);
    message.setText(messageText);
    message.setTextColor(0xFFEEEEEE);
    message.setTextSize(16);
    message.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 16));
    page.addView(message);
    if (!UiTasks.isShizukuRunning()) {
      Button open = styledButton("Open Shizuku", accentColor(), 0xFF000000);
      open.setOnClickListener(
          v -> {
            if (!UiTasks.openShizukuApp(this)) {
              announce("Shizuku is not installed.");
            }
          });
      page.addView(open);
    } else {
      Button grant = styledButton("Grant Shizuku access", accentColor(), 0xFF000000);
      grant.setOnClickListener(
          v -> {
            UiTasks.requestPermission(1);
            announce("Answer the Shizuku permission request.");
          });
      page.addView(grant);
    }
    Button back = styledButton("Close app switcher", 0xFF444444, 0xFFFFFFFF);
    back.setOnClickListener(v -> finish());
    page.addView(back);
  }

  private String themeTitle() {
    switch (theme) {
      case UiPrefs.THEME_WINDOWS_PHONE:
        return "Windows Phone";
      case UiPrefs.THEME_UBUNTU_TOUCH:
        return "Ubuntu Touch";
      case UiPrefs.THEME_ONE_UI:
      default:
        return "Recent apps";
    }
  }

  private int accentColor() {
    if (UiPrefs.THEME_WINDOWS_PHONE.equals(theme)) {
      return WINDOWS_PHONE_ACCENT;
    }
    if (UiPrefs.THEME_UBUNTU_TOUCH.equals(theme)) {
      return UBUNTU_ORANGE;
    }
    return 0xFF8AB4F8;
  }

  private void render() {
    rootFrame.removeAllViews();
    imageViews.clear();
    rootFrame.setBackgroundColor(backgroundForTheme());
    if (tasks.isEmpty()) {
      renderEmpty();
      return;
    }
    switch (theme) {
      case UiPrefs.THEME_WINDOWS_PHONE:
        renderWindowsPhone();
        break;
      case UiPrefs.THEME_UBUNTU_TOUCH:
        renderUbuntuTouch();
        break;
      case UiPrefs.THEME_ONE_UI:
      default:
        renderOneUi();
        break;
    }
  }

  private void renderEmpty() {
    LinearLayout page = new LinearLayout(this);
    page.setOrientation(LinearLayout.VERTICAL);
    page.setGravity(Gravity.CENTER);
    page.setPadding(Ui.dp(this, 24), Ui.dp(this, 24), Ui.dp(this, 24), Ui.dp(this, 24));
    TextView message = new TextView(this);
    message.setText("No recent apps");
    message.setTextColor(0xFFFFFFFF);
    message.setTextSize(18);
    message.setGravity(Gravity.CENTER);
    page.addView(message);
    Button back = styledButton("Close app switcher", 0xFF444444, 0xFFFFFFFF);
    back.setOnClickListener(v -> finish());
    page.addView(back);
    rootFrame.addView(
        page,
        new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
  }

  private LinearLayout buildHeader(boolean colored) {
    LinearLayout header = new LinearLayout(this);
    header.setOrientation(LinearLayout.HORIZONTAL);
    header.setGravity(Gravity.CENTER_VERTICAL);
    int background;
    if (colored) {
      background = UBUNTU_ORANGE;
    } else if (UiPrefs.THEME_WINDOWS_PHONE.equals(theme)) {
      background = 0xFF0A0A0A;
    } else {
      background = 0x00000000;
    }
    header.setBackgroundColor(background);
    header.setPadding(Ui.dp(this, 12), Ui.dp(this, 10), Ui.dp(this, 12), Ui.dp(this, 10));

    Button back =
        styledButton(
            "Back",
            UiPrefs.THEME_WINDOWS_PHONE.equals(theme) ? 0xFF222222 : 0x33FFFFFF,
            0xFFFFFFFF);
    back.setOnClickListener(v -> finish());
    header.addView(back);

    TextView title =
        titleView(
            themeTitle(),
            UiPrefs.THEME_WINDOWS_PHONE.equals(theme) ? WINDOWS_PHONE_ACCENT : 0xFFFFFFFF);
    LinearLayout.LayoutParams titleParams =
        new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
    titleParams.leftMargin = Ui.dp(this, 8);
    header.addView(title, titleParams);

    Button closeAll =
        styledButton(
            "Close all",
            UiPrefs.THEME_UBUNTU_TOUCH.equals(theme)
                ? 0xFFC7431A
                : UiPrefs.THEME_WINDOWS_PHONE.equals(theme) ? 0xFF222222 : 0xFF3A3A3C,
            0xFFFFFFFF);
    closeAll.setOnClickListener(v -> closeAllTasks());
    header.addView(closeAll);
    return header;
  }

  private LinearLayout buildCard(UiTasks.Task task, int screenshotHeight, boolean compact) {
    LinearLayout card = new LinearLayout(this);
    card.setOrientation(LinearLayout.VERTICAL);
    card.setFocusable(true);
    card.setClickable(true);
    card.setContentDescription("Switch to " + task.label);
    int cardColor;
    if (UiPrefs.THEME_WINDOWS_PHONE.equals(theme)) {
      cardColor = 0xFF1E1E1E;
    } else if (UiPrefs.THEME_UBUNTU_TOUCH.equals(theme)) {
      cardColor = 0xFF3B3B3B;
    } else {
      cardColor = 0xFF1C1C1E;
    }
    card.setBackground(rounded(cardColor, cornerForTheme()));
    if (UiPrefs.THEME_ONE_UI.equals(theme)) {
      card.setClipToOutline(true);
      card.setElevation(Ui.dp(this, 4));
    }
    int padding = Ui.dp(this, compact ? 10 : 12);
    card.setPadding(padding, padding, padding, padding);

    ImageView screenshot = new ImageView(this);
    screenshot.setScaleType(ImageView.ScaleType.CENTER_CROP);
    screenshot.setBackgroundColor(0xFF111111);
    screenshot.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
    Bitmap cached = thumbnails.get(task.taskId);
    if (cached != null) {
      screenshot.setScaleType(ImageView.ScaleType.CENTER_CROP);
      screenshot.setImageBitmap(cached);
    } else if (task.icon != null) {
      screenshot.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
      screenshot.setImageDrawable(task.icon);
    }
    card.addView(
        screenshot, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, screenshotHeight));
    imageViews.put(task.taskId, screenshot);

    LinearLayout row = new LinearLayout(this);
    row.setOrientation(LinearLayout.HORIZONTAL);
    row.setGravity(Gravity.CENTER_VERTICAL);
    row.setPadding(0, Ui.dp(this, 8), 0, 0);

    ImageView icon = new ImageView(this);
    icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
    Drawable drawable = task.icon;
    if (drawable != null) {
      icon.setImageDrawable(drawable);
    }
    row.addView(icon, new LinearLayout.LayoutParams(Ui.dp(this, 32), Ui.dp(this, 32)));

    TextView name = new TextView(this);
    name.setText(task.label);
    name.setTextColor(0xFFFFFFFF);
    name.setTextSize(compact ? 15 : 18);
    name.setSingleLine(true);
    name.setPadding(Ui.dp(this, 8), 0, Ui.dp(this, 8), 0);
    row.addView(name, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

    Button close = styledButton("Close", 0x33FFFFFF, 0xFFFFFFFF);
    close.setContentDescription("Close " + task.label);
    close.setOnClickListener(v -> closeTask(task));
    row.addView(close);
    card.addView(row);

    card.setOnClickListener(v -> switchTo(task));
    return card;
  }

  private void renderWindowsPhone() {
    LinearLayout page = new LinearLayout(this);
    page.setOrientation(LinearLayout.VERTICAL);
    page.setBackgroundColor(0xFF000000);
    rootFrame.addView(
        page,
        new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    page.addView(buildHeader(false));

    HorizontalScrollView scroll = new HorizontalScrollView(this);
    scroll.setHorizontalScrollBarEnabled(false);
    scroll.setFillViewport(true);
    LinearLayout row = new LinearLayout(this);
    row.setOrientation(LinearLayout.HORIZONTAL);
    row.setGravity(Gravity.CENTER_VERTICAL);
    row.setPadding(Ui.dp(this, 16), Ui.dp(this, 12), Ui.dp(this, 16), Ui.dp(this, 16));

    int widthPixels = getResources().getDisplayMetrics().widthPixels;
    int cardWidth = (int) (widthPixels * 0.78f);
    int screenshotHeight = (int) (cardWidth * 1.35f);
    for (int i = 0; i < tasks.size(); i++) {
      UiTasks.Task task = tasks.get(i);
      LinearLayout card = buildCard(task, screenshotHeight, false);
      LinearLayout.LayoutParams params =
          new LinearLayout.LayoutParams(cardWidth, ViewGroup.LayoutParams.WRAP_CONTENT);
      params.leftMargin = i == 0 ? 0 : Ui.dp(this, 14);
      row.addView(card, params);
    }
    scroll.addView(row);
    page.addView(
        scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

    TextView hint = new TextView(this);
    hint.setText("Swipe sideways to move between apps");
    hint.setTextColor(0xFFAAAAAA);
    hint.setTextSize(13);
    hint.setPadding(Ui.dp(this, 16), Ui.dp(this, 4), Ui.dp(this, 16), Ui.dp(this, 12));
    page.addView(hint);
  }

  private void renderOneUi() {
    LinearLayout page = new LinearLayout(this);
    page.setOrientation(LinearLayout.VERTICAL);
    page.setBackgroundColor(0x00000000);
    rootFrame.addView(
        page,
        new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    page.addView(buildHeader(false));

    ScrollView scroll = new ScrollView(this);
    scroll.setFillViewport(true);
    LinearLayout list = new LinearLayout(this);
    list.setOrientation(LinearLayout.VERTICAL);
    int padding = Ui.dp(this, 14);
    list.setPadding(padding, Ui.dp(this, 4), padding, padding);

    int screenshotHeight = (int) (getResources().getDisplayMetrics().heightPixels * 0.34f);
    for (int i = 0; i < tasks.size(); i++) {
      LinearLayout card = buildCard(tasks.get(i), screenshotHeight, false);
      LinearLayout.LayoutParams params =
          new LinearLayout.LayoutParams(
              ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
      params.bottomMargin = Ui.dp(this, 14);
      list.addView(card, params);
    }
    scroll.addView(list);
    page.addView(
        scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
  }

  private void renderUbuntuTouch() {
    LinearLayout page = new LinearLayout(this);
    page.setOrientation(LinearLayout.VERTICAL);
    page.setBackgroundColor(0xFF2C2C2C);
    rootFrame.addView(
        page,
        new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    page.addView(buildHeader(true));

    ScrollView scroll = new ScrollView(this);
    scroll.setFillViewport(true);
    LinearLayout grid = new LinearLayout(this);
    grid.setOrientation(LinearLayout.VERTICAL);
    grid.setPadding(Ui.dp(this, 10), Ui.dp(this, 10), Ui.dp(this, 10), Ui.dp(this, 10));

    for (int i = 0; i < tasks.size(); i += 2) {
      LinearLayout row = new LinearLayout(this);
      row.setOrientation(LinearLayout.HORIZONTAL);
      row.setLayoutParams(
          new LinearLayout.LayoutParams(
              ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
      row.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 4));
      for (int column = 0; column < 2; column++) {
        int index = i + column;
        if (index >= tasks.size()) {
          View spacer = new View(this);
          LinearLayout.LayoutParams spacerParams =
              new LinearLayout.LayoutParams(0, Ui.dp(this, 1), 1f);
          spacerParams.leftMargin = Ui.dp(this, 6);
          spacerParams.rightMargin = Ui.dp(this, 6);
          row.addView(spacer, spacerParams);
          continue;
        }
        UiTasks.Task task = tasks.get(index);
        LinearLayout tile = new LinearLayout(this);
        tile.setOrientation(LinearLayout.VERTICAL);
        tile.setGravity(Gravity.CENTER);
        tile.setFocusable(true);
        tile.setClickable(true);
        tile.setContentDescription("Switch to " + task.label);
        tile.setBackground(rounded(0xFF3B3B3B, 8));
        tile.setPadding(Ui.dp(this, 10), Ui.dp(this, 14), Ui.dp(this, 10), Ui.dp(this, 8));
        ImageView icon = new ImageView(this);
        icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        if (task.icon != null) {
          icon.setImageDrawable(task.icon);
        }
        tile.addView(icon, new LinearLayout.LayoutParams(Ui.dp(this, 56), Ui.dp(this, 56)));
        TextView name = new TextView(this);
        name.setText(task.label);
        name.setTextColor(0xFFFFFFFF);
        name.setTextSize(16);
        name.setGravity(Gravity.CENTER);
        name.setMaxLines(2);
        name.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));
        tile.addView(name);
        Button close = styledButton("Close", 0x33FFFFFF, 0xFFFFFFFF);
        close.setContentDescription("Close " + task.label);
        close.setOnClickListener(v -> closeTask(task));
        tile.addView(close);
        tile.setOnClickListener(v -> switchTo(task));
        LinearLayout.LayoutParams tileParams =
            new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tileParams.leftMargin = Ui.dp(this, 6);
        tileParams.rightMargin = Ui.dp(this, 6);
        row.addView(tile, tileParams);
      }
      grid.addView(row);
    }
    scroll.addView(grid);
    page.addView(
        scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

    Button closeAll = styledButton("Close all apps", UBUNTU_ORANGE, 0xFFFFFFFF);
    closeAll.setOnClickListener(v -> closeAllTasks());
    LinearLayout.LayoutParams closeParams =
        new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    closeParams.leftMargin = Ui.dp(this, 16);
    closeParams.rightMargin = Ui.dp(this, 16);
    closeParams.bottomMargin = Ui.dp(this, 16);
    page.addView(closeAll, closeParams);
  }

  private void loadSnapshots() {
    for (UiTasks.Task task : new ArrayList<>(tasks)) {
      final int taskId = task.taskId;
      final ImageView view = imageViews.get(taskId);
      if (view == null) {
        continue;
      }
      Bitmap cached = thumbnails.get(taskId);
      if (cached != null) {
        view.setScaleType(ImageView.ScaleType.CENTER_CROP);
        view.setImageBitmap(cached);
        continue;
      }
      io.execute(
          () -> {
            Bitmap bitmap = UiTasks.snapshot(taskId);
            if (bitmap == null) {
              return;
            }
            thumbnails.put(taskId, bitmap);
            main.post(
                () -> {
                  if (isFinishing() || isDestroyed()) {
                    return;
                  }
                  ImageView target = imageViews.get(taskId);
                  if (target != null) {
                    target.setScaleType(ImageView.ScaleType.CENTER_CROP);
                    target.setImageBitmap(bitmap);
                  }
                });
          });
    }
  }

  private void switchTo(UiTasks.Task task) {
    boolean launched = UiTasks.launch(task.taskId, UiTasks.taskAnimation(this));
    if (launched) {
      finish();
    } else {
      Toast.makeText(this, "Could not open " + task.label, Toast.LENGTH_SHORT).show();
    }
  }

  private void closeTask(UiTasks.Task task) {
    io.execute(
        () -> {
          UiTasks.remove(task.taskId);
          main.post(
              () -> {
                if (!isFinishing() && !isDestroyed()) {
                  reload();
                }
              });
        });
  }

  private void closeAllTasks() {
    List<UiTasks.Task> toClose = new ArrayList<>(tasks);
    io.execute(
        () -> {
          for (UiTasks.Task task : toClose) {
            UiTasks.remove(task.taskId);
          }
          main.post(
              () -> {
                goHome();
                finish();
              });
        });
  }

  private void goHome() {
    try {
      startActivity(
          new Intent(Intent.ACTION_MAIN)
              .addCategory(Intent.CATEGORY_HOME)
              .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
    } catch (Throwable ignored) {
      // The home key still works.
    }
  }

  private void announce(String message) {
    Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
  }
}
