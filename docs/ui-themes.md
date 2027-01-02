# UI themes in Mobile Manager

Mobile Manager (the Your Suite app) has UI themes in its main screen.

## Visual themes

Open **Mobile Manager > UI themes**.

- App switcher themes: **Windows Phone**, **One UI** and **Ubuntu Touch**.
- Power menu themes: **Windows Phone**, **One UI** and **Ubuntu Touch**.
- These are custom, theme-aware screens. They do not change the SystemUI APK or
  Resource Overlay files, so they cannot cause a SystemUI boot loop.
- **Shizuku** runs recent-app reads, thumbnails, app switching, app closing and the
  power-menu shell commands as the shell user. The Shizuku app must be running and
  must allow Mobile Manager.
- To replace the Recents button, turn on **Use this app switcher for the Recents
  button** and enable the **Mobile Manager UI themes** accessibility service.
  Without the service, use **Open app switcher now**.

### Danger warning

The power menu is a custom screen. **Open system power menu**, **Screenshot** and
**Lock screen** use Shizuku shell commands. **Restart phone** and **Power off phone**
act on the real device. They ask for confirmation twice and show a warning. Test
those two actions only in an emulator. The developer did not run them on the phone.

## UI sound themes

Open **Mobile Manager > UI sound themes**.

- Themes: **Windows Phone 8.1**, **Windows 10 Mobile**, **Ubuntu Touch**.
- Sounds are played by the **Mobile Manager UI sounds** accessibility service for
  clicks, long presses, scrolling, window changes and notifications. Enable that
  service in Android's Accessibility settings.
- Preview buttons play each theme's event sounds.
- The mapping follows the approach of the Sound Events app (event to sound, stream
  and level), with Mobile Manager's own UI.

## Windows ringtones

Open **Mobile Manager > Windows Phone and Windows 10 Mobile ringtones**.

- The Windows Phone 8.1 and Windows 10 Mobile sound packs are bundled. WMA files
  were converted to OGG.
- **Preview** plays the sound and vibrates with its pattern. If a sound has no
  vibration metadata, the app makes a pattern from its loudness pulses and caches
  it in the app's files.
- **Use as...** copies the sound to MediaStore and sets it as the phone ringtone,
  notification sound or alarm sound. Android needs **Modify system settings**
  permission for this.
- System-wide incoming-call vibration is still controlled by Android's own
  vibration settings; the per-sound pattern is used by the in-app preview.

## Source files

- `suite/mobilemanager/src/main/java/fyi/quin/mobilemanager/uithemes/`
- `suite/mobilemanager/src/main/java/fyi/quin/mobilemanager/sounds/`
- `suite/mobilemanager/src/main/java/fyi/quin/mobilemanager/ringtones/`
- `suite/mobilemanager/src/main/assets/`
