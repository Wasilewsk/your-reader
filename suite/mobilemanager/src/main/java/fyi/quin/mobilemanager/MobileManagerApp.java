package fyi.quin.mobilemanager;

import android.app.Application;
import android.content.Context;
import org.lsposed.hiddenapibypass.HiddenApiBypass;

/** Allows the hidden task manager API calls that Shizuku runs as the shell user. */
public class MobileManagerApp extends Application {
  @Override
  protected void attachBaseContext(Context base) {
    super.attachBaseContext(base);
    try {
      HiddenApiBypass.addHiddenApiExemptions("");
    } catch (Throwable ignored) {
      // Older Android versions do not restrict these calls.
    }
  }
}
