package fyi.quin.mobilemanager.sounds;

import android.accessibilityservice.AccessibilityService;
import android.content.res.AssetFileDescriptor;
import android.media.AudioAttributes;
import android.media.SoundPool;
import android.os.SystemClock;
import android.util.Log;
import android.view.accessibility.AccessibilityEvent;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Plays UI sound themes: listens for accessibility events and plays the click and event sounds of
 * the selected pack. The approach follows the Sound Events app: event -> sound, stream and level.
 */
public class UiSoundService extends AccessibilityService {
  private static final String TAG = "UiSoundService";
  private static final long CLICK_THROTTLE_MS = 35;
  private static final long SCROLL_THROTTLE_MS = 120;
  private static final long WINDOW_THROTTLE_MS = 150;

  private SoundPool soundPool;
  private final Map<String, Integer> loadedSounds = new HashMap<>();
  private final List<AssetFileDescriptor> openDescriptors = new ArrayList<>();
  private final List<Integer> pendingFirstPlay = new ArrayList<>();
  private String loadedTheme = "";
  private long lastClickAt;
  private long lastScrollAt;
  private long lastWindowAt;

  @Override
  protected void onServiceConnected() {
    super.onServiceConnected();
    AudioAttributes attributes =
        new AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build();
    soundPool =
        new SoundPool.Builder()
            .setMaxStreams(4)
            .setAudioAttributes(attributes)
            .build();
    soundPool.setOnLoadCompleteListener(
        (pool, sampleId, status) -> {
          if (status == 0 && pendingFirstPlay.remove(Integer.valueOf(sampleId))) {
            pool.play(sampleId, 1f, 1f, 1, 0, 1f);
          }
        });
  }

  @Override
  public void onAccessibilityEvent(AccessibilityEvent event) {
    if (event == null || soundPool == null) {
      return;
    }
    String theme = UiSoundStore.theme(this);
    if (UiSoundStore.NONE.equals(theme)) {
      return;
    }
    if (event.getPackageName() != null
        && getPackageName().contentEquals(event.getPackageName())) {
      return;
    }
    int type = event.getEventType();
    long now = SystemClock.uptimeMillis();
    String soundEvent;
    long throttle;
    if (type == AccessibilityEvent.TYPE_VIEW_CLICKED) {
      soundEvent = UiSoundStore.EVENT_CLICK;
      throttle = CLICK_THROTTLE_MS;
    } else if (type == AccessibilityEvent.TYPE_VIEW_LONG_CLICKED) {
      soundEvent = UiSoundStore.EVENT_LONG_CLICK;
      throttle = CLICK_THROTTLE_MS;
    } else if (type == AccessibilityEvent.TYPE_VIEW_SCROLLED) {
      soundEvent = UiSoundStore.EVENT_SCROLL;
      throttle = SCROLL_THROTTLE_MS;
    } else if (type == AccessibilityEvent.TYPE_NOTIFICATION_STATE_CHANGED) {
      soundEvent = UiSoundStore.EVENT_NOTIFICATION;
      throttle = 250;
    } else if (type == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
      if ("com.android.systemui".contentEquals(String.valueOf(event.getPackageName()))) {
        return;
      }
      soundEvent = UiSoundStore.EVENT_WINDOW_OPEN;
      throttle = WINDOW_THROTTLE_MS;
    } else {
      return;
    }

    if (type == AccessibilityEvent.TYPE_VIEW_SCROLLED) {
      if (now - lastScrollAt < throttle) {
        return;
      }
      lastScrollAt = now;
    } else if (type == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
      if (now - lastWindowAt < throttle) {
        return;
      }
      lastWindowAt = now;
    } else if (type == AccessibilityEvent.TYPE_VIEW_CLICKED
        || type == AccessibilityEvent.TYPE_VIEW_LONG_CLICKED) {
      if (now - lastClickAt < throttle) {
        return;
      }
      lastClickAt = now;
    }
    play(theme, soundEvent);
  }

  private void play(String theme, String soundEvent) {
    if (!theme.equals(loadedTheme)) {
      loadedSounds.clear();
      pendingFirstPlay.clear();
      closeDescriptors();
      loadedTheme = theme;
    }
    String path = UiSoundStore.assetFor(theme, soundEvent);
    if (path == null) {
      return;
    }
    Integer id = loadedSounds.get(path);
    if (id == null) {
      try {
        AssetFileDescriptor afd = getAssets().openFd(path);
        openDescriptors.add(afd);
        int soundId = soundPool.load(afd, 1);
        loadedSounds.put(path, soundId);
        id = soundId;
      } catch (Exception e) {
        Log.w(TAG, "Could not load " + path, e);
        return;
      }
    }
    // SoundPool plays at once when the sound is loaded. If it is still loading, play it when the
    // load completes so that the first click is not lost.
    int stream = soundPool.play(id, 1f, 1f, 1, 0, 1f);
    if (stream == 0 && !pendingFirstPlay.contains(id)) {
      pendingFirstPlay.add(id);
    }
  }

  @Override
  public void onInterrupt() {}

  private void closeDescriptors() {
    for (AssetFileDescriptor afd : openDescriptors) {
      try {
        afd.close();
      } catch (Exception ignored) {
      }
    }
    openDescriptors.clear();
  }

  @Override
  public void onDestroy() {
    if (soundPool != null) {
      soundPool.release();
      soundPool = null;
    }
    closeDescriptors();
    super.onDestroy();
  }
}
