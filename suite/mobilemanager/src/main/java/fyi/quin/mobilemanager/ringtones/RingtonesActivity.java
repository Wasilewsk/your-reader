package fyi.quin.mobilemanager.ringtones;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Intent;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.provider.Settings;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import fyi.quin.suite.common.Ui;
import java.io.File;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Preview and set Windows Phone 8.1 and Windows 10 Mobile sounds as phone sounds. */
public class RingtonesActivity extends Activity {
  private static final int REQ_WRITE_SETTINGS = 41;

  private TextView status;
  private RingtonePlayer player;
  private final Map<String, VibrationMetadata.Pattern> patterns = new HashMap<>();
  private RingtoneCatalog.Entry pendingSet;
  private int pendingType;
  private String pendingLabel;

  @Override
  protected void onCreate(Bundle savedInstanceState) {
    super.onCreate(savedInstanceState);
    LinearLayout root =
        Ui.screen(this, getString(fyi.quin.mobilemanager.R.string.ringtones_title));
    status = Ui.status(this);
    root.addView(status);
    root.addView(
        Ui.text(
            this,
            "Preview plays each sound and vibrates with its pattern. If a sound has no vibration"
                + " metadata, a pattern is generated from the sound the first time it is used."));
    root.addView(
        Ui.button(
            this,
            "Allow changing system settings",
            v -> openWriteSettingsPermission()));
    root.addView(
        Ui.button(
            this,
            getString(fyi.quin.mobilemanager.R.string.ringtone_stop_preview),
            v -> {
              if (player != null) {
                player.stop();
              }
            }));

    player =
        new RingtonePlayer(
            this,
            () -> {
              if (status != null) {
                say("Preview stopped.");
              }
            });

    List<RingtoneCatalog.Entry> entries = RingtoneCatalog.load(this);
    if (entries.isEmpty()) {
      root.addView(Ui.text(this, "The sound files were not found."));
      return;
    }
    String lastPack = "";
    for (final RingtoneCatalog.Entry entry : entries) {
      if (!entry.packLabel.equals(lastPack)) {
        lastPack = entry.packLabel;
        root.addView(Ui.section(this, entry.packLabel));
      }
      LinearLayout block = new LinearLayout(this);
      block.setOrientation(LinearLayout.VERTICAL);
      block.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 10));

      TextView title = Ui.text(this, entry.displayName + " \u2014 " + entry.categoryLabel());
      block.addView(title);

