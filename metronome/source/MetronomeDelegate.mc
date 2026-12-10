import Toybox.Lang;
import Toybox.WatchUi;

class MetronomeDelegate extends WatchUi.BehaviorDelegate {
    function initialize() {
        BehaviorDelegate.initialize();
    }

    // START/STOP button, or tap on touch screens.
    function onSelect() as Boolean {
        getApp().metronome.toggle();
        return true;
    }

    // UP button or swipe down: faster.
    function onPreviousPage() as Boolean {
        var m = getApp().metronome;
        m.changeBpm(m.step);
        return true;
    }

    // DOWN button or swipe up: slower.
    function onNextPage() as Boolean {
        var m = getApp().metronome;
        m.changeBpm(-m.step);
        return true;
    }

    // Long press UP or menu button: settings.
    function onMenu() as Boolean {
        var menu = new WatchUi.Menu2({:title => WatchUi.loadResource(Rez.Strings.AppName)});
        var m = getApp().metronome;
        menu.addItem(new WatchUi.MenuItem(WatchUi.loadResource(Rez.Strings.MenuRhythm), m.beatsPerBar.toString(), :rhythm, {}));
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
        if (id == :rhythm) {
            m.cycleBeatsPerBar();
            item.setSubLabel(m.beatsPerBar.toString());
        } else if (id == :feedback) {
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
