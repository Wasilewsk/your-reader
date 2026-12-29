package fyi.quin.yourreader.launcher;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.Drawable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/** Loads and opens apps for the Your Reader launcher. */
public final class LauncherApps {
  public static final class AppInfo {
    public final String label;
    public final String packageName;
    public final String activityName;
    public final String key;
    public final ComponentName component;

    AppInfo(String label, ComponentName component) {
      this.label = label;
      this.component = component;
      this.packageName = component.getPackageName();
      this.activityName = component.getClassName();
      this.key = component.flattenToString();
    }
  }

  private LauncherApps() {}

  /** Returns all apps that have a launcher icon, sorted by name. */
  public static List<AppInfo> loadApps(Context context) {
    PackageManager pm = context.getPackageManager();
    Intent intent = new Intent(Intent.ACTION_MAIN);
    intent.addCategory(Intent.CATEGORY_LAUNCHER);
    List<ResolveInfo> found = pm.queryIntentActivities(intent, 0);
    List<AppInfo> apps = new ArrayList<>();
    String self = context.getPackageName();
    for (ResolveInfo ri : found) {
      ActivityInfo ai = ri.activityInfo;
      if (ai == null || ai.packageName == null || ai.name == null) {
        continue;
      }
      ComponentName cn = new ComponentName(ai.packageName, ai.name);
      if (self.equals(cn.getPackageName())) {
        continue;
      }
      CharSequence label = ri.loadLabel(pm);
      String name = label == null ? ai.name : label.toString().trim();
      if (name.isEmpty()) {
        name = ai.packageName;
      }
      apps.add(new AppInfo(name, cn));
    }
    Collections.sort(apps, Comparator.comparing(a -> a.label.toLowerCase()));
    return apps;
  }

  /** Finds an app by its stored "package/activity" key, even if it has no launcher icon. */
  public static AppInfo find(Context context, String key) {
    if (key == null || key.isEmpty()) {
      return null;
    }
    ComponentName cn = ComponentName.unflattenFromString(key);
    if (cn == null) {
      return null;
    }
    PackageManager pm = context.getPackageManager();
    try {
      ActivityInfo ai = pm.getActivityInfo(cn, 0);
      CharSequence label = ai.loadLabel(pm);
      String name = label == null ? ai.name : label.toString().trim();
      if (name.isEmpty()) {
        name = ai.packageName;
      }
      return new AppInfo(name, cn);
    } catch (Exception e) {
      return null;
    }
  }

  public static Drawable icon(Context context, AppInfo app) {
    PackageManager pm = context.getPackageManager();
    try {
      Drawable d = pm.getActivityIcon(app.component);
      if (d != null) {
        return d;
      }
    } catch (Exception ignored) {
      // Fall back to the default icon.
    }
    return pm.getDefaultActivityIcon();
  }

  public static String label(Context context, String key) {
    AppInfo app = find(context, key);
    return app == null ? "" : app.label;
  }

  public static String packageOf(String key) {
    ComponentName cn = ComponentName.unflattenFromString(key);
    return cn == null ? "" : cn.getPackageName();
  }

  public static boolean launch(Context context, String key) {
    AppInfo app = find(context, key);
    if (app == null) {
      return false;
    }
    Intent intent = new Intent(Intent.ACTION_MAIN);
    intent.addCategory(Intent.CATEGORY_LAUNCHER);
    intent.setComponent(app.component);
    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
    try {
      context.startActivity(intent);
      return true;
    } catch (Exception e) {
      return false;
    }
  }
}
