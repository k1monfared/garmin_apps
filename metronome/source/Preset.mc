import Toybox.Lang;
import Toybox.Test;

// A preset sent from the phone: one flat dictionary. The watch checks every field itself and
// ignores the whole preset if anything is wrong, so a bad message can never change the settings.
module Preset {
    const VERSION = 1;

    function isNumber(v) as Boolean {
        return v instanceof Number;
    }

    function inRange(v, lo as Number, hi as Number) as Boolean {
        return isNumber(v) && v >= lo && v <= hi;
    }

    function inList(v, options as Array) as Boolean {
        return isNumber(v) && options.indexOf(v) >= 0;
    }

    // config is the parsed config.json, so the limits live in one place.
    function isValid(d, config as Dictionary) as Boolean {
        if (!(d instanceof Dictionary)) { return false; }
        if (d["version"] != VERSION) { return false; }
        var bpm = config["bpm"] as Dictionary;
        var beats = config["numerator"] as Dictionary;
        return inRange(d["bpm"], bpm["min"], bpm["max"])
            && inRange(d["beats"], beats["min"], beats["max"])
            && Bar.isValid(d["pattern"], d["beats"])
            && inRange(d["feedback"], 0, 3)
            && inRange(d["primaryTone"], 0, Bar.toneCount() - 1)
            && inRange(d["secondaryTone"], 0, Bar.toneCount() - 1)
            && inList(d["vibration"], (config["vibration"] as Dictionary)["options"])
            && inList(d["step"], (config["step"] as Dictionary)["options"]);
    }
}

function goodPreset() as Dictionary {
    return {
        "m" => 1, "version" => 1, "bpm" => 120, "beats" => 3, "pattern" => [2, 0, 1],
        "feedback" => 1, "primaryTone" => 2, "secondaryTone" => 1, "vibration" => 50, "step" => 5
    };
}

function testConfig() as Dictionary {
    return {
        "bpm" => { "min" => 2, "max" => 500 },
        "numerator" => { "min" => 1, "max" => 16 },
        "step" => { "options" => [1, 2, 5, 10, 20] },
        "vibration" => { "options" => [25, 50, 75, 100] }
    };
}

(:test)
function testPresetValidAccepts(logger as Logger) as Boolean {
    return Preset.isValid(goodPreset(), testConfig());
}

(:test)
function testPresetRejectsWrongVersion(logger as Logger) as Boolean {
    var d = goodPreset();
    d["version"] = 2;
    var e = goodPreset();
    e.remove("version");
    return !Preset.isValid(d, testConfig()) && !Preset.isValid(e, testConfig());
}

(:test)
function testPresetRejectsPatternLengthMismatch(logger as Logger) as Boolean {
    var d = goodPreset();
    d["pattern"] = [2, 1];
    var e = goodPreset();
    e["pattern"] = [2, 1, 1, 1];
    var f = goodPreset();
    f["pattern"] = [2, 1, 5];
    return !Preset.isValid(d, testConfig()) && !Preset.isValid(e, testConfig()) && !Preset.isValid(f, testConfig());
}

(:test)
function testPresetRejectsOutOfRange(logger as Logger) as Boolean {
    var keys = ["bpm", "bpm", "beats", "beats", "step", "vibration", "feedback", "primaryTone", "secondaryTone"];
    var bad = [1, 501, 0, 17, 3, 60, 4, 4, 4];
    for (var i = 0; i < keys.size(); i++) {
        var d = goodPreset();
        d[keys[i]] = bad[i];
        if (keys[i].equals("beats")) { d["pattern"] = (bad[i] == 0) ? [] : [2, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1]; }
        if (Preset.isValid(d, testConfig())) {
            logger.debug("accepted bad " + keys[i] + " " + bad[i]);
            return false;
        }
    }
    return true;
}

(:test)
function testPresetRejectsWrongTypes(logger as Logger) as Boolean {
    var d = goodPreset();
    d["bpm"] = "120";
    var e = goodPreset();
    e["step"] = 5.0;
    return !Preset.isValid(d, testConfig()) && !Preset.isValid(e, testConfig());
}

(:test)
function testPresetRejectsMissingField(logger as Logger) as Boolean {
    var names = ["bpm", "beats", "pattern", "feedback", "primaryTone", "secondaryTone", "vibration", "step"];
    for (var i = 0; i < names.size(); i++) {
        var d = goodPreset();
        d.remove(names[i]);
        if (Preset.isValid(d, testConfig())) { return false; }
    }
    return true;
}

(:test)
function testPresetRejectsNotADictionary(logger as Logger) as Boolean {
    return !Preset.isValid(null, testConfig()) && !Preset.isValid("preset", testConfig())
        && !Preset.isValid([1, 2], testConfig()) && !Preset.isValid(5, testConfig());
}

(:test)
function testPresetAcceptsSilentFeedback(logger as Logger) as Boolean {
    var d = goodPreset();
    d["feedback"] = 3;
    var e = goodPreset();
    e["feedback"] = 4;
    return Preset.isValid(d, testConfig()) && !Preset.isValid(e, testConfig());
}
