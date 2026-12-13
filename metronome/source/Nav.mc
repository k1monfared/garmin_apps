import Toybox.Lang;
import Toybox.Test;

// What the focus can rest on, top to bottom as they are drawn.
const NAV_BEATS = 0;
const NAV_TEMPO = 1;
const NAV_SETTINGS = 2;
const NAV_DOTS = 3;
const NAV_START = 4;
const NAV_ITEMS = 5;

// What UP and DOWN do right now.
const NAV_MOVE = 0;    // move the focus between items
const NAV_ADJUST = 1;  // raise or lower the beat count or the tempo
const NAV_INSIDE = 2;  // move between the dots

// Button only watches: every item on the screen takes the focus, START goes into
// the focused item and BACK comes out again.
class Nav {
    var focus = NAV_START;
    var mode = NAV_MOVE;
    var cursor = 0;
    private var _m;

    function initialize(metronome) {
        _m = metronome;
    }

    function up() as Void { press(-1); }
    function down() as Void { press(1); }

    // The dot the cursor is on, kept inside the bar if the beat count changed.
    function dot() as Number {
        return cursor >= _m.numerator ? _m.numerator - 1 : cursor;
    }

    // UP and DOWN. While the beat runs they only change the tempo, UP faster and DOWN slower.
    // Otherwise they move the focus, and in adjust mode UP raises and DOWN lowers.
    private function press(dir as Number) as Void {
        if (_m.running) {
            _m.changeBpm(-dir * _m.step, true);
        } else if (mode == NAV_MOVE) {
            focus = Bar.wrapIndex(focus, dir, NAV_ITEMS);
        } else if (mode == NAV_INSIDE) {
            cursor = Bar.wrapIndex(dot(), dir, _m.numerator);
        } else if (focus == NAV_BEATS) {
            _m.stepNumerator(-dir);
        } else {
            _m.changeBpm(-dir * _m.step, true);
        }
        WatchUi.requestUpdate();
    }

    // START. Returns :settings when the settings menu should open.
    function select() as Symbol? {
        var result = null;
        if (_m.running) {
            // START always stops a running beat, and the focus returns to START.
            _m.toggle();
            focus = NAV_START;
            mode = NAV_MOVE;
        } else if (mode == NAV_ADJUST) {
            mode = NAV_MOVE;
        } else if (mode == NAV_INSIDE) {
            _m.cycleDot(dot());
        } else if (focus == NAV_BEATS || focus == NAV_TEMPO) {
            mode = NAV_ADJUST;
        } else if (focus == NAV_DOTS) {
            mode = NAV_INSIDE;
            cursor = 0;
        } else if (focus == NAV_SETTINGS) {
            result = :settings;
        } else {
            _m.toggle();
        }
        WatchUi.requestUpdate();
        return result;
    }

    // BACK. Returns true when it only stepped out, false when the app should exit.
    function back() as Boolean {
        if (_m.running || mode == NAV_MOVE) { return false; }
        mode = NAV_MOVE;
        WatchUi.requestUpdate();
        return true;
    }
}

function freshMetronome(beats as Number) as Metronome {
    var m = new Metronome();
    m.numerator = beats;
    m.pattern = Bar.defaultPattern(beats);
    m.bpm = 100;
    m.step = 5;
    m.sink = new TickRecorder().method(:play);
    return m;
}

(:test)
function testNavStartsOnStart(logger as Logger) as Boolean {
    var n = freshMetronome(4).nav;
    return n.focus == NAV_START && n.mode == NAV_MOVE;
}

(:test)
function testNavMovesUpAndDownAndWraps(logger as Logger) as Boolean {
    var n = freshMetronome(4).nav;
    n.up();
    var one = n.focus == NAV_DOTS;
    n.down();
    n.down();
    return one && n.focus == NAV_BEATS;
}

(:test)
function testNavFocusOrderTopToBottom(logger as Logger) as Boolean {
    var n = freshMetronome(4).nav;
    var seen = [];
    for (var i = 0; i < NAV_ITEMS; i++) { n.down(); seen.add(n.focus); }
    return arraysEqual(seen, [NAV_BEATS, NAV_TEMPO, NAV_SETTINGS, NAV_DOTS, NAV_START]);
}

