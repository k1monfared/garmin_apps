import Toybox.Lang;
import Toybox.Math;
import Toybox.Test;

// Screen geometry shared by drawing and tap handling, all as fractions of the screen.
// Top to bottom: the beat count, the BPM number, then the dots with the
// rest of the screen to themselves, then the status text.
module Layout {
    function countY(h as Number) as Number { return (h * 0.24).toNumber(); }
    function bpmY(h as Number) as Number { return (h * 0.41).toNumber(); }
    function statusY(h as Number) as Number { return (h * 0.93).toNumber(); }

    // Small menu hint on the left edge, level with the physical UP button where a
    // long press opens Settings. Returns [left, top, right, bottom].
    function menuIconBox(w as Number, h as Number) as Array {
        return [(w * 0.045).toNumber(), (h * 0.47).toNumber(), (w * 0.115).toNumber(), (h * 0.53).toNumber()];
    }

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

    // A row of n dots split into two even groups (the left one takes the extra dot)
    // with a small spacer between them, so 6 reads as 3 + 3 and 8 as 4 + 4.
    function addRow(pts as Array, n as Number, y as Number, gap as Number, w as Number) as Void {
        var left = (n + 1) / 2;
        var spacer = n > 1 ? (gap * 0.15).toNumber() : 0;
        var x0 = w / 2.0 - (gap * (n - 1) + spacer) / 2.0;
        for (var i = 0; i < n; i++) {
            var x = x0 + gap * i + (i >= left ? spacer : 0);
            pts.add([(x + 0.5).toNumber(), y]);
        }
    }

    // One row up to 8 dots, then two even rows with the top row taking the extra dot,
    // each row grouped the same way.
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

    // The box drawn around an item that can take the focus on a watch without touch, as
    // [left, top, width, height]. item is one of the NAV_ constants.
    function focusRect(item as Number, count as Number, w as Number, h as Number) as Array {
        if (item == NAV_SETTINGS) {
            var box = menuIconBox(w, h);
            var pad = (w * 0.01).toNumber();
            return [box[0] - pad, box[1] - pad, box[2] - box[0] + 2 * pad, box[3] - box[1] + 2 * pad];
        }
        if (item == NAV_DOTS) {
            var pts = dotCenters(count, w, h);
            var reach = dotRadius(w, h) + (w * 0.012).toNumber();
            var x0 = pts[0][0];
            var x1 = pts[0][0];
            var y0 = pts[0][1];
            var y1 = pts[0][1];
            for (var i = 1; i < pts.size(); i++) {
                if (pts[i][0] < x0) { x0 = pts[i][0]; }
                if (pts[i][0] > x1) { x1 = pts[i][0]; }
                if (pts[i][1] < y0) { y0 = pts[i][1]; }
                if (pts[i][1] > y1) { y1 = pts[i][1]; }
            }
            return [x0 - reach, y0 - reach, x1 - x0 + 2 * reach, y1 - y0 + 2 * reach];
        }
        var cy = countY(h);
        var bw = 0.44;
        var bh = 0.12;
        if (item == NAV_TEMPO) {
            cy = bpmY(h);
            bw = 0.62;
            bh = 0.17;
        } else if (item == NAV_START) {
            cy = statusY(h);
            bw = 0.46;
            bh = 0.09;
        }
        var width = (w * bw).toNumber();
        var height = (h * bh).toNumber();
        return [(w - width) / 2, cy - height / 2, width, height];
    }

