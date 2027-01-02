package fyi.quin.mobilemanager.sounds;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Stores the selected UI sound theme and maps UI events to sound files in the bundled packs. */
public final class UiSoundStore {
  public static final String PREFS = "ui_sound_prefs";
  public static final String KEY_THEME = "ui_sound_theme";

  public static final String NONE = "none";
  public static final String WINDOWS_PHONE_81 = "windows_phone_81";
  public static final String WINDOWS_10_MOBILE = "windows_10_mobile";
  public static final String UBUNTU_TOUCH = "ubuntu_touch";

  public static final String EVENT_CLICK = "click";
  public static final String EVENT_LONG_CLICK = "long_click";
  public static final String EVENT_SCROLL = "scroll";
  public static final String EVENT_WINDOW_OPEN = "window_open";
  public static final String EVENT_WINDOW_CLOSE = "window_close";
  public static final String EVENT_NOTIFICATION = "notification";
  public static final String EVENT_CHARGER = "charger";
  public static final String EVENT_ERROR = "error";
  public static final String EVENT_UNLOCK = "unlock";

  public static final String[] THEME_IDS = {
    NONE, WINDOWS_PHONE_81, WINDOWS_10_MOBILE, UBUNTU_TOUCH
  };
  public static final String[] THEME_LABELS = {
    "None", "Windows Phone 8.1", "Windows 10 Mobile", "Ubuntu Touch"
  };

  public static final String[] EVENTS = {
    EVENT_CLICK,
    EVENT_LONG_CLICK,
    EVENT_SCROLL,
    EVENT_WINDOW_OPEN,
    EVENT_WINDOW_CLOSE,
    EVENT_NOTIFICATION,
    EVENT_CHARGER,
    EVENT_ERROR,
    EVENT_UNLOCK,
  };
  public static final String[] EVENT_LABELS = {
    "Click",
    "Long press",
    "Scroll",
    "Window open",
    "Window close",
    "Notification",
    "Charger connected",
    "Error",
    "Unlock",
  };

  private UiSoundStore() {}

  public static SharedPreferences prefs(Context context) {
    return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
  }

  public static String theme(Context context) {
    String value = prefs(context).getString(KEY_THEME, NONE);
    for (String id : THEME_IDS) {
      if (id.equals(value)) {
        return value;
      }
    }
    return NONE;
  }

  public static void setTheme(Context context, String theme) {
    String value = NONE;
    for (String id : THEME_IDS) {
      if (id.equals(theme)) {
        value = id;
      }
    }
    prefs(context).edit().putString(KEY_THEME, value).apply();
  }

  public static String labelOf(String theme) {
    for (int i = 0; i < THEME_IDS.length; i++) {
      if (THEME_IDS[i].equals(theme)) {
        return THEME_LABELS[i];
      }
    }
    return THEME_LABELS[0];
  }

  /** Asset folder for a theme id, or null for none. */
  public static String folderOf(String theme) {
    if (WINDOWS_PHONE_81.equals(theme)) {
      return "windows_phone_81";
    }
    if (WINDOWS_10_MOBILE.equals(theme)) {
      return "windows_10_mobile";
    }
    if (UBUNTU_TOUCH.equals(theme)) {
      return "ubuntu";
    }
    return null;
  }

  private static Map<String, String> baseWindowsMap() {
    Map<String, String> map = new LinkedHashMap<>();
    map.put(EVENT_CLICK, "KbdKeyTap.wav");
    map.put(EVENT_LONG_CLICK, "KbdFunction.wav");
    map.put(EVENT_SCROLL, "Reorder.wav");
    map.put(EVENT_WINDOW_OPEN, "unlock.wav");
    map.put(EVENT_WINDOW_CLOSE, "lock.wav");
    map.put(EVENT_NOTIFICATION, "AchievementNotifyPopup.wav");
    map.put(EVENT_CHARGER, "Alert_charging.wav");
    map.put(EVENT_ERROR, "Alert_low_battery.wav");
    map.put(EVENT_UNLOCK, "ImeSelectCandidate.wav");
    return map;
  }

  private static Map<String, String> windowsPhone81Map() {
    Map<String, String> map = baseWindowsMap();
    map.put(EVENT_CLICK, "KbdKeyTap.wav");
    map.put(EVENT_LONG_CLICK, "KbdFunction.wav");
    map.put(EVENT_SCROLL, "Reorder.wav");
    map.put(EVENT_WINDOW_OPEN, "unlock.wav");
    map.put(EVENT_WINDOW_CLOSE, "lock.wav");
    map.put(EVENT_NOTIFICATION, "AchievementNotifyPopup.wav");
    map.put(EVENT_CHARGER, "Alert_charging.wav");
    map.put(EVENT_ERROR, "Alert_low_battery.wav");
    map.put(EVENT_UNLOCK, "ImeSelectCandidate.wav");
    return map;
  }

  private static Map<String, String> windows10MobileMap() {
    Map<String, String> map = baseWindowsMap();
    map.put(EVENT_LONG_CLICK, "KbdCaretFlickLR.wav");
    map.put(EVENT_SCROLL, "KbdSpacebar.wav");
    map.put(EVENT_WINDOW_OPEN, "unlock.wav");
    map.put(EVENT_WINDOW_CLOSE, "lock.wav");
    map.put(EVENT_NOTIFICATION, "AchievementNotifyPopup.wav");
    map.put(EVENT_CHARGER, "Alert_charging.wav");
    map.put(EVENT_ERROR, "Alert_low_battery.wav");
    map.put(EVENT_UNLOCK, "ImeSelectCandidate.wav");
    return map;
  }

  private static Map<String, String> ubuntuMap() {
    Map<String, String> map = new LinkedHashMap<>();
    map.put(EVENT_CLICK, "device-added.oga");
    map.put(EVENT_LONG_CLICK, "device-removed.oga");
    map.put(EVENT_SCROLL, "audio-volume-change.oga");
    map.put(EVENT_WINDOW_OPEN, "desktop-login.oga");
    map.put(EVENT_WINDOW_CLOSE, "desktop-logoff.oga");
    map.put(EVENT_NOTIFICATION, "message-new-instant.oga");
    map.put(EVENT_CHARGER, "power-plug.oga");
    map.put(EVENT_ERROR, "dialog-error.oga");
    map.put(EVENT_UNLOCK, "message.oga");
    return map;
  }

  public static Map<String, String> mapping(String theme) {
    if (WINDOWS_PHONE_81.equals(theme)) {
      return windowsPhone81Map();
    }
    if (WINDOWS_10_MOBILE.equals(theme)) {
      return windows10MobileMap();
    }
    if (UBUNTU_TOUCH.equals(theme)) {
      return ubuntuMap();
    }
    return new LinkedHashMap<>();
  }

  /** Asset path inside the APK for [event] in [theme], or null. */
  public static String assetFor(String theme, String event) {
    String folder = folderOf(theme);
    String file = mapping(theme).get(event);
    if (folder == null || file == null) {
      return null;
    }
    return folder + "/" + file;
  }

  /** Event ids and labels that have a sound in [theme], for the preview screen. */
  public static List<String[]> previewEvents(String theme) {
    List<String[]> out = new ArrayList<>();
    Map<String, String> map = mapping(theme);
    for (int i = 0; i < EVENTS.length; i++) {
      if (map.containsKey(EVENTS[i])) {
        out.add(new String[] {EVENTS[i], EVENT_LABELS[i], map.get(EVENTS[i])});
      }
    }
    return out;
  }
}
