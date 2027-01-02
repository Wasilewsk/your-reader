package fyi.quin.mobilemanager;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.database.Cursor;
import android.media.AudioManager;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import fyi.quin.suite.common.Ui;

/** Changes phone settings with Modify system settings, and opens system settings for risky actions. */
public class MobileManagerActivity extends Activity {
  private static final int REQ_WRITE_SETTINGS = 1;

  private TextView permissionStatus;
  private TextView status;
  private Switch autoRotate;
  private boolean updatingSwitch;
  private SeekBar brightnessBar;

  @Override
  protected void onCreate(Bundle savedInstanceState) {
    super.onCreate(savedInstanceState);
    LinearLayout root = Ui.screen(this, "Mobile Manager");

    permissionStatus = Ui.text(this, "");
    root.addView(permissionStatus);
    root.addView(
        Ui.button(
            this,
            "Allow changing system settings",
            v -> {
              Intent intent =
                  new Intent(
                      Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:" + getPackageName()));
              try {
                startActivityForResult(intent, REQ_WRITE_SETTINGS);
              } catch (Exception e) {
                say("Could not open the permission screen.");
              }
            }));

    status = Ui.status(this);
    root.addView(status);

    // UI themes
    root.addView(Ui.section(this, "Themes"));
    root.addView(
        Ui.button(
            this,
            "UI themes (app switcher and power menu)",
            v -> startActivity(new Intent(this, fyi.quin.mobilemanager.uithemes.UiThemesActivity.class))));
    root.addView(
        Ui.button(
            this,
            "UI sound themes",
            v -> startActivity(new Intent(this, fyi.quin.mobilemanager.sounds.UiSoundsActivity.class))));
    root.addView(
        Ui.button(
            this,
            "Windows Phone and Windows 10 Mobile ringtones",
            v -> startActivity(new Intent(this, fyi.quin.mobilemanager.ringtones.RingtonesActivity.class))));

    // Ringtones
    root.addView(Ui.section(this, "Sounds"));
    root.addView(
        Ui.button(this, "Phone ringtone", v -> chooseRingtone(RingtoneManager.TYPE_RINGTONE, "Phone ringtone")));
    root.addView(
        Ui.button(
            this,
            "Notification sound",
            v -> chooseRingtone(RingtoneManager.TYPE_NOTIFICATION, "Notification sound")));
    root.addView(Ui.button(this, "Alarm sound", v -> chooseRingtone(RingtoneManager.TYPE_ALARM, "Alarm sound")));

    AudioManager audio = (AudioManager) getSystemService(AUDIO_SERVICE);
    addVolume(root, audio, AudioManager.STREAM_MUSIC, "Music volume");
    addVolume(root, audio, AudioManager.STREAM_RING, "Ringtone volume");
    addVolume(root, audio, AudioManager.STREAM_NOTIFICATION, "Notification volume");
    addVolume(root, audio, AudioManager.STREAM_ALARM, "Alarm volume");

    // Display
    root.addView(Ui.section(this, "Display"));
    brightnessBar = addSeek(root, "Brightness", 255);
    brightnessBar.setProgress(Settings.System.getInt(getContentResolver(), Settings.System.SCREEN_BRIGHTNESS, 128));
    brightnessBar.setOnSeekBarChangeListener(
        new SeekBar.OnSeekBarChangeListener() {
          @Override
          public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
            if (fromUser) {
              if (!canWrite()) {
                say("Allow changing system settings first.");
                return;
              }
              try {
                Settings.System.putInt(
                    getContentResolver(), Settings.System.SCREEN_BRIGHTNESS_MODE,
                    Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL);
                Settings.System.putInt(getContentResolver(), Settings.System.SCREEN_BRIGHTNESS, progress);
                say("Brightness " + progress);
              } catch (SecurityException e) {
                say("Allow changing system settings first.");
              }
            }
          }

          @Override
          public void onStartTrackingTouch(SeekBar seekBar) {}

          @Override
          public void onStopTrackingTouch(SeekBar seekBar) {}
        });

    root.addView(Ui.text(this, "Screen timeout"));
    addTimeout(root, "15 seconds", 15_000);
    addTimeout(root, "30 seconds", 30_000);
    addTimeout(root, "1 minute", 60_000);
    addTimeout(root, "2 minutes", 120_000);
    addTimeout(root, "5 minutes", 300_000);
    addTimeout(root, "10 minutes", 600_000);

    autoRotate = new Switch(this);
    autoRotate.setText("Auto rotate screen");
    autoRotate.setContentDescription("Auto rotate screen");
    autoRotate.setOnCheckedChangeListener(
        (buttonView, isChecked) -> {
          if (updatingSwitch) {
            return;
          }
          if (!canWrite()) {
            say("Allow changing system settings first.");
            refreshSwitch();
            return;
          }
          try {
            Settings.System.putInt(
                getContentResolver(), Settings.System.ACCELEROMETER_ROTATION, isChecked ? 1 : 0);
            say("Auto rotate " + (isChecked ? "on" : "off"));
          } catch (SecurityException e) {
            say("Allow changing system settings first.");
            refreshSwitch();
          }
        });
    root.addView(autoRotate);

    // System settings
    root.addView(Ui.section(this, "System settings"));
    addSettings(root, "Wi-Fi settings", Settings.ACTION_WIFI_SETTINGS);
    addSettings(root, "Bluetooth settings", Settings.ACTION_BLUETOOTH_SETTINGS);
    addSettings(root, "Location settings", Settings.ACTION_LOCATION_SOURCE_SETTINGS);
    addSettings(root, "Sound settings", Settings.ACTION_SOUND_SETTINGS);
    addSettings(root, "Display settings", Settings.ACTION_DISPLAY_SETTINGS);
    addSettings(root, "Date and time settings", Settings.ACTION_DATE_SETTINGS);
    addSettings(root, "Battery settings", Settings.ACTION_BATTERY_SAVER_SETTINGS);
    root.addView(Ui.button(this, "Reset phone (opens Settings)", v -> openReset()));

    refreshPermission();
  }

