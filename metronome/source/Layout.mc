import Toybox.Lang;
import Toybox.Math;
import Toybox.Test;

// Screen geometry shared by drawing and tap handling, all as fractions of the screen.
module Layout {
    function bpmLabelY(h as Number) as Number { return (h * 0.25).toNumber(); }
    function bpmY(h as Number) as Number { return (h * 0.40).toNumber(); }
    function numeratorY(h as Number) as Number { return (h * 0.55).toNumber(); }
    function denominatorY(h as Number) as Number { return (h * 0.64).toNumber(); }
    function statusY(h as Number) as Number { return (h * 0.93).toNumber(); }

    function dotRadius(w as Number, h as Number) as Number {
        return (h * 0.032).toNumber();
    }

    // Horizontal gap between neighbouring dots, tighter when there are two rows.
    function gapFor(count as Number, w as Number) as Number {
        return (w * (count <= 8 ? 0.10 : 0.085)).toNumber();
    }

    function addRow(pts as Array, n as Number, y as Number, gap as Number, w as Number) as Void {
        var x0 = w / 2.0 - gap * (n - 1) / 2.0;
        for (var i = 0; i < n; i++) {
            pts.add([(x0 + gap * i).toNumber(), y]);
        }
    }

    // One row up to 8 dots, then two rows with the top row taking the extra dot.
    function dotCenters(count as Number, w as Number, h as Number) as Array {
        var pts = [];
        var gap = gapFor(count, w);
        if (count <= 8) {
            addRow(pts, count, (h * 0.77).toNumber(), gap, w);
        } else {
            var top = (count + 1) / 2;
            addRow(pts, top, (h * 0.74).toNumber(), gap, w);
            addRow(pts, count - top, (h * 0.85).toNumber(), gap, w);
        }
        return pts;
    }

    // What a tap at (x, y) landed on: :dot with :index, :numerator, :denominator, or :none.
    function hitTest(x as Number, y as Number, count as Number, w as Number, h as Number) as Dictionary {
        var pts = dotCenters(count, w, h);
        var reach = gapFor(count, w) * 0.6;
        var best = -1;
        var bestDist = reach;
        for (var i = 0; i < pts.size(); i++) {
            var dx = x - pts[i][0];
            var dy = y - pts[i][1];
            var d = Math.sqrt(dx * dx + dy * dy);
            if (d <= bestDist) {
                best = i;
                bestDist = d;
            }
        }
        if (best >= 0) {
            return {:target => :dot, :index => best};
        }
        if ((x - w / 2).abs() <= w * 0.15) {
            if ((y - numeratorY(h)).abs() <= h * 0.05) { return {:target => :numerator}; }
            if ((y - denominatorY(h)).abs() <= h * 0.05) { return {:target => :denominator}; }
        }
        return {:target => :none};
    }
}

(:test)
function testDotCenters7(logger as Logger) as Boolean {
    var w = 454;
    var h = 454;
    var pts = Layout.dotCenters(7, w, h);
    var r = Layout.dotRadius(w, h);
    if (pts.size() != 7) { return false; }
    for (var i = 0; i < 7; i++) {
        var dx = pts[i][0] - w / 2;
        var dy = pts[i][1] - h / 2;
        if (Math.sqrt(dx * dx + dy * dy) + r > w / 2) { return false; }
        for (var j = i + 1; j < 7; j++) {
            var ex = pts[i][0] - pts[j][0];
            var ey = pts[i][1] - pts[j][1];
            if (Math.sqrt(ex * ex + ey * ey) <= 2 * r) { return false; }
        }
    }
    return true;
}

(:test)
function testDotCenters16(logger as Logger) as Boolean {
    var w = 454;
    var h = 454;
    var pts = Layout.dotCenters(16, w, h);
    var r = Layout.dotRadius(w, h);
    if (pts.size() != 16) { return false; }
    var rows = {};
    for (var i = 0; i < 16; i++) {
        rows[pts[i][1]] = true;
        var dx = pts[i][0] - w / 2;
        var dy = pts[i][1] - h / 2;
        if (Math.sqrt(dx * dx + dy * dy) + r > w / 2) { return false; }
        for (var j = i + 1; j < 16; j++) {
            var ex = pts[i][0] - pts[j][0];
            var ey = pts[i][1] - pts[j][1];
            if (Math.sqrt(ex * ex + ey * ey) < w * 0.08) { return false; }
        }
    }
    return rows.size() == 2;
}

(:test)
function testHitEveryDot16(logger as Logger) as Boolean {
    var pts = Layout.dotCenters(16, 454, 454);
    for (var i = 0; i < 16; i++) {
        var hit = Layout.hitTest(pts[i][0], pts[i][1], 16, 454, 454);
        if (hit[:target] != :dot || hit[:index] != i) { return false; }
    }
    return true;
}

(:test)
function testHitFractionAndNone(logger as Logger) as Boolean {
    var num = Layout.hitTest(227, Layout.numeratorY(454), 7, 454, 454);
    var den = Layout.hitTest(227, Layout.denominatorY(454), 7, 454, 454);
    var none = Layout.hitTest(10, 10, 7, 454, 454);
    return num[:target] == :numerator && den[:target] == :denominator && none[:target] == :none;
}
