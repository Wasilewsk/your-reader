package fyi.quin.yourreader.launcher;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Saved settings for the Your Reader launcher. */
public final class LauncherPrefs {
  public static final String NAME = "your_launcher";
  public static final int MAX_PAGES = 20;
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
    boolean done = sp.getBoolean("defaults_done", false);
    boolean layoutV2 = sp.getBoolean("layout_v2", false);
    if (done && layoutV2) {
      return;
    }
    List<LauncherApps.AppInfo> ordered = orderApps(LauncherApps.loadApps(context));
    if (!done) {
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
      sp.edit()
          .putString("dock_apps", join(dock))
          .putBoolean("defaults_done", true)
          .apply();
    }
    rebuildPagesFromApps(ordered);
    sp.edit()
        .putBoolean("layout_v2", true)
        .remove("home_pages")
        .remove("last_page")
        .apply();
  }

  /** Fills home pages with apps in order, as many pages as the grid needs. */
  private void rebuildPagesFromApps(List<LauncherApps.AppInfo> ordered) {
    List<List<String>> pages = new ArrayList<>();
    int capacity = Math.max(1, getColumnsRaw() * getRowsRaw());
    List<String> current = null;
    for (LauncherApps.AppInfo app : ordered) {
      if (current == null || current.size() >= capacity) {
        current = new ArrayList<>();
        pages.add(current);
      }
      current.add(app.key);
    }
    writePagesRaw(pages);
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
  /** Reads the home pages in order. Empty pages are left out, and there is always one page. */
  private List<List<String>> readPagesRaw() {
    List<List<String>> raw = new ArrayList<>();
    int last = 0;
    for (int i = 0; i < MAX_PAGES; i++) {
      List<String> page = split(sp.getString("page_apps_" + i, ""));
      raw.add(page);
      if (!page.isEmpty()) {
        last = i;
      }
    }
    List<List<String>> pages = new ArrayList<>();
    for (int i = 0; i <= last && i < raw.size(); i++) {
      if (!raw.get(i).isEmpty()) {
        pages.add(new ArrayList<>(raw.get(i)));
      }
    }
    if (pages.isEmpty()) {
      pages.add(new ArrayList<>());
    }
    return pages;
  }

  /** Writes the home pages in order, drops empty pages, and removes pages past the end. */
  private void writePagesRaw(List<List<String>> input) {
    List<List<String>> pages = new ArrayList<>();
    for (List<String> page : input) {
      if (!page.isEmpty()) {
        pages.add(new ArrayList<>(page));
      }
    }
    if (pages.isEmpty()) {
      pages.add(new ArrayList<>());
    }
    SharedPreferences.Editor ed = sp.edit();
    for (int i = 0; i < MAX_PAGES; i++) {
      if (i < pages.size()) {
        ed.putString("page_apps_" + i, join(pages.get(i)));
      } else {
        ed.remove("page_apps_" + i);
      }
    }
    ed.remove("home_pages");
    ed.apply();
  }

  /** The number of home pages. It grows and shrinks with the apps on them. */
  public int getHomePages() {
    ensureDefaults();
    return readPagesRaw().size();
  }

  public int pageCapacity() {
    return getColumns() * getRows();
  }

  public List<String> getPageApps(int page) {
    ensureDefaults();
    if (page < 0 || page >= MAX_PAGES) {
      return new ArrayList<>();
    }
    return split(sp.getString("page_apps_" + page, ""));
  }

  public void savePageApps(int page, List<String> keys) {
    if (page < 0 || page >= MAX_PAGES) {
      return;
    }
    sp.edit().putString("page_apps_" + page, join(keys)).apply();
  }

  public boolean isAppOnHome(String key) {
    ensureDefaults();
    for (List<String> page : readPagesRaw()) {
      if (page.contains(key)) {
        return true;
      }
    }
    return false;
  }

  /**
   * Adds an app to a home page. A full page passes the app to the next page with room, and the
   * last page opens a new page when it is full. Use a negative [preferredPage] for the first page
   * with room, or [preferredPage] equal to the page count to open a new page when there is room.
   *
   * @return the page the app was added to, -1 if all pages are full, or -2 if the app is already on
   *     a home page
   */
  public int addAppToHome(String key, int preferredPage) {
    ensureDefaults();
    if (key == null || key.isEmpty()) {
      return -1;
    }
    List<List<String>> pages = readPagesRaw();
    for (List<String> page : pages) {
      if (page.contains(key)) {
        return -2;
      }
    }
    int capacity = pageCapacity();
    int start = preferredPage < 0 ? 0 : preferredPage;
    if (start >= pages.size() && start > pages.size()) {
      while (pages.size() < start && pages.size() < MAX_PAGES) {
        pages.add(new ArrayList<>());
      }
    }
    for (int p = start; p < pages.size(); p++) {
      if (pages.get(p).size() < capacity) {
        pages.get(p).add(key);
        writePagesRaw(pages);
        return p;
      }
    }
    if (pages.size() < MAX_PAGES) {
      List<String> page = new ArrayList<>();
      page.add(key);
      pages.add(page);
      writePagesRaw(pages);
      return pages.size() - 1;
    }
    return -1;
  }

  public void removeAppFromHome(String key, int pageIndex) {
    ensureDefaults();
    List<List<String>> pages = readPagesRaw();
    if (pageIndex >= 0 && pageIndex < pages.size()) {
      pages.get(pageIndex).remove(key);
    } else {
      for (List<String> page : pages) {
        page.remove(key);
      }
    }
    writePagesRaw(pages);
  }

  /**
   * Moves an app to the next or previous home page. Moving past the last page opens a new page
   * when it is full and there is room for another page.
   *
   * @return the new page, or -1 if it could not move
   */
  public int moveAppAcrossPages(int fromPage, String key, int direction) {
    ensureDefaults();
    List<List<String>> pages = readPagesRaw();
    if (fromPage < 0 || fromPage >= pages.size()) {
      return -1;
    }
    if (!pages.get(fromPage).remove(key)) {
      return -1;
    }
    int target = fromPage + direction;
    if (target < 0) {
      pages.get(fromPage).add(key);
      writePagesRaw(pages);
      return -1;
    }
    int capacity = pageCapacity();
    int dest = -1;
    if (target < pages.size()) {
      for (int p = target; p < pages.size(); p++) {
        if (pages.get(p).size() < capacity) {
          dest = p;
          break;
        }
      }
    }
    if (dest < 0 && direction > 0 && pages.size() < MAX_PAGES) {
      pages.add(new ArrayList<>());
      dest = pages.size() - 1;
    }
    if (dest < 0 && target < pages.size()) {
      dest = target;
    }
    if (dest < 0) {
      pages.get(fromPage).add(key);
      writePagesRaw(pages);
      return -1;
    }
    pages.get(dest).add(key);
    writePagesRaw(pages);
    List<List<String>> after = readPagesRaw();
    for (int i = 0; i < after.size(); i++) {
      if (after.get(i).contains(key)) {
        return i;
      }
    }
    return dest;
  }

  /** Sends every app to the pages again, keeping their order, for a new grid size. */
  private void repackPages() {
    List<List<String>> old = readPagesRaw();
    List<String> all = new ArrayList<>();
    for (List<String> page : old) {
      all.addAll(page);
    }
    int capacity = Math.max(1, getColumnsRaw() * getRowsRaw());
    List<List<String>> pages = new ArrayList<>();
    List<String> current = null;
    for (String key : all) {
      if (current == null || current.size() >= capacity) {
        current = new ArrayList<>();
        pages.add(current);
      }
      current.add(key);
    }
    writePagesRaw(pages);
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
    ensureDefaults();
    sp.edit().putInt("columns", Math.max(3, Math.min(5, columns))).apply();
    repackPages();
  }

  public int getRows() {
    ensureDefaults();
    return getRowsRaw();
  }

  private int getRowsRaw() {
    return Math.max(3, Math.min(6, sp.getInt("rows", 5)));
  }

  public void setRows(int rows) {
    ensureDefaults();
    sp.edit().putInt("rows", Math.max(3, Math.min(6, rows))).apply();
    repackPages();
  }

  public int getIconSizeDp() {
    return Math.max(40, Math.min(80, sp.getInt("icon_size", 48)));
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
    sp.edit().putBoolean("defaults_done", false).apply();
    ensureDefaults();
    return getDock();
  }

  public static List<String> asList(String[] values) {
    return new ArrayList<>(Arrays.asList(values));
  }
}