    // What a tap at (x, y) landed on: :dot with :index, :count (the beat count at
    // the top, :countDown on its left half and :countUp on its right half), :menu (the icon on the left edge), or :none. The nearest dot always wins, so there are no dead gaps
    // between dots.
    function hitTest(x as Number, y as Number, count as Number, w as Number, h as Number) as Dictionary {
        // The menu icon gets a thumb-sized area around it, checked before the dots.
        var box = menuIconBox(w, h);
        var pad = (w * 0.035).toNumber();
        if (x >= box[0] - pad && x <= box[2] + pad && y >= box[1] - pad && y <= box[3] + pad) {
            return {:target => :menu};
        }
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
        if ((y - countY(h)).abs() <= h * 0.08 && (x - w / 2).abs() <= w * 0.24) {
            return {:target => x < w / 2 ? :countDown : :countUp};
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
    var y = Layout.countY(454);
    var left = Layout.hitTest(227 - 20, y, 7, 454, 454);
    var right = Layout.hitTest(227 + 20, y, 7, 454, 454);
    var none = Layout.hitTest(10, 10, 7, 454, 454);
    return left[:target] == :countDown && right[:target] == :countUp && none[:target] == :none;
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

// Horizontal distance from dot i to dot i + 1.
function stepAt(pts as Array, i as Number) as Number {
    return pts[i + 1][0] - pts[i][0];
}

(:test)
function testSixIsThreeAndThree(logger as Logger) as Boolean {
    var p = Layout.dotCenters(6, 280, 280);
    return stepAt(p, 0) == stepAt(p, 1) && stepAt(p, 3) == stepAt(p, 4)
        && stepAt(p, 2) > stepAt(p, 1) && p[0][1] == p[5][1];
}

(:test)
function testEightIsFourAndFour(logger as Logger) as Boolean {
    var p = Layout.dotCenters(8, 280, 280);
    return stepAt(p, 3) > stepAt(p, 2) && stepAt(p, 3) > stepAt(p, 4)
        && stepAt(p, 0) == stepAt(p, 1) && stepAt(p, 4) == stepAt(p, 5);
}

(:test)
function testSevenIsFourAndThree(logger as Logger) as Boolean {
    var p = Layout.dotCenters(7, 280, 280);
    return stepAt(p, 3) > stepAt(p, 2) && stepAt(p, 3) > stepAt(p, 4);
}

(:test)
function testTwelveIsTwoRowsOfThreeAndThree(logger as Logger) as Boolean {
    var p = Layout.dotCenters(12, 280, 280);
    return p[0][1] == p[5][1] && p[6][1] == p[11][1] && p[6][1] > p[0][1]
        && stepAt(p, 2) > stepAt(p, 1) && stepAt(p, 8) > stepAt(p, 7)
        && stepAt(p, 0) == stepAt(p, 1) && stepAt(p, 6) == stepAt(p, 7);
}

(:test)
function testSingleDotIsCentered(logger as Logger) as Boolean {
    var p = Layout.dotCenters(1, 280, 280);
    return p.size() == 1 && (p[0][0] - 140).abs() <= 1;
}

(:test)
function testRowsStayCentered(logger as Logger) as Boolean {
    var counts = [2, 6, 7, 8];
    for (var k = 0; k < counts.size(); k++) {
        var p = Layout.dotCenters(counts[k], 280, 280);
        if ((p[0][0] + p[p.size() - 1][0] - 280).abs() > 1) { return false; }
    }
    return true;
}

(:test)
function testMenuIconStaysClearOfDots(logger as Logger) as Boolean {
    var sizes = [260, 280];
    for (var s = 0; s < sizes.size(); s++) {
        var w = sizes[s];
        var box = Layout.menuIconBox(w, w);
        // The icon sits on the left edge, inside the round screen.
        var cx = (box[0] + box[2]) / 2 - w / 2;
        var cy = (box[1] + box[3]) / 2 - w / 2;
        if (Math.sqrt(cx * cx + cy * cy) > w / 2 - 4) { return false; }
        for (var n = 1; n <= 16; n++) {
            var pts = Layout.dotCenters(n, w, w);
            var r = Layout.dotRadius(w, w) + 4;
            for (var i = 0; i < pts.size(); i++) {
                var nearX = pts[i][0] < box[0] ? box[0] : (pts[i][0] > box[2] ? box[2] : pts[i][0]);
                var nearY = pts[i][1] < box[1] ? box[1] : (pts[i][1] > box[3] ? box[3] : pts[i][1]);
                var dx = pts[i][0] - nearX;
                var dy = pts[i][1] - nearY;
                if (Math.sqrt(dx * dx + dy * dy) < r) { return false; }
            }
        }
    }
    return true;
}

(:test)
function testGroupGapIsSubtle(logger as Logger) as Boolean {
    var p = Layout.dotCenters(8, 280, 280);
    var normal = stepAt(p, 0);
    var extra = stepAt(p, 3) - normal;
    // Still visible (at least 3 px) but well under a quarter of a normal step.
    return extra >= 3 && extra * 4 < normal;
}

(:test)
function testTapOnMenuIconOpensMenu(logger as Logger) as Boolean {
    var sizes = [260, 280, 454];
    for (var s = 0; s < sizes.size(); s++) {
        var w = sizes[s];
        var box = Layout.menuIconBox(w, w);
        var cx = (box[0] + box[2]) / 2;
        var cy = (box[1] + box[3]) / 2;
        // The icon centre and a thumb's width around it all count as the menu,
        // at every beat count, and no dot centre is ever taken by the menu.
        for (var n = 1; n <= 16; n++) {
            if (Layout.hitTest(cx, cy, n, w, w)[:target] != :menu) { return false; }
            if (Layout.hitTest(box[0] - 4, cy, n, w, w)[:target] != :menu) { return false; }
            var pts = Layout.dotCenters(n, w, w);
            for (var i = 0; i < pts.size(); i++) {
                if (Layout.hitTest(pts[i][0], pts[i][1], n, w, w)[:target] != :dot) { return false; }
            }
        }
    }
    return true;
}

function rectsOverlap(a as Array, b as Array) as Boolean {
    return a[0] < b[0] + b[2] && b[0] < a[0] + a[2] && a[1] < b[1] + b[3] && b[1] < a[1] + a[3];
}

(:test)
function testFocusBoxesStayOnScreen(logger as Logger) as Boolean {
    var sizes = [[176, 176], [163, 156], [166, 166], [208, 208], [240, 240], [280, 280], [390, 390], [454, 454]];
    var counts = [1, 4, 8, 9, 16];
    for (var s = 0; s < sizes.size(); s++) {
        for (var c = 0; c < counts.size(); c++) {
            for (var item = 0; item < NAV_ITEMS; item++) {
                var r = Layout.focusRect(item, counts[c], sizes[s][0], sizes[s][1]);
                if (r[0] < 0 || r[1] < 0 || r[0] + r[2] > sizes[s][0] || r[1] + r[3] > sizes[s][1]) {
                    logger.debug("off screen " + item + " " + counts[c] + " " + sizes[s] + " " + r);
                    return false;
                }
            }
        }
    }
    return true;
}

(:test)
function testFocusBoxesNeverOverlap(logger as Logger) as Boolean {
    var sizes = [[176, 176], [163, 156], [166, 166], [208, 208], [240, 240], [280, 280], [390, 390], [454, 454]];
    var counts = [1, 4, 8, 9, 16];
    for (var s = 0; s < sizes.size(); s++) {
        for (var c = 0; c < counts.size(); c++) {
            for (var i = 0; i < NAV_ITEMS; i++) {
                for (var j = i + 1; j < NAV_ITEMS; j++) {
                    var a = Layout.focusRect(i, counts[c], sizes[s][0], sizes[s][1]);
                    var b = Layout.focusRect(j, counts[c], sizes[s][0], sizes[s][1]);
                    if (rectsOverlap(a, b)) {
                        logger.debug("overlap " + i + " " + j + " " + counts[c] + " " + sizes[s]);
                        return false;
                    }
                }
            }
        }
    }
    return true;
}
