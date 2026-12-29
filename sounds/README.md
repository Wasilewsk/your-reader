# Replacement sounds

These WAV files are the premade sounds for the new sound events. Replace any of them
with your own WAV file that has the same name. Keep the file short and use mono PCM WAV
if you can.

## Where to put the files

Copy your replacement files into:

```
talkback/src/main/res/raw/
```

Keep the same file name, including `.wav`. For example, to replace the charger plugged
sound, copy your file to:

```
talkback/src/main/res/raw/charger_plugged.wav
```

The files in `talkback/src/main/res/raw/` are the ones the app uses. The copies in this
`sounds/` folder are only for reference and for easy replacement. After you copy your
files, rebuild the app.

## File names

| File | Plays when |
| --- | --- |
| `charger_plugged.wav` | The charger is plugged in |
| `charger_unplugged.wav` | The charger is unplugged |
| `screen_reader_on.wav` | Your Reader turns on |
| `screen_reader_off.wav` | Your Reader turns off |
| `assistant_on.wav` | The voice assistant starts listening |
| `assistant_off.wav` | The voice assistant stops listening |

You can also give any theme its own version of these sounds with the same names in
`theme.json`, for example:

```json
"sounds": {
  "charger_plugged": "none"
}
```

or a sound file named `charger_plugged.wav` in the theme.

## To replace a sound without rebuilding

Install a sound theme, open Your Reader settings > Sound and vibration > Sound themes,
open the theme in use, and select Sounds. Choose the event, then select a sound file of
your own.
