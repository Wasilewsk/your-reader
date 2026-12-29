package fyi.quin.talkingclock;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;

/** Speaks the time at each interval, then schedules the next announcement. */
public class ClockAlarmReceiver extends BroadcastReceiver {
  @Override
  public void onReceive(Context context, Intent intent) {
    if (!ClockScheduler.isEnabled(context)) {
      return;
    }
    // Always schedule the next one before speaking, so a speech failure never stops the clock.
    ClockScheduler.scheduleNext(context);

    Calendar now = Calendar.getInstance();
    int hour = now.get(Calendar.HOUR_OF_DAY);
    if (ClockScheduler.isQuiet(hour, ClockScheduler.quietStart(context), ClockScheduler.quietEnd(context))) {
      return;
    }
    String time = new SimpleDateFormat("h:mm a", Locale.getDefault()).format(new Date());
    String text = ClockScheduler.greeting(hour) + ". It is " + time + ".";

    final PendingResult pending = goAsync();
    final AtomicBoolean finished = new AtomicBoolean(false);
    final Handler handler = new Handler(Looper.getMainLooper());
    final TextToSpeech[] holder = new TextToSpeech[1];
    final Runnable finish =
        () -> {
          if (finished.compareAndSet(false, true)) {
            if (holder[0] != null) {
              holder[0].shutdown();
            }
            pending.finish();
          }
        };
    // Never hold the broadcast open for more than a few seconds.
    handler.postDelayed(finish, 10000);

    TextToSpeech tts =
        new TextToSpeech(
            context.getApplicationContext(),
            status -> {
              if (status != TextToSpeech.SUCCESS) {
                finish.run();
                return;
              }
              holder[0].setLanguage(Locale.getDefault());
              holder[0].setOnUtteranceProgressListener(
                  new UtteranceProgressListener() {
                    @Override
                    public void onStart(String utteranceId) {}

                    @Override
                    public void onDone(String utteranceId) {
                      finish.run();
                    }

                    @Override
                    public void onError(String utteranceId) {
                      finish.run();
                    }
                  });
              holder[0].speak(text, TextToSpeech.QUEUE_FLUSH, null, "talking-clock");
            });
    holder[0] = tts;
  }
}
