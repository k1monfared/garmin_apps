import Toybox.Attention;
import Toybox.Lang;
import Toybox.Test;

// Beat states stored in a pattern: 0 off, 1 secondary, 2 primary.
module Bar {
    // First beat primary, the rest secondary.
    function defaultPattern(count as Number) as Array<Number> {
        var p = [] as Array<Number>;
        for (var i = 0; i < count; i++) {
            p.add(i == 0 ? 2 : 1);
        }
        return p;
    }

    // Keep the beats that still exist, new beats start secondary.
    function resize(pattern as Array<Number>, count as Number) as Array<Number> {
        var p = [] as Array<Number>;
        for (var i = 0; i < count; i++) {
            p.add(i < pattern.size() ? pattern[i] : 1);
        }
        return p;
    }

    // Cycle order: primary, secondary, off, then primary again.
    function nextState(state as Number) as Number {
        return state == 2 ? 1 : (state == 1 ? 0 : 2);
    }

    function isValid(pattern as Object?, count as Number) as Boolean {
        if (!(pattern instanceof Array) || pattern.size() != count) { return false; }
        for (var i = 0; i < count; i++) {
            var v = pattern[i];
            if (!(v instanceof Number) || v < 0 || v > 2) { return false; }
        }
        return true;
    }

    function storageKey(count as Number) as String {
        return "pattern_" + count;
    }

    // One tick per dot, BPM is ticks per minute.
    function intervalMs(bpm as Number) as Number {
        return (60000.0 / bpm).toNumber();
    }

    // What a beat sounds like, or null for an off beat.
    function soundFor(state as Number) as Dictionary? {
        if (state == 2) {
            return {:strength => 100, :ms => 100};
        }
        if (state == 1) {
            return {:strength => 50, :ms => 50};
        }
        return null;
    }

    // Move value by delta and stop at the ends instead of wrapping.
    function stepClamped(value as Number, delta as Number, lo as Number, hi as Number) as Number {
        var v = value + delta;
        return v < lo ? lo : (v > hi ? hi : v);
    }

    // Built-in tones the user can pick for the primary and the secondary beat. No alert tones
    // (they are double beeps) and no KEY (the watch mutes it when key sounds are off).
    function tonePool() as Array {
        return [Attention.TONE_LOUD_BEEP, Attention.TONE_START, Attention.TONE_STOP,
                Attention.TONE_INTERVAL_ALERT];
    }

    // A saved tone index, or the fallback when it is not a valid index of the current list.
    function safeToneIndex(saved, fallback as Number) as Number {
        if (saved instanceof Number && saved >= 0 && saved < toneCount()) { return saved; }
        return fallback;
    }

    function toneCount() as Number {
        return tonePool().size();
    }

    function toneAt(index as Number) {
        return tonePool()[index];
    }

    // Vibration strength after the user's level (a percent), never below 1.
    function scaledStrength(base as Number, percent as Number) as Number {
        var v = base * percent / 100;
        return v < 1 ? 1 : v;
    }

    // Delay until the next tick after the tempo changed, measured from the last tick.
    function nextDelay(intervalMs as Number, elapsedMs as Number, minMs as Number) as Number {
        var d = intervalMs - elapsedMs;
        return d < minMs ? minMs : d;
    }

    function clampBpm(bpm as Number, min as Number, max as Number) as Number {
        return bpm < min ? min : (bpm > max ? max : bpm);
    }

    // Move an index by delta around a ring of count items, either direction.
    function wrapIndex(index as Number, delta as Number, count as Number) as Number {
        return ((index + delta) % count + count) % count;
    }

    // Step up by one and wrap from max back to min.
    function nextInRange(value as Number, min as Number, max as Number) as Number {
        return value >= max ? min : value + 1;
    }
}

function arraysEqual(a as Array, b as Array) as Boolean {
    if (a.size() != b.size()) { return false; }
    for (var i = 0; i < a.size(); i++) {
        if (a[i] != b[i]) { return false; }
    }
    return true;
}

(:test)
function testDefaultPattern(logger as Logger) as Boolean {
    return arraysEqual(Bar.defaultPattern(7), [2, 1, 1, 1, 1, 1, 1]);
}

(:test)
function testNextState(logger as Logger) as Boolean {
    return Bar.nextState(2) == 1 && Bar.nextState(1) == 0 && Bar.nextState(0) == 2;
}

(:test)
function testResizeKeeps(logger as Logger) as Boolean {
    return arraysEqual(Bar.resize([2, 0, 1], 5), [2, 0, 1, 1, 1])
        && arraysEqual(Bar.resize([2, 0, 1], 2), [2, 0]);
}

