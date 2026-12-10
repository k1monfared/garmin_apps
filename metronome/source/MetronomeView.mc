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
        var center = Graphics.TEXT_JUSTIFY_CENTER | Graphics.TEXT_JUSTIFY_VCENTER;

        dc.setColor(Graphics.COLOR_WHITE, Graphics.COLOR_BLACK);
        dc.clear();
        // Transparent text background so neighbouring texts never cut each other off.
        dc.setColor(Graphics.COLOR_WHITE, Graphics.COLOR_TRANSPARENT);

        dc.drawText(w / 2, Layout.bpmLabelY(h), Graphics.FONT_TINY, WatchUi.loadResource(Rez.Strings.Bpm), center);
        dc.drawText(w / 2, Layout.bpmY(h), Graphics.FONT_NUMBER_MEDIUM, m.bpm.toString(), center);

        // Time signature as a fraction, each number is its own tap target.
        var ny = Layout.numeratorY(h);
        var dy = Layout.denominatorY(h);
        dc.drawText(w / 2, ny, Graphics.FONT_SMALL, m.numerator.toString(), center);
        dc.drawLine(w / 2 - w * 0.06, (ny + dy) / 2, w / 2 + w * 0.06, (ny + dy) / 2);
        dc.drawText(w / 2, dy, Graphics.FONT_SMALL, m.denominator.toString(), center);

        // One dot per beat: hard is filled orange, soft is half filled, off is an outline.
        var pts = Layout.dotCenters(m.numerator, w, h);
        var r = Layout.dotRadius(w, h);
        for (var i = 0; i < pts.size(); i++) {
            var x = pts[i][0];
            var y = pts[i][1];
            var state = m.pattern[i];
            if (state == 2) {
                dc.setColor(Graphics.COLOR_ORANGE, Graphics.COLOR_BLACK);
                dc.fillCircle(x, y, r);
            } else if (state == 1) {
                dc.setColor(Graphics.COLOR_WHITE, Graphics.COLOR_BLACK);
                dc.drawCircle(x, y, r);
                dc.fillCircle(x, y, r / 2);
            } else {
                dc.setColor(Graphics.COLOR_LT_GRAY, Graphics.COLOR_BLACK);
                dc.drawCircle(x, y, r);
            }
            // Ring around the beat that just played.
            if (m.running && i == m.beat) {
                dc.setColor(Graphics.COLOR_WHITE, Graphics.COLOR_BLACK);
                dc.drawCircle(x, y, r + 4);
            }
        }

        dc.setColor(Graphics.COLOR_LT_GRAY, Graphics.COLOR_TRANSPARENT);
        var status = m.running ? Rez.Strings.Running : Rez.Strings.Stopped;
        dc.drawText(w / 2, Layout.statusY(h), Graphics.FONT_XTINY, WatchUi.loadResource(status), center);
    }
}
