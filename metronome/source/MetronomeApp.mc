import Toybox.Application;
import Toybox.Communications;
import Toybox.Lang;
import Toybox.WatchUi;

class MetronomeApp extends Application.AppBase {
    var metronome;

    function initialize() {
        AppBase.initialize();
        metronome = new Metronome();
        // Presets and start or stop from the phone. Without a phone nothing ever arrives.
        if (Communications has :registerForPhoneAppMessages) {
            Communications.registerForPhoneAppMessages(method(:onPhoneMessage));
        }
    }

    function onPhoneMessage(msg as Communications.PhoneAppMessage) as Void {
        Phone.handle(msg.data, metronome);
    }

    function onStop(state as Dictionary?) as Void {
        metronome.stop();
        // Tell the phone the beat ended, so it does not keep showing the watch as playing.
        Phone.sendState(metronome);
    }

    function getInitialView() as [Views] or [Views, InputDelegates] {
        return [new MetronomeView(), new MetronomeDelegate()];
    }
}

function getApp() as MetronomeApp {
    return Application.getApp() as MetronomeApp;
}
