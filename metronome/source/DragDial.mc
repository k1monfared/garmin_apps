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

    // friction is the fraction of speed left after one second.
    function initialize(pxPerBpm as Float, friction as Float, minSpeed as Float) {
        _pxPerBpm = pxPerBpm;
        _friction = friction;
        _minSpeed = minSpeed;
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
    var d = new DragDial(TEST_PX_PER_BPM, TEST_FRICTION, TEST_MIN_SPEED);
    return d.move(60.0) == 10;
}

(:test)
function testDragUpLowers(logger as Logger) as Boolean {
    var d = new DragDial(TEST_PX_PER_BPM, TEST_FRICTION, TEST_MIN_SPEED);
    return d.move(-30.0) == -5;
}

(:test)
function testRemainderCarries(logger as Logger) as Boolean {
    var d = new DragDial(TEST_PX_PER_BPM, TEST_FRICTION, TEST_MIN_SPEED);
    return d.move(4.0) == 0 && d.move(4.0) == 1;
}

(:test)
function testCoastDecays(logger as Logger) as Boolean {
    var d = new DragDial(TEST_PX_PER_BPM, TEST_FRICTION, TEST_MIN_SPEED);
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
    var d = new DragDial(TEST_PX_PER_BPM, TEST_FRICTION, TEST_MIN_SPEED);
    d.release(10.0);
    return !d.isCoasting() && d.tick(30) == 0;
}

(:test)
function testStopCancels(logger as Logger) as Boolean {
    var d = new DragDial(TEST_PX_PER_BPM, TEST_FRICTION, TEST_MIN_SPEED);
    d.release(-600.0);
    d.stop();
    return !d.isCoasting() && d.tick(30) == 0;
}
