import Toybox.Lang;
import Toybox.System;
import Toybox.Timer;
import Toybox.WatchUi;

class MetronomeDelegate extends WatchUi.BehaviorDelegate {
    private var _dial;
    private var _coastTimer;
    private var _tickMs;
    private var _suppressMs;
    private var _flickSpeed;
    private var _lastCoastT = 0;
    // Holding UP or DOWN while the tempo is being adjusted, without a touch screen: after a moment the tempo
    // keeps changing by ten until the button is let go.
    private var _holdTimer;
    private var _holdKey = null;
    private var _holdDone = false;
    // True while the tempo changed during a drag or coast and is not saved yet.
    private var _dirty = false;

    function initialize() {
        BehaviorDelegate.initialize();
        var d = getApp().metronome.section("drag");
        _dial = new DragDial(d["pixelsPerBpm"], d["friction"], d["minSpeed"], d["tapSlopPx"]);
        _tickMs = d["tickMs"];
        _suppressMs = d["tapSuppressMs"];
        _flickSpeed = d["flickSpeed"];
        _coastTimer = new Timer.Timer();
        _holdTimer = new Timer.Timer();
    }

    // Returning true from a behavior stops the raw input callback from running, so
    // these three return false and the buttons are handled in onKey and taps in onTap.
    function onSelect() as Boolean { return false; }
    function onPreviousPage() as Boolean { return false; }
    function onNextPage() as Boolean { return false; }

    // True when UP and DOWN change the tempo and the buttons are what is used: the tempo is being adjusted, or the beat runs.
    private function tempoByButtons() as Boolean {
        var m = getApp().metronome;
        return !m.usesTouch() && (m.running || (m.nav.mode == NAV_ADJUST && m.nav.focus == NAV_TEMPO));
    }

    // While the tempo is changed by the buttons, UP and DOWN are handled on the press and reported as handled,
    // so the watch has less reason to run its own long press action. A short press steps once, a hold goes on.
    function onKeyPressed(evt as KeyEvent) as Boolean {
        var key = evt.getKey();
        if ((key == WatchUi.KEY_UP || key == WatchUi.KEY_DOWN) && tempoByButtons()) {
            var n = getApp().metronome.nav;
            if (key == WatchUi.KEY_UP) { n.up(); } else { n.down(); }
            _holdKey = key;
            _holdDone = false;
            _holdTimer.stop();
            _holdTimer.start(method(:onHoldStart), 450, false);
            return true;
        }
        return false;
    }

    function onKeyReleased(evt as KeyEvent) as Boolean {
        var key = evt.getKey();
        if (_holdKey == null || (key != WatchUi.KEY_UP && key != WatchUi.KEY_DOWN)) { return false; }
        _holdTimer.stop();
        _holdKey = null;
        if (_holdDone) { getApp().metronome.persist(); }
        _holdDone = false;
        return true;
    }

    function onHoldStart() as Void {
        _holdDone = true;
        onHoldTick();
        _holdTimer.stop();
        _holdTimer.start(method(:onHoldTick), 250, true);
    }

    function onHoldTick() as Void {
        if (_holdKey == null) { return; }
        getApp().metronome.changeBpm(_holdKey == WatchUi.KEY_UP ? 10 : -10, false);
    }

    // START/STOP toggles, UP is faster and DOWN is slower by the step setting.
    function onKey(evt as KeyEvent) as Boolean {
        var m = getApp().metronome;
        var key = evt.getKey();
        // The press already did the work, see onKeyPressed.
        if ((key == WatchUi.KEY_UP || key == WatchUi.KEY_DOWN) && tempoByButtons()) { return true; }
        if (!m.usesTouch()) {
            // Without a touch screen every item takes the focus, see Nav.
            if (key == WatchUi.KEY_ENTER) {
                if (m.nav.select() == :settings) { onMenu(); }
            } else if (key == WatchUi.KEY_UP) {
                m.nav.up();
            } else if (key == WatchUi.KEY_DOWN) {
                m.nav.down();
            } else {
                return false;
            }
            return true;
        }
        if (key == WatchUi.KEY_ENTER) {
            stopCoast();
            m.toggle();
            return true;
        } else if (key == WatchUi.KEY_UP) {
            m.changeBpm(m.step, true);
            return true;
        } else if (key == WatchUi.KEY_DOWN) {
            m.changeBpm(-m.step, true);
            return true;
        }
        return false;
    }

    // Without a touch screen BACK steps out of the item being adjusted, else exits the app.
    function onBack() as Boolean {
        return !getApp().metronome.usesTouch() && getApp().metronome.nav.back();
    }

    // A tap changes the number or dot under the finger, anywhere else starts or stops.
    // Taps right after a drag are ignored and must not cancel the coast it started.
    function onTap(evt as ClickEvent) as Boolean {
        if (getApp().metronome.water) { return true; }
        if (_dial.tapSuppressed(System.getTimer(), _suppressMs)) { return true; }
        stopCoast();
        var m = getApp().metronome;
        var xy = evt.getCoordinates();
        var ds = System.getDeviceSettings();
        var hit = Layout.hitTest(xy[0], xy[1], m.numerator, ds.screenWidth, ds.screenHeight);
        if (hit[:target] == :menu) {
            return onMenu();
        } else if (hit[:target] == :countDown) {
            m.stepNumerator(-1);
        } else if (hit[:target] == :countUp) {
            m.stepNumerator(1);
        } else if (hit[:target] == :dot) {
            m.cycleDot(hit[:index]);
        } else {
            m.toggle();
        }
        return true;
    }

