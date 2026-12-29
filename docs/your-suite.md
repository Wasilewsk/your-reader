# Your Suite

Your Suite is a set of small extension apps for Your Reader. Each app is its own APK.
The apps have no icon in your app list. Your Reader opens them from its menu.

## How to use it

1. Turn on Your Reader.
2. Open the Your Reader menu.
3. Choose **Your Suite**.
4. If no app is installed, choose **Download Applications**.
5. Allow Your Reader to install apps when Android asks.
6. Confirm each installation.
7. Choose **Open** next to an app to start it.

Your Suite downloads the APKs from the releases of
[Wasilewsk/your-suite](https://github.com/Wasilewsk/your-suite/releases).

## The apps

| App | What it does |
| --- | --- |
| Mobile Manager | Changes ringtones, notification and alarm sounds, volumes, brightness, screen timeout and auto rotate. Opens system Settings for risky actions like resetting the phone. Needs Modify system settings. |
| Your Camera | Guides you to take a picture of a face, an object or a screen. Describes the picture with the Gemini API key from Your Reader > Settings > Automatic descriptions. Can also describe the screen. Plays the loading sound while it waits. |
| Your Calculator | A simple talking calculator. |
| Your Phone | Quick dial, contacts and recent calls. |
| Your Alarms and Timers | Sets alarms and timers in the Clock app. |
| Talking Clock | Reads the time every 15, 30 or 45 minutes, or every hour, with a greeting and quiet hours. Needs Your Alarms and Timers. |
| Your Battery | Reads the battery level, charging state, temperature and health aloud. |

## For developers

The source of the apps is in the `suite/` folder of
[Wasilewsk/your-reader](https://github.com/Wasilewsk/your-reader). Build them with:

```sh
./gradlew :suite:camera:assembleDebug
```

APK file names on the release:

- `mobile-manager.apk`
- `your-camera.apk`
- `your-calculator.apk`
- `your-phone.apk`
- `your-alarms.apk`
- `talking-clock.apk`
- `your-battery.apk`
