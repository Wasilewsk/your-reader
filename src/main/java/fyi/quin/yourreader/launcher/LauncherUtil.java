package fyi.quin.yourreader.launcher;

import android.app.Activity;
import android.app.role.RoleManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.view.View;
import android.widget.Toast;

/** Small helpers shared by the launcher screens. */
public final class LauncherUtil {
  private LauncherUtil() {}

  public static boolean isDefaultLauncher(Context context) {
    try {
      if (Build.VERSION.SDK_INT >= 29) {
        RoleManager rm = (RoleManager) context.getSystemService(Context.ROLE_SERVICE);
        if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_HOME)) {
          return rm.isRoleHeld(RoleManager.ROLE_HOME);
        }
      }
      Intent home = new Intent(Intent.ACTION_MAIN);
      home.addCategory(Intent.CATEGORY_HOME);
      ComponentName resolved = home.resolveActivity(context.getPackageManager());
      return resolved != null
          && context.getPackageName().equals(resolved.getPackageName())
          && LauncherActivity.class.getName().equals(resolved.getClassName());
    } catch (Exception e) {
      return false;
    }
  }

  public static void requestDefaultLauncher(Activity activity) {
    try {
      if (Build.VERSION.SDK_INT >= 29) {
        RoleManager rm = (RoleManager) activity.getSystemService(Context.ROLE_SERVICE);
        if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_HOME)) {
          activity.startActivityForResult(rm.createRequestRoleIntent(RoleManager.ROLE_HOME), 1);
          return;
        }
      }
      activity.startActivity(new Intent(Settings.ACTION_HOME_SETTINGS));
    } catch (Exception e) {
      try {
        activity.startActivity(new Intent(Settings.ACTION_SETTINGS));
      } catch (Exception ignored) {
        // Nothing else to open.
      }
      announce(activity.getWindow().getDecorView(),
          "Open Settings, Apps, Default apps, and choose Your Reader as Home app.");
    }
  }

  public static void changeWallpaper(Activity activity) {
    try {
      Intent intent = new Intent(Intent.ACTION_SET_WALLPAPER);
      activity.startActivity(Intent.createChooser(intent, "Change wallpaper"));
    } catch (Exception e) {
      Toast.makeText(activity, "Could not open wallpaper settings.", Toast.LENGTH_SHORT).show();
    }
  }

  public static void openNotificationAccess(Context context) {
    try {
      Intent intent = new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS);
      intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
      context.startActivity(intent);
    } catch (Exception e) {
      try {
        Intent fallback = new Intent(Settings.ACTION_SETTINGS);
        fallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        context.startActivity(fallback);
      } catch (Exception ignored) {
        // Cannot open settings.
      }
    }
  }

  public static void openAppDetails(Context context, String packageName) {
    try {
      Intent intent =
          new Intent(
              Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
              Uri.parse("package:" + packageName));
      intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
      context.startActivity(intent);
    } catch (Exception e) {
      Toast.makeText(context, "Could not open app info.", Toast.LENGTH_SHORT).show();
    }
  }

  public static void openSuite(Context context) {
    try {
      context.startActivity(
          new Intent(context, fyi.quin.yourreader.suite.SuiteActivity.class)
              .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
    } catch (Exception e) {
      Toast.makeText(context, "Could not open Your Suite.", Toast.LENGTH_SHORT).show();
    }
  }

  public static boolean openSuiteApp(Context context, String packageName) {
    for (fyi.quin.yourreader.suite.SuiteActivity.App app :
        fyi.quin.yourreader.suite.SuiteActivity.APPS) {
      if (app.packageName.equals(packageName)
          && fyi.quin.yourreader.suite.SuiteActivity.isSuiteAppInstalled(context, app)) {
        fyi.quin.yourreader.suite.SuiteActivity.launchSuiteApp(context, app);
        return true;
      }
    }
    return false;
  }

  public static void announce(View view, String message) {
    try {
      view.announceForAccessibility(message);
    } catch (Exception ignored) {
      // View is not attached yet.
    }
  }

  public static void toast(Context context, String message) {
    Toast.makeText(context, message, Toast.LENGTH_SHORT).show();
  }
}
