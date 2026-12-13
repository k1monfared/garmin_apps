**Status**: 🟡 MVP | **Mode**: 🤖 Claude Code | **Updated**: 2026-12-13

# Metronome for Garmin watches

**Project page, usage guide and downloads: <https://k1monfared.com/garmin_apps/>**

A musical metronome for 134 Garmin watches, touch and button models. Set a tempo and the number of beats in the bar, choose how each beat sounds, and the watch ticks with a beep, a vibration, or both.

<p align="center">
  <img src="../docs/images/screen-dots.png" width="230" alt="Eight beats with one off" />
  <img src="../docs/images/screen-running.png" width="230" alt="Running, with a ring on the current beat" />
  <img src="../docs/images/screen-two-rows.png" width="230" alt="Fourteen beats in two rows" />
</p>

## Install

The quickest way is the project page, which has a download for each model and step by step install instructions:
<https://k1monfared.com/garmin_apps/>

In short: download the `.prg` for your watch, connect it to a computer over USB, and copy the file into `GARMIN/Apps/` on the watch. The app is sideloaded and is not in the Connect IQ Store.

Every model needs its own file. The project page lists them in folds by Garmin series, then model. The five fenix 8 files are in [`../docs/downloads/`](../docs/downloads/) and the rest are attached to the GitHub release `metronome-v1`. [`../docs/models.json`](../docs/models.json) is the list the page is generated from, and `../docs/build_downloads.py` regenerates the folds.

## What it does

- **Beats per bar:** 1 to 16. Tap the left half of the beat count to lower it and the right half to raise it.
- **Tempo:** 2 to 500 BPM. Drag down to raise the tempo and drag up to lower it. A flick keeps coasting and slows to a stop. The UP and DOWN buttons change it by a step you choose.
- **Dots:** one per beat, large enough for a fingertip. Tap a dot to cycle it between primary (filled orange), secondary (half filled) and off (empty outline). A ring marks the beat that just played.
- **Layout:** the dots are split into two even groups with a small gap, so 6 is 3 + 3 and 8 is 4 + 4. More than 8 beats wrap into two even rows.
- **Feedback:** beep, vibrate, or both. Primary and secondary beats can use different tones, and the secondary vibration is half the strength of the primary.
- **Memory:** each beat count remembers its own pattern, and all settings are saved on the watch.

## Controls

One build covers both kinds of watch. It checks at runtime whether the watch has a touch screen.

### Touch watches

| Action | Result |
|--------|--------|
| Tap anywhere else, or press START | Start and stop |
| Tap a dot | Cycle primary, secondary, off |
| Tap the left or right half of the beat count | Fewer or more beats |
| Drag down or up | Raise or lower the tempo |
| UP and DOWN buttons | Tempo by the step setting |
| Tap the menu icon, or hold UP, or press the menu button | Open Settings |
| BACK | Exit the app, which stops the beat |

### Watches without a touch screen

UP and DOWN move a focus box between the items on screen: beats, tempo, settings icon, the dots, and a Start label at the bottom. START enters the focused item, and then UP and DOWN change it. Inside the dots, each dot is focusable and START cycles it. BACK steps out one level. While the metronome runs, UP and DOWN only change the tempo (UP faster) and START stops it.

## Phone companion

An optional Android app, [`../android/`](../android/README.md), sends presets to the watch and starts or stops it from the phone. The watch checks every preset it receives and ignores anything invalid. Without the phone app nothing changes: the watch app is complete on its own.

## Settings

| Setting | Choices |
|---------|---------|
| Feedback | Beep, Vibrate, Both |
| Primary beep | Beep, Start, Stop, Interval (default Beep) |
| Secondary beep | Beep, Start, Stop, Interval (default Interval) |
| Vibration strength | 25, 50, 75, 100 percent (default 100) |
| Tempo step | 1, 2, 5, 10, 20 BPM for the UP and DOWN buttons |

Tap an item to step through its values.

## Good to know

- The beeps are the watch's own built in tones. Connect IQ gives apps no volume control, so the loudness follows the watch volume.
- App tones need the watch's Sounds setting to be on. The app cannot make sound while the watch sounds are off.
- The beat keeps running while Settings is open in the simulator. This has not been checked on a real watch.
- A Connect IQ app cannot keep ticking in the background, so leaving the app stops the beat.
- Custom pitch and length tones were silent on the fenix 8 Solar 51mm, so only the built in tones are offered.

## Tested on

Tested on a real fenix 8 Solar 51mm (280 by 280 touch screen), with an earlier build that had touch controls only. The files now offered add receiving presets from the phone. All 134 models build and pass the 88 unit tests in the Garmin simulator. The button controls have not been seen on a real watch, and the button screens have not been checked by eye. Sound and vibration timing has been checked by ear on one watch only. The original Instinct and Instinct Solar are not in the Connect IQ SDK, so they are not supported.

## Build from source

You need the [Connect IQ SDK](https://developer.garmin.com/connect-iq/sdk/) and a developer key. From this folder:

```
monkeyc -f monkey.jungle -o bin/metronome.prg -y developer_key.der -d fenix8solar51mm
```

Run the unit tests (50) in the simulator:

```
monkeyc -f monkey.jungle -o bin/test.prg -y developer_key.der -d fenix8solar51mm -t
monkeydo bin/test.prg fenix8solar51mm -t
```

Run the app in the simulator:

```
monkeydo bin/metronome.prg fenix8solar51mm
```

Supported devices are listed in `manifest.xml`.

## Project layout

| Path | Contents |
|------|----------|
| `source/Bar.mc` | Beat count, pattern and sound rules, with tests |
| `source/DragDial.mc` | Weighted tempo dial, with tests |
| `source/Layout.mc` | Screen geometry and tap targets, with tests |
| `source/Metronome.mc` | Engine, timer and storage |
| `source/MetronomeView.mc` | Drawing |
| `source/MetronomeDelegate.mc` | Touch, button and Settings input |
| `resources/jsonData/config.json` | Defaults, limits and drag tuning |
| `resources/strings/strings.xml` | Text shown in the app |
| `docs/` | Design notes and the launcher icon script |
| `readme.log` | Detailed project notes in loglog format |

## License

GNU General Public License, version 3. See [`../LICENSE`](../LICENSE).

Garmin, fenix and Connect IQ are trademarks of Garmin Ltd. This project is not affiliated with or endorsed by Garmin.
