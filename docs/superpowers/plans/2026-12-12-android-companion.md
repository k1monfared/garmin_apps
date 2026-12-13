# Android Companion Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** An Android app that edits, saves and sends metronome presets to the Garmin watch app, and starts and stops it, with the watch app staying fully standalone.

**Architecture:** A `Preset` is plain data with one validation rule set, mirrored in Kotlin and Monkey C and sent as a flat dictionary. The phone owns the preset list and the UI. The watch gains a message receiver that applies a valid preset or starts or stops the existing engine, and reports its running state back. Nothing else on the watch changes.

**Tech Stack:** Kotlin, Jetpack Compose with Material 3, one Activity with a `ViewModel`, JUnit for JVM tests, Gradle wrapper, Connect IQ Mobile SDK for Android (`com.garmin.connectiq:ciq-companion-app-sdk`, 2.4.0 was listed on Maven Central, confirm the newest). Watch side is Monkey C with `(:test)` functions.

**Spec:** `docs/superpowers/specs/2026-12-10-android-companion-design.log`

## Global Constraints

- Watch app UUID stays `0ea64bf8dddf4441a98619fc4b2c3c57`. Do not change the manifest id or products.
- The phone never makes sound or vibration.
- No change to watch screens, drawing or the beat engine timing. Watch changes are limited to a message receiver, `Metronome.applyPreset`, a state sender and the `Communications` permission.
- Preset limits and defaults equal `metronome/resources/jsonData/config.json`: bpm 2 to 500 default 100, beats 1 to 16 default 4, step one of 1, 2, 5, 10, 20 default 1, feedback 0 beep, 1 vibrate, 2 both, default 2, tone indexes 0 to 3 (Beep, Start, Stop, Interval) with primary default 0 and secondary default 3, vibration one of 25, 50, 75, 100 default 100. Pattern values 0 off, 1 secondary, 2 primary, length equals beats, default first beat 2 and the rest 1.
- Wire version is 1. The preset name is never sent.
- A message is a flat dictionary. Key `m` is the message code: 1 preset, 2 start, 3 stop, 4 state (watch to phone).
- The watch rejects an unknown version or any bad value and keeps its current settings.
- Android code lives in `android/`, package `com.k1monfared.metronome`. No iOS, no sound, no preset list on the watch, no Store release.
- No emojis in UI. Use text labels and Material icons.
- Tests must pass before every commit. Commit messages end with the attribution lines from the session reminder.
- Watch commands run from `metronome/` with the SDK `bin` on PATH and key `~/.Garmin/keys/developer_key.der`. Watch tests: `monkeyc -f monkey.jungle -o bin/test.prg -y ~/.Garmin/keys/developer_key.der -d fenix8solar51mm -t` then `monkeydo bin/test.prg fenix8solar51mm -t` with the simulator running.

## Review Focus

1. A preset whose pattern length differs from beats, or with an out of range value: rejected on both phone and watch, the watch keeps its settings (Tasks 2, 4, 5).
2. Sending while the watch app is not running: the phone shows a clear failure, tries a remote launch and one retry (Task 6).
3. A preset applied while the watch is running, with fewer beats than the current beat index: no crash, keeps ticking on the new tempo (Task 4).
4. Garmin Connect Mobile missing, Bluetooth off or no watch paired: the app shows that status and does not crash (Tasks 6, 8).
5. Blank preset name, a duplicate name and an unknown message code: blank refused, duplicate replaces the saved one, unknown code ignored on the watch (Tasks 3, 5).

---

### Task 1: Android project scaffold

**Files:**
- Create: `android/` Gradle project (`settings.gradle.kts`, `build.gradle.kts`, `app/build.gradle.kts`, `gradle/libs.versions.toml`, wrapper files, `app/src/main/AndroidManifest.xml`, `MainActivity.kt`, `.gitignore` entries for `android/build`, `android/.gradle`, `local.properties`)

**Interfaces:**
- Produces: a building app with `MainActivity` showing a placeholder Material 3 screen, the Mobile SDK dependency resolved, and `./gradlew test` and `./gradlew assembleDebug` working from `android/`.

