package fyi.quin.mobilemanager.uithemes;

import android.app.ActivityOptions;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.ColorSpace;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.util.Log;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import rikka.shizuku.Shizuku;
import rikka.shizuku.ShizukuBinderWrapper;
import rikka.shizuku.SystemServiceHelper;

/**
 * Recent apps and shell commands through Shizuku. The hidden task API calls run as the shell user,
 * which Shizuku allows with the user's permission. No SystemUI files are changed.
 */
final class UiTasks {
  private static final String TAG = "MobileManagerThemes";
  private static final int ACTIVITY_TYPE_STANDARD = 1;
  private static final int ACTIVITY_TYPE_UNDEFINED = 0;
  private static final int RECENT_IGNORE_UNAVAILABLE = 0x0002;
  private static final int MAX_TASKS = 30;

  static final class Task {
    int taskId;
    ComponentName component;
    String packageName;
    String label;
    Drawable icon;
    Intent baseIntent;
  }

  private static Object activityTaskManager;

  private UiTasks() {}

  static boolean isShizukuRunning() {
    try {
      return Shizuku.pingBinder();
    } catch (Throwable t) {
      return false;
    }
  }

  static boolean hasPermission() {
    try {
      return Shizuku.pingBinder() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED;
    } catch (Throwable t) {
      return false;
    }
  }

  static boolean isReady() {
    return hasPermission();
  }

  static void requestPermission(int requestCode) {
    try {
      Shizuku.requestPermission(requestCode);
    } catch (Throwable t) {
      Log.w(TAG, "requestPermission failed", t);
    }
  }

  static boolean openShizukuApp(Context context) {
    try {
      Intent intent = context.getPackageManager().getLaunchIntentForPackage("moe.shizuku.privileged.api");
      if (intent == null) {
        return false;
      }
      intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
      context.startActivity(intent);
      return true;
    } catch (Throwable t) {
      return false;
    }
  }

  private static synchronized Object atm() throws ReflectiveOperationException {
    if (activityTaskManager == null) {
      IBinder raw = SystemServiceHelper.getSystemService("activity_task");
      IBinder wrapped = new ShizukuBinderWrapper(raw);
      activityTaskManager =
          Class.forName("android.app.IActivityTaskManager$Stub")
              .getMethod("asInterface", IBinder.class)
              .invoke(null, wrapped);
    }
    return activityTaskManager;
  }

  private static synchronized void reset() {
    activityTaskManager = null;
  }

  private static Method findMethod(Object target, String name, int... parameterCounts) {
    for (Method method : target.getClass().getMethods()) {
      if (!method.getName().equals(name)) {
        continue;
      }
      for (int count : parameterCounts) {
        if (method.getParameterCount() == count) {
          return method;
        }
      }
    }
    return null;
  }

  private static Field findField(Class<?> type, String name) {
    for (Class<?> c = type; c != null; c = c.getSuperclass()) {
      try {
        Field field = c.getDeclaredField(name);
        field.setAccessible(true);
        return field;
      } catch (NoSuchFieldException ignored) {
        // Try the parent class.
      }
    }
    return null;
  }

  private static int intField(Object object, String name, int fallback) {
    try {
      Field field = findField(object.getClass(), name);
      return field == null ? fallback : field.getInt(object);
    } catch (ReflectiveOperationException e) {
      return fallback;
    }
  }

  private static Object objectField(Object object, String name) {
    try {
      Field field = findField(object.getClass(), name);
      return field == null ? null : field.get(object);
    } catch (ReflectiveOperationException e) {
      return null;
    }
  }

  /** Most recent first; the home app and Mobile Manager itself are left out. */
  static List<Task> recentTasks(Context context) throws ReflectiveOperationException {
    Object manager = atm();
    Method method = findMethod(manager, "getRecentTasks", 3);
    if (method == null) {
      throw new NoSuchMethodException("getRecentTasks");
    }
    int userId = android.os.Process.myUid() / 100000;
    Object slice = method.invoke(manager, MAX_TASKS, RECENT_IGNORE_UNAVAILABLE, userId);
    @SuppressWarnings("unchecked")
    List<Object> infos = (List<Object>) slice.getClass().getMethod("getList").invoke(slice);
    PackageManager packageManager = context.getPackageManager();
    String selfPackage = context.getPackageName();
    List<Task> result = new ArrayList<>();
    for (Object info : infos) {
      int type = intField(info, "topActivityType", ACTIVITY_TYPE_UNDEFINED);
      if (type != ACTIVITY_TYPE_STANDARD && type != ACTIVITY_TYPE_UNDEFINED) {
        continue;
      }
      Intent base = (Intent) objectField(info, "baseIntent");
      ComponentName top = (ComponentName) objectField(info, "topActivity");
      ComponentName baseActivity = (ComponentName) objectField(info, "baseActivity");
      ComponentName component =
          top != null ? top : baseActivity != null ? baseActivity : base != null ? base.getComponent() : null;
      if (component == null) {
        continue;
      }
      String packageName =
          baseActivity != null ? baseActivity.getPackageName() : component.getPackageName();
      if (packageName.equals(selfPackage)) {
        continue;
      }
      if (base != null && base.hasCategory(Intent.CATEGORY_HOME)) {
        continue;
      }
      int taskId = intField(info, "taskId", -1);
      if (taskId < 0) {
        continue;
      }
      Task task = new Task();
      task.taskId = taskId;
      task.component = component;
      task.packageName = packageName;
      task.baseIntent = base;
      try {
        ApplicationInfo appInfo = packageManager.getApplicationInfo(packageName, 0);
        CharSequence label = packageManager.getApplicationLabel(appInfo);
        task.label = label == null ? packageName : label.toString();
      } catch (Throwable t) {
        task.label = packageName;
      }
      try {
        task.icon = packageManager.getApplicationIcon(packageName);
      } catch (Throwable t) {
        task.icon = null;
      }
      result.add(task);
    }
    return result;
  }

