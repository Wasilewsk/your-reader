package fyi.quin.mobilemanager.uithemes;

import android.content.Context;
import android.content.SharedPreferences;

/** Saved choices of the UI themes screen. */
final class UiPrefs {
  static final String PREFS = "ui_theme_prefs";
  static final String KEY_APP_SWITCHER = "app_switcher_theme";
  static final String KEY_POWER_MENU = "power_menu_theme";
  static final String KEY_INTERCEPT_RECENTS = "intercept_recents";

  static final String THEME_SYSTEM = "system";
  static final String THEME_WINDOWS_PHONE = "windows_phone";
  static final String THEME_ONE_UI = "one_ui";
  static final String THEME_UBUNTU_TOUCH = "ubuntu_touch";

  static final String[] APP_THEMES = {
    THEME_SYSTEM, THEME_WINDOWS_PHONE, THEME_ONE_UI, THEME_UBUNTU_TOUCH
  };
  static final String[] APP_THEME_LABELS = {
    "System default", "Windows Phone", "One UI", "Ubuntu Touch"
  };

  static final String[] POWER_THEMES = {
    THEME_SYSTEM, THEME_WINDOWS_PHONE, THEME_ONE_UI, THEME_UBUNTU_TOUCH
  };
  static final String[] POWER_THEME_LABELS = {
    "System power menu", "Windows Phone", "One UI", "Ubuntu Touch"
  };

  private UiPrefs() {}

  private static SharedPreferences prefs(Context context) {
    return context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
  }

  static String appTheme(Context context) {
    return prefs(context).getString(KEY_APP_SWITCHER, THEME_ONE_UI);
  }

  static void setAppTheme(Context context, String theme) {
    prefs(context).edit().putString(KEY_APP_SWITCHER, theme).apply();
  }

  static String powerTheme(Context context) {
    return prefs(context).getString(KEY_POWER_MENU, THEME_ONE_UI);
  }

  static void setPowerTheme(Context context, String theme) {
    prefs(context).edit().putString(KEY_POWER_MENU, theme).apply();
  }

  static boolean interceptRecents(Context context) {
    return prefs(context).getBoolean(KEY_INTERCEPT_RECENTS, false);
  }

  static void setInterceptRecents(Context context, boolean enabled) {
    prefs(context).edit().putBoolean(KEY_INTERCEPT_RECENTS, enabled).apply();
  }

  static int indexOf(String[] values, String value) {
    for (int i = 0; i < values.length; i++) {
      if (values[i].equals(value)) {
        return i;
      }
    }
    return 0;
  }

  static String labelFor(String[] values, String[] labels, String value) {
    int index = indexOf(values, value);
    return labels[index];
  }
}
