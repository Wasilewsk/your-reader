package fyi.quin.mobilemanager.ringtones;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.os.Build;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.os.VibratorManager;

/** Plays a ringtone preview and vibrates in time with its pattern. */
final class RingtonePlayer {
  interface Listener {
    void onStopped();
  }

  private final Context context;
  private final Listener listener;
  private MediaPlayer player;
  private Vibrator vibrator;
  private RingtoneCatalog.Entry current;

  RingtonePlayer(Context context, Listener listener) {
    this.context = context.getApplicationContext();
    this.listener = listener;
    this.vibrator = obtainVibrator();
  }

  private Vibrator obtainVibrator() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      VibratorManager manager =
          (VibratorManager) context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE);
      return manager != null ? manager.getDefaultVibrator() : null;
    }
    return (Vibrator) context.getSystemService(Context.VIBRATOR_SERVICE);
  }

  RingtoneCatalog.Entry current() {
    return current;
  }

  boolean isPlaying() {
    return player != null;
  }

  void play(RingtoneCatalog.Entry entry, long[] vibrationPattern) {
    stop(false);
    try (AssetFileDescriptor afd = context.getAssets().openFd(entry.assetPath)) {
      MediaPlayer mp = new MediaPlayer();
      mp.setAudioAttributes(
          new AudioAttributes.Builder()
              .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
              .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
              .build());
      mp.setDataSource(afd.getFileDescriptor(), afd.getStartOffset(), afd.getLength());
      mp.setOnCompletionListener(p -> stop(true));
      mp.setOnErrorListener(
          (p, what, extra) -> {
            stop(true);
            return true;
          });
      mp.prepare();
      mp.start();
      player = mp;
      current = entry;
      startVibration(vibrationPattern);
    } catch (Exception e) {
      stop(false);
      current = null;
      if (listener != null) {
        listener.onStopped();
      }
    }
  }

  private void startVibration(long[] pattern) {
    if (vibrator == null || !vibrator.hasVibrator() || pattern == null || pattern.length < 2) {
      return;
    }
    try {
      vibrator.vibrate(VibrationEffect.createWaveform(pattern, -1));
    } catch (Exception ignored) {
    }
  }

  void stop() {
    stop(true);
  }

  private void stop(boolean notify) {
    if (vibrator != null) {
      try {
        vibrator.cancel();
      } catch (Exception ignored) {
      }
    }
    if (player != null) {
      try {
        player.stop();
      } catch (Exception ignored) {
      }
      try {
        player.release();
      } catch (Exception ignored) {
      }
      player = null;
    }
    current = null;
    if (notify && listener != null) {
      listener.onStopped();
    }
  }
}
