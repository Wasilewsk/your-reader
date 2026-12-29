package fyi.quin.youralarms;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.os.Bundle;
import android.provider.AlarmClock;
import android.text.InputType;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import fyi.quin.suite.common.Ui;

public class AlarmsActivity extends Activity {
  private EditText timeInput;
  private EditText minutesInput;
  private EditText secondsInput;
  private TextView status;

  @Override
  protected void onCreate(Bundle savedInstanceState) {
    super.onCreate(savedInstanceState);
    LinearLayout root = Ui.screen(this, "Your Alarms and Timers");

    root.addView(Ui.text(this, "Set alarm"));
    timeInput =
        Ui.input(
            this, "Time, for example 07:30", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD);
    root.addView(timeInput);
    root.addView(Ui.button(this, "Set alarm", v -> setAlarm()));

    root.addView(Ui.section(this, "Set timer"));
    minutesInput = Ui.numberInput(this, "Minutes");
    root.addView(minutesInput);
    secondsInput = Ui.numberInput(this, "Seconds");
    root.addView(secondsInput);
    root.addView(Ui.button(this, "Set timer", v -> setTimer()));

    root.addView(Ui.section(this, "System clock"));
    root.addView(Ui.button(this, "Show alarms", v -> open(new Intent(AlarmClock.ACTION_SHOW_ALARMS))));
    root.addView(Ui.button(this, "Show timers", v -> open(new Intent(AlarmClock.ACTION_SHOW_TIMERS))));

    status = Ui.status(this);
    root.addView(status);
  }

  private void setAlarm() {
    String text = timeInput.getText().toString().trim().replace('.', ':');
    int hour;
    int minute;
    try {
      String[] parts;
      if (text.contains(":")) {
        parts = text.split(":");
      } else if (text.length() == 4) {
        parts = new String[] {text.substring(0, 2), text.substring(2)};
      } else if (text.length() == 3) {
        parts = new String[] {text.substring(0, 1), text.substring(1)};
      } else {
        throw new NumberFormatException();
      }
      hour = Integer.parseInt(parts[0].trim());
      minute = Integer.parseInt(parts[1].trim());
    } catch (Exception e) {
      say("Enter the alarm time as hours and minutes, for example 7:30.");
      return;
    }
    if (hour < 0 || hour > 23 || minute < 0 || minute > 59) {
      say("Enter the alarm time as hours and minutes, for example 7:30.");
      return;
    }
    Intent intent = new Intent(AlarmClock.ACTION_SET_ALARM);
    intent.putExtra(AlarmClock.EXTRA_HOUR, hour);
    intent.putExtra(AlarmClock.EXTRA_MINUTES, minute);
    intent.putExtra(AlarmClock.EXTRA_SKIP_UI, true);
    if (open(intent)) {
      say("Alarm set for " + hour + ":" + String.format("%02d", minute) + ".");
    }
  }

  private void setTimer() {
    int minutes = parseInt(minutesInput.getText().toString());
    int seconds = parseInt(secondsInput.getText().toString());
    int total = minutes * 60 + seconds;
    if (total <= 0) {
      say("Enter the timer length in minutes or seconds.");
      return;
    }
    Intent intent = new Intent(AlarmClock.ACTION_SET_TIMER);
    intent.putExtra(AlarmClock.EXTRA_LENGTH, total);
    intent.putExtra(AlarmClock.EXTRA_SKIP_UI, true);
    intent.putExtra(AlarmClock.EXTRA_MESSAGE, "Timer from Your Reader");
    if (open(intent)) {
      say("Timer set for " + describeLength(minutes, seconds) + ".");
    }
  }

  private static int parseInt(String s) {
    try {
      return Integer.parseInt(s.trim());
    } catch (Exception e) {
      return 0;
    }
  }

  private static String describeLength(int minutes, int seconds) {
    StringBuilder sb = new StringBuilder();
    if (minutes > 0) {
      sb.append(minutes).append(minutes == 1 ? " minute" : " minutes");
    }
    if (seconds > 0) {
      if (sb.length() > 0) {
        sb.append(" and ");
      }
      sb.append(seconds).append(seconds == 1 ? " second" : " seconds");
    }
    return sb.toString();
  }

  private boolean open(Intent intent) {
    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
    try {
      startActivity(intent);
      return true;
    } catch (ActivityNotFoundException e) {
      say("The Clock app is not available on this phone.");
      return false;
    }
  }

  private void say(String message) {
    status.setText(message);
    status.announceForAccessibility(message);
  }
}
