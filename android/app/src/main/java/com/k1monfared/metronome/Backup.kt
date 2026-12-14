package com.k1monfared.metronome

import org.json.JSONArray
import org.json.JSONObject

/** Settings read from a settings file. */
data class ImportedSettings(val flash: FlashSettings, val vibrationMethod: VibrationMethod)

/** What importing a list of presets will do: [toSave] are written, [alreadyThere] were skipped as exact copies. */
data class ImportPlan(val toSave: List<Preset>, val alreadyThere: Int)

/**
 * The files the app exports and imports: plain JSON, one for presets and one for settings, each saying
 * what it is so one cannot be imported as the other. Reading never throws, a bad file gives null.
 */
object Backup {
    const val PRESETS_FILE = "metronome-presets.json"
    const val SETTINGS_FILE = "metronome-settings.json"
    /** A file name for one preset: its name with anything but letters, digits, dot, dash and underscore made an underscore. */
    fun presetFileName(name: String): String =
        name.trim().replace(Regex("[^A-Za-z0-9._-]+"), "_").trim('_').ifEmpty { "preset" } + ".json"

    private const val APP = "metronome-presets"
    private const val VERSION = 1

    fun presetsText(presets: List<Preset>): String {
        val arr = JSONArray()
        presets.forEach { arr.put(PresetJson.encode(it)) }
        return JSONObject().put("app", APP).put("kind", "presets").put("version", VERSION).put("presets", arr).toString(2)
    }

    /** The valid presets in a presets file, or null when the text is not a presets file. */
    fun readPresets(text: String): List<Preset>? = try {
        val o = JSONObject(text)
        if (o.optString("app") != APP || o.optString("kind") != "presets") null
        else PresetJson.parseAll(o.getJSONArray("presets"))
    } catch (e: Exception) {
        null
    }

    fun settingsText(flash: FlashSettings, method: VibrationMethod): String = JSONObject()
        .put("app", APP).put("kind", "settings").put("version", VERSION)
        .put("lightUpDots", flash.lightUpDots)
        .put("flashScreen", flash.flashScreen)
        .put("accentColor", flash.accentColor)
        .put("normalColor", flash.normalColor)
        .put("torch", flash.torch.name)
        .put("screenMs", flash.screenMs)
        .put("vibrationMethod", method.name)
        .toString(2)

    /** Settings from a settings file. A missing or unknown value keeps its default. Null when it is not a settings file. */
    fun readSettings(text: String): ImportedSettings? = try {
        val o = JSONObject(text)
        if (o.optString("app") != APP || o.optString("kind") != "settings") {
            null
        } else {
            val d = FlashSettings()
            ImportedSettings(
                FlashSettings(
                    lightUpDots = o.optBoolean("lightUpDots", d.lightUpDots),
                    flashScreen = o.optBoolean("flashScreen", d.flashScreen),
                    accentColor = o.optInt("accentColor", d.accentColor).takeIf { it in FLASH_PALETTE } ?: d.accentColor,
                    normalColor = o.optInt("normalColor", d.normalColor).takeIf { it in FLASH_PALETTE } ?: d.normalColor,
                    torch = TorchMode.entries.firstOrNull { it.name == o.optString("torch") } ?: d.torch,
                    screenMs = o.optInt("screenMs", d.screenMs).takeIf { it in SCREEN_MS_OPTIONS } ?: d.screenMs,
                ),
                VibrationMethod.entries.firstOrNull { it.name == o.optString("vibrationMethod") } ?: VibrationMethod.ALARM,
            )
        }
    } catch (e: Exception) {
        null
    }

    /**
     * A copy of a saved preset is skipped, also when an earlier import saved it as "Name 2". One with the same name but other content is kept under a free
     * name, "Name 2", "Name 3" and so on, so importing never overwrites what is saved.
     */
    fun plan(saved: List<Preset>, incoming: List<Preset>): ImportPlan {
        val taken = saved.map { it.name }.toMutableSet()
        var skipped = 0
        val out = mutableListOf<Preset>()
        for (p in incoming) {
            // Already saved, under its own name or under the "Name 2" an earlier import gave it.
            val numbered = Regex(Regex.escape(p.name) + " \\d+")
            val have = (saved + out).any { it.copy(name = p.name) == p && (it.name == p.name || numbered.matches(it.name)) }
            if (have) { skipped++; continue }
            var name = p.name
            var n = 2
            while (name in taken) name = "${p.name} ${n++}"
            taken += name
            out += p.copy(name = name)
        }
        return ImportPlan(out, skipped)
    }
}