  private boolean canWrite() {
    return Settings.System.canWrite(this);
  }

  private void refreshPermission() {
    if (canWrite()) {
      permissionStatus.setText("Permission granted: You can change system settings.");
    } else {
      permissionStatus.setText(
          "To change ringtones, brightness and other settings, allow Modify system settings. Without it, these buttons only tell you what is missing.");
    }
  }

  @Override
  protected void onResume() {
    super.onResume();
    refreshPermission();
    refreshSwitch();
    if (brightnessBar != null) {
      brightnessBar.setProgress(
          Settings.System.getInt(getContentResolver(), Settings.System.SCREEN_BRIGHTNESS, 128));
    }
  }

  private void refreshSwitch() {
    updatingSwitch = true;
    autoRotate.setChecked(
        Settings.System.getInt(getContentResolver(), Settings.System.ACCELEROMETER_ROTATION, 0) == 1);
    updatingSwitch = false;
  }

  private void chooseRingtone(int type, String label) {
    if (!canWrite()) {
      say("Allow changing system settings first.");
      return;
    }
    final RingtoneManager manager = new RingtoneManager(this);
    manager.setType(type);
    Cursor cursor = manager.getCursor();
    final String[] titles = new String[cursor.getCount()];
    final Uri[] uris = new Uri[cursor.getCount()];
    int current = -1;
    Uri currentUri = RingtoneManager.getDefaultUri(type);
    int titleIndex = RingtoneManager.TITLE_COLUMN_INDEX;
    for (int i = 0; i < cursor.getCount(); i++) {
      cursor.moveToPosition(i);
      titles[i] = cursor.getString(titleIndex);
      uris[i] = manager.getRingtoneUri(i);
      if (uris[i] != null && uris[i].equals(currentUri)) {
        current = i;
      }
    }
    cursor.close();
    if (titles.length == 0) {
      say("No " + label.toLowerCase() + " choices found.");
      return;
    }
    AlertDialog.Builder builder = new AlertDialog.Builder(this);
    builder.setTitle(label);
    builder.setSingleChoiceItems(
        titles,
        current,
        (dialog, which) -> {
          try {
            RingtoneManager.setActualDefaultRingtoneUri(this, type, uris[which]);
            say(label + " set to " + titles[which]);
          } catch (SecurityException e) {
            say("Allow changing system settings first.");
          }
          dialog.dismiss();
        });
    builder.setNegativeButton("Cancel", null);
    builder.show();
  }

  private void addVolume(LinearLayout root, AudioManager audio, int stream, String label) {
    int max = audio.getStreamMaxVolume(stream);
    SeekBar bar = addSeek(root, label, max);
    bar.setProgress(audio.getStreamVolume(stream));
    bar.setOnSeekBarChangeListener(
        new SeekBar.OnSeekBarChangeListener() {
          @Override
          public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
            if (fromUser) {
              try {
                audio.setStreamVolume(stream, progress, 0);
              } catch (SecurityException e) {
                say("Could not change the volume.");
              }
            }
          }

          @Override
          public void onStartTrackingTouch(SeekBar seekBar) {}

          @Override
          public void onStopTrackingTouch(SeekBar seekBar) {}
        });
  }

  private SeekBar addSeek(LinearLayout root, String label, int max) {
    TextView labelView = Ui.text(this, label);
    root.addView(labelView);
    SeekBar bar = new SeekBar(this);
    bar.setMax(max);
    bar.setContentDescription(label);
    root.addView(bar);
    return bar;
  }

  private void addTimeout(LinearLayout root, String label, int millis) {
    root.addView(
        Ui.button(
            this,
            label,
            v -> {
              if (!canWrite()) {
                say("Allow changing system settings first.");
                return;
              }
              try {
                Settings.System.putInt(getContentResolver(), Settings.System.SCREEN_OFF_TIMEOUT, millis);
                say("Screen timeout set to " + label);
              } catch (SecurityException e) {
                say("Allow changing system settings first.");
              }
            }));
  }

  private void addSettings(LinearLayout root, String label, String action) {
    root.addView(
        Ui.button(
            this,
            label,
            v -> {
              try {
                startActivity(new Intent(action));
              } catch (Exception e) {
                say("Could not open " + label + ".");
              }
            }));
  }

  private void openReset() {
    Intent intent = new Intent("com.android.settings.action.FACTORY_RESET");
    if (intent.resolveActivity(getPackageManager()) == null) {
      intent = new Intent(Settings.ACTION_SETTINGS);
    }
    try {
      startActivity(intent);
      say("Opened system Settings. Choose System, then Reset options.");
    } catch (Exception e) {
      say("Could not open Settings.");
    }
  }

  @Override
  protected void onActivityResult(int requestCode, int resultCode, Intent data) {
    super.onActivityResult(requestCode, resultCode, data);
    if (requestCode == REQ_WRITE_SETTINGS) {
      refreshPermission();
    }
  }

  private void say(String message) {
    status.setText(message);
    status.announceForAccessibility(message);
  }
}
