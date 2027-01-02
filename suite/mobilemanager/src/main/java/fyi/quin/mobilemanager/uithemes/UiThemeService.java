package fyi.quin.mobilemanager.uithemes;

import android.accessibilityservice.AccessibilityService;
import android.content.Intent;
import android.view.KeyEvent;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;

/**
 * Optional helper for the custom app switcher. When the user turns Recents interception on, a press
 * of the Recents button or key opens the selected theme's switcher instead of the system one. The
 * service does nothing when interception is off or the system app switcher is selected.
 */
public class UiThemeService extends AccessibilityService {
  private long lastOpenedAt;

  @Override
  public void onAccessibilityEvent(AccessibilityEvent event) {
    if (event == null) {
      return;
    }
    if (event.getEventType() == AccessibilityEvent.TYPE_VIEW_CLICKED && isRecentsButton(event)) {
      openSwitcher();
    }
  }

  private static boolean isRecentsButton(AccessibilityEvent event) {
    if (event.getPackageName() == null
        || !"com.android.systemui".contentEquals(event.getPackageName())) {
      return false;
    }
    AccessibilityNodeInfo source = event.getSource();
    if (source != null) {
      String id = source.getViewIdResourceName();
      if (id != null && id.endsWith(":id/recent_apps")) {
        return true;
      }
    }
    CharSequence description = event.getContentDescription();
    return description != null
        && ("Overview".contentEquals(description) || "Recents".contentEquals(description));
  }

  @Override
  protected boolean onKeyEvent(KeyEvent event) {
    if (event == null || event.getKeyCode() != KeyEvent.KEYCODE_APP_SWITCH) {
      return false;
    }
    if (!shouldIntercept()) {
      return false;
    }
    if (event.getAction() == KeyEvent.ACTION_UP && !event.isCanceled()) {
      openSwitcher();
    }
    return true;
  }

  private boolean shouldIntercept() {
    if (!UiPrefs.interceptRecents(this)) {
      return false;
    }
    String theme = UiPrefs.appTheme(this);
    return !UiPrefs.THEME_SYSTEM.equals(theme);
  }

  private void openSwitcher() {
    if (!shouldIntercept()) {
      return;
    }
    long now = System.currentTimeMillis();
    if (now - lastOpenedAt < 300) {
      return;
    }
    lastOpenedAt = now;
    try {
      Intent intent =
          new Intent(this, SwitcherActivity.class)
              .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
      startActivity(intent);
    } catch (Throwable ignored) {
      // Never let the accessibility service crash the app.
    }
    try {
      if (SwitcherActivity.isVisibleInstance()) {
        SwitcherActivity.reloadVisibleInstance();
      }
    } catch (Throwable ignored) {
      // Nothing else to do.
    }
  }

  @Override
  public void onInterrupt() {}
}
