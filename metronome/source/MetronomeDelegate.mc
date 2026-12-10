import Toybox.Lang;
import Toybox.System;
import Toybox.Timer;
import Toybox.WatchUi;

class MetronomeDelegate extends WatchUi.BehaviorDelegate {
    private var _dial;
    private var _coastTimer;
    private var _tickMs;
    private var _slop;
    private var _suppressMs;
    private var _lastY = 0;
    private var _lastT = 0;
    private var _startY = 0;
    private var _velocity = 0.0;
    private var _dragMoved = false;
    private var _lastDragEnd = -10000;

    function initialize() {
        BehaviorDelegate.initialize();
        var d = getApp().metronome.section("drag");
        _dial = new DragDial(d["pixelsPerBpm"], d["friction"], d["minSpeed"]);
        _tickMs = d["tickMs"];
        _slop = d["tapSlopPx"];
        _suppressMs = d["tapSuppressMs"];
        _coastTimer = new Timer.Timer();
    }

    // Returning true from a behavior stops the raw input callback from running, so
    // these three return false and the buttons are handled in onKey and taps in onTap.
    function onSelect() as Boolean { return false; }
    function onPreviousPage() as Boolean { return false; }
    function onNextPage() as Boolean { return false; }

    // START/STOP toggles, UP is faster and DOWN is slower by the step setting.
    function onKey(evt as KeyEvent) as Boolean {
        var m = getApp().metronome;
        var key = evt.getKey();
        if (key == WatchUi.KEY_ENTER) {
            stopCoast();
            m.toggle();
            return true;
        } else if (key == WatchUi.KEY_UP) {
            m.changeBpm(m.step);
            return true;
        } else if (key == WatchUi.KEY_DOWN) {
            m.changeBpm(-m.step);
            return true;
        }
        return false;
    }

    // A tap changes the number or dot under the finger, anywhere else starts or stops.
    function onTap(evt as ClickEvent) as Boolean {
        stopCoast();
        if (System.getTimer() - _lastDragEnd < _suppressMs) { return true; }
        var m = getApp().metronome;
        var xy = evt.getCoordinates();
        var ds = System.getDeviceSettings();
        var hit = Layout.hitTest(xy[0], xy[1], m.numerator, ds.screenWidth, ds.screenHeight);        if (hit[:target] == :numerator) {
            m.cycleNumerator();
        } else if (hit[:target] == :denominator) {
            m.cycleDenominator();
        } else if (hit[:target] == :dot) {
            m.cycleDot(hit[:index]);
        } else {
            m.toggle();
        }
        return true;
    }

    // Vertical drag is the tempo dial: down raises, up lowers, a flick coasts.
    function onDrag(evt as DragEvent) as Boolean {
        var y = evt.getCoordinates()[1];
        var now = System.getTimer();
        var type = evt.getType();
        if (type == WatchUi.DRAG_TYPE_START) {
            stopCoast();
            _startY = y;
            _lastY = y;
            _lastT = now;
            _velocity = 0.0;
            _dragMoved = false;
        } else if (type == WatchUi.DRAG_TYPE_CONTINUE) {
            if ((y - _startY).abs() > _slop) { _dragMoved = true; }
            var dt = now - _lastT;
            if (dt > 0) {
                var v = (y - _lastY) * 1000.0 / dt;
                _velocity = 0.5 * _velocity + 0.5 * v;
            }
            applySteps(_dial.move((y - _lastY).toFloat()));
            _lastY = y;
            _lastT = now;
        } else if (type == WatchUi.DRAG_TYPE_STOP) {
            if (_dragMoved) {
                _lastDragEnd = now;
                // A pause before lifting means no flick.
                var held = (now - _lastT) > 100;
                _dial.release(held ? 0.0 : _velocity);
                if (_dial.isCoasting()) {
                    _coastTimer.start(method(:onCoastTick), _tickMs, true);
                }
            }
        }
        return true;
    }

    // The drag already changed the tempo, so swipe events must not change it again.
    function onSwipe(evt as SwipeEvent) as Boolean {
        return true;
    }

    function onCoastTick() as Void {
        applySteps(_dial.tick(_tickMs));
        if (!_dial.isCoasting()) {
            _coastTimer.stop();
        }
    }

    private function applySteps(steps as Number) as Void {
        if (steps != 0 && !getApp().metronome.changeBpm(steps)) {
            stopCoast();
        }
    }

    function stopCoast() as Void {
        _dial.stop();
        _coastTimer.stop();
    }

    // Long press UP or menu button: settings.
    function onMenu() as Boolean {
        stopCoast();
        var menu = new WatchUi.Menu2({:title => WatchUi.loadResource(Rez.Strings.AppName)});
        var m = getApp().metronome;
        menu.addItem(new WatchUi.MenuItem(WatchUi.loadResource(Rez.Strings.MenuFeedback), feedbackLabel(m.feedback), :feedback, {}));
        menu.addItem(new WatchUi.MenuItem(WatchUi.loadResource(Rez.Strings.MenuStep), m.step.toString(), :step, {}));
        WatchUi.pushView(menu, new MetronomeMenuDelegate(), WatchUi.SLIDE_UP);
        return true;
    }
}

function feedbackLabel(mode) {
    var ids = [Rez.Strings.FeedbackBeep, Rez.Strings.FeedbackVibrate, Rez.Strings.FeedbackBoth];
    return WatchUi.loadResource(ids[mode]);
}

class MetronomeMenuDelegate extends WatchUi.Menu2InputDelegate {
    function initialize() {
        Menu2InputDelegate.initialize();
    }

    function onSelect(item as MenuItem) as Void {
        var m = getApp().metronome;
        var id = item.getId();
        if (id == :feedback) {
            m.cycleFeedback();
            item.setSubLabel(feedbackLabel(m.feedback));
        } else if (id == :step) {
            m.cycleStep();
            item.setSubLabel(m.step.toString());
        }
        WatchUi.requestUpdate();
    }

    function onBack() as Void {
        WatchUi.popView(WatchUi.SLIDE_DOWN);
    }
}
