import Toybox.Lang;
import Toybox.Math;
import Toybox.Test;

// A weighted dial: finger movement turns into whole BPM steps, and a flick keeps
// coasting with friction. Positive pixels and steps mean downward and faster.
class DragDial {
    private var _pxPerBpm;
    private var _friction;
    private var _minSpeed;
    private var _carry = 0.0;
    private var _velocity = 0.0;
    private var _coasting = false;
    private var _slop;
    private var _startY = 0;
    private var _lastY = 0;
    private var _lastT = 0;
    private var _flick = 0.0;
    private var _moved = false;
    private var _lastEnd = -100000;

    // friction is the fraction of speed left after one second, slopPx is how far a
    // finger may wobble before a touch counts as a drag instead of a tap.
    function initialize(pxPerBpm as Float, friction as Float, minSpeed as Float, slopPx as Number) {
        _pxPerBpm = pxPerBpm;
        _friction = friction;
        _minSpeed = minSpeed;
        _slop = slopPx;
    }

    // Finger down at y, any coast in progress ends.
    function begin(y as Number, now as Number) as Void {
        stop();
        _startY = y;
        _lastY = y;
        _lastT = now;
        _flick = 0.0;
        _moved = false;
    }

    // Finger now at y. No steps until it has left the tap slop, so a wobbly tap
    // never changes the tempo.
    function drag(y as Number, now as Number) as Number {
        if (!_moved) {
            if ((y - _startY).abs() <= _slop) { return 0; }
            _moved = true;
            _lastY = y;
            _lastT = now;
            return 0;
        }
        var dt = now - _lastT;
        if (dt > 0) {
            _flick = 0.5 * _flick + 0.5 * ((y - _lastY) * 1000.0 / dt);
        }
        var steps = move((y - _lastY).toFloat());
        _lastY = y;
        _lastT = now;
        return steps;
    }

    // Finger up. A real drag starts a coast unless the finger paused before lifting.
    function finish(now as Number) as Void {
        if (!_moved) { return; }
        _lastEnd = now;
        release((now - _lastT) > 100 ? 0.0 : _flick);
    }

    // True shortly after a real drag ended, so its trailing tap is ignored.
    function tapSuppressed(now as Number, windowMs as Number) as Boolean {
        return now - _lastEnd < windowMs;
    }

    // Whole BPM steps for this movement, the remainder carries to the next call.
    function move(deltaPixels as Float) as Number {
        _carry += deltaPixels;
        var steps = (_carry / _pxPerBpm).toNumber();
        _carry -= steps * _pxPerBpm;
        return steps;
    }

    // Finger lifted at this speed in pixels per second.
    function release(velocity as Float) as Void {
        _velocity = velocity;
        _coasting = velocity.abs() >= _minSpeed;
    }

    // Advance the coast by dtMs, returns the whole steps to apply.
    function tick(dtMs as Number) as Number {
        if (!_coasting) { return 0; }
        var dt = dtMs / 1000.0;
        var steps = move(_velocity * dt);
        _velocity = _velocity * Math.pow(_friction, dt);
        if (_velocity.abs() < _minSpeed) { _coasting = false; }
        return steps;
    }

    function isCoasting() as Boolean {
        return _coasting;
    }

    function stop() as Void {
        _coasting = false;
        _velocity = 0.0;
        _carry = 0.0;
    }
}

// Same values as the "drag" section of config.json.
const TEST_PX_PER_BPM = 6.0;
const TEST_FRICTION = 0.05;
const TEST_MIN_SPEED = 40.0;

(:test)
function testDragDownRaises(logger as Logger) as Boolean {
    var d = new DragDial(TEST_PX_PER_BPM, TEST_FRICTION, TEST_MIN_SPEED, 10);
    return d.move(60.0) == 10;
}

(:test)
function testDragUpLowers(logger as Logger) as Boolean {
    var d = new DragDial(TEST_PX_PER_BPM, TEST_FRICTION, TEST_MIN_SPEED, 10);
    return d.move(-30.0) == -5;
}

(:test)
function testRemainderCarries(logger as Logger) as Boolean {
    var d = new DragDial(TEST_PX_PER_BPM, TEST_FRICTION, TEST_MIN_SPEED, 10);
    return d.move(4.0) == 0 && d.move(4.0) == 1;
}

(:test)
function testCoastDecays(logger as Logger) as Boolean {
    var d = new DragDial(TEST_PX_PER_BPM, TEST_FRICTION, TEST_MIN_SPEED, 10);
    d.release(600.0);
    if (!d.isCoasting()) { return false; }
    var first = d.tick(30);
    var total = first;
    var last = first;
    var guard = 0;
    while (d.isCoasting() && guard < 1000) {
        var s = d.tick(30);
        if (s > first) { return false; }
        if (s > 0) { last = s; }
        total += s;
        guard++;
    }
    return first == 3 && last <= first && total > first && !d.isCoasting();
}

(:test)
function testSlowReleaseDoesNotCoast(logger as Logger) as Boolean {
    var d = new DragDial(TEST_PX_PER_BPM, TEST_FRICTION, TEST_MIN_SPEED, 10);
    d.release(10.0);
    return !d.isCoasting() && d.tick(30) == 0;
}

(:test)
function testStopCancels(logger as Logger) as Boolean {
    var d = new DragDial(TEST_PX_PER_BPM, TEST_FRICTION, TEST_MIN_SPEED, 10);
    d.release(-600.0);
    d.stop();
    return !d.isCoasting() && d.tick(30) == 0;
}

(:test)
function testJitterBelowSlopIsIgnored(logger as Logger) as Boolean {
    var d = new DragDial(6.0, 0.05, 40.0, 10);
    d.begin(100, 0);
    var steps = d.drag(107, 20);
    d.finish(30);
    return steps == 0 && !d.tapSuppressed(40, 250);
}

(:test)
function testDragPastSlopThenSteps(logger as Logger) as Boolean {
    var d = new DragDial(6.0, 0.05, 40.0, 10);
    d.begin(100, 0);
    var crossing = d.drag(130, 20);
    var steps = d.drag(160, 40);
    return crossing == 0 && steps == 5;
}

(:test)
function testTapSuppressedAfterRealDrag(logger as Logger) as Boolean {
    var d = new DragDial(6.0, 0.05, 40.0, 10);
    d.begin(100, 0);
    d.drag(130, 20);
    d.drag(160, 40);
    d.finish(100);
    return d.tapSuppressed(200, 250) && !d.tapSuppressed(400, 250);
}

(:test)
function testFlickAfterSlopCoasts(logger as Logger) as Boolean {
    var d = new DragDial(6.0, 0.05, 40.0, 10);
    d.begin(300, 0);
    d.drag(280, 10);
    d.drag(250, 40);
    d.finish(45);
    return d.isCoasting();
}

(:test)
function testSlowDragEndDoesNotCoast(logger as Logger) as Boolean {
    var d = new DragDial(6.0, 0.05, 40.0, 10);
    d.begin(300, 0);
    d.drag(280, 10);
    d.drag(250, 40);
    d.finish(400);
    return !d.isCoasting();
}
