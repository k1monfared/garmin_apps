import Toybox.Graphics;
import Toybox.Lang;
import Toybox.WatchUi;

class MetronomeView extends WatchUi.View {
    function initialize() {
        View.initialize();
    }

    function onUpdate(dc as Dc) as Void {
        var m = getApp().metronome;
        var w = dc.getWidth();
        var h = dc.getHeight();

        dc.setColor(Graphics.COLOR_WHITE, Graphics.COLOR_BLACK);
        dc.clear();

        dc.drawText(w / 2, h * 0.22, Graphics.FONT_TINY, WatchUi.loadResource(Rez.Strings.Bpm), Graphics.TEXT_JUSTIFY_CENTER | Graphics.TEXT_JUSTIFY_VCENTER);
        dc.drawText(w / 2, h * 0.45, Graphics.FONT_NUMBER_HOT, m.bpm.toString(), Graphics.TEXT_JUSTIFY_CENTER | Graphics.TEXT_JUSTIFY_VCENTER);

        // One dot per beat in the bar, current beat filled, accent beat in orange.
        var n = m.numerator;
        var r = h * 0.035;
        var gap = r * 3.2;
        var x0 = w / 2 - gap * (n - 1) / 2;
        for (var i = 0; i < n; i++) {
            var color = (m.pattern[i] == 2) ? Graphics.COLOR_ORANGE : Graphics.COLOR_WHITE;
            dc.setColor(color, Graphics.COLOR_BLACK);
            if (i == m.beat) {
                dc.fillCircle(x0 + gap * i, h * 0.68, r);
            } else {
                dc.drawCircle(x0 + gap * i, h * 0.68, r);
            }
        }

        dc.setColor(Graphics.COLOR_LT_GRAY, Graphics.COLOR_BLACK);
        var status = m.running ? Rez.Strings.Running : Rez.Strings.Stopped;
        dc.drawText(w / 2, h * 0.82, Graphics.FONT_XTINY, WatchUi.loadResource(status), Graphics.TEXT_JUSTIFY_CENTER | Graphics.TEXT_JUSTIFY_VCENTER);
    }
}
