package fyi.quin.talkingclock;

import android.app.Activity;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.text.InputType;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;
import fyi.quin.suite.common.Speaker;
import fyi.quin.suite.common.Ui;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

public class TalkingClockActivity extends Activity {
  private CheckBox enabled;
  private RadioGroup intervals;
  private EditText quietStart;
  private EditText quietEnd;
  private TextView status;
  private Speaker speaker;
  private boolean loading;

  private static final String ALARMS_PACKAGE = "fyi.quin.youralarms";

  @Override
  protected void onCreate(Bundle savedInstanceState) {
    super.onCreate(savedInstanceState);
    LinearLayout root = Ui.screen(this, "Talking Clock");

    root.addView(
        Ui.text(
            this,
            "Talking Clock reads the time at every interval, with a greeting. It needs Your Alarms and Timers."));

    enabled = new CheckBox(this);
    enabled.setText("Talking clock on");
    enabled.setContentDescription("Talking clock on");
    root.addView(enabled);

    root.addView(Ui.section(this, "Read the time"));
    intervals = new RadioGroup(this);
    addOption("Every 15 minutes", 15);
    addOption("Every 30 minutes", 30);
    addOption("Every 45 minutes", 45);
    addOption("Every hour", 60);
    root.addView(intervals);

    root.addView(Ui.section(this, "Quiet hours"));
    root.addView(Ui.text(this, "Start hour, 0 to 23"));
    quietStart = Ui.numberInput(this, "Quiet hours start hour");
    root.addView(quietStart);
    root.addView(Ui.text(this, "End hour, 0 to 23"));
    quietEnd = Ui.numberInput(this, "Quiet hours end hour");
    root.addView(quietEnd);

    root.addView(Ui.button(this, "Save settings", v -> save()));
    root.addView(Ui.button(this, "Test announcement", v -> testAnnounce()));

    status = Ui.status(this);
    root.addView(status);
    speaker = new Speaker(this);
    load();
  }

  private void addOption(String label, int minutes) {
    RadioButton rb = new RadioButton(this);
    rb.setId(minutes);
    rb.setText(label);
    rb.setContentDescription(label);
    intervals.addView(rb);
  }

  private void load() {
    loading = true;
    SharedPreferences p = ClockScheduler.prefs(this);
    enabled.setChecked(p.getBoolean(ClockScheduler.KEY_ENABLED, false));
    intervals.check(ClockScheduler.interval(this));
    quietStart.setText(String.valueOf(ClockScheduler.quietStart(this)));
    quietEnd.setText(String.valueOf(ClockScheduler.quietEnd(this)));
    loading = false;
    updateStatus(false);
  }

  private void save() {
    int start = parseInt(quietStart.getText().toString(), -1);
    int end = parseInt(quietEnd.getText().toString(), -1);
    if (start < 0 || start > 23 || end < 0 || end > 23) {
      say("Enter quiet hours as hours from 0 to 23.");
      return;
    }
    boolean on = enabled.isChecked();
    if (on && !alarmsInstalled()) {
      enabled.setChecked(false);
      say("Your Alarms and Timers is required. Download it from Your Suite in Your Reader.");
      return;
    }
    int checked = intervals.getCheckedRadioButtonId();
    int interval = (checked == 15 || checked == 30 || checked == 45 || checked == 60) ? checked : 60;
    ClockScheduler.prefs(this)
        .edit()
        .putBoolean(ClockScheduler.KEY_ENABLED, on)
        .putInt(ClockScheduler.KEY_INTERVAL, interval)
        .putInt(ClockScheduler.KEY_QUIET_START, start)
        .putInt(ClockScheduler.KEY_QUIET_END, end)
        .apply();
    if (on) {
      ClockScheduler.scheduleNext(this);
    } else {
      ClockScheduler.cancel(this);
    }
    load();
    say(on ? "Talking clock saved. " + nextText(interval) : "Talking clock off.");
  }

  private void testAnnounce() {
    Calendar now = Calendar.getInstance();
    String time = new SimpleDateFormat("h:mm a", Locale.getDefault()).format(new Date());
    speaker.speak(ClockScheduler.greeting(now.get(Calendar.HOUR_OF_DAY)) + ". It is " + time + ".");
    say("Test announcement.");
  }

  private boolean alarmsInstalled() {
    try {
      getPackageManager().getPackageInfo(ALARMS_PACKAGE, 0);
      return true;
    } catch (PackageManager.NameNotFoundException e) {
      return false;
    }
  }

  private void updateStatus(boolean detailed) {
    if (!ClockScheduler.isEnabled(this)) {
      status.setText("Off.");
      return;
    }
    status.setText(nextText(ClockScheduler.interval(this)));
  }

  private String nextText(int interval) {
    long next = ClockScheduler.nextTriggerMillis(System.currentTimeMillis(), interval);
    String time = new SimpleDateFormat("h:mm a", Locale.getDefault()).format(new Date(next));
    return "On. Next announcement at " + time + ".";
  }

  private static int parseInt(String s, int fallback) {
    try {
      return Integer.parseInt(s.trim());
    } catch (Exception e) {
      return fallback;
    }
  }

  private void say(String message) {
    status.setText(message);
    status.announceForAccessibility(message);
  }

  @Override
  protected void onResume() {
    super.onResume();
    if (!loading) {
      load();
    }
    updateStatus(false);
  }

  @Override
  protected void onDestroy() {
    speaker.shutdown();
    super.onDestroy();
  }
}
