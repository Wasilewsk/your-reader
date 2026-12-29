package fyi.quin.talkingclock;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import java.util.Calendar;

/** Stores the Talking Clock settings and schedules the next announcement. */
public final class ClockScheduler {
  private ClockScheduler() {}

  public static final String PREFS = "talking_clock";
  public static final String KEY_ENABLED = "enabled";
  public static final String KEY_INTERVAL = "interval";
  public static final String KEY_QUIET_START = "quiet_start";
  public static final String KEY_QUIET_END = "quiet_end";
  public static final String ACTION_ANNOUNCE = "fyi.quin.talkingclock.action.ANNOUNCE";

  public static SharedPreferences prefs(Context c) {
    return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
  }

  public static boolean isEnabled(Context c) {
    return prefs(c).getBoolean(KEY_ENABLED, false);
  }

  public static int interval(Context c) {
    int value = prefs(c).getInt(KEY_INTERVAL, 60);
    return (value == 15 || value == 30 || value == 45 || value == 60) ? value : 60;
  }

  public static int quietStart(Context c) {
    return prefs(c).getInt(KEY_QUIET_START, 22);
  }

  public static int quietEnd(Context c) {
    return prefs(c).getInt(KEY_QUIET_END, 7);
  }

  /** True when the hour is inside the quiet hours. An empty range (start equal to end) is never quiet. */
  public static boolean isQuiet(int hour, int start, int end) {
    if (start == end) {
      return false;
    }
    if (start < end) {
      return hour >= start && hour < end;
    }
    return hour >= start || hour < end;
  }

  public static String greeting(int hour) {
    if (hour >= 5 && hour < 12) {
      return "Good morning";
    }
    if (hour >= 12 && hour < 17) {
      return "Good afternoon";
    }
    if (hour >= 17 && hour < 21) {
      return "Good evening";
    }
    return "Good night";
  }

  public static long nextTriggerMillis(long now, int interval) {
    Calendar cal = Calendar.getInstance();
    cal.setTimeInMillis(now);
    int minute = cal.get(Calendar.MINUTE);
    cal.set(Calendar.SECOND, 0);
    cal.set(Calendar.MILLISECOND, 0);
    int remainder = minute % interval;
    int add = (remainder == 0 && now == cal.getTimeInMillis()) ? interval : (interval - remainder);
    cal.add(Calendar.MINUTE, add);
    return cal.getTimeInMillis();
  }

  public static void scheduleNext(Context c) {
    if (!isEnabled(c)) {
      return;
    }
    int interval = interval(c);
    long triggerAt = nextTriggerMillis(System.currentTimeMillis(), interval);
    AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
    PendingIntent pi =
        PendingIntent.getBroadcast(
            c,
            42,
            new Intent(c, ClockAlarmReceiver.class).setAction(ACTION_ANNOUNCE),
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    try {
      am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi);
    } catch (SecurityException e) {
      am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi);
    }
  }

  public static void cancel(Context c) {
    AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
    PendingIntent pi =
        PendingIntent.getBroadcast(
            c,
            42,
            new Intent(c, ClockAlarmReceiver.class).setAction(ACTION_ANNOUNCE),
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    am.cancel(pi);
  }
}
