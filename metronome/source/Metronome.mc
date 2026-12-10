import Toybox.Application;
import Toybox.Attention;
import Toybox.Lang;
import Toybox.System;
import Toybox.Test;
import Toybox.Timer;
import Toybox.WatchUi;

// Feedback modes, stored as an index.
const FEEDBACK_BEEP = 0;
const FEEDBACK_VIBRATE = 1;
const FEEDBACK_BOTH = 2;

class Metronome {
    var config;
    var bpm;
    var numerator;
    var pattern;
    var step;
    var feedback;
    var vibration;
    var pitch;
    var softPitch;
    var beepMs;
    var beepSound;
    var running = false;
    var beat = -1;
    // Test seam: when set, ticks go here instead of the speaker and motor.
    var sink = null;
    private var _timer;
    private var _lastTick = 0;

    function initialize() {
        config = WatchUi.loadResource(Rez.JsonData.config) as Dictionary;
        bpm = load("bpm", section("bpm")["default"]);
        numerator = load("numerator", section("numerator")["default"]);
        step = load("step", section("step")["default"]);
        feedback = load("feedback", section("feedback")["default"]);
        vibration = load("vibration", section("vibration")["default"]);
        pitch = load("pitch", section("pitch")["default"]);
        softPitch = load("softPitch", section("softPitch")["default"]);
        beepMs = load("beepMs", section("beepMs")["default"]);
        beepSound = load("beepSound", section("beepSound")["default"]);
        var stored = Application.Storage.getValue(Bar.storageKey(numerator));
        pattern = Bar.isValid(stored, numerator) ? stored : Bar.defaultPattern(numerator);
        _timer = new Timer.Timer();
    }

    // Read one section of config.json, e.g. section("bpm")["min"].
    function section(name as String) as Dictionary {
        return config[name] as Dictionary;
    }

    private function load(key, fallback) {
        var v = Application.Storage.getValue(key);
        return (v == null) ? fallback : v;
    }

    private function save() {
        Application.Storage.setValue("bpm", bpm);
        Application.Storage.setValue("numerator", numerator);
        Application.Storage.setValue("step", step);
        Application.Storage.setValue("feedback", feedback);
        Application.Storage.setValue("vibration", vibration);
        Application.Storage.setValue("pitch", pitch);
        Application.Storage.setValue("softPitch", softPitch);
        Application.Storage.setValue("beepMs", beepMs);
        Application.Storage.setValue("beepSound", beepSound);
        Application.Storage.setValue(Bar.storageKey(numerator), pattern);
    }

    function intervalMs() {
        return Bar.intervalMs(bpm);
    }

    function toggle() {
        if (running) {
            stop();
        } else {
            start();
        }
        WatchUi.requestUpdate();
    }

    function start() {
        running = true;
        beat = -1;
        onTick();
        _timer.start(method(:onTick), intervalMs(), true);
    }

    function stop() {
        _timer.stop();
        running = false;
        beat = -1;
    }

    // Returns false when the limit stopped the full change, so a coast can end there.
    // Drags pass persist false and call persist() once when they end.
    function changeBpm(delta, persist) as Boolean {
        var target = bpm + delta;
        var old = bpm;
        bpm = Bar.clampBpm(target, section("bpm")["min"], section("bpm")["max"]);
        if (bpm == old) { return bpm == target; }
        if (persist) { save(); }
        if (running) { resync(); }
        WatchUi.requestUpdate();
        return bpm == target;
    }

    function persist() {
        save();
    }

    // The tempo changed while running: keep the beat going by timing the next tick
    // from the last one, then return to the steady timer.
    private function resync() {
        _timer.stop();
        var delay = Bar.nextDelay(intervalMs(), System.getTimer() - _lastTick, 50);
        _timer.start(method(:onResync), delay, false);
    }

    function onResync() as Void {
        onTick();
        _timer.start(method(:onTick), intervalMs(), true);
    }

    // Move to the next value in a config option list, wrapping around.
    function cycle(current, options) {
        var i = options.indexOf(current);
        return options[(i + 1) % options.size()];
    }

    // After the signature changes, use the pattern saved for it, else carry the
    // current one over, keeping the beats that still exist.
    private function switchSignature() {
        var stored = Application.Storage.getValue(Bar.storageKey(numerator));
        pattern = Bar.isValid(stored, numerator) ? stored : Bar.resize(pattern, numerator);
        beat = -1;
        save();
        WatchUi.requestUpdate();
    }

    function stepNumerator(delta) {
        var r = section("numerator");
        var next = Bar.stepClamped(numerator, delta, r["min"], r["max"]);
        if (next == numerator) { return; }
        numerator = next;
        switchSignature();
    }

    function cycleDot(index) {
        pattern[index] = Bar.nextState(pattern[index]);
        save();
        WatchUi.requestUpdate();
    }

    function cycleStep() {
        step = cycle(step, section("step")["options"]);
        save();
    }

    function cycleBeepSound() {
        beepSound = cycle(beepSound, section("beepSound")["options"]);
        save();
    }

    function cycleBeepLength() {
        beepMs = cycle(beepMs, section("beepMs")["options"]);
        save();
    }