    // Vertical drag is the tempo dial: down raises, up lowers, a flick coasts.
    function onDrag(evt as DragEvent) as Boolean {
        if (getApp().metronome.water) { return true; }
        var y = evt.getCoordinates()[1];
        var now = System.getTimer();
        var type = evt.getType();
        if (type == WatchUi.DRAG_TYPE_START) {
            stopCoast();
            _dial.begin(y, now);
        } else if (type == WatchUi.DRAG_TYPE_CONTINUE) {
            applySteps(_dial.drag(y, now));
        } else if (type == WatchUi.DRAG_TYPE_STOP) {
            _dial.finish(now);
            if (_dial.isCoasting()) {
                startCoast();
            } else {
                flush();
            }
        }
        return true;
    }

    // A flick too quick to produce drag events arrives only as a swipe, so it starts
    // a coast at a fixed speed. A swipe after a real drag was already handled.
    function onSwipe(evt as SwipeEvent) as Boolean {
        if (getApp().metronome.water) { return true; }
        if (_dial.tapSuppressed(System.getTimer(), _suppressMs)) { return true; }
        var dir = evt.getDirection();
        if (dir == WatchUi.SWIPE_UP) {
            stopCoast();
            _dial.release(-_flickSpeed);
            startCoast();
        } else if (dir == WatchUi.SWIPE_DOWN) {
            stopCoast();
            _dial.release(_flickSpeed);
            startCoast();
        }
        return true;
    }

    private function startCoast() as Void {
        _lastCoastT = System.getTimer();
        _coastTimer.start(method(:onCoastTick), _tickMs, true);
    }

    // Uses the time that really passed, the watch timer is slower and less steady
    // than the period asked for.
    function onCoastTick() as Void {
        var now = System.getTimer();
        var dt = now - _lastCoastT;
        _lastCoastT = now;
        applySteps(_dial.tick(dt));
        if (!_dial.isCoasting()) {
            _coastTimer.stop();
            flush();
        }
    }

    private function applySteps(steps as Number) as Void {
        if (steps == 0) { return; }
        _dirty = true;
        if (!getApp().metronome.changeBpm(steps, false)) {
            stopCoast();
        }
    }

    // Save the tempo once after a drag or coast instead of at every step.
    private function flush() as Void {
        if (_dirty) {
            _dirty = false;
            getApp().metronome.persist();
        }
    }

    function stopCoast() as Void {
        _dial.stop();
        _coastTimer.stop();
        flush();
    }

    // Long press UP or menu button: settings.
    function onMenu() as Boolean {
        // A long press of UP while the tempo is adjusted changes it, it does not open Settings.
        if (tempoByButtons()) { return true; }
        stopCoast();
        var menu = new WatchUi.Menu2({:title => WatchUi.loadResource(Rez.Strings.Settings)});
        var m = getApp().metronome;
        menu.addItem(new WatchUi.MenuItem(WatchUi.loadResource(Rez.Strings.MenuFeedback), feedbackLabel(m.feedback), :feedback, {}));
        menu.addItem(new WatchUi.MenuItem(WatchUi.loadResource(Rez.Strings.MenuPrimary), toneLabel(m.primaryTone), :primaryTone, {}));
        menu.addItem(new WatchUi.MenuItem(WatchUi.loadResource(Rez.Strings.MenuSecondary), toneLabel(m.secondaryTone), :secondaryTone, {}));
        menu.addItem(new WatchUi.MenuItem(WatchUi.loadResource(Rez.Strings.MenuVibration), m.vibration.toString() + "%", :vibration, {}));
        menu.addItem(new WatchUi.MenuItem(WatchUi.loadResource(Rez.Strings.MenuStep), m.step.toString(), :step, {}));
        menu.addItem(new WatchUi.MenuItem(WatchUi.loadResource(Rez.Strings.MenuWater), waterLabel(m.water), :water, {}));
        WatchUi.pushView(menu, new MetronomeMenuDelegate(), WatchUi.SLIDE_UP);
        return true;
    }
}

function toneLabel(index) {
    var ids = [Rez.Strings.Tone0, Rez.Strings.Tone1, Rez.Strings.Tone2, Rez.Strings.Tone3];
    return WatchUi.loadResource(ids[index]);
}

function waterLabel(on) {
    return WatchUi.loadResource(on ? Rez.Strings.On : Rez.Strings.Off);
}

function feedbackLabel(mode) {
    var ids = [Rez.Strings.FeedbackBeep, Rez.Strings.FeedbackVibrate, Rez.Strings.FeedbackBoth, Rez.Strings.FeedbackNone];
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
        } else if (id == :primaryTone) {
            m.cyclePrimaryTone();
            item.setSubLabel(toneLabel(m.primaryTone));
        } else if (id == :secondaryTone) {
            m.cycleSecondaryTone();
            item.setSubLabel(toneLabel(m.secondaryTone));
        } else if (id == :vibration) {
            m.cycleVibration();
            item.setSubLabel(m.vibration.toString() + "%");
        } else if (id == :water) {
            m.toggleWater();
            item.setSubLabel(waterLabel(m.water));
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
