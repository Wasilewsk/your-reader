package fyi.quin.yourreader.launcher;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.provider.Settings;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import java.util.HashMap;
import java.util.Map;

/** Counts notifications for each app so the launcher can show dots and a notification count. */
public class NotificationDotsService extends NotificationListenerService {
  public static final String ACTION_DOTS_UPDATED = "fyi.quin.yourreader.action.DOTS_UPDATED";

  @Override
  public void onListenerConnected() {
    super.onListenerConnected();
    update();
  }

  @Override
  public void onNotificationPosted(StatusBarNotification sbn) {
    update();
  }

  @Override
  public void onNotificationRemoved(StatusBarNotification sbn) {
    update();
  }

  private void update() {
    Map<String, Integer> counts = new HashMap<>();
    try {
      StatusBarNotification[] active = getActiveNotifications();
      String self = getPackageName();
      if (active != null) {
        for (StatusBarNotification sbn : active) {
          if (sbn == null || sbn.getPackageName() == null) {
            continue;
          }
          if (self.equals(sbn.getPackageName())) {
            continue;
          }
          Integer old = counts.get(sbn.getPackageName());
          counts.put(sbn.getPackageName(), old == null ? 1 : old + 1);
        }
      }
    } catch (Exception ignored) {
      // Service is not connected yet.
    }
    StringBuilder sb = new StringBuilder();
    for (Map.Entry<String, Integer> e : counts.entrySet()) {
      if (sb.length() > 0) {
        sb.append('\n');
      }
      sb.append(e.getKey()).append('=').append(e.getValue());
    }
    SharedPreferences sp = getSharedPreferences(LauncherPrefs.NAME, MODE_PRIVATE);
    sp.edit().putString("notif_counts", sb.toString()).apply();
    sendBroadcast(
        new Intent(ACTION_DOTS_UPDATED).setPackage(getPackageName()));
  }

  private static Map<String, Integer> readCounts(Context context) {
    Map<String, Integer> map = new HashMap<>();
    SharedPreferences sp = context.getSharedPreferences(LauncherPrefs.NAME, MODE_PRIVATE);
    String value = sp.getString("notif_counts", "");
    if (value == null || value.isEmpty()) {
      return map;
    }
    for (String line : value.split("\n")) {
      int eq = line.lastIndexOf('=');
      if (eq > 0) {
        try {
          map.put(line.substring(0, eq), Integer.parseInt(line.substring(eq + 1)));
        } catch (NumberFormatException ignored) {
          // Ignore a bad line.
        }
      }
    }
    return map;
  }

  public static int countForPackage(Context context, String packageName) {
    Integer c = readCounts(context).get(packageName);
    return c == null ? 0 : c;
  }

  public static int totalCount(Context context) {
    int total = 0;
    for (int c : readCounts(context).values()) {
      total += c;
    }
    return total;
  }

  public static boolean isEnabled(Context context) {
    try {
      String flat =
          new ComponentName(context, NotificationDotsService.class).flattenToString();
      String enabled =
          Settings.Secure.getString(context.getContentResolver(), "enabled_notification_listeners");
      if (enabled == null) {
        return false;
      }
      for (String part : enabled.split(":")) {
        if (part.equals(flat) || part.startsWith(flat + "/")) {
          return true;
        }
      }
      return enabled.contains(context.getPackageName() + "/." + "launcher.NotificationDotsService")
          || enabled.contains(flat);
    } catch (Exception e) {
      return false;
    }
  }
}
