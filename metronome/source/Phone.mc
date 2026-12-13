import Toybox.Application;
import Toybox.Communications;
import Toybox.Lang;
import Toybox.System;
import Toybox.Test;
import Toybox.WatchUi;

// Messages between the phone and the watch, one flat dictionary each, key "m" is the code.
// The watch works fine without any of this: no phone, no messages, nothing changes.
module Phone {
    const MSG_PRESET = 1;  // phone to watch: a preset to apply
    const MSG_START = 2;   // phone to watch: start the beat
    const MSG_STOP = 3;    // phone to watch: stop the beat
    const MSG_STATE = 4;   // watch to phone: running, bpm, beats

    // Test seam: when it is an array, state messages are collected here and not transmitted.
    var outbox = null;

    // Returns true when the message was understood. Unknown codes and anything that is not
    // a dictionary change nothing.
    function handle(data, m) as Boolean {
        if (!(data instanceof Dictionary)) { return false; }
        var code = data["m"];
        if (code == MSG_PRESET) {
            if (!m.applyPreset(data)) { return false; }
        } else if (code == MSG_START) {
            if (!m.running) { m.start(); WatchUi.requestUpdate(); }
        } else if (code == MSG_STOP) {
            if (m.running) { m.stop(); WatchUi.requestUpdate(); }
        } else {
            return false;
        }
        sendState(m);
        return true;
    }

    function stateMessage(m) as Dictionary {
        return { "m" => MSG_STATE, "running" => (m.running ? 1 : 0), "bpm" => m.bpm, "beats" => m.numerator };
    }

    // Tell the phone what the watch is doing, but only when a phone is connected.
    function sendState(m) as Void {
        var msg = stateMessage(m);
        if (outbox != null) {
            outbox.add(msg);
            return;
        }
        // Tests drive the engine with a sink and must never reach the phone link.
        if (m.sink != null) { return; }
        if (!(Communications has :transmit)) { return; }
        if (!System.getDeviceSettings().phoneConnected) { return; }
        Communications.transmit(msg, null, new QuietListener());
    }

    // Success and failure are both fine, the phone asks again when it wants to know.
    class QuietListener extends Communications.ConnectionListener {
        function initialize() {
            Communications.ConnectionListener.initialize();
        }
        function onComplete() as Void {}
        function onError() as Void {}
    }
}

function freshPhoneMetronome() as Metronome {
    var m = new Metronome();
    m.sink = new TickRecorder().method(:play);
    Phone.outbox = [];
    return m;
}

function cleanPhoneTest(m as Metronome) as Void {
    m.stop();
    Phone.outbox = null;
    Application.Storage.clearValues();
}

(:test)
function testHandleStartStarts(logger as Logger) as Boolean {
    var m = freshPhoneMetronome();
    var ok = Phone.handle({ "m" => 2 }, m);
    var running = m.running;
    var state = Phone.outbox[Phone.outbox.size() - 1];
    cleanPhoneTest(m);
    return ok && running && state["running"] == 1;
}

(:test)
function testHandleStartWhenRunningIsIgnored(logger as Logger) as Boolean {
    var m = freshPhoneMetronome();
    m.start();
    var beat = m.beat;
    Phone.handle({ "m" => 2 }, m);
    var same = m.running && m.beat == beat;
    cleanPhoneTest(m);
    return same;
}

(:test)
function testHandleStopStops(logger as Logger) as Boolean {
    var m = freshPhoneMetronome();
    m.start();
    var ok = Phone.handle({ "m" => 3 }, m);
    var stopped = !m.running;
    var state = Phone.outbox[Phone.outbox.size() - 1];
    cleanPhoneTest(m);
    return ok && stopped && state["running"] == 0;
}

(:test)
function testHandleStopWhenStoppedIsFine(logger as Logger) as Boolean {
    var m = freshPhoneMetronome();
    var ok = Phone.handle({ "m" => 3 }, m);
    var stopped = !m.running;
    cleanPhoneTest(m);
    return ok && stopped;
}

(:test)
function testHandleUnknownCodeIgnored(logger as Logger) as Boolean {
    var m = freshPhoneMetronome();
    var bpm = m.bpm;
    var before = Phone.outbox.size();
    var ok = Phone.handle({ "m" => 99, "bpm" => 300 }, m);
    var same = m.bpm == bpm && !m.running && Phone.outbox.size() == before;
    cleanPhoneTest(m);
    return !ok && same;
}

(:test)
function testHandleNonDictionaryIgnored(logger as Logger) as Boolean {
    var m = freshPhoneMetronome();
    var bad = ["start", null, [2], 2, 2.0];
    var any = false;
    for (var i = 0; i < bad.size(); i++) {
        if (Phone.handle(bad[i], m)) { any = true; }
    }
    var quiet = !m.running && Phone.outbox.size() == 0;
    cleanPhoneTest(m);
    return !any && quiet;
}

(:test)
function testHandleDictionaryWithoutCodeIgnored(logger as Logger) as Boolean {
    var m = freshPhoneMetronome();
    var ok = Phone.handle({ "bpm" => 120 }, m);
    cleanPhoneTest(m);
    return !ok;
}

(:test)
function testHandlePresetApplies(logger as Logger) as Boolean {
    var m = freshPhoneMetronome();
    var ok = Phone.handle(goodPreset(), m);
    var applied = m.bpm == 120 && m.numerator == 3 && arraysEqual(m.pattern, [2, 0, 1]);
    var state = Phone.outbox[Phone.outbox.size() - 1];
    cleanPhoneTest(m);
    return ok && applied && state["bpm"] == 120 && state["beats"] == 3;
}

(:test)
function testHandleBadPresetKeepsSettings(logger as Logger) as Boolean {
    var m = freshPhoneMetronome();
    var bpm = m.bpm;
    var beats = m.numerator;
    var d = goodPreset();
    d["step"] = 3;
    var ok = Phone.handle(d, m);
    var same = m.bpm == bpm && m.numerator == beats;
    cleanPhoneTest(m);
    return !ok && same;
}

(:test)
function testStateMessageFields(logger as Logger) as Boolean {
    var m = new Metronome();
    var s = Phone.stateMessage(m);
    return s["m"] == 4 && s["running"] == 0 && s["bpm"] == m.bpm && s["beats"] == m.numerator;
}
