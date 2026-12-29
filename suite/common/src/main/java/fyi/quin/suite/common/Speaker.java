package fyi.quin.suite.common;

import android.content.Context;
import android.speech.tts.TextToSpeech;
import java.util.Locale;

/** Small wrapper around TextToSpeech. Call shutdown() when the screen closes. */
public class Speaker {
  private TextToSpeech tts;
  private boolean ready;
  private String pending;

  public Speaker(Context context) {
    tts =
        new TextToSpeech(
            context.getApplicationContext(),
            status -> {
              if (status == TextToSpeech.SUCCESS) {
                ready = true;
                tts.setLanguage(Locale.getDefault());
                if (pending != null) {
                  speakNow(pending);
                  pending = null;
                }
              }
            });
  }

  public void speak(String text) {
    if (text == null || text.isEmpty()) {
      return;
    }
    if (!ready) {
      pending = text;
      return;
    }
    speakNow(text);
  }

  private void speakNow(String text) {
    tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "your-suite");
  }

  public void stop() {
    pending = null;
    if (ready) {
      tts.stop();
    }
  }

  public void shutdown() {
    if (tts != null) {
      tts.shutdown();
      tts = null;
    }
    ready = false;
  }
}
