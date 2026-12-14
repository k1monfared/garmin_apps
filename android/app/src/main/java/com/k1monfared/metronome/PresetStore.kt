package com.k1monfared.metronome

import java.io.File
import org.json.JSONArray
import org.json.JSONObject

/** Where saved presets live. Names are unique and trimmed. */
interface PresetStore {
    fun loadAll(): List<Preset>

    /** False for a blank name or an invalid preset. A saved preset with the same name is replaced in place. */
    fun save(preset: Preset): Boolean
    fun delete(name: String)

    /** False for a blank new name, an unknown old name or a new name that is already taken. */
    fun rename(old: String, new: String): Boolean

    /** The preset being edited when the app was last used, saved or not. */
    fun loadDraft(): Preset? = null
    fun saveDraft(preset: Preset) {}
}

/** The shared rules, so the file store and the test store cannot drift apart. */
abstract class ListPresetStore : PresetStore {
    protected abstract fun read(): List<Preset>
    protected abstract fun write(list: List<Preset>)

    override fun loadAll(): List<Preset> = read()

    override fun save(preset: Preset): Boolean {
        val clean = preset.copy(name = preset.name.trim())
        if (clean.name.isEmpty() || !clean.isValid()) return false
        val list = read().toMutableList()
        val at = list.indexOfFirst { it.name == clean.name }
        if (at >= 0) list[at] = clean else list.add(clean)
        write(list)
        return true
    }

    override fun delete(name: String) {
        write(read().filterNot { it.name == name })
    }

    override fun rename(old: String, new: String): Boolean {
        val target = new.trim()
        val list = read().toMutableList()
        val at = list.indexOfFirst { it.name == old }
        if (target.isEmpty() || at < 0 || list.any { it.name == target }) return false
        list[at] = list[at].copy(name = target)
        write(list)
        return true
    }
}

class MemoryPresetStore : ListPresetStore() {
    private var items: List<Preset> = emptyList()
    private var draft: Preset? = null
    override fun loadDraft() = draft
    override fun saveDraft(preset: Preset) { draft = preset }
    override fun read() = items
    override fun write(list: List<Preset>) { items = list }
}

/** A JSON file, written to a temp file first and then renamed so a crash never leaves half a list. */
class FilePresetStore(private val file: File) : ListPresetStore() {
    override fun read(): List<Preset> = try {
        if (!file.exists()) {
            emptyList()
        } else {
            val arr = JSONObject(file.readText()).getJSONArray("presets")
            PresetJson.parseAll(arr)
        }
    } catch (e: Exception) {
        emptyList()
    }

    private val draftFile = File(file.parentFile, "draft.json")

    override fun loadDraft(): Preset? = try {
        if (draftFile.exists()) PresetJson.parse(JSONObject(draftFile.readText())).takeIf { it.isValid() } else null
    } catch (e: Exception) {
        null
    }

    override fun saveDraft(preset: Preset) {
        try { draftFile.writeText(PresetJson.encode(preset).toString()) } catch (e: Exception) { /* the draft is a convenience */ }
    }

    override fun write(list: List<Preset>) {
        val arr = JSONArray()
        list.forEach { arr.put(PresetJson.encode(it)) }
        val text = JSONObject().put("version", 2).put("presets", arr).toString()
        val tmp = File(file.parentFile, file.name + ".tmp")
        tmp.writeText(text)
        if (!tmp.renameTo(file)) {
            file.writeText(text)
            tmp.delete()
        }
    }
}

/** One preset as JSON and back, shared by the saved list and by export files. */
object PresetJson {
    private fun encodeSound(s: Sound) = JSONObject()
        .put("feedback", s.feedback)
        .put("primaryTone", s.primaryTone)
        .put("secondaryTone", s.secondaryTone)
        .put("vibration", s.vibration)

    fun encode(p: Preset) = JSONObject()
        .put("name", p.name)
        .put("bpm", p.bpm)
        .put("beats", p.beats)
        .put("pattern", JSONArray(p.pattern))
        .put("phone", encodeSound(p.phone))
        .put("watch", encodeSound(p.watch))
        .put("step", p.step)

    private fun parseSound(o: JSONObject) = Sound(
        feedback = o.getInt("feedback"),
        primaryTone = o.getInt("primaryTone"),
        secondaryTone = o.getInt("secondaryTone"),
        vibration = o.getInt("vibration"),
    )

    /** Files written before the phone made sound have one sound at the top level, it goes to both sides. */
    fun parse(o: JSONObject): Preset {
        val arr = o.getJSONArray("pattern")
        val phone = if (o.has("phone")) parseSound(o.getJSONObject("phone")) else parseSound(o)
        val watch = if (o.has("watch")) parseSound(o.getJSONObject("watch")) else parseSound(o)
        return Preset(
            name = o.getString("name"),
            bpm = o.getInt("bpm"),
            beats = o.getInt("beats"),
            pattern = List(arr.length()) { arr.getInt(it) },
            phone = phone,
            watch = watch,
            step = o.getInt("step"),
        )
    }

    /** Every valid preset in the array. Entries that are damaged, blank named or out of range are skipped. */
    fun parseAll(arr: JSONArray): List<Preset> =
        (0 until arr.length()).mapNotNull { i -> runCatching { parse(arr.getJSONObject(i)) }.getOrNull() }
            .filter { it.name.isNotBlank() && it.isValid() }
}
