package fyi.quin.yourbattery;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.BatteryManager;
import android.os.Bundle;
import android.widget.LinearLayout;
import android.widget.TextView;
import fyi.quin.suite.common.Speaker;
import fyi.quin.suite.common.Ui;

public class BatteryActivity extends Activity {
  private TextView info;
  private TextView status;
  private Speaker speaker;
  private String spoken = "";

  @Override
  protected void onCreate(Bundle savedInstanceState) {
    super.onCreate(savedInstanceState);
    LinearLayout root = Ui.screen(this, "Your Battery");
    info = Ui.text(this, "");
    info.setTextSize(18);
    root.addView(info);
    root.addView(Ui.button(this, "Read aloud", v -> speaker.speak(spoken)));
    root.addView(Ui.button(this, "Refresh", v -> refresh()));
    status = Ui.status(this);
    root.addView(status);
    speaker = new Speaker(this);
    refresh();
  }

  private void refresh() {
    Intent intent = registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
    if (intent == null) {
      status.setText("Battery information is not available.");
      return;
    }
    int level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
    int scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
    int percent = scale > 0 ? Math.round(level * 100f / scale) : -1;
    int plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0);
    int pluggedStatusRes =
        intent.getIntExtra(BatteryManager.EXTRA_STATUS, BatteryManager.BATTERY_STATUS_UNKNOWN);
    boolean charging =
        pluggedStatusRes == BatteryManager.BATTERY_STATUS_CHARGING
            || pluggedStatusRes == BatteryManager.BATTERY_STATUS_FULL
            || plugged != 0;
    int tempTenths = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0);
    int voltageMv = intent.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0);
    int health = intent.getIntExtra(BatteryManager.EXTRA_HEALTH, BatteryManager.BATTERY_HEALTH_UNKNOWN);
    String tech = intent.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY);

    String levelText = percent < 0 ? "unknown" : percent + " percent";
    String chargingText = charging ? "Charging" : "Not charging";
    String tempText =
        tempTenths == 0 ? "unknown" : String.format(java.util.Locale.US, "%.1f degrees Celsius", tempTenths / 10f);
    String voltageText = voltageMv == 0 ? "unknown" : String.format(java.util.Locale.US, "%.2f volts", voltageMv / 1000f);

    String display =
        "Battery level: "
            + levelText
            + "\n"
            + chargingText
            + "\nTemperature: "
            + tempText
            + "\nHealth: "
            + healthText(health)
            + "\nVoltage: "
            + voltageText
            + (tech == null ? "" : "\nTechnology: " + tech);
    info.setText(display);

    spoken =
        "Battery is at "
            + levelText
            + ". "
            + (charging ? "The phone is charging." : "The phone is not charging.")
            + " Temperature is "
            + tempText
            + ". Health is "
            + healthText(health)
            + ".";
    status.setText("Updated");
  }

  private static String healthText(int health) {
    switch (health) {
      case BatteryManager.BATTERY_HEALTH_GOOD:
        return "Good";
      case BatteryManager.BATTERY_HEALTH_OVERHEAT:
        return "Overheat";
      case BatteryManager.BATTERY_HEALTH_DEAD:
        return "Dead";
      case BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE:
        return "Over voltage";
      case BatteryManager.BATTERY_HEALTH_UNSPECIFIED_FAILURE:
        return "Failure";
      case BatteryManager.BATTERY_HEALTH_COLD:
        return "Cold";
      default:
        return "Unknown";
    }
  }

  @Override
  protected void onDestroy() {
    speaker.shutdown();
    super.onDestroy();
  }
}
