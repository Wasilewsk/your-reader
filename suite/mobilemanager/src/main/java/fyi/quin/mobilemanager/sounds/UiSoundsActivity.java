package fyi.quin.mobilemanager.sounds;

import android.app.Activity;
import android.content.Intent;
import android.content.res.AssetFileDescriptor;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.os.Bundle;
import android.provider.Settings;
import android.view.accessibility.AccessibilityManager;
import android.widget.LinearLayout;
import android.widget.TextView;
import fyi.quin.mobilemanager.ringtones.RingtonesActivity;
import fyi.quin.suite.common.Ui;
import java.util.List;

/** Chooses a UI sound theme and previews each of its event sounds. */
public class UiSoundsActivity extends Activity {
  private TextView status;
  private TextView current;
  private LinearLayout previewContainer;
  private MediaPlayer player;

  @Override
  protected void onCreate(Bundle savedInstanceState) {
    super.onCreate(savedInstanceState);
    LinearLayout root = Ui.screen(this, getString(fyi.quin.mobilemanager.R.string.ui_sounds_title));
    status = Ui.status(this);
    root.addView(status);

    current = Ui.text(this, "");
    root.addView(current);

    root.addView(Ui.section(this, "Choose a UI sound theme"));
    for (int i = 0; i < UiSoundStore.THEME_IDS.length; i++) {
      final String id = UiSoundStore.THEME_IDS[i];
      final String label = UiSoundStore.THEME_LABELS[i];
      root.addView(
          Ui.button(
              this,
              label,
              v -> {
                UiSoundStore.setTheme(this, id);
                say("UI sound theme: " + label);
                refresh();
              }));
    }

    root.addView(
        Ui.button(
            this,
            "Enable UI sounds accessibility service",
            v -> {
              try {
                startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
                say("Turn on Mobile Manager UI sounds in Accessibility settings.");
              } catch (Exception e) {
                say("Could not open accessibility settings.");
              }
            }));

    root.addView(Ui.section(this, "Preview sounds"));
    previewContainer = new LinearLayout(this);
    previewContainer.setOrientation(LinearLayout.VERTICAL);
    root.addView(previewContainer);
    root.addView(
        Ui.button(
            this,
            getString(fyi.quin.mobilemanager.R.string.ringtone_stop_preview),
            v -> {
              stopPreview();
              say("Preview stopped.");
            }));

    root.addView(Ui.section(this, "Ringtones"));
    root.addView(
        Ui.button(
            this,
            getString(fyi.quin.mobilemanager.R.string.ringtones_title),
            v -> startActivity(new Intent(this, RingtonesActivity.class))));
    refresh();
  }

  @Override
  protected void onResume() {
    super.onResume();
    refresh();
  }

  @Override
  protected void onPause() {
    stopPreview();
    super.onPause();
  }

  private void refresh() {
    String theme = UiSoundStore.theme(this);
    current.setText(
        "Current theme: "
            + UiSoundStore.labelOf(theme)
            + "\nUI sounds service: "
            + (isServiceEnabled() ? "on" : "off"));
    previewContainer.removeAllViews();
    String folder = UiSoundStore.folderOf(theme);
    if (folder == null) {
      previewContainer.addView(Ui.text(this, "Choose a theme to see its sounds."));
      return;
    }
    List<String[]> events = UiSoundStore.previewEvents(theme);
    for (String[] event : events) {
      final String label = event[1];
      final String asset = folder + "/" + event[2];
      LinearLayout row = new LinearLayout(this);
      row.setOrientation(LinearLayout.HORIZONTAL);
      row.addView(Ui.text(this, label + ": " + event[2]));
      row.addView(
          Ui.button(
              this,
              "Preview " + label,
              v -> {
                playAsset(asset);
                say("Preview " + label);
              }));
      previewContainer.addView(row);
    }
  }

  private boolean isServiceEnabled() {
    AccessibilityManager manager =
        (AccessibilityManager) getSystemService(ACCESSIBILITY_SERVICE);
    if (manager == null) {
      return false;
    }
    String expected = getPackageName() + "/" + UiSoundService.class.getName();
    for (android.accessibilityservice.AccessibilityServiceInfo info :
        manager.getEnabledAccessibilityServiceList(
            android.accessibilityservice.AccessibilityServiceInfo.FEEDBACK_ALL_MASK)) {
      if (info.getResolveInfo() != null
          && info.getResolveInfo().serviceInfo != null
          && expected.equals(
              info.getResolveInfo().serviceInfo.packageName
                  + "/"
                  + info.getResolveInfo().serviceInfo.name)) {
        return true;
      }
    }
    return false;
  }

  private void playAsset(String assetPath) {
    stopPreview();
    try (AssetFileDescriptor afd = getAssets().openFd(assetPath)) {
      MediaPlayer mp = new MediaPlayer();
      mp.setAudioAttributes(
          new AudioAttributes.Builder()
              .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
              .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
              .build());
      mp.setDataSource(afd.getFileDescriptor(), afd.getStartOffset(), afd.getLength());
      mp.setOnCompletionListener(p -> stopPreview());
      mp.prepare();
      mp.start();
      player = mp;
    } catch (Exception e) {
      say("Could not play " + assetPath);
    }
  }

  private void stopPreview() {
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
  }

  private void say(String message) {
    status.setText(message);
    status.announceForAccessibility(message);
  }
}
