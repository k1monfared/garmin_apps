**Status**: 🟡 MVP | **Mode**: 🤖 Claude Code | **Updated**: 2026-12-13

# Metronome Presets, an Android companion for the Garmin metronome

A metronome for Android that works on its own, and that can also send presets to the [Garmin metronome watch app](../metronome/README.md) and start or stop it, on one watch or several. The watch app stays a complete app on its own, and so does this one.

**Project page: <https://k1monfared.com/garmin_apps/>**

## What it does

- **Metronome tab:** tempo (2 to 500 BPM) with a slider and fine buttons, beats per bar (1 to 16), a circle for each beat to set accent, normal or silent, and how the phone sounds: beep, vibrate or both, the two beeps, the vibration strength. A ring follows the beat while it plays.
- **Start:** a tap starts the metronome on the phone and the button becomes Stop. It keeps playing with the screen off and the app in the background, with a notification that has a Stop button. **Hold Start** to choose phone only, watch only, or phone and watch together.
- **Watch tab:** your paired watches, the sound on the watch (it can differ from the phone, for example the phone beeps and the watch vibrates), the tempo step of the watch buttons, and **Send to watch**. The same send button, with a watch logo, is in the bottom bar.
- **Several watches:** with one watch there is nothing to choose, it gets everything. With more, tick the ones to use or press All watches. The choice is remembered.
- **Presets:** save everything as a named preset, load it again, send it to the watches, rename, delete.

## How a preset travels

A preset is plain data with one set of rules, checked on both sides. The phone sends one flat dictionary through Garmin Connect Mobile and the Connect IQ Mobile SDK:

| Key | Meaning |
|-----|---------|
| `m` | Message code: 1 preset, 2 start, 3 stop, 4 state (watch to phone) |
| `version` | 1 |
| `bpm` | 2 to 500 |
| `beats` | 1 to 16 |
| `pattern` | One number per beat, 2 accent, 1 normal, 0 silent, length equals `beats` |
| `feedback` | 0 beep, 1 vibrate, 2 both |
| `primaryTone`, `secondaryTone` | 0 to 3: Beep, Start, Stop, Interval |
| `vibration` | 25, 50, 75 or 100 |
| `step` | 1, 2, 5, 10 or 20 |

The name and the phone sound stay on the phone, the watch gets the watch sound. The watch checks every field and ignores a whole preset if anything is wrong, so a bad message can never change its settings.

## Install

1. Install Garmin Connect on the phone and pair your watch.
2. Put the metronome on the watch, see the [project page](https://k1monfared.com/garmin_apps/). The watch needs the build from this version or later, which can receive messages.
3. Build and install this app, see below. It is not on the Play Store.

## Build

You need a JDK 21 (with `javac`) and the Android SDK. From this folder:

```bash
./gradlew test            # unit tests
./gradlew assembleDebug   # app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Set the SDK path in `local.properties` (`sdk.dir=...`, git ignored) and, if the system Java has no compiler, `org.gradle.java.home` in `~/.gradle/gradle.properties`.

### Trying it without a watch

A debug build can talk to the Connect IQ simulator instead of Garmin Connect Mobile:

```bash
./gradlew assembleDebug -Ptethered=true
adb forward tcp:7381 tcp:7381
```

Start the simulator with the metronome loaded, then use the simulator's menu to connect to the phone app.

## Limits

- Android only.
- Phone and watch together are started one after the other over Bluetooth, so they are close but not beat synchronised. A preset takes effect on the watch when it arrives.
- The watch app must be open or launchable. Some watches ask you to confirm opening an app from the phone.
- The watch cannot tell the phone when its app closes, so the status can say "running" a little after the app was closed on the watch.
- The preset list lives on the phone only.
- The phone plays over other audio and does not ask for audio focus.

## Decisions

Every choice and the reason for it is in [`decisions.log`](decisions.log), with notes on how to change it.

## Try it on your watch

This has not been run against a real watch yet. To check it:

1. Sideload the metronome `.prg` for your model from the project page, and open it on the watch.
2. Install the debug APK, open the app and look at the Watch tab. It should say "Connected to" and your watch name.
3. Press **Send to watch** with a new tempo. The watch screen should change to it.
4. Hold **Start** and choose **Watch only**. The watch should tick. Press **Stop**.
5. Hold **Start** and choose **Phone and watch together**, then Stop.
6. Close the metronome on the watch and press **Send to watch** again. The phone should ask the watch to open the app and then deliver the preset.

If you have two watches, tick one, then both, and repeat steps 3 to 5. Please report what happens at each step.

## Tested on

- **Unit tests:** 86 on the phone side (presets and storage, tick timing and click synthesis, message parsing, watch selection, view model, labels) and 88 on the watch side, all 134 watch models. All pass.
- **Android emulator (Android 15, 1080 by 2400):** the three tabs, saving a preset, starting the metronome (the audio stream and the foreground service were running, the beat ring moved), the long press menu with the watch options disabled when Garmin Connect is missing.
- **Connect IQ simulator:** the new watch app starts and shows its normal screen, with the message receiver registered.
- **Not tested:** the sound by ear (the emulator has no speaker here), a real phone with Garmin Connect, a real watch, more than one watch, remote launch of the watch app, the tethered debug mode, how closely phone and watch line up when started together.
