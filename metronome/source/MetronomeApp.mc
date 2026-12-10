import Toybox.Application;
import Toybox.Lang;
import Toybox.WatchUi;

class MetronomeApp extends Application.AppBase {
    var metronome;

    function initialize() {
        AppBase.initialize();
        metronome = new Metronome();
    }

    function onStop(state as Dictionary?) as Void {
        metronome.stop();
    }

    function getInitialView() as [Views] or [Views, InputDelegates] {
        return [new MetronomeView(), new MetronomeDelegate()];
    }
}

function getApp() as MetronomeApp {
    return Application.getApp() as MetronomeApp;
}
