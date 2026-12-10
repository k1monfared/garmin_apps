import Toybox.Attention;
import Toybox.Lang;
import Toybox.Test;

// Beat states stored in a pattern: 0 off, 1 soft, 2 hard.
module Bar {
    // First beat hard, the rest soft.
    function defaultPattern(count as Number) as Array<Number> {
        var p = [] as Array<Number>;
        for (var i = 0; i < count; i++) {
            p.add(i == 0 ? 2 : 1);
        }
        return p;
    }

    // Keep the beats that still exist, new beats start soft.
    function resize(pattern as Array<Number>, count as Number) as Array<Number> {
        var p = [] as Array<Number>;
        for (var i = 0; i < count; i++) {
            p.add(i < pattern.size() ? pattern[i] : 1);
        }
        return p;
    }

    // Cycle order: hard, soft, off, then hard again.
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
            return {:tone => Attention.TONE_LOUD_BEEP, :strength => 100, :ms => 100};
        }
        if (state == 1) {
            return {:tone => Attention.TONE_LOUD_BEEP, :strength => 50, :ms => 50};
        }
        return null;
    }

    // Move value by delta and stop at the ends instead of wrapping.
    function stepClamped(value as Number, delta as Number, lo as Number, hi as Number) as Number {
        var v = value + delta;
        return v < lo ? lo : (v > hi ? hi : v);
    }

    // Pitch in Hz for a beat: the hard beat uses the chosen pitch. The soft beat sits
    // at 55 percent of it (mode 0, lower) or 140 percent of it (mode 1, higher, capped
    // at 4000 Hz) so the two stay easy to tell apart.
    function freqFor(state as Number, pitch as Number, mode as Number) as Number {
        if (state == 2) { return pitch; }
        if (mode == 1) {
            var up = pitch * 140 / 100;
            return up > 4000 ? 4000 : up;
        }
        return pitch * 55 / 100;
    }

    // Built-in tone for a beat in beep sound mode 1 to 4 (mode 0 is the custom tone and
    // has none). Each mode pairs a hard tone with a soft one.
    function toneFor(mode as Number, state as Number) {
        var hard = [null, Attention.TONE_ALERT_HI, Attention.TONE_LOUD_BEEP, Attention.TONE_START, Attention.TONE_MSG];
        var soft = [null, Attention.TONE_ALERT_LO, Attention.TONE_LAP, Attention.TONE_STOP, Attention.TONE_KEY];
        return state == 2 ? hard[mode] : soft[mode];
    }

    // Beep length: the full length, or 60 percent of the beat when the beat is shorter.
    function toneLength(baseMs as Number, intervalMs as Number) as Number {
        var cap = intervalMs * 60 / 100;
        return baseMs > cap ? cap : baseMs;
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
    var hard = Bar.soundFor(2);
    var soft = Bar.soundFor(1);
    return Bar.soundFor(0) == null
        && hard[:strength] == 100 && soft[:strength] == 50;
}

(:test)
function testBeepsAreSingleTonesHardHigherThanSoft(logger as Logger) as Boolean {
    var hard = Bar.soundFor(2);
    var soft = Bar.soundFor(1);
    // One pitch each, hard clearly higher, both short enough to finish inside a
    // 500 BPM beat (120 ms) and long enough to hear.
    return Bar.freqFor(2, 1500, 0) > Bar.freqFor(1, 1500, 0) + 300
        && hard[:toneMs] == null && soft[:toneMs] == null;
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
function testSoftPitchStaysWellBelowHardAtEveryLevel(logger as Logger) as Boolean {
    var levels = [800, 1000, 1250, 1500, 2000, 2500];
    for (var i = 0; i < levels.size(); i++) {
        var hard = Bar.freqFor(2, levels[i], 0);
        var soft = Bar.freqFor(1, levels[i], 0);
        if (hard != levels[i] || soft * 10 > hard * 6 || soft * 10 < hard * 5) { return false; }
    }
    return true;
}

(:test)
function testHigherSoftBeatIsAboveHardAndInRange(logger as Logger) as Boolean {
    var levels = [800, 1000, 1250, 1500, 2000, 2500];
    for (var i = 0; i < levels.size(); i++) {
        var hard = Bar.freqFor(2, levels[i], 1);
        var soft = Bar.freqFor(1, levels[i], 1);
        if (hard != levels[i] || soft < hard + 300 || soft > 4000) { return false; }
    }
    return true;
}

(:test)
function testToneLengthShrinksOnlyAtFastTempos(logger as Logger) as Boolean {
    // 100 BPM is a 600 ms beat, the full 150 ms fits. 500 BPM is 120 ms, so 72 ms.
    return Bar.toneLength(150, 600) == 150 && Bar.toneLength(150, 250) == 150
        && Bar.toneLength(150, 120) == 72 && Bar.toneLength(150, 30000) == 150;
}

(:test)
function testBuiltInToneFamiliesPairHardAndSoft(logger as Logger) as Boolean {
    // Mode 0 is the custom tone, so it has no built-in tone to give.
    return Bar.toneFor(0, 2) == null && Bar.toneFor(0, 1) == null
        && Bar.toneFor(1, 2) == Attention.TONE_ALERT_HI && Bar.toneFor(1, 1) == Attention.TONE_ALERT_LO
        && Bar.toneFor(2, 2) == Attention.TONE_LOUD_BEEP && Bar.toneFor(2, 1) == Attention.TONE_LAP
        && Bar.toneFor(3, 2) == Attention.TONE_START && Bar.toneFor(3, 1) == Attention.TONE_STOP
        && Bar.toneFor(4, 2) == Attention.TONE_MSG && Bar.toneFor(4, 1) == Attention.TONE_KEY;
}
