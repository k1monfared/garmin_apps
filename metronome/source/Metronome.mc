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
const FEEDBACK_NONE = 3;

class Metronome {
    var config;
    var bpm;
    var numerator;
    var pattern;
    var step;
    var feedback;
    var vibration;
    var primaryTone;
    var secondaryTone;
    // Under water the touch screen reads droplets as taps, so it is ignored and the buttons do everything.
    var water = false;
    var running = false;
    var beat = -1;
    // Button only watches: which item has the focus and what the buttons do to it.
    var nav;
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
        water = load("water", false) == true;
        vibration = load("vibration", section("vibration")["default"]);
        primaryTone = Bar.safeToneIndex(load("tonePrimary", null), section("primaryTone")["default"]);
        secondaryTone = Bar.safeToneIndex(load("toneSecondary", null), section("secondaryTone")["default"]);
        var stored = Application.Storage.getValue(Bar.storageKey(numerator));
        pattern = Bar.isValid(stored, numerator) ? stored : Bar.defaultPattern(numerator);
        _timer = new Timer.Timer();
        nav = new Nav(self);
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
        Application.Storage.setValue("water", water);
        Application.Storage.setValue("vibration", vibration);
        Application.Storage.setValue("tonePrimary", primaryTone);
        Application.Storage.setValue("toneSecondary", secondaryTone);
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
        // Tell the phone. Not done in start and stop, the app calls stop while it shuts down.
        Phone.sendState(self);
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

    function cyclePrimaryTone() {
        primaryTone = (primaryTone + 1) % Bar.toneCount();
        save();
    }

    function cycleSecondaryTone() {
        secondaryTone = (secondaryTone + 1) % Bar.toneCount();
        save();
    }

    function cycleVibration() {
        vibration = cycle(vibration, section("vibration")["options"]);
        save();
    }

    // True when taps and drags are used: a touch screen that is not in water mode.
    function usesTouch() as Boolean {
        return System.getDeviceSettings().isTouchScreen && !water;
    }

    function toggleWater() as Void {
        water = !water;
        nav.mode = NAV_MOVE;
        nav.focus = NAV_START;
        save();
    }

    function cycleFeedback() {
        feedback = (feedback + 1) % 4;
        save();
    }

    // Take a preset sent from the phone. Anything invalid changes nothing and returns false.
    // A running beat keeps going on the new tempo, the next tick starts the new bar.
    function applyPreset(d) as Boolean {
        if (!Preset.isValid(d, config)) { return false; }
        bpm = d["bpm"];
        numerator = d["beats"];
        pattern = (d["pattern"] as Array).slice(null, null);
        feedback = d["feedback"];
        primaryTone = d["primaryTone"];
        secondaryTone = d["secondaryTone"];
        vibration = d["vibration"];
        step = d["step"];
        beat = -1;
        // The button focus could now point past the last dot.
        if (nav.mode == NAV_INSIDE) { nav.mode = NAV_MOVE; }
        nav.cursor = 0;
        save();
        if (running) { resync(); }
        WatchUi.requestUpdate();
        return true;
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
        if ((feedback == FEEDBACK_BEEP || feedback == FEEDBACK_BOTH) && Attention has :playTone) {
            // A tone built into the watch, one for the primary beat and one for the secondary beat.
            Attention.playTone(Bar.toneAt(state == 2 ? primaryTone : secondaryTone));
        }
        if ((feedback == FEEDBACK_VIBRATE || feedback == FEEDBACK_BOTH) && Attention has :vibrate) {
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
function testBeepDefaultsAreBeepAndInterval(logger as Logger) as Boolean {
    var m = new Metronome();
    return m.section("primaryTone")["default"] == 0 && m.section("secondaryTone")["default"] == 3
        && Bar.toneAt(0) == Attention.TONE_LOUD_BEEP && Bar.toneAt(3) == Attention.TONE_INTERVAL_ALERT;
}


(:test)
function testApplyChangesSettings(logger as Logger) as Boolean {
    var m = new Metronome();
    var ok = m.applyPreset(goodPreset());
    var all = m.bpm == 120 && m.numerator == 3 && arraysEqual(m.pattern, [2, 0, 1])
        && m.feedback == 1 && m.primaryTone == 2 && m.secondaryTone == 1
        && m.vibration == 50 && m.step == 5;
    Application.Storage.clearValues();
    return ok && all;
}

(:test)
function testApplyInvalidKeepsSettings(logger as Logger) as Boolean {
    var m = new Metronome();
    var bpm = m.bpm;
    var d = goodPreset();
    d["bpm"] = 501;
    var ok = m.applyPreset(d);
    var same = m.bpm == bpm && m.numerator == 4;
    Application.Storage.clearValues();
    return !ok && same;
}

(:test)
function testApplyWhileRunningWithFewerBeatsDoesNotCrash(logger as Logger) as Boolean {
    var m = new Metronome();
    var rec = new TickRecorder();
    m.sink = rec.method(:play);
    m.numerator = 8;
    m.pattern = [2, 1, 1, 1, 1, 1, 1, 1];
    m.running = true;
    m.beat = 7;
    var ok = m.applyPreset(goodPreset());
    // stop() also cancels the timer that applyPreset restarted
    m.stop();
    m.beat = 0;
    m.onTick();
    m.onTick();
    var beatOk = m.beat >= 0 && m.beat <= 2;
    Application.Storage.clearValues();
    return ok && beatOk && rec.states.size() == 2;
}

(:test)
function testApplyDoesNotShareTheMessageArray(logger as Logger) as Boolean {
    var m = new Metronome();
    var d = goodPreset();
    m.applyPreset(d);
    m.cycleDot(0);
    var untouched = d["pattern"][0] == 2;
    Application.Storage.clearValues();
    return untouched;
}

(:test)
function testFeedbackCyclesThroughSilent(logger as Logger) as Boolean {
    var m = new Metronome();
    m.feedback = 0;
    m.cycleFeedback();
    var a = m.feedback;
    m.cycleFeedback();
    var b = m.feedback;
    m.cycleFeedback();
    var c = m.feedback;
    m.cycleFeedback();
    var d = m.feedback;
    Application.Storage.clearValues();
    return a == 1 && b == 2 && c == 3 && d == 0;
}

(:test)
function testWaterModeTurnsTouchOff(logger as Logger) as Boolean {
    var m = new Metronome();
    m.water = false;
    m.toggleWater();
    var on = m.water && !m.usesTouch();
    m.toggleWater();
    var off = !m.water;
    Application.Storage.clearValues();
    return on && off;
}