    function cycleSoftPitch() {
        softPitch = cycle(softPitch, section("softPitch")["options"]);
        save();
    }

    function cyclePitch() {
        pitch = cycle(pitch, section("pitch")["options"]);
        save();
    }

    function cycleVibration() {
        vibration = cycle(vibration, section("vibration")["options"]);
        save();
    }

    function cycleFeedback() {
        feedback = (feedback + 1) % 3;
        save();
    }

    function onTick() as Void {
        _lastTick = System.getTimer();
        beat =(beat + 1) % numerator;
        playFor(pattern[beat]);
        WatchUi.requestUpdate();
    }

    function playFor(state as Number) as Void {
        if (sink != null) {
            sink.invoke(state);
            return;
        }
        var s = Bar.soundFor(state);
        if (s == null) { return; }
        if (feedback != FEEDBACK_VIBRATE && Attention has :playTone) {
            if (beepSound != 0) {
                // A tone built into the watch, chosen in Settings.
                Attention.playTone(Bar.toneFor(beepSound, state));
            } else if (Attention has :ToneProfile) {
                // One clean tone at the pitch for this beat.
                Attention.playTone({:toneProfile => [new Attention.ToneProfile(Bar.freqFor(state, pitch, softPitch), Bar.toneLength(beepMs, intervalMs()))]});
            } else {
                Attention.playTone(s[:tone]);
            }
        }
        if (feedback != FEEDBACK_BEEP && Attention has :vibrate) {
            var ms = s[:ms];
            var max = intervalMs() / 2;
            if (ms > max) { ms = max; }
            Attention.vibrate([new Attention.VibeProfile(Bar.scaledStrength(s[:strength], vibration), ms)]);
        }
    }
}

class TickRecorder {
    var states = [];
    function play(state as Number) as Void { states.add(state); }
}

(:test)
function testOffBeatAdvances(logger as Logger) as Boolean {
    var m = new Metronome();
    m.numerator = 3;
    m.pattern = [2, 0, 1];
    m.beat = -1;
    var rec = new TickRecorder();
    m.sink = rec.method(:play);
    m.onTick();
    m.onTick();
    m.onTick();
    return arraysEqual(rec.states, [2, 0, 1]) && m.beat == 2;
}

(:test)
function testChangeBpmAtLimitChangesNothing(logger as Logger) as Boolean {
    var m = new Metronome();
    m.bpm = 500;
    var applied = m.changeBpm(5, false);
    return !applied && m.bpm == 500;
}

(:test)
function testChangeBpmWithoutPersistDoesNotWrite(logger as Logger) as Boolean {
    var m = new Metronome();
    var old = Application.Storage.getValue("bpm");
    Application.Storage.setValue("bpm", 12345);
    m.bpm = 100;
    m.changeBpm(1, false);
    var untouched = Application.Storage.getValue("bpm") == 12345;
    if (old == null) {
        Application.Storage.deleteValue("bpm");
    } else {
        Application.Storage.setValue("bpm", old);
    }
    return untouched && m.bpm == 101;
}

(:test)
function testStepOptionsOfferOneFiveTen(logger as Logger) as Boolean {
    var m = new Metronome();
    var options = m.section("step")["options"];
    return options.indexOf(1) >= 0 && options.indexOf(5) >= 0 && options.indexOf(10) >= 0;
}

(:test)
function testCycleWrapsAroundOptions(logger as Logger) as Boolean {
    var m = new Metronome();
    return m.cycle(5, [1, 5, 10]) == 10 && m.cycle(10, [1, 5, 10]) == 1 && m.cycle(7, [1, 5, 10]) == 1;
}

(:test)
function testVibrationLevelsOfferQuarterSteps(logger as Logger) as Boolean {
    var m = new Metronome();
    var options = m.section("vibration")["options"];
    return options.size() == 4 && options[0] == 25 && options[3] == 100
        && m.section("vibration")["default"] == 100;
}

(:test)
function testPitchLevelsIncludeTheOldDefault(logger as Logger) as Boolean {
    var m = new Metronome();
    var s = m.section("pitch");
    return s["options"].indexOf(s["default"]) >= 0 && s["default"] == 1500 && s["options"].size() == 6;
}

(:test)
function testSoftPitchModeOffersLowerAndHigher(logger as Logger) as Boolean {
    var m = new Metronome();
    var s = m.section("softPitch");
    return s["default"] == 0 && s["options"].size() == 2;
}

(:test)
function testBeepLengthOptionsAreMeaningful(logger as Logger) as Boolean {
    var m = new Metronome();
    var s = m.section("beepMs");
    var o = s["options"];
    // From a short click to a bit over Garmin's own 250 ms example, default 150.
    return o[0] == 40 && o[o.size() - 1] == 300 && o.size() == 6
        && o.indexOf(s["default"]) >= 0 && s["default"] == 150;
}

(:test)
function testBeepSoundDefaultsToTheAlertThatWasHeard(logger as Logger) as Boolean {
    var m = new Metronome();
    var s = m.section("beepSound");
    return s["default"] == 1 && s["options"].size() == 5;
}
