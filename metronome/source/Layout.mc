import Toybox.Lang;
import Toybox.Math;
import Toybox.Test;

// Screen geometry shared by drawing and tap handling, all as fractions of the screen.
// Top to bottom: the fraction on one line, the BPM number, then the dots with the
// rest of the screen to themselves, then the status text.
module Layout {
    function fractionY(h as Number) as Number { return (h * 0.24).toNumber(); }
    function bpmY(h as Number) as Number { return (h * 0.41).toNumber(); }
    function statusY(h as Number) as Number { return (h * 0.93).toNumber(); }

    function dotRadius(w as Number, h as Number) as Number {
        return (h * 0.045).toNumber();
    }

    // Horizontal gap between neighbouring dots, tighter when there are two rows.
    function gapFor(count as Number, w as Number) as Number {
        return (w * (count <= 8 ? 0.11 : 0.095)).toNumber();
    }

    function rowSeparation(h as Number) as Number {
        return (h * 0.18).toNumber();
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
            addRow(pts, count, (h * 0.67).toNumber(), gap, w);
        } else {
            var top = (count + 1) / 2;
            addRow(pts, top, (h * 0.60).toNumber(), gap, w);
            addRow(pts, count - top, (h * 0.78).toNumber(), gap, w);
        }
        return pts;
    }

    // What a tap at (x, y) landed on: :dot with :index, :numerator (left of the
    // slash), :denominator (right of it), or :none. The nearest dot always wins, so
    // there are no dead gaps between dots.
    function hitTest(x as Number, y as Number, count as Number, w as Number, h as Number) as Dictionary {
        var pts = dotCenters(count, w, h);
        var gap = gapFor(count, w);
        var sep = rowSeparation(h);
        var reach = (count <= 8 ? gap : (gap > sep ? gap : sep)) * 0.75;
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
        if ((y - fractionY(h)).abs() <= h * 0.08) {
            if (x < w / 2 && x >= w / 2 - w * 0.24) { return {:target => :numerator}; }
            if (x >= w / 2 && x <= w / 2 + w * 0.24) { return {:target => :denominator}; }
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
    var y = Layout.fractionY(454);
    var num = Layout.hitTest(227 - 20, y, 7, 454, 454);
    var den = Layout.hitTest(227 + 20, y, 7, 454, 454);
    var none = Layout.hitTest(10, 10, 7, 454, 454);
    return num[:target] == :numerator && den[:target] == :denominator && none[:target] == :none;
}

function dotsFit(count as Number, w as Number) as Boolean {
    var pts = Layout.dotCenters(count, w, w);
    var r = Layout.dotRadius(w, w);
    if (pts.size() != count) { return false; }
    for (var i = 0; i < count; i++) {
        var dx = pts[i][0] - w / 2;
        var dy = pts[i][1] - w / 2;
        if (Math.sqrt(dx * dx + dy * dy) + r > w / 2) { return false; }
        for (var j = i + 1; j < count; j++) {
            var ex = pts[i][0] - pts[j][0];
            var ey = pts[i][1] - pts[j][1];
            if (Math.sqrt(ex * ex + ey * ey) < w * 0.08) { return false; }
        }
    }
    return true;
}

(:test)
function testSixteenDotsFitOnRealScreens(logger as Logger) as Boolean {
    return dotsFit(16, 260) && dotsFit(16, 280) && dotsFit(16, 416);
}

(:test)
function testEveryDotHitOnRealScreens(logger as Logger) as Boolean {
    var sizes = [260, 280];
    for (var s = 0; s < sizes.size(); s++) {
        var w = sizes[s];
        var pts = Layout.dotCenters(16, w, w);
        for (var i = 0; i < 16; i++) {
            var hit = Layout.hitTest(pts[i][0], pts[i][1], 16, w, w);
            if (hit[:target] != :dot || hit[:index] != i) { return false; }
        }
    }
    return true;
}

(:test)
function testTapBetweenDotsPicksNearest(logger as Logger) as Boolean {
    var w = 280;
    var pts = Layout.dotCenters(16, w, w);
    // Just either side of the midpoint between dot 0 and dot 1.
    var mid = (pts[0][0] + pts[1][0]) / 2;
    var a = Layout.hitTest(mid - 2, pts[0][1], 16, w, w);
    var b = Layout.hitTest(mid + 2, pts[0][1], 16, w, w);
    // A fingertip 12 px below a dot in the top row still lands on that dot.
    var c = Layout.hitTest(pts[0][0], pts[0][1] + 12, 16, w, w);
    return a[:index] == 0 && b[:index] == 1 && c[:target] == :dot && c[:index] == 0;
}

(:test)
function testDotsAreBiggerThanBefore(logger as Logger) as Boolean {
    // The old layout had a 9 px radius and a 13 px reach on the 280 px screen.
    return Layout.dotRadius(280, 280) >= 12 && Layout.gapFor(16, 280) >= 26;
}
