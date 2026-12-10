import Toybox.Application;
import Toybox.Attention;
import Toybox.Lang;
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
    var denominator;
    var pattern;
    var step;
    var feedback;
    var running = false;
    var beat = -1;
    // Test seam: when set, ticks go here instead of the speaker and motor.
    var sink = null;
    private var _timer;

    function initialize() {
        config = WatchUi.loadResource(Rez.JsonData.config) as Dictionary;
        bpm = load("bpm", section("bpm")["default"]);
        numerator = load("numerator", section("numerator")["default"]);
        denominator = load("denominator", section("denominator")["default"]);
        step = load("step", section("step")["default"]);
        feedback = load("feedback", section("feedback")["default"]);
        var stored = Application.Storage.getValue(Bar.storageKey(numerator, denominator));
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
        Application.Storage.setValue("denominator", denominator);
        Application.Storage.setValue("step", step);
        Application.Storage.setValue("feedback", feedback);
        Application.Storage.setValue(Bar.storageKey(numerator, denominator), pattern);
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
    function changeBpm(delta) as Boolean {
        var target = bpm + delta;
        bpm = Bar.clampBpm(target, section("bpm")["min"], section("bpm")["max"]);
        save();
        if (running) {
            _timer.stop();
            _timer.start(method(:onTick), intervalMs(), true);
        }
        WatchUi.requestUpdate();
        return bpm == target;
    }

    // Move to the next value in a config option list, wrapping around.
    function cycle(current, options) {
        var i = options.indexOf(current);
        return options[(i + 1) % options.size()];
    }

    // After the signature changes, use the pattern saved for it, else carry the
    // current one over, keeping the beats that still exist.
    private function switchSignature() {
        var stored = Application.Storage.getValue(Bar.storageKey(numerator, denominator));
        pattern = Bar.isValid(stored, numerator) ? stored : Bar.resize(pattern, numerator);
        beat = -1;
        save();
        WatchUi.requestUpdate();
    }

    function cycleNumerator() {
        var r = section("numerator");
        numerator = Bar.nextInRange(numerator, r["min"], r["max"]);
        switchSignature();
    }

    function cycleDenominator() {
        denominator = cycle(denominator, section("denominator")["options"]);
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

    function cycleFeedback() {
        feedback = (feedback + 1) % 3;
        save();
    }

    function onTick() as Void {
        beat = (beat + 1) % numerator;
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
            Attention.playTone(s[:tone]);
        }
        if (feedback != FEEDBACK_BEEP && Attention has :vibrate) {
            var ms = s[:ms];
            var max = intervalMs() / 2;
            if (ms > max) { ms = max; }
            Attention.vibrate([new Attention.VibeProfile(s[:strength], ms)]);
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
