package fyi.quin.yourreader.launcher;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Saved settings for the Your Reader launcher. */
public final class LauncherPrefs {
  public static final String NAME = "your_launcher";
  private final SharedPreferences sp;
  private final Context context;

  public LauncherPrefs(Context context) {
    this.context = context.getApplicationContext();
    this.sp = this.context.getSharedPreferences(NAME, Context.MODE_PRIVATE);
  }

  public SharedPreferences raw() {
    return sp;
  }

  public void ensureDefaults() {
    if (sp.getBoolean("defaults_done", false)) {
      return;
    }
    List<LauncherApps.AppInfo> all = LauncherApps.loadApps(context);
    List<LauncherApps.AppInfo> ordered = orderApps(all);
    int pages = getHomePagesRaw();
    int capacity = getColumnsRaw() * getRowsRaw();
    SharedPreferences.Editor ed = sp.edit();
    int index = 0;
    for (int p = 0; p < pages; p++) {
      List<String> keys = new ArrayList<>();
      while (keys.size() < capacity && index < ordered.size()) {
        keys.add(ordered.get(index).key);
        index++;
      }
      ed.putString("page_apps_" + p, join(keys));
    }
    List<String> dock = new ArrayList<>();
    int dockMax = getDockMaxRaw();
    for (LauncherApps.AppInfo app : ordered) {
      if (dock.size() >= dockMax) {
        break;
      }
      if (isPreferredDock(app)) {
        dock.add(app.key);
      }
    }
    for (LauncherApps.AppInfo app : ordered) {
      if (dock.size() >= dockMax) {
        break;
      }
      if (!dock.contains(app.key)) {
        dock.add(app.key);
      }
    }
    ed.putString("dock_apps", join(dock));
    ed.putBoolean("defaults_done", true);
    ed.apply();
  }

  private static List<LauncherApps.AppInfo> orderApps(List<LauncherApps.AppInfo> all) {
    String[] wanted = {
      "dialer", "messaging", "camera", "deskclock", "settings", "chrome", "gmail", "youtube",
      "maps", "photos", "calendar", "contacts", "files", "drive", "weather", "calculator"
    };
    List<LauncherApps.AppInfo> result = new ArrayList<>();
    for (String want : wanted) {
      for (LauncherApps.AppInfo app : all) {
        if (result.contains(app)) {
          continue;
        }
        String pkg = app.packageName.toLowerCase();
        String label = app.label.toLowerCase();
        if (pkg.contains(want) || label.contains(want)) {
          result.add(app);
          break;
        }
      }
    }
    for (LauncherApps.AppInfo app : all) {
      if (!result.contains(app)) {
        result.add(app);
      }
    }
    return result;
  }

  private static boolean isPreferredDock(LauncherApps.AppInfo app) {
    String pkg = app.packageName.toLowerCase();
    String label = app.label.toLowerCase();
    return pkg.contains("dialer")
        || pkg.contains("messaging")
        || pkg.contains("chrome")
        || pkg.contains("camera")
        || pkg.equals("com.android.settings")
        || label.equals("phone")
        || label.equals("messages");
  }

  private static String join(List<String> list) {
    StringBuilder sb = new StringBuilder();
    for (String s : list) {
      if (s != null && !s.isEmpty()) {
        if (sb.length() > 0) {
          sb.append('\n');
        }
        sb.append(s);
      }
    }
    return sb.toString();
  }

  private static List<String> split(String value) {
    List<String> list = new ArrayList<>();
    if (value == null || value.isEmpty()) {
      return list;
    }
    for (String s : value.split("\n")) {
      if (!s.isEmpty()) {
        list.add(s);
      }
    }
    return list;
  }

  // Pages
  public int getHomePages() {
    ensureDefaults();
    return getHomePagesRaw();
  }

  private int getHomePagesRaw() {
    return Math.max(1, Math.min(9, sp.getInt("home_pages", 3)));
  }

  public void setHomePages(int pages) {
    pages = Math.max(1, Math.min(9, pages));
    int old = getHomePages();
    if (pages < old) {
      List<String> moved = new ArrayList<>();
      for (int p = pages; p < old; p++) {
        moved.addAll(getPageApps(p));
        sp.edit().remove("page_apps_" + p).apply();
      }
      if (!moved.isEmpty()) {
        List<String> target = getPageApps(pages - 1);
        for (String key : moved) {
          if (!target.contains(key)) {
            target.add(key);
          }
        }
        savePageApps(pages - 1, target);
      }
    }
    sp.edit().putInt("home_pages", pages).apply();
  }