- [ ] **Step 1:** Download a current Gradle binary distribution into the scratchpad directory (not the repo), run it once to generate the wrapper inside `android/`, then use only `./gradlew` from then on. Pin the latest stable Android Gradle Plugin and Kotlin that support `compileSdk 36` on JDK 21. Use `minSdk 26`, `targetSdk 36`. Set `ANDROID_HOME` to `~/Android/Sdk` in `local.properties` (git ignored).
- [ ] **Step 2:** Add dependencies: Compose BOM with Material 3, `androidx.lifecycle:lifecycle-viewmodel-compose`, `org.json` is built in, `com.garmin.connectiq:ciq-companion-app-sdk` (read its README at https://github.com/garmin/connectiq-android-sdk for the exact artifact type), JUnit 4 for tests.
- [ ] **Step 3:** Add the manifest `<queries>` entry for package `com.garmin.android.apps.connectmobile` so Android 11 and later can see Garmin Connect Mobile.
- [ ] **Step 4:** Write a trivial test `ScaffoldTest.sanity` asserting `1 + 1 == 2`. Run `cd android && ./gradlew test assembleDebug`. Expected: BUILD SUCCESSFUL.
- [ ] **Step 5:** Commit `android: scaffold Compose project`.

### Task 2: Preset model, validation and wire form

**Files:**
- Create: `android/app/src/main/java/com/k1monfared/metronome/Preset.kt`
- Test: `android/app/src/test/java/com/k1monfared/metronome/PresetTest.kt`

**Interfaces:**
- Produces:
  - `object Limits` with `BPM_MIN=2`, `BPM_MAX=500`, `BEATS_MIN=1`, `BEATS_MAX=16`, `STEPS=listOf(1,2,5,10,20)`, `VIBRATIONS=listOf(25,50,75,100)`, `TONES=listOf("Beep","Start","Stop","Interval")`, `FEEDBACKS=listOf("Beep","Vibrate","Both")`.
  - `data class Preset(val name: String, val bpm: Int, val beats: Int, val pattern: List<Int>, val feedback: Int, val primaryTone: Int, val secondaryTone: Int, val vibration: Int, val step: Int)` with `companion fun default(): Preset`.
  - `fun Preset.isValid(): Boolean`
  - `fun Preset.withBeats(n: Int): Preset` (keeps existing beats, new beats are 1, clamps n to the limits)
  - `fun Preset.withBpm(v: Int): Preset` (clamps)
  - `fun Preset.withBeatCycled(i: Int): Preset` (order primary 2 to secondary 1 to off 0 to primary)
  - `fun Preset.toWire(): Map<String, Any>` (keys `m`=1, `version`=1, `bpm`, `beats`, `pattern` as `List<Int>`, `feedback`, `primaryTone`, `secondaryTone`, `vibration`, `step`, no name)
  - `fun startMessage(): Map<String, Any>` (`m`=2) and `fun stopMessage(): Map<String, Any>` (`m`=3)

- [ ] **Step 1: Write the failing tests** in `PresetTest`: `defaultMatchesWatchConfig` (bpm 100, beats 4, pattern `[2,1,1,1]`, feedback 2, tones 0 and 3, vibration 100, step 1), `validRejectsPatternLengthMismatch`, `validRejectsOutOfRangeBpm` (1 and 501), `validRejectsBadStepVibrationFeedbackTone`, `withBeatsKeepsExistingAndFillsSecondary` (`[2,0,1]` to 5 gives `[2,0,1,1,1]`, to 2 gives `[2,0]`), `withBeatsClamps` (0 gives 1, 17 gives 16), `withBpmClamps`, `beatCycleOrder` (2 to 1 to 0 to 2), `wireHasNoNameAndCodeOne`, `wireIsFlat` (every value is Int or `List<Int>`), `startAndStopCodes`.
- [ ] **Step 2:** Run `cd android && ./gradlew testDebugUnitTest --tests '*PresetTest*'`. Expected: FAIL, unresolved references.
- [ ] **Step 3:** Implement the signatures above in `Preset.kt`. Keep it dependency free.
- [ ] **Step 4:** Run the same command. Expected: PASS.
- [ ] **Step 5:** Commit `android: preset model and wire form`.

### Task 3: Preset storage

**Files:**
- Create: `android/app/src/main/java/com/k1monfared/metronome/PresetStore.kt`
- Test: `android/app/src/test/java/com/k1monfared/metronome/PresetStoreTest.kt`

**Interfaces:**
- Consumes: `Preset`, `isValid()` from Task 2.
- Produces:
  - `interface PresetStore { fun loadAll(): List<Preset>; fun save(preset: Preset): Boolean; fun delete(name: String); fun rename(old: String, new: String): Boolean }`
  - `class FilePresetStore(private val file: java.io.File) : PresetStore` storing the list as JSON with `org.json`. Add `testImplementation("org.json:json:20240303")` so JVM tests can use it.
  - `class MemoryPresetStore : PresetStore` for tests elsewhere.

Rules: `save` returns false for a blank name or an invalid preset. A duplicate name replaces the saved one in place. `rename` returns false for a blank new name or if `new` already exists. `loadAll` skips invalid or unreadable entries and returns an empty list for a missing or corrupt file.

- [ ] **Step 1: Write the failing tests** `saveThenLoadRoundTrips`, `blankNameRefused`, `invalidPresetRefused`, `duplicateNameReplaces` (list size stays 1, new values kept), `deleteRemoves`, `renameRefusesExistingName`, `corruptFileGivesEmptyList`, `invalidEntrySkipped` (use a temp file).
- [ ] **Step 2:** Run `./gradlew testDebugUnitTest --tests '*PresetStoreTest*'`. Expected: FAIL.
- [ ] **Step 3:** Implement. Write to a temp file then rename so a crash cannot leave a half written list.
- [ ] **Step 4:** Run. Expected: PASS.
- [ ] **Step 5:** Commit `android: preset storage`.

### Task 4: Watch applies a preset

**Files:**
- Create: `metronome/source/Preset.mc`
- Modify: `metronome/source/Metronome.mc` (add `applyPreset`)
- Test: tests live in `Preset.mc` and `Metronome.mc` as `(:test)` functions, matching the existing style.

**Interfaces:**
- Produces:
  - `module Preset { function isValid(d as Dictionary?, config as Dictionary) as Boolean }` checks version 1, every field present and a Number, ranges and option lists from `config`, tone indexes `< Bar.toneCount()`, `pattern` an Array of length `beats` via `Bar.isValid`.
  - `Metronome.applyPreset(d as Dictionary?) as Boolean`: returns false and changes nothing when invalid. When valid it sets `bpm, numerator, pattern, feedback, primaryTone, secondaryTone, vibration, step`, sets `beat = -1`, calls `save()`, resyncs the timer when `running`, calls `WatchUi.requestUpdate()`, returns true.

- [ ] **Step 1: Write the failing tests:** `testPresetValidAccepts`, `testPresetRejectsWrongVersion`, `testPresetRejectsPatternLengthMismatch`, `testPresetRejectsOutOfRange` (bpm 1, bpm 501, beats 0, beats 17, step 3, vibration 60, feedback 3, tone 4), `testPresetRejectsMissingField`, `testPresetRejectsNull`, `testApplyChangesSettings` (all eight fields set), `testApplyInvalidKeepsSettings`, `testApplyWhileRunningWithFewerBeatsDoesNotCrash` (running metronome with `beat = 7`, apply a 3 beat preset, call `onTick()` twice with the `sink` test seam, no exception and beats cycle in `0..2`).
- [ ] **Step 2:** Build with the `-t` command from Global Constraints. Expected: build error or FAIL for the new tests.
- [ ] **Step 3:** Implement `Preset.isValid` and `Metronome.applyPreset` as above. Reuse `Bar.isValid` and `section(...)`, do not copy limits.
- [ ] **Step 4:** Run the watch tests. Expected: all existing 50 plus the new ones PASS.
- [ ] **Step 5:** Commit `watch: apply a preset received as data`.

### Task 5: Watch phone messaging

**Files:**
- Create: `metronome/source/Phone.mc`
- Modify: `metronome/manifest.xml` (add `<iq:uses-permission id="Communications"/>` inside `<iq:permissions>`), `metronome/source/MetronomeApp.mc` (register on start), `metronome/source/Metronome.mc` (send state on `start`, `stop`)
- Test: `(:test)` functions in `Phone.mc`

**Interfaces:**
- Consumes: `Metronome.applyPreset`, `Metronome.start`, `Metronome.stop`, `Metronome.running`.
- Produces:
  - `module Phone { function register() as Void; function handle(data as Object?, m as Metronome) as Boolean; function stateMessage(m as Metronome) as Dictionary; function sendState(m as Metronome) as Void }`
  - `handle` returns true when the message was understood. Code 1 applies a preset, 2 starts if not running, 3 stops if running, anything else or a non dictionary returns false and changes nothing. After a handled message it calls `sendState`.
  - `stateMessage` is `{"m" => 4, "running" => 0 or 1, "bpm" => bpm, "beats" => numerator}`.
  - `sendState` transmits only when `System.getDeviceSettings().phoneConnected`, using a small `Communications.ConnectionListener` subclass with empty `onComplete` and `onError`.
  - `register` calls `Communications.registerForPhoneAppMessages(method(:onMessage))` where `onMessage(msg as Communications.PhoneAppMessage)` calls `handle(msg.data, getApp().metronome)`.

- [ ] **Step 1: Write the failing tests:** `testHandleStartStarts`, `testHandleStartWhenRunningIsIgnored`, `testHandleStopStops`, `testHandleUnknownCodeIgnored` (code 99 returns false, settings unchanged), `testHandleNonDictionaryIgnored` (string, null, array), `testHandlePresetApplies`, `testHandleBadPresetKeepsSettings`, `testStateMessageFields`. Use the `sink` seam so no sound plays, and guard `sendState` so tests do not transmit.
- [ ] **Step 2:** Build with `-t`. Expected: FAIL.
- [ ] **Step 3:** Implement. In `Metronome.start` and `Metronome.stop` call `Phone.sendState(self)` after the state changes so watch started sessions also report. Add the manifest permission. Call `Phone.register()` from `MetronomeApp.initialize` after the engine exists.
- [ ] **Step 4:** Run watch tests. Expected: PASS. Then build the normal `.prg` for `fenix8solar51mm` and confirm it builds with no warnings about the new permission.
- [ ] **Step 5:** Commit `watch: receive presets and start or stop from the phone`.

### Task 6: Watch link on the phone

**Files:**
- Create: `android/app/src/main/java/com/k1monfared/metronome/WatchLink.kt`, `GarminWatchLink.kt`, `FakeWatchLink.kt` (test source set)
- Test: `android/app/src/test/java/com/k1monfared/metronome/WatchLinkTest.kt` for the pure parts

**Interfaces:**
- Consumes: wire builders from Task 2.
- Produces:
  - `sealed interface LinkStatus { object Unavailable; object NoWatch; object Searching; data class Ready(val deviceName: String); }` where Unavailable means Garmin Connect Mobile is missing or not initialised.
  - `data class WatchState(val running: Boolean, val bpm: Int, val beats: Int)`
  - `sealed interface SendResult { object Delivered; data class Failed(val reason: String) }`
  - `interface WatchLink { val status: StateFlow<LinkStatus>; val watchState: StateFlow<WatchState?>; fun start(context: Context); suspend fun send(message: Map<String, Any>): SendResult; fun stop() }`
  - `fun parseState(data: List<Any>): WatchState?` (pure, in `WatchLink.kt`)
  - `GarminWatchLink(context)` uses `ConnectIQ.getInstance(context, WIRELESS)`, initialises with `autoUI = false`, takes the first known device with status connected, looks up the app id `0ea64bf8dddf4441a98619fc4b2c3c57`, registers device and app events, and parses `m == 4` messages with `parseState`. `send` calls `sendMessage`. On a failure status it calls `openApplication` once, waits about 2 seconds, retries once, and returns `Failed` with a plain reason (watch not connected, app not installed, watch app did not respond). Verify exact listener and status names against the SDK README before coding.
  - `FakeWatchLink` records sent messages and lets tests set status, state and next result.

- [ ] **Step 1: Write the failing tests** for `parseState`: `parsesRunningState`, `ignoresOtherCodes`, `ignoresMalformedData` (missing keys, strings, empty list).
- [ ] **Step 2:** Run `./gradlew testDebugUnitTest --tests '*WatchLinkTest*'`. Expected: FAIL.
- [ ] **Step 3:** Implement the interfaces, `parseState` and the two links. Unavailable when the SDK reports Garmin Connect Mobile not installed or initialisation fails, NoWatch when there are no known devices, no crashes in either case.
- [ ] **Step 4:** Run the tests and `./gradlew assembleDebug`. Expected: PASS and BUILD SUCCESSFUL.
- [ ] **Step 5:** Commit `android: watch link over the Connect IQ Mobile SDK`.

### Task 7: View model

**Files:**
- Create: `android/app/src/main/java/com/k1monfared/metronome/MainViewModel.kt`
- Test: `android/app/src/test/java/com/k1monfared/metronome/MainViewModelTest.kt`

**Interfaces:**
- Consumes: `Preset` functions, `PresetStore`, `WatchLink`, `SendResult`.
- Produces `class MainViewModel(store: PresetStore, link: WatchLink)` with `StateFlow` fields `current: Preset`, `presets: List<Preset>`, `link: LinkStatus`, `watch: WatchState?`, `message: String?` (last result for a snackbar) and functions `setBpm(Int)`, `setBeats(Int)`, `cycleBeat(Int)`, `setFeedback(Int)`, `setPrimaryTone(Int)`, `setSecondaryTone(Int)`, `setVibration(Int)`, `setStep(Int)`, `saveCurrent(name: String)`, `load(name: String)`, `delete(name: String)`, `rename(old: String, new: String)`, `sendCurrent()`, `sendPreset(name: String)`, `startWatch()`, `stopWatch()`, `consumeMessage()`.

Rules: edits go through the `Preset` helpers so `current` is always valid. `sendCurrent` refuses and sets a message if `current` is invalid or the link is not Ready. A blank save name sets a message and saves nothing. Results of sends set `message` to a plain sentence.

- [ ] **Step 1: Write the failing tests** with `MemoryPresetStore` and `FakeWatchLink` and a test dispatcher: `editsKeepPresetValid` (set beats 3 then bpm 9999 stays within limits and pattern length 3), `saveBlankNameRefused`, `saveThenListedAndLoadable`, `duplicateSaveReplaces`, `sendCurrentSendsWireOnce`, `sendWhileNotReadyDoesNotSendAndSaysWhy`, `sendFailureShowsReason`, `startAndStopSendCodesTwoAndThree`, `watchStateIsExposed`.
- [ ] **Step 2:** Run `./gradlew testDebugUnitTest --tests '*MainViewModelTest*'`. Expected: FAIL.
- [ ] **Step 3:** Implement. The editor draft lives in memory only, so a fresh launch starts at `Preset.default()`.
- [ ] **Step 4:** Run. Expected: PASS.
- [ ] **Step 5:** Commit `android: view model`.

### Task 8: Screens

**Files:**
- Create: `android/app/src/main/java/com/k1monfared/metronome/ui/` with `App.kt` (scaffold with two bottom tabs and a status chip), `EditorScreen.kt`, `PresetsScreen.kt`, `Theme.kt`
- Modify: `MainActivity.kt` to build the real `GarminWatchLink` and `FilePresetStore(filesDir/presets.json)` and host `App`
- Test: `android/app/src/test/java/com/k1monfared/metronome/ui/BeatLabelTest.kt` for any pure text helpers, plus a manual emulator check

**Interfaces:**
- Consumes: `MainViewModel` from Task 7.

Layout, phone oriented and simple: Material 3 with dynamic color, light and dark. A top status chip reads the link state (Garmin Connect not found, No watch found, Connected to NAME) and the watch state (Watch running or Watch stopped) when known.
- **Editor tab:** large tempo number with a slider from 2 to 500 and minus and plus buttons, a beats stepper, a wrapping grid of tappable beat circles (filled primary, half filled secondary, outline off), feedback segmented control, tone dropdowns shown only when feedback includes beep, vibration segmented control shown only when it includes vibrate, tempo step segmented control. A bottom bar has Send to watch, Start, Stop and Save preset (opens a name dialog).
- **Presets tab:** list rows with name and a summary like `120 BPM, 4 beats`, and an overflow menu with Load, Send, Rename, Delete (delete asks to confirm). Empty state text when there are none.
- Snackbar shows `message`. Every control has at least a 48dp touch target and a content description.

- [ ] **Step 1:** Add the pure helper `presetSummary(p: Preset): String` returning `"<bpm> BPM, <beats> beats"` (singular `1 beat`) with tests `summaryPlural` and `summarySingular`. Run `./gradlew testDebugUnitTest --tests '*BeatLabelTest*'`, FAIL, implement, PASS.
- [ ] **Step 2:** Implement the screens and wiring as described.
- [ ] **Step 3:** Run `./gradlew testDebugUnitTest assembleDebug`. Expected: PASS and BUILD SUCCESSFUL.
- [ ] **Step 4:** Start an emulator with the installed system image, install the debug build with `adb install -r`, and check by screenshot: editing, saving, loading, deleting, renaming, the status chip showing the not found states, dark and light, and a large font size. Fix anything cut off or hard to tap.
- [ ] **Step 5:** Commit `android: editor and presets screens`.

### Task 9: End to end, docs and real watch check

**Files:**
- Create: `android/README.md`
- Modify: `metronome/README.md` (link and one paragraph on the companion), `STATUS.log` (loglog, update the date), `readme.log`

- [ ] **Step 1:** Run the Connect IQ simulator with the watch app, run the app on the emulator or a phone with the SDK in tethered mode (Mobile SDK `TETHERED` type, ADB port forward 7381, per the SDK README), send a preset, start and stop. Record what worked and what did not in `android/README.md` under Tested on. Switch `GarminWatchLink` between `WIRELESS` and `TETHERED` with a single `BuildConfig` flag for debug builds only.
- [ ] **Step 2:** On the real fenix 8 Solar 51mm with the phone and Garmin Connect Mobile: sideload the new watch `.prg` from `metronome/bin` (copy to `GARMIN/Apps/`), open the app on the watch, send a preset, then start and stop from the phone, then close the watch app and send again to check the remote launch. Write the actual result, including any failure, in the README.
- [ ] **Step 3:** Write `android/README.md` (what it does, build, install the debug APK, how presets travel, limits: watch app must be open or launchable, messages are not beat synchronised). Update the `metronome/README.md`, `STATUS.log` and run `/home/k1/public/update_project_status.sh`.
- [ ] **Step 4:** Rebuild the downloadable `.prg` files in `docs/downloads/` for the five models only if the real watch check passed, otherwise leave them and say so.
- [ ] **Step 5:** Run both test suites. Expected: all PASS. Commit `docs: Android companion readme and status`.

## Self-review notes

- Spec coverage: preset abstraction (Tasks 2, 4), storage, editor, send, start and stop, state reporting (Tasks 3, 5, 6, 7, 8), watch changes (Tasks 4, 5), testing (every task, Task 9), open items (Task 9 steps 1 and 2, SDK source settled as Maven Central in Task 1).
- Names used across tasks: `Preset`, `Limits`, `toWire`, `startMessage`, `stopMessage`, `WatchLink`, `LinkStatus`, `WatchState`, `SendResult`, `PresetStore`, `MemoryPresetStore`, `FakeWatchLink`, `MainViewModel`, `Phone.handle`, `Phone.stateMessage`, `Metronome.applyPreset`. All are defined before use.
