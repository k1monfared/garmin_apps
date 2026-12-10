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

        // Time signature on one line, each number is its own tap target.
        var fy = Layout.fractionY(h);
        dc.drawText(w / 2 - 14, fy, Graphics.FONT_SMALL, m.numerator.toString(), Graphics.TEXT_JUSTIFY_RIGHT | Graphics.TEXT_JUSTIFY_VCENTER);
        dc.drawText(w / 2, fy, Graphics.FONT_SMALL, "/", center);
        dc.drawText(w / 2 + 14, fy, Graphics.FONT_SMALL, m.denominator.toString(), Graphics.TEXT_JUSTIFY_LEFT | Graphics.TEXT_JUSTIFY_VCENTER);

        // BPM number with its small unit label to the right, together centered.
        var bpmText = m.bpm.toString();
        var unit = WatchUi.loadResource(Rez.Strings.Bpm);
        var numW = dc.getTextWidthInPixels(bpmText, Graphics.FONT_NUMBER_MEDIUM);
        var unitW = dc.getTextWidthInPixels(unit, Graphics.FONT_XTINY);
        var x0 = (w - (numW + 8 + unitW)) / 2;
        var by = Layout.bpmY(h);
        dc.drawText(x0, by, Graphics.FONT_NUMBER_MEDIUM, bpmText, Graphics.TEXT_JUSTIFY_LEFT | Graphics.TEXT_JUSTIFY_VCENTER);
        dc.setColor(Graphics.COLOR_LT_GRAY, Graphics.COLOR_TRANSPARENT);
        dc.drawText(x0 + numW + 8, by + h * 0.04, Graphics.FONT_XTINY, unit, Graphics.TEXT_JUSTIFY_LEFT | Graphics.TEXT_JUSTIFY_VCENTER);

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
