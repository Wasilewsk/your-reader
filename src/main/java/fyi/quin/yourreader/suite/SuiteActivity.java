package fyi.quin.yourreader.suite;

import android.app.Activity;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageInstaller;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Your Suite: lists the extension apps, downloads them from GitHub, installs them, and opens them.
 * Each app is its own APK with no launcher icon, called here with an explicit intent.
 */
public class SuiteActivity extends Activity {
  private static final String RELEASE_BASE =
      "https://github.com/Wasilewsk/your-suite/releases/download/v1.0/";
  private static final String ACTION_INSTALL_RESULT = "fyi.quin.yourreader.action.SUITE_INSTALL";

  public static final class App {
    public final String name;
    public final String description;
    public final String packageName;
    public final String activityClass;
    public final String asset;

    App(String name, String description, String packageName, String activityClass, String asset) {
      this.name = name;
      this.description = description;
      this.packageName = packageName;
      this.activityClass = activityClass;
      this.asset = asset;
    }
  }

  public static final App[] APPS = {
    new App(
        "Mobile Manager",
        "Change ringtones, volumes, brightness, screen timeout and auto rotate. Opens system Settings for risky actions like resetting the phone.",
        "fyi.quin.mobilemanager",
        "fyi.quin.mobilemanager.MobileManagerActivity",
        "mobile-manager.apk"),
    new App(
        "Your Camera",
        "Take a picture of a face, an object or a screen. Describe it with your AI key, or describe what is on your screen.",
        "fyi.quin.yourcamera",
        "fyi.quin.yourcamera.CameraActivity",
        "your-camera.apk"),
    new App(
        "Your Calculator",
        "A simple calculator that reads each button and result.",
        "fyi.quin.yourcalculator",
        "fyi.quin.yourcalculator.CalculatorActivity",
        "your-calculator.apk"),
    new App(
        "Your Phone",
        "Quickly dial a number, open your contacts and see your recent calls.",
        "fyi.quin.yourphone",
        "fyi.quin.yourphone.PhoneActivity",
        "your-phone.apk"),
    new App(
        "Your Alarms and Timers",
        "Set alarms and timers in the Clock app.",
        "fyi.quin.youralarms",
        "fyi.quin.youralarms.AlarmsActivity",
        "your-alarms.apk"),
    new App(
        "Talking Clock",
        "Reads the time every 15, 30 or 45 minutes, or every hour, with a greeting and quiet hours. Needs Your Alarms and Timers.",
        "fyi.quin.talkingclock",
        "fyi.quin.talkingclock.TalkingClockActivity",
        "talking-clock.apk"),
    new App(
        "Your Battery",
        "Reads the battery level, charging state, temperature and health aloud.",
        "fyi.quin.yourbattery",
        "fyi.quin.yourbattery.BatteryActivity",
        "your-battery.apk")
  };

  private LinearLayout root;
  private LinearLayout appContainer;
  private TextView status;
  private Button downloadAllButton;
  private final List<App> installed = new ArrayList<>();
  private final ExecutorService executor = Executors.newSingleThreadExecutor();
  private final List<App> queue = new ArrayList<>();
  private App currentApp;
  private boolean working;
  private BroadcastReceiver installReceiver;

  @Override
  protected void onCreate(Bundle savedInstanceState) {
    super.onCreate(savedInstanceState);
    ScrollView scroll = new ScrollView(this);
    scroll.setFillViewport(true);
    root = new LinearLayout(this);
    root.setOrientation(LinearLayout.VERTICAL);
    int p = dp(16);
    root.setPadding(p, p, p, p * 2);
    scroll.addView(root);
    setContentView(scroll);

    TextView heading = new TextView(this);
    heading.setText("Your Suite");
    heading.setTextSize(26);
    heading.setTypeface(Typeface.DEFAULT_BOLD);
    root.addView(heading);

    TextView intro = new TextView(this);
    intro.setText(
        "Applications for Your Reader. Each one installs on its own and has no icon in your app list. Open them from here.");
    intro.setTextSize(16);
    root.addView(intro);

    downloadAllButton = new Button(this);
    downloadAllButton.setOnClickListener(v -> onDownloadAllClicked());
    root.addView(downloadAllButton);

    status = new TextView(this);
    status.setTextSize(16);
    status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
    root.addView(status);

    appContainer = new LinearLayout(this);
    appContainer.setOrientation(LinearLayout.VERTICAL);
    root.addView(appContainer);

    installReceiver =
        new BroadcastReceiver() {
          @Override
          public void onReceive(Context context, Intent intent) {
            onInstallResult(intent);
          }
        };
    IntentFilter filter = new IntentFilter(ACTION_INSTALL_RESULT);
    if (Build.VERSION.SDK_INT >= 33) {
      registerReceiver(installReceiver, filter, Context.RECEIVER_NOT_EXPORTED);
    } else {
      registerReceiver(installReceiver, filter);
    }
    refresh();
  }

