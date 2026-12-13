import Toybox.Graphics;
import Toybox.Lang;
import Toybox.System;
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

        var touch = System.getDeviceSettings().isTouchScreen;

        // Menu icon, three short lines level with the UP button. Tap it, or hold UP, for Settings.
        // Without a touch screen it is one of the items the focus can rest on.
        var box = Layout.menuIconBox(w, h);
        dc.setColor(Graphics.COLOR_LT_GRAY, Graphics.COLOR_TRANSPARENT);
        dc.setPenWidth(2);
        dc.drawLine(box[0], box[1], box[2], box[1]);
        dc.drawLine(box[0], (box[1] + box[3]) / 2, box[2], (box[1] + box[3]) / 2);
        dc.drawLine(box[0], box[3], box[2], box[3]);
        dc.setPenWidth(1);
        dc.setColor(Graphics.COLOR_WHITE, Graphics.COLOR_TRANSPARENT);

        // Beat count with its small label, together centered. The left half lowers it, the right half raises it.
        var cy = Layout.countY(h);
        var countText = m.numerator.toString();
        var beats = WatchUi.loadResource(Rez.Strings.Beats);
        var cw = dc.getTextWidthInPixels(countText, Graphics.FONT_MEDIUM);
        var bw = dc.getTextWidthInPixels(beats, Graphics.FONT_XTINY);
        var cx0 = (w - (cw + 8 + bw)) / 2;
        dc.drawText(cx0, cy, Graphics.FONT_MEDIUM, countText, Graphics.TEXT_JUSTIFY_LEFT | Graphics.TEXT_JUSTIFY_VCENTER);
        dc.setColor(Graphics.COLOR_LT_GRAY, Graphics.COLOR_TRANSPARENT);
        dc.drawText(cx0 + cw + 8, cy + h * 0.015, Graphics.FONT_XTINY, beats, Graphics.TEXT_JUSTIFY_LEFT | Graphics.TEXT_JUSTIFY_VCENTER);

        // Small arrows: left lowers the count, right raises it, dim at the limits. Touch only.
        var range = m.section("numerator");
        if (touch) {
        var ax = (w * 0.2).toNumber();
        var ar = (h * 0.025).toNumber();
        dc.setColor(m.numerator > range["min"] ? Graphics.COLOR_LT_GRAY : Graphics.COLOR_DK_GRAY, Graphics.COLOR_TRANSPARENT);
        dc.fillPolygon([[w / 2 - ax, cy], [w / 2 - ax + ar, cy - ar], [w / 2 - ax + ar, cy + ar]]);
        dc.setColor(m.numerator < range["max"] ? Graphics.COLOR_LT_GRAY : Graphics.COLOR_DK_GRAY, Graphics.COLOR_TRANSPARENT);
        dc.fillPolygon([[w / 2 + ax, cy], [w / 2 + ax - ar, cy - ar], [w / 2 + ax - ar, cy + ar]]);
        }
        dc.setColor(Graphics.COLOR_WHITE, Graphics.COLOR_TRANSPARENT);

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

        // One dot per beat: primary is filled orange, secondary is half filled, off is an outline.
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
        if (touch) {
            var status = m.running ? Rez.Strings.Running : Rez.Strings.Stopped;
            dc.drawText(w / 2, Layout.statusY(h), Graphics.FONT_XTINY, WatchUi.loadResource(status), center);
        } else {
            // The START item: its label says what pressing START will do.
            dc.setColor(Graphics.COLOR_WHITE, Graphics.COLOR_TRANSPARENT);
            var label = m.running ? Rez.Strings.Stop : Rez.Strings.Start;
            dc.drawText(w / 2, Layout.statusY(h), Graphics.FONT_SMALL, WatchUi.loadResource(label), center);
            drawFocus(dc, m, w, h);
        }
    }

    // Without a touch screen: a box on the focused item, thicker while it is being adjusted.
    // Inside the dots, a heavy ring on the dot picked.
    // While the beat runs the only item is START.
    private function drawFocus(dc as Dc, m as Metronome, w as Number, h as Number) as Void {
        var nav = m.nav;
        var item = m.running ? NAV_START : nav.focus;
        dc.setColor(Graphics.COLOR_WHITE, Graphics.COLOR_TRANSPARENT);
        if (!m.running && nav.mode == NAV_INSIDE) {
            var p = Layout.dotCenters(m.numerator, w, h)[nav.dot()];
            dc.setPenWidth(3);
            dc.drawCircle(p[0], p[1], Layout.dotRadius(w, h) + 7);
        } else {
            var r = Layout.focusRect(item, m.numerator, w, h);
            dc.setPenWidth(!m.running && nav.mode == NAV_ADJUST ? 4 : 2);
            dc.drawRoundedRectangle(r[0], r[1], r[2], r[3], 6);
        }
        dc.setPenWidth(1);
    }
}