(:test)
function testIsValid(logger as Logger) as Boolean {
    return !Bar.isValid(null, 3)
        && !Bar.isValid([2, 1], 3)
        && !Bar.isValid([2, 1, 3], 3)
        && !Bar.isValid("abc", 3)
        && Bar.isValid([2, 1, 0], 3);
}

(:test)
function testStorageKey(logger as Logger) as Boolean {
    return Bar.storageKey(7).equals("pattern_7");
}

(:test)
function testIntervalMs(logger as Logger) as Boolean {
    return Bar.intervalMs(120) == 500 && Bar.intervalMs(100) == 600;
}

(:test)
function testSoundFor(logger as Logger) as Boolean {
    var primary = Bar.soundFor(2);
    var secondary = Bar.soundFor(1);
    return Bar.soundFor(0) == null
        && primary[:strength] == 100 && secondary[:strength] == 50;
}

(:test)
function testClampBpm(logger as Logger) as Boolean {
    return Bar.clampBpm(245, 30, 240) == 240 && Bar.clampBpm(20, 30, 240) == 30 && Bar.clampBpm(100, 30, 240) == 100;
}

(:test)
function testNextInRange(logger as Logger) as Boolean {
    return Bar.nextInRange(16, 1, 16) == 1 && Bar.nextInRange(3, 1, 16) == 4;
}

(:test)
function testNextDelay(logger as Logger) as Boolean {
    return Bar.nextDelay(500, 100, 50) == 400
        && Bar.nextDelay(500, 480, 50) == 50
        && Bar.nextDelay(500, 900, 50) == 50;
}

(:test)
function testScaledStrength(logger as Logger) as Boolean {
    return Bar.scaledStrength(100, 100) == 100
        && Bar.scaledStrength(100, 50) == 50
        && Bar.scaledStrength(60, 50) == 30
        && Bar.scaledStrength(60, 25) == 15
        && Bar.scaledStrength(1, 25) == 1;
}

(:test)
function testStepClampedStopsAtTheEnds(logger as Logger) as Boolean {
    return Bar.stepClamped(8, -1, 1, 16) == 7 && Bar.stepClamped(8, 1, 1, 16) == 9
        && Bar.stepClamped(1, -1, 1, 16) == 1 && Bar.stepClamped(16, 1, 1, 16) == 16;
}

(:test)
function testSoftVibrationIsHalfOfHard(logger as Logger) as Boolean {
    var levels = [25, 50, 75, 100];
    for (var i = 0; i < levels.size(); i++) {
        var h = Bar.scaledStrength(Bar.soundFor(2)[:strength], levels[i]);
        var s = Bar.scaledStrength(Bar.soundFor(1)[:strength], levels[i]);
        if ((h / 2 - s).abs() > 1) { return false; }
    }
    return true;
}

(:test)
function testTonePoolHasNoDoubleBeepsOrKey(logger as Logger) as Boolean {
    var n = Bar.toneCount();
    var seen = [];
    for (var i = 0; i < n; i++) {
        var t = Bar.toneAt(i);
        // Alert tones are double beeps and KEY is muted when key sounds are off.
        if (t == Attention.TONE_ALERT_HI || t == Attention.TONE_ALERT_LO || t == Attention.TONE_KEY) { return false; }
        if (seen.indexOf(t) >= 0) { return false; }
        seen.add(t);
    }
    // MSG sounds the same as INTERVAL_ALERT on the watch, so only INTERVAL_ALERT is kept.
    return n == 4 && Bar.toneAt(0) == Attention.TONE_LOUD_BEEP && Bar.toneAt(1) == Attention.TONE_START
        && Bar.toneAt(2) == Attention.TONE_STOP && Bar.toneAt(3) == Attention.TONE_INTERVAL_ALERT;
}

(:test)
function testSavedToneIndexFromAnOlderListFallsBack(logger as Logger) as Boolean {
    // A watch that saved one of the removed tones (index 5 to 8) must not crash.
    return Bar.safeToneIndex(3, 0) == 3 && Bar.safeToneIndex(4, 0) == 0
        && Bar.safeToneIndex(8, 3) == 3 && Bar.safeToneIndex(-1, 3) == 3
        && Bar.safeToneIndex("x", 3) == 3 && Bar.safeToneIndex(null, 0) == 0;
}

(:test)
function testWrapIndexBothWays(logger as Logger) as Boolean {
    return Bar.wrapIndex(0, -1, 4) == 3 && Bar.wrapIndex(3, 1, 4) == 0
        && Bar.wrapIndex(2, 1, 4) == 3 && Bar.wrapIndex(0, 1, 1) == 0;
}
