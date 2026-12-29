# Your Reader

Your Reader is an Android screen reader. It is a fork of
[Backtalk](https://github.com/trypsynth/backtalk), which itself is built from
[Google's TalkBack](https://github.com/google/talkback) source code. Your Reader is not
affiliated with Google or with the Backtalk project.

## Credit

Your Reader would not exist without [Backtalk](https://github.com/trypsynth/backtalk) by
trypsynth and its contributors, and without Google's TalkBack. All credit for the core
screen reader, its speed fixes, sound themes, scripting, voice commands, and documentation
goes to those projects and their authors. Your Reader adds a new name and the changes
listed below.

## What Your Reader adds

*   **Your Reader name.** Every user-visible reference to Backtalk now says Your Reader.
    The app installs as `fyi.quin.yourreader`, next to TalkBack and Backtalk, with its own
    settings.
*   **Automatic theme and script sources.** The
    [backtalk-themes](https://github.com/trypsynth/backtalk-themes) and
    [backtalk-scripts](https://github.com/trypsynth/backtalk-scripts) repositories are
    added by default. The
    [audex-themes](https://github.com/Wasilewsk/audex-themes) store is also added by
    default as a sound theme source, and Your Reader can install `.audextheme` packages
    directly, mapping their sound names to Your Reader's names.
*   **More sound events.** Themes and Individual sounds and vibrations now include:
    *   `charger_plugged` and `charger_unplugged` for charging
    *   `screen_reader_on` and `screen_reader_off` when the screen reader turns on or off
    *   `assistant_on` and `assistant_off` when the voice assistant starts or stops
        listening
*   **Voice assistant.** Voice commands are renamed to the voice assistant and can answer
    simple questions such as the time, date and battery level, and reply to greetings,
    "who are you", "how are you" and "thank you".

*   **Your Suite.** The Your Reader menu has a **Your Suite** item. It lists small
    extension apps: Mobile Manager, Your Camera, Your Calculator, Your Phone, Your Alarms
    and Timers, Talking Clock and Your Battery. Each app is a separate APK with no icon in
    the app list. Your Reader downloads them from
    [Wasilewsk/your-suite](https://github.com/Wasilewsk/your-suite/releases) and opens
    them. See [docs/your-suite.md](docs/your-suite.md).

For the full feature list from the upstream project, see
[What Your Reader adds](docs/features.md).

## Install

1.  Build or download `your-reader.apk` and install it.
2.  Go to Settings > Accessibility on your phone.
3.  If Google's TalkBack or Backtalk is on, turn it off.
4.  Turn on Your Reader.

The names of these screens can differ between phones.

Your Reader installs next to Google's TalkBack and Backtalk and does not replace them.
The apps have separate settings.

### If Android says the setting is restricted

On Android 13 and later, Android can refuse to turn on an accessibility service that
didn't come from an app store. To allow Your Reader:

1.  Try to turn on Your Reader once.
2.  Go to Settings > Apps > Your Reader.
3.  Open More options, and select Allow restricted settings.
4.  Turn on Your Reader again.

### If Android blocks the install

Google Play Protect can block Your Reader as a harmful or suspected malicious app, as it
can for any app with an accessibility service. Pause Scan apps with Play Protect while
you install, then turn it on again. On a Samsung phone, also turn off Auto Blocker in
Settings > Security and privacy while you install, if it is on.

## Sounds

The new sound events have premade WAV files in the [sounds](sounds) folder. Replace them
with your own files that have the same names, then copy them to
`talkback/src/main/res/raw/` before you build. See [sounds/README.md](sounds/README.md)
for the list of names and where each file goes.

The sound events can also be overridden by any sound theme, using the same names.

## Themes and scripts

*   **Sound themes.** In Your Reader settings, open Sound and vibration > Sound themes >
    Install a theme > From a source. The list already includes the Backtalk themes
    repository and the Audex themes store. You can also install a `.zip` or
    `.audextheme` file from a file or a link.
*   **Scripts.** In Your Reader settings, open Apps > Scripts > Script sources. The list
    already includes the Backtalk scripts repository. The script API is still named
    `backtalk` so that existing Backtalk scripts work without changes.

## Documentation

*   [What Your Reader adds](docs/features.md) describes each feature and where its setting is.
*   [Writing Your Reader scripts](docs/scripting.md) is the guide to scripts. Ready-made scripts are in [backtalk-scripts](https://github.com/trypsynth/backtalk-scripts).
*   [Sound themes](themes.md) is the guide to installing and making sound themes.
*   [Building Your Reader](docs/building.md) is for people who want to build the app themselves.
*   [Android accessibility quirks](docs/android-quirks.md) is for people who work on the code.
*   [Speech API](docs/speech-api.md), [Braille display API](docs/braille-display-api.md) and [Direct touch for developers](docs/direct-touch-api.md) are for developers of other apps.

## Contributing

Before you open a pull request, read [Contributing](CONTRIBUTING.md).

## Third-party data

The emoji names are from the [Unicode CLDR](https://cldr.unicode.org/) and the Unicode emoji data, copyright Unicode, Inc., used under the Unicode License v3. The license is in `utils/src/main/assets/emoji_names/LICENSE`.

Scripts run in [QuickJS-NG](https://github.com/quickjs-ng/quickjs), copyright Fabrice Bellard, Charlie Gordon, Ben Noordhuis, and Saúl Ibarra Corretgé, used under the MIT License. The license is in `scripting/quickjs/src/main/assets/quickjs/LICENSE`.

3D audio uses the MIT Media Lab KEMAR measurements, by Bill Gardner and Keith Martin.

## License

Your Reader keeps the Apache License 2.0 of its upstream projects. See [LICENSE](LICENSE).