  @Override
  protected void onResume() {
    super.onResume();
    if (!working) {
      refresh();
    }
  }

  @Override
  protected void onDestroy() {
    try {
      unregisterReceiver(installReceiver);
    } catch (Exception ignored) {
      // Was not registered.
    }
    executor.shutdownNow();
    super.onDestroy();
  }

  private int dp(int value) {
    return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
  }

  private boolean isInstalled(App app) {
    try {
      getPackageManager().getPackageInfo(app.packageName, 0);
      return true;
    } catch (PackageManager.NameNotFoundException e) {
      return false;
    }
  }

  private void refresh() {
    installed.clear();
    for (App app : APPS) {
      if (isInstalled(app)) {
        installed.add(app);
      }
    }
    appContainer.removeAllViews();
    for (App app : APPS) {
      boolean has = installed.contains(app);
      TextView title = new TextView(this);
      title.setText(app.name);
      title.setTextSize(19);
      title.setTypeface(Typeface.DEFAULT_BOLD);
      title.setPadding(0, dp(14), 0, 0);
      appContainer.addView(title);

      TextView desc = new TextView(this);
      desc.setText(app.description);
      desc.setTextSize(15);
      appContainer.addView(desc);

      Button action = new Button(this);
      if (has) {
        action.setText("Open " + app.name);
        action.setContentDescription("Open " + app.name);
        action.setOnClickListener(v -> openApp(app));
      } else {
        action.setText("Download " + app.name);
        action.setContentDescription("Download " + app.name);
        action.setOnClickListener(v -> startDownloading(singleList(app)));
      }
      appContainer.addView(action);
    }

    if (installed.isEmpty()) {
      downloadAllButton.setText("Download Applications");
    } else if (installed.size() < APPS.length) {
      downloadAllButton.setText("Download missing applications");
    } else {
      downloadAllButton.setText("Reinstall all applications");
    }
  }

  private List<App> singleList(App app) {
    List<App> list = new ArrayList<>();
    list.add(app);
    return list;
  }

  private void onDownloadAllClicked() {
    List<App> missing = new ArrayList<>();
    for (App app : APPS) {
      if (!installed.contains(app)) {
        missing.add(app);
      }
    }
    if (missing.isEmpty()) {
      missing.addAll(installed);
    }
    startDownloading(missing);
  }