  static Bitmap snapshot(int taskId) {
    if (Build.VERSION.SDK_INT < 29) {
      return null;
    }
    try {
      return Snapshot29.snapshot(atm(), taskId);
    } catch (Throwable t) {
      Log.w(TAG, "snapshot " + taskId + " failed", t);
      return null;
    }
  }

  /** Keeps the HardwareBuffer classes off older Android versions. */
  private static final class Snapshot29 {
    static Bitmap snapshot(Object manager, int taskId) throws ReflectiveOperationException {
      Object snapshot = null;
      Method method2 = findMethod(manager, "getTaskSnapshot", 2);
      Method method3 = findMethod(manager, "getTaskSnapshot", 3);
      if (method2 != null) {
        snapshot = method2.invoke(manager, taskId, false);
      } else if (method3 != null) {
        snapshot = method3.invoke(manager, taskId, false, false);
      }
      if (snapshot == null) {
        return null;
      }
      Object hardwareBufferObject =
          snapshot.getClass().getMethod("getHardwareBuffer").invoke(snapshot);
      Object colorSpace = null;
      try {
        colorSpace = snapshot.getClass().getMethod("getColorSpace").invoke(snapshot);
      } catch (NoSuchMethodException ignored) {
        // Use sRGB.
      }
      if (!(hardwareBufferObject instanceof android.hardware.HardwareBuffer)) {
        return null;
      }
      android.hardware.HardwareBuffer hardwareBuffer =
          (android.hardware.HardwareBuffer) hardwareBufferObject;
      Bitmap bitmap =
          Bitmap.wrapHardwareBuffer(
              hardwareBuffer,
              colorSpace instanceof ColorSpace ? (ColorSpace) colorSpace : ColorSpace.get(ColorSpace.Named.SRGB));
      hardwareBuffer.close();
      return bitmap;
    }
  }

  static boolean launch(int taskId, Bundle options) {
    try {
      Object manager = atm();
      Method method = findMethod(manager, "startActivityFromRecents", 2);
      if (method == null) {
        return false;
      }
      int result = (int) method.invoke(manager, taskId, options);
      return result >= 0;
    } catch (Throwable t) {
      Log.w(TAG, "launch " + taskId + " failed", t);
      reset();
      return false;
    }
  }

  static Bundle taskAnimation(Context context) {
    try {
      return ActivityOptions.makeCustomAnimation(
              context, android.R.anim.fade_in, android.R.anim.fade_out)
          .toBundle();
    } catch (Throwable t) {
      return null;
    }
  }

  static boolean remove(int taskId) {
    try {
      Object manager = atm();
      Method method = findMethod(manager, "removeTask", 1);
      if (method == null) {
        return false;
      }
      method.invoke(manager, taskId);
      return true;
    } catch (Throwable t) {
      Log.w(TAG, "remove " + taskId + " failed", t);
      reset();
      return false;
    }
  }

  /**
   * Runs a shell command as the shell user through Shizuku. Returns true when the command ends with
   * exit code 0. Only fixed commands from this app are passed here.
   */
  static boolean runShell(Context context, String... command) {
    if (!hasPermission()) {
      return false;
    }
    if (context == null || command == null || command.length == 0) {
      return false;
    }
    StringBuilder joined = new StringBuilder();
    for (int i = 0; i < command.length; i++) {
      if (command[i] == null || command[i].isEmpty()) {
        return false;
      }
      if (i > 0) {
        joined.append(' ');
      }
      joined.append(command[i]);
    }
    final String shellCommand = joined.toString();
    final Context appContext = context.getApplicationContext();
    final Object lock = new Object();
    final IShellService[] service = new IShellService[1];
    final boolean[] done = new boolean[1];
    final ServiceConnection connection =
        new ServiceConnection() {
          @Override
          public void onServiceConnected(ComponentName name, IBinder binder) {
            synchronized (lock) {
              service[0] = IShellService.Stub.asInterface(binder);
              done[0] = true;
              lock.notifyAll();
            }
          }

          @Override
          public void onServiceDisconnected(ComponentName name) {
            synchronized (lock) {
              service[0] = null;
              done[0] = true;
              lock.notifyAll();
            }
          }
        };
    Shizuku.UserServiceArgs args =
        new Shizuku.UserServiceArgs(
                new ComponentName(appContext.getPackageName(), ShellService.class.getName()))
            .daemon(false)
            .processNameSuffix("shell")
            .tag("shell")
            .version(1);
    boolean bound = false;
    try {
      Shizuku.bindUserService(args, connection);
      bound = true;
      synchronized (lock) {
        long deadline = System.currentTimeMillis() + 12_000L;
        while (service[0] == null && !done[0]) {
          long remaining = deadline - System.currentTimeMillis();
          if (remaining <= 0) {
            break;
          }
          lock.wait(remaining);
        }
        if (service[0] == null) {
          return false;
        }
        String result = service[0].run(shellCommand);
        return result != null && result.startsWith("OK");
      }
    } catch (Throwable t) {
      Log.w(TAG, "shell command failed", t);
      return false;
    } finally {
      if (bound) {
        try {
          Shizuku.unbindUserService(args, connection, true);
        } catch (Throwable ignored) {
          // The service may already be gone.
        }
      }
    }
  }

  static void announce(Handler handler, Runnable action) {
    if (handler != null && Looper.myLooper() != handler.getLooper()) {
      handler.post(action);
    } else {
      action.run();
    }
  }
}
