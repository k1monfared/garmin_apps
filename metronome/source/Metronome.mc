import Toybox.Application;
import Toybox.Attention;
import Toybox.Lang;
import Toybox.Timer;
import Toybox.WatchUi;

// Feedback modes, stored as an index.
const FEEDBACK_BEEP = 0;
const FEEDBACK_VIBRATE = 1;
const FEEDBACK_BOTH = 2;

class Metronome {
    var config;
    var bpm;
    var beatsPerBar;
    var step;
    var feedback;
    var running = false;
    var beat = -1;
    private var _timer;

    function initialize() {
        config = WatchUi.loadResource(Rez.JsonData.config) as Dictionary;
        bpm = load("bpm", section("bpm")["default"]);
        beatsPerBar = load("beatsPerBar", section("beatsPerBar")["default"]);
        step = load("step", section("step")["default"]);
        feedback = load("feedback", section("feedback")["default"]);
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
        Application.Storage.setValue("beatsPerBar", beatsPerBar);
        Application.Storage.setValue("step", step);
        Application.Storage.setValue("feedback", feedback);
    }

    function intervalMs() {
        return (60000.0 / bpm).toNumber();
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

    function changeBpm(delta) {
        bpm += delta;
        if (bpm < section("bpm")["min"]) { bpm = section("bpm")["min"]; }
        if (bpm > section("bpm")["max"]) { bpm = section("bpm")["max"]; }
        save();
        if (running) {
            _timer.stop();
            _timer.start(method(:onTick), intervalMs(), true);
        }
        WatchUi.requestUpdate();
    }

    // Move to the next value in a config option list, wrapping around.
    function cycle(current, options) {
        var i = options.indexOf(current);
        return options[(i + 1) % options.size()];
    }

    function cycleBeatsPerBar() {
        beatsPerBar = cycle(beatsPerBar, section("beatsPerBar")["options"]);
        beat = -1;
        save();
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
        beat = (beat + 1) % beatsPerBar;
        var accent = (beat == 0 && beatsPerBar > 1);

        if (feedback != FEEDBACK_VIBRATE && Attention has :playTone) {
            Attention.playTone(accent ? Attention.TONE_ALERT_HI : Attention.TONE_KEY);
        }
        if (feedback != FEEDBACK_BEEP && Attention has :vibrate) {
            var ms = accent ? 100 : 50;
            var max = intervalMs() / 2;
            if (ms > max) { ms = max; }
            Attention.vibrate([new Attention.VibeProfile(accent ? 100 : 60, ms)]);
        }
        WatchUi.requestUpdate();
    }
}
