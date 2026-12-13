**Status**: 🟡 MVP | **Mode**: 🤖 Claude Code | **Updated**: 2026-12-13

# Metronome Presets, an Android companion for the Garmin metronome

An Android app to edit, save and send metronome presets to the [Garmin metronome watch app](../metronome/README.md), and to start or stop it from the phone. The phone never ticks. The watch does all the beeping and vibrating, and it stays a complete app on its own: nothing here is needed to use it.

**Project page: <https://k1monfared.com/garmin_apps/>**

## What it does

- **Editor:** tempo (2 to 500 BPM) with a slider and fine buttons, beats per bar (1 to 16), a circle for each beat to set accent, normal or silent, the sound (beep, vibrate or both), the two beeps, the vibration strength and the tempo step of the watch buttons.
- **Presets:** save the editor as a named preset, load it again, rename, delete.
- **Send to watch:** pushes the current editor or any saved preset to the watch. The watch applies it, saves it as its own settings and keeps ticking if it was running.
- **Start and Stop:** starts or stops the beat on the watch. If the watch app is not open, the phone asks the watch to open it and tries once more.
- **Status line:** shows whether Garmin Connect is available, whether a watch is connected, whether the metronome is installed on it, and whether it is running.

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

The name stays on the phone. The watch checks every field and ignores a whole preset if anything is wrong, so a bad message can never change its settings.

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

- Android only, one watch at a time (the first connected one).
- Messages are not synchronised to the beat, a preset takes effect when it arrives.
- The watch app must be open or launchable. Some watches ask you to confirm opening an app from the phone.
- The watch cannot tell the phone when its app closes, so the status can say "running" a little after the app was closed on the watch.
- The preset list lives on the phone only.

## Decisions

Every choice and the reason for it is in [`decisions.log`](decisions.log), with notes on how to change it.

## Try it on your watch

This has not been run against a real watch yet. To check it:

1. Sideload the metronome `.prg` for your model from the project page, and open it on the watch.
2. Install the debug APK, open the app. The status line should say "Connected to" and your watch name.
3. Press **Send to watch** with a new tempo. The watch screen should change to it.
4. Press **Start**. The watch should tick and the status line should say the watch is running. Press **Stop**.
5. Close the metronome on the watch and press **Send to watch** again. The phone should ask the watch to open the app and then deliver the preset.

Please report what happens at each step.

## Tested on

- **Unit tests:** 53 tests on the phone side (presets, storage, message parsing, view model, labels) and 88 on the watch side, all 134 watch models. All pass.
- **Android emulator (Android 15, 1080 by 2400):** the screens in light and dark, font scale 1.6, saving and listing a preset, the status line and the refusal to send when Garmin Connect is missing.
- **Connect IQ simulator:** the new watch app starts and shows its normal screen, with the message receiver registered.
- **Not tested:** a real phone with Garmin Connect, a real watch, remote launch of the watch app, the tethered debug mode.
