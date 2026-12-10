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

    function storageKey(num as Number, den as Number) as String {
        return "pattern_" + num + "_" + den;
    }

    // One tick per dot, BPM counts the denominator note.
    function intervalMs(bpm as Number) as Number {
        return (60000.0 / bpm).toNumber();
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
    return Bar.storageKey(7, 8).equals("pattern_7_8");
}

(:test)
function testIntervalMs(logger as Logger) as Boolean {
    return Bar.intervalMs(120) == 500 && Bar.intervalMs(100) == 600;
}