      LinearLayout buttons = new LinearLayout(this);
      buttons.setOrientation(LinearLayout.HORIZONTAL);
      buttons.addView(
          Ui.button(
              this,
              getString(fyi.quin.mobilemanager.R.string.ringtone_preview),
              v -> preview(entry)));
      buttons.addView(
          Ui.button(
              this,
              "Use as...",
              v -> chooseType(entry)));
      block.addView(buttons);
      root.addView(block);
    }
  }

  @Override
  protected void onPause() {
    super.onPause();
    if (player != null) {
      player.stop();
    }
  }

  @Override
  protected void onDestroy() {
    if (player != null) {
      player.stop();
      player = null;
    }
    super.onDestroy();
  }

  private void preview(final RingtoneCatalog.Entry entry) {
    String key = entry.assetPath;
    VibrationMetadata.Pattern cached = patterns.get(key);
    if (cached != null) {
      startPreview(entry, cached);
      return;
    }
    say("Preparing preview of " + entry.displayName + ".");
    new Thread(
            () -> {
              VibrationMetadata.Pattern pattern =
                  VibrationMetadata.loadOrGenerate(getApplicationContext(), entry);
              runOnUiThread(
                  () -> {
                    if (isFinishing() || isDestroyed()) {
                      return;
                    }
                    patterns.put(key, pattern);
                    startPreview(entry, pattern);
                  });
            })
        .start();
  }

  private void startPreview(RingtoneCatalog.Entry entry, VibrationMetadata.Pattern pattern) {
    player.play(entry, pattern.timings);
    int pulses = Math.max(1, pattern.timings.length / 2);
    String vibration =
        pattern.generated
            ? getString(fyi.quin.mobilemanager.R.string.ringtone_vibration_generated, pulses)
            : getString(fyi.quin.mobilemanager.R.string.ringtone_vibration_custom);
    say("Playing " + entry.displayName + ". " + vibration + ".");
  }

  private void chooseType(final RingtoneCatalog.Entry entry) {
    final String[] labels = {
      getString(fyi.quin.mobilemanager.R.string.ringtone_set_phone),
      getString(fyi.quin.mobilemanager.R.string.ringtone_set_notification),
      getString(fyi.quin.mobilemanager.R.string.ringtone_set_alarm),
    };
    final int[] types = {
      RingtoneManager.TYPE_RINGTONE,
      RingtoneManager.TYPE_NOTIFICATION,
      RingtoneManager.TYPE_ALARM,
    };
    new AlertDialog.Builder(this)
        .setTitle(
            getString(fyi.quin.mobilemanager.R.string.ringtone_choose_title, entry.displayName))
        .setItems(
            labels,
            (dialog, which) -> {
              if (!Settings.System.canWrite(this)) {
                pendingSet = entry;
                pendingType = types[which];
                pendingLabel = labels[which];
                say(getString(fyi.quin.mobilemanager.R.string.ringtone_permission_needed));
                openWriteSettingsPermission();
                return;
              }
              setSound(entry, types[which], labels[which]);
            })
        .setNegativeButton(android.R.string.cancel, null)
        .show();
  }

  private void openWriteSettingsPermission() {
    try {
      startActivityForResult(
          new Intent(
              Settings.ACTION_MANAGE_WRITE_SETTINGS,
              Uri.parse("package:" + getPackageName())),
          REQ_WRITE_SETTINGS);
    } catch (Exception e) {
      say("Could not open the permission screen.");
    }
  }

  @Override
  protected void onActivityResult(int requestCode, int resultCode, Intent data) {
    super.onActivityResult(requestCode, resultCode, data);
    if (requestCode == REQ_WRITE_SETTINGS && pendingSet != null) {
      RingtoneCatalog.Entry entry = pendingSet;
      int type = pendingType;
      String label = pendingLabel;
      pendingSet = null;
      if (Settings.System.canWrite(this)) {
        setSound(entry, type, label);
      } else {
        say(getString(fyi.quin.mobilemanager.R.string.ringtone_permission_needed));
      }
    }
  }

  private void setSound(RingtoneCatalog.Entry entry, int type, String typeLabel) {
    Uri uri = null;
    try {
      String folder;
      String flag;
      if (type == RingtoneManager.TYPE_RINGTONE) {
        folder = Environment.DIRECTORY_RINGTONES;
        flag = MediaStore.Audio.Media.IS_RINGTONE;
      } else if (type == RingtoneManager.TYPE_NOTIFICATION) {
        folder = Environment.DIRECTORY_NOTIFICATIONS;
        flag = MediaStore.Audio.Media.IS_NOTIFICATION;
      } else {
        folder = Environment.DIRECTORY_ALARMS;
        flag = MediaStore.Audio.Media.IS_ALARM;
      }
      String outName = entry.packId + "_" + entry.file.replace(' ', '_');
      ContentResolver resolver = getContentResolver();
      ContentValues values = new ContentValues();
      values.put(MediaStore.Audio.Media.DISPLAY_NAME, outName);
      values.put(MediaStore.Audio.Media.TITLE, entry.packLabel + " " + entry.displayName);
      values.put(MediaStore.Audio.Media.MIME_TYPE, entry.mimeType());
      values.put(flag, 1);
      Uri collection;
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        values.put(MediaStore.Audio.Media.RELATIVE_PATH, folder + "/");
        collection = MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY);
      } else {
        File dir = new File(Environment.getExternalStoragePublicDirectory(folder), "");
        if (!dir.exists()) {
          dir.mkdirs();
        }
        values.put(MediaStore.Audio.Media.DATA, new File(dir, outName).getAbsolutePath());
        collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI;
      }
      uri = resolver.insert(collection, values);
      if (uri == null) {
        say(getString(fyi.quin.mobilemanager.R.string.ringtone_set_failed));
        return;
      }
      try (InputStream in = getAssets().open(entry.assetPath);
          OutputStream out = resolver.openOutputStream(uri)) {
        if (out == null) {
          throw new IllegalStateException("No output stream");
        }
        byte[] buffer = new byte[16 * 1024];
        int read;
        while ((read = in.read(buffer)) != -1) {
          out.write(buffer, 0, read);
        }
      }
      RingtoneManager.setActualDefaultRingtoneUri(this, type, uri);
      say(getString(fyi.quin.mobilemanager.R.string.ringtone_set_ok, entry.displayName, typeLabel));
    } catch (Exception e) {
      if (uri != null) {
        try {
          getContentResolver().delete(uri, null, null);
        } catch (Exception ignored) {
        }
      }
      say(getString(fyi.quin.mobilemanager.R.string.ringtone_set_failed));
    }
  }

  private void say(String message) {
    status.setText(message);
    status.announceForAccessibility(message);
  }
}