  private void startDownloading(List<App> apps) {
    if (working) {
      say("Please wait. The current download is not finished.");
      return;
    }
    if (!getPackageManager().canRequestPackageInstalls()) {
      say("Allow Your Reader to install apps, then try again.");
      try {
        startActivity(
            new Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:" + getPackageName())));
      } catch (Exception e) {
        say("Open Settings, Apps, Your Reader, and allow Install unknown apps.");
      }
      return;
    }
    if (!isOnline()) {
      say("No internet connection. Connect to the internet and try again.");
      return;
    }
    queue.clear();
    queue.addAll(apps);
    working = true;
    downloadNext();
  }

  private boolean isOnline() {
    try {
      ConnectivityManager cm = (ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
      NetworkInfo info = cm.getActiveNetworkInfo();
      return info != null && info.isConnected();
    } catch (Exception e) {
      return true;
    }
  }

  private File apkFile(App app) {
    File dir = new File(getCacheDir(), "suite-apks");
    if (!dir.exists()) {
      dir.mkdirs();
    }
    return new File(dir, app.asset);
  }

  /** Downloads the next app in the queue on a worker thread, then installs the queue. */
  private void downloadNext() {
    if (queue.isEmpty()) {
      say("Download finished. Opening the installer.");
      installNext();
      return;
    }
    final App app = queue.remove(0);
    say("Downloading " + app.name + ".");
    executor.execute(
        () -> {
          String error = null;
          try {
            URL url = new URL(RELEASE_BASE + app.asset);
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            conn.setConnectTimeout(20000);
            conn.setReadTimeout(120000);
            conn.setInstanceFollowRedirects(true);
            int code = conn.getResponseCode();
            if (code < 200 || code >= 300) {
              throw new Exception("server code " + code);
            }
            File out = apkFile(app);
            try (InputStream in = conn.getInputStream();
                FileOutputStream fos = new FileOutputStream(out)) {
              byte[] buf = new byte[16384];
              int n;
              while ((n = in.read(buf)) != -1) {
                fos.write(buf, 0, n);
              }
            }
          } catch (Exception e) {
            error = e.getMessage() == null ? e.toString() : e.getMessage();
          }
          final String finalError = error;
          runOnUiThread(
              () -> {
                if (finalError != null) {
                  working = false;
                  say("Could not download " + app.name + ": " + finalError);
                  refresh();
                } else {
                  toInstall.add(app);
                  downloadNext();
                }
              });
        });
  }

  private final List<App> toInstall = new ArrayList<>();

  private void installNext() {
    if (toInstall.isEmpty()) {
      working = false;
      say("All applications are installed.");
      refresh();
      return;
    }
    App app = toInstall.remove(0);
    File file = apkFile(app);
    if (!file.exists()) {
      say("The file for " + app.name + " is missing.");
      installNext();
      return;
    }
    currentApp = app;
    say("Installing " + app.name + ". Confirm the installation on the screen.");
    PackageInstaller installer = getPackageManager().getPackageInstaller();
    try {
      PackageInstaller.SessionParams params =
          new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
      int sessionId = installer.createSession(params);
      PackageInstaller.Session session = installer.openSession(sessionId);
      try (FileInputStream in = new FileInputStream(file);
          java.io.OutputStream out = session.openWrite("suite", 0, file.length())) {
        byte[] buf = new byte[16384];
        int n;
        while ((n = in.read(buf)) != -1) {
          out.write(buf, 0, n);
        }
        session.fsync(out);
      }
      PendingIntent pending =
          PendingIntent.getBroadcast(
              this,
              sessionId,
              new Intent(ACTION_INSTALL_RESULT).setPackage(getPackageName()),
              PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_MUTABLE);
      session.commit(pending.getIntentSender());
      session.close();
    } catch (Exception e) {
      say("Could not install " + app.name + ": " + e.getMessage());
      currentApp = null;
      installNext();
    }
  }

  private void onInstallResult(Intent intent) {
    int statusCode =
        intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
    if (statusCode == PackageInstaller.STATUS_PENDING_USER_ACTION) {
      Intent confirm;
      if (Build.VERSION.SDK_INT >= 33) {
        confirm = intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent.class);
      } else {
        @SuppressWarnings("deprecation")
        Intent legacy = intent.getParcelableExtra(Intent.EXTRA_INTENT);
        confirm = legacy;
      }
      if (confirm != null) {
        confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
          startActivity(confirm);
        } catch (Exception e) {
          say("Could not open the install screen.");
        }
      }
      return;
    }
    App app = currentApp;
    currentApp = null;
    String name = app == null ? "The application" : app.name;
    if (statusCode == PackageInstaller.STATUS_SUCCESS) {
      say(name + " installed.");
      refresh();
      installNext();
    } else {
      String message = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE);
      say(name + " was not installed." + (message == null ? "" : " " + message));
      refresh();
      installNext();
    }
  }

  private void openApp(App app) {
    Intent intent = new Intent();
    intent.setClassName(app.packageName, app.activityClass);
    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
    String key = readAiValue("pref_gemini_api_key");
    String model = readAiValue("pref_gemini_model");
    intent.putExtra("ai_key", key);
    intent.putExtra("ai_model", model);
    try {
      startActivity(intent);
    } catch (Exception e) {
      say("Could not open " + app.name + ". Try downloading it again.");
    }
  }

  /** Reads a preference that Your Reader stores in its default preferences. */
  private String readAiValue(String key) {
    try {
      Context de = createDeviceProtectedStorageContext();
      SharedPreferences prefs =
          de.getSharedPreferences(getPackageName() + "_preferences", MODE_PRIVATE);
      String value = prefs.getString(key, "");
      if (value != null && !value.isEmpty()) {
        return value;
      }
      SharedPreferences normal =
          getSharedPreferences(getPackageName() + "_preferences", MODE_PRIVATE);
      value = normal.getString(key, "");
      return value == null ? "" : value;
    } catch (Exception e) {
      return "";
    }
  }

  private void say(String message) {
    status.setText(message);
    status.announceForAccessibility(message);
  }

  /** Returns true if a suite app is installed on this phone. */
  public static boolean isSuiteAppInstalled(Context context, App app) {
    try {
      context.getPackageManager().getPackageInfo(app.packageName, 0);
      return true;
    } catch (PackageManager.NameNotFoundException e) {
      return false;
    }
  }

  /** Opens a suite app with the AI settings from Your Reader. */
  public static void launchSuiteApp(Context context, App app) {
    Intent intent = new Intent();
    intent.setClassName(app.packageName, app.activityClass);
    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
    intent.putExtra("ai_key", staticAiValue(context, "pref_gemini_api_key"));
    intent.putExtra("ai_model", staticAiValue(context, "pref_gemini_model"));
    try {
      context.startActivity(intent);
    } catch (Exception e) {
      Toast.makeText(context, "Could not open " + app.name + ".", Toast.LENGTH_SHORT).show();
    }
  }

  private static String staticAiValue(Context context, String key) {
    try {
      Context de = context.createDeviceProtectedStorageContext();
      SharedPreferences prefs =
          de.getSharedPreferences(context.getPackageName() + "_preferences", MODE_PRIVATE);
      String value = prefs.getString(key, "");
      if (value != null && !value.isEmpty()) {
        return value;
      }
      SharedPreferences normal =
          context.getSharedPreferences(context.getPackageName() + "_preferences", MODE_PRIVATE);
      value = normal.getString(key, "");
      return value == null ? "" : value;
    } catch (Exception e) {
      return "";
    }
  }
}