(:test)
function testNavAdjustBeatsUpRaisesDownLowers(logger as Logger) as Boolean {
    var m = freshMetronome(4);
    var n = m.nav;
    n.focus = NAV_BEATS;
    n.select();
    var adjusting = n.mode == NAV_ADJUST;
    n.up();
    var raised = m.numerator == 5 && m.pattern.size() == 5;
    n.down();
    n.down();
    var lowered = m.numerator == 3 && m.pattern.size() == 3;
    n.select();
    return adjusting && raised && lowered && n.mode == NAV_MOVE;
}

(:test)
function testNavAdjustBeatsStopsAtTheEnds(logger as Logger) as Boolean {
    var m = freshMetronome(16);
    var n = m.nav;
    n.focus = NAV_BEATS;
    n.select();
    n.up();
    var top = m.numerator == 16;
    m.numerator = 1;
    m.pattern = Bar.defaultPattern(1);
    n.down();
    return top && m.numerator == 1;
}

(:test)
function testNavAdjustTempoUsesTheStep(logger as Logger) as Boolean {
    var m = freshMetronome(4);
    var n = m.nav;
    n.focus = NAV_TEMPO;
    n.select();
    n.up();
    var up = m.bpm == 105;
    n.down();
    n.down();
    return up && m.bpm == 95;
}

(:test)
function testNavDotsGoInMoveCycleAndComeOut(logger as Logger) as Boolean {
    var m = freshMetronome(4);
    var n = m.nav;
    n.focus = NAV_DOTS;
    n.select();
    var inside = n.mode == NAV_INSIDE && n.cursor == 0;
    n.down();
    n.select();
    var cycled = m.pattern[1] == 0;
    n.up();
    n.up();
    var wrapped = n.cursor == 3;
    var out = n.back() && n.mode == NAV_MOVE && n.focus == NAV_DOTS;
    return inside && cycled && wrapped && out;
}

(:test)
function testNavBackExitsOnlyFromTheTop(logger as Logger) as Boolean {
    var n = freshMetronome(4).nav;
    var exit = !n.back();
    n.focus = NAV_BEATS;
    n.select();
    return exit && n.back() && !n.back();
}

(:test)
function testNavSettingsAsksToOpen(logger as Logger) as Boolean {
    var n = freshMetronome(4).nav;
    n.focus = NAV_SETTINGS;
    return n.select() == :settings && n.mode == NAV_MOVE;
}

(:test)
function testNavStartTogglesTheBeat(logger as Logger) as Boolean {
    var m = freshMetronome(4);
    var n = m.nav;
    n.select();
    var on = m.running;
    n.select();
    return on && !m.running;
}

(:test)
function testNavCursorStaysInsideWhenBeatsShrink(logger as Logger) as Boolean {
    var m = freshMetronome(8);
    var n = m.nav;
    n.cursor = 7;
    m.numerator = 3;
    m.pattern = Bar.defaultPattern(3);
    return n.dot() == 2;
}

(:test)
function testNavUpDownWhileRunningOnlyChangeTempo(logger as Logger) as Boolean {
    var m = freshMetronome(4);
    var n = m.nav;
    n.focus = NAV_BEATS;
    m.start();
    n.up();
    var faster = m.bpm == 105;
    n.down();
    n.down();
    var slower = m.bpm == 95;
    var untouched = m.numerator == 4 && n.focus == NAV_BEATS && n.mode == NAV_MOVE;
    m.stop();
    return faster && slower && untouched;
}

(:test)
function testNavStartWhileRunningStopsFromAnyFocus(logger as Logger) as Boolean {
    var m = freshMetronome(4);
    var n = m.nav;
    n.focus = NAV_DOTS;
    m.start();
    n.select();
    return !m.running && n.focus == NAV_START && n.mode == NAV_MOVE && m.pattern[0] == 2;
}

(:test)
function testNavBackWhileRunningExits(logger as Logger) as Boolean {
    var m = freshMetronome(4);
    m.start();
    var exits = !m.nav.back();
    m.stop();
    return exits;
}
