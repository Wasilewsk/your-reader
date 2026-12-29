package fyi.quin.talkingclock;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class BootReceiver extends BroadcastReceiver {
  @Override
  public void onReceive(Context context, Intent intent) {
    if (ClockScheduler.isEnabled(context)) {
      ClockScheduler.scheduleNext(context);
    }
  }
}
