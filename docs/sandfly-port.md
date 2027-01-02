# SandFly free feature port

Your Reader keeps its own code base. Features from the public SandFly screen reader are ported here in stages. The paid SandFly Pro features are not part of this port. Your Reader's JavaScript scripts stay and keep working. SandFly's Lua scripts are added next to them.

Reference: https://github.com/aaron-gh/SandFly (`master`) and its user guide in `docs/user-guide/en`.

## Rules for each stage

1. Port one feature group at a time.
2. Keep existing JavaScript scripts and the `backtalk` API unchanged.
3. Build `:assemblePhoneDebug`.
4. Install on the test phone and check the group.
5. Commit and push to `Wasilewsk/your-reader` `main`.

## Stages

### 1. Scripts (first part added)

- Keep QuickJS `.js` scripts and `backtalk` API.
- Add Lua 5.4 engine with LuaJava next to QuickJS.
- Add Lua manifest reader and `.lua` script files.
- Add `sf` API on Lua, mapped to Your Reader's script host.
- Add `github.com/aaron-gh/sandfly-scripts` as a default script source.
- Add script builder, script directory, signing, files and shared files as far as they are free features.
- Test with official SandFly scripts: keyhub-keys, dialect-keypad, keyboard-voice-gesture, google-messages-actions, openbubbles-messages, whatsapp-messages, youtube-actions.

### 2. Gestures, touch, navigation and commands

- Extra gestures: rotor, edge and scrub, corners, tap-then-swipe, holds, two-finger angle, multi-part and two-stroke swipes, swipe-and-hold, pinch and spread, four-finger half-screen taps, two-finger double-tap top and bottom, triple and quadruple taps, back tap, shake.
- Gesture profiles per app, gesture layouts, customization.
- Touch: lift to activate, tap to activate, swipe on item, screen grid, lock touch, tap to move focus, explore by touch command, stuck touch exploration fixes.
- Navigation: wrap around, focus in new windows, sentences control, vertical navigation, place markers, container navigation, reading order and list fixes.
- Commands, menus, circular menu, reading controls, voice commands and macros.

### 3. Speech and sound (partly done)

- Speed improvements and low-latency audio settings.
- Speech dictionary and symbol dictionary.
- Speech history.
- Speech profiles, speech rate and pitch changes, effects, pronunciation, voice commands.
- Verbosity, sounds, vibration, audio output and notifications sounds.

### 4. Notifications

- Notification rules, replacement text, notification list, quick settings, notification overview, copy and history.
- Notification dots and counts where they differ from Your Reader.

### 5. Typing, keyboards and braille

- Typing options, dictation (Whisper/Parakeet/GigaAM as free features), handwriting, on-screen keyboard support.
- Physical keyboards, keymaps for NVDA, JAWS and Orca, keyboard input and key pass-through.
- Braille display support, braille keyboard, braille dictionary, braille display API.

### 6. Web, display and system

- Web reading improvements.
- Display and touch tools.
- Pause and turn off options.
- Volume keys and sensors.
- NVDA Remote.
- Updates and help screens.

### 7. Voice, AI and translation

- Descriptions using the user's own API key or a local model. No paid SandFly service.
- Translation with the user's own key or model.
- Rich item files and shared files that these features use.

### 8. Settings, profiles and backup

- Settings search.
- Profiles and backup/restore.
- Tour, tutorial, and feature settings pages from SandFly that are free.

## Current status

- Added: SandFly sound themes source (`github.com/aaron-gh/sandfly-themes`).
- Added: speech dictionary in Text-to-speech settings (whole word, any text, regular expression, on/off), with app-specific and speech-engine-specific entries and SandFly precedence.
- Added: Lua 5.4 script support with LuaJava next to QuickJS: `.lua` files and zips with `main.lua`, Lua manifest reader, SandFly `prelude.lua` with `sf` API on Your Reader's script host, and `github.com/aaron-gh/sandfly-scripts` as a default source. Tested on the phone with a Lua script; dialect-keypad and google-messages-actions install from their manifests.
- Added: Speech history (in memory, newest first, paused on its screen, not recorded on password fields, copy and clear) in Text-to-speech settings.
- Added: Symbol dictionary (plain-text symbol and symbol sequence entries, in order, app-specific, applied after the speech dictionary and engine entries) in Text-to-speech settings.
- Added: AI service list with the user's own API key for Gemini, Claude, OpenAI, Mistral, Groq, OpenRouter, Ollama, Qwen, Zhipu, Baichuan, DeepSeek, Kimi, Hunyuan, SiliconFlow and another OpenAI-compatible service. Each keeps its own key and model. No SandFly Pro service is present.
- Added: Translation settings and the Translate last spoken phrase command. It supports on-device ML Kit translation, the active AI service with your own API key, DeepL and LibreTranslate. Choose source and target languages, say the source language, copy the translation and use the target language voice.
- Added: Settings search field on every settings screen, with a toolbar Search settings action. It filters the current screen by title, summary and key, and announces the number found.
- Added: Clipboard history (in-app, persistent, newest first, deduplicated, configurable limit). Your Reader's own copy actions are recorded; the screen can save the current clipboard, copy an entry, delete one or clear history. It does not record copies in other apps without Shizuku.
- Added: Macros in Controls settings. A macro is a named list of steps: wait, tap item by text, type text, open app, system command, speak, copy text, vibrate or show message. You can add, rename, delete, reorder and run macros. The Run macro command works from gestures, keyboard shortcuts and the Your Reader menu, and opens a picker. SandFly macro recording, conditions, loops, folders and item files are not ported yet.
- Added: Mobile Manager UI themes (Windows Phone, One UI and Ubuntu Touch app switcher and power menu screens), with an optional Accessibility service for the Recents button and Shizuku for recent tasks and shell actions. The power menu is a custom screen, not a SystemUI replacement. Its Restart and Power off actions need two confirmations and must be tested only in an emulator.
- Added: Mobile Manager UI sound themes (Windows Phone 8.1, Windows 10 Mobile, Ubuntu Touch) played by an Accessibility service, plus bundled Windows Phone 8.1 and Windows 10 Mobile sounds with ringtone preview, generated vibration patterns when metadata is missing, and Set as ringtone/notification/alarm.
- Partly done: full SandFly script compatibility. Official scripts that use list `inside` queries, `sf.keys.passAll`, and some host APIs still fail to parse or run.
- Not done yet: the remaining free SandFly features in stages 1-8 below. The open-source SandFly code excludes the paid SandFly Pro module; writing this app from scratch cannot use that module.