  // Grid and look
  public int getColumns() {
    ensureDefaults();
    return getColumnsRaw();
  }

  private int getColumnsRaw() {
    return Math.max(3, Math.min(5, sp.getInt("columns", 4)));
  }

  public void setColumns(int columns) {
    sp.edit().putInt("columns", Math.max(3, Math.min(5, columns))).apply();
  }

  public int getRows() {
    ensureDefaults();
    return getRowsRaw();
  }

  private int getRowsRaw() {
    return Math.max(3, Math.min(6, sp.getInt("rows", 5)));
  }

  public void setRows(int rows) {
    sp.edit().putInt("rows", Math.max(3, Math.min(6, rows))).apply();
  }

  public int getIconSizeDp() {
    return Math.max(40, Math.min(80, sp.getInt("icon_size", 56)));
  }

  public void setIconSizeDp(int size) {
    sp.edit().putInt("icon_size", Math.max(40, Math.min(80, size))).apply();
  }

  public boolean getLabels() {
    ensureDefaults();
    return sp.getBoolean("labels", true);
  }

  public void setLabels(boolean on) {
    sp.edit().putBoolean("labels", on).apply();
  }

  public boolean getSuitePage() {
    ensureDefaults();
    return sp.getBoolean("suite_page", true);
  }

  public void setSuitePage(boolean on) {
    sp.edit().putBoolean("suite_page", on).apply();
  }

  public boolean getDockEnabled() {
    ensureDefaults();
    return sp.getBoolean("dock_enabled", true);
  }

  public void setDockEnabled(boolean on) {
    sp.edit().putBoolean("dock_enabled", on).apply();
  }

  public int getDockMax() {
    ensureDefaults();
    return getDockMaxRaw();
  }

  private int getDockMaxRaw() {
    return Math.max(2, Math.min(6, sp.getInt("dock_max", 5)));
  }

  public void setDockMax(int max) {
    max = Math.max(2, Math.min(6, max));
    List<String> dock = getDock();
    while (dock.size() > max) {
      dock.remove(dock.size() - 1);
    }
    saveDock(dock);
    sp.edit().putInt("dock_max", max).apply();
  }

  // At a glance
  public boolean getShowClock() {
    ensureDefaults();
    return sp.getBoolean("ag_clock", true);
  }

  public void setShowClock(boolean on) {
    sp.edit().putBoolean("ag_clock", on).apply();
  }

  public boolean getShowDate() {
    ensureDefaults();
    return sp.getBoolean("ag_date", true);
  }

  public void setShowDate(boolean on) {
    sp.edit().putBoolean("ag_date", on).apply();
  }

  public boolean getShowBattery() {
    ensureDefaults();
    return sp.getBoolean("ag_battery", true);
  }

  public void setShowBattery(boolean on) {
    sp.edit().putBoolean("ag_battery", on).apply();
  }

  public boolean getShowNotifications() {
    ensureDefaults();
    return sp.getBoolean("ag_notifications", true);
  }

  public void setShowNotifications(boolean on) {
    sp.edit().putBoolean("ag_notifications", on).apply();
  }

  public boolean getDots() {
    ensureDefaults();
    return sp.getBoolean("dots", true);
  }

  public void setDots(boolean on) {
    sp.edit().putBoolean("dots", on).apply();
  }

  // Page apps
  public List<String> getPageApps(int page) {
    ensureDefaults();
    return split(sp.getString("page_apps_" + page, ""));
  }

  public void savePageApps(int page, List<String> keys) {
    sp.edit().putString("page_apps_" + page, join(keys)).apply();
  }

  // Dock
  public List<String> getDock() {
    ensureDefaults();
    return split(sp.getString("dock_apps", ""));
  }

  public void saveDock(List<String> keys) {
    sp.edit().putString("dock_apps", join(keys)).apply();
  }

  // Last shown home page
  public int getLastPage() {
    return Math.max(0, sp.getInt("last_page", 0));
  }

  public void setLastPage(int page) {
    sp.edit().putInt("last_page", Math.max(0, page)).apply();
  }

  public void reset() {
    sp.edit().clear().apply();
    ensureDefaults();
  }

  public List<String> defaultDock() {
    SharedPreferences.Editor keep = sp.edit();
    keep.putBoolean("defaults_done", false);
    keep.apply();
    ensureDefaults();
    return getDock();
  }

  public static List<String> asList(String[] values) {
    return new ArrayList<>(Arrays.asList(values));
  }
}
