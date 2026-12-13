package com.k1monfared.metronome

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * All the state of the app. The editor draft [current] is always a valid preset, because every
 * edit goes through the clamping helpers. Results of actions end up in [message] for a snackbar.
 */
class MainViewModel(
    private val store: PresetStore,
    private val watchLink: WatchLink,
    scope: CoroutineScope? = null,
) : ViewModel() {
    private val scope: CoroutineScope = scope ?: viewModelScope

    private val _current = MutableStateFlow(Preset.default())
    val current: StateFlow<Preset> = _current

    private val _presets = MutableStateFlow(store.loadAll())
    val presets: StateFlow<List<Preset>> = _presets

    val link: StateFlow<LinkStatus> get() = watchLink.status
    val watch: StateFlow<WatchState?> get() = watchLink.watchState

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message

    // Editing

    private fun edit(change: (Preset) -> Preset) {
        _current.value = change(_current.value)
    }

    fun setBpm(v: Int) = edit { it.withBpm(v) }
    fun setBeats(n: Int) = edit { it.withBeats(n) }
    fun cycleBeat(i: Int) = edit { it.withBeatCycled(i) }
    fun setFeedback(v: Int) = edit { if (v in Limits.FEEDBACKS.indices) it.copy(feedback = v) else it }
    fun setPrimaryTone(v: Int) = edit { if (v in Limits.TONES.indices) it.copy(primaryTone = v) else it }
    fun setSecondaryTone(v: Int) = edit { if (v in Limits.TONES.indices) it.copy(secondaryTone = v) else it }
    fun setVibration(v: Int) = edit { if (v in Limits.VIBRATIONS) it.copy(vibration = v) else it }
    fun setStep(v: Int) = edit { if (v in Limits.STEPS) it.copy(step = v) else it }

    // Saved presets

    private fun refresh() {
        _presets.value = store.loadAll()
    }

    fun saveCurrent(name: String) {
        if (name.isBlank()) {
            say("Give the preset a name first.")
            return
        }
        if (store.save(_current.value.copy(name = name))) {
            refresh()
            say("Saved ${name.trim()}.")
        } else {
            say("The preset could not be saved.")
        }
    }

    fun load(name: String) {
        val p = _presets.value.firstOrNull { it.name == name } ?: return
        _current.value = p
    }

    fun delete(name: String) {
        store.delete(name)
        refresh()
    }

    fun rename(old: String, new: String) {
        if (store.rename(old, new)) refresh() else say("That name is empty or already used.")
    }

    // The watch

    fun sendCurrent() = sendPresetData(_current.value)

    fun sendPreset(name: String) {
        val p = _presets.value.firstOrNull { it.name == name } ?: return
        sendPresetData(p)
    }

    fun startWatch() = sendMessage(startMessage(), "Start sent.")
    fun stopWatch() = sendMessage(stopMessage(), "Stop sent.")

    private fun sendPresetData(p: Preset) {
        if (!p.isValid()) {
            say("That preset is not valid.")
            return
        }
        sendMessage(p.toWire(), "Sent to the watch.")
    }

    private fun sendMessage(wire: Map<String, Any>, success: String) {
        val blocked = notReadyReason(link.value)
        if (blocked != null) {
            say(blocked)
            return
        }
        scope.launch {
            say(
                when (val r = watchLink.send(wire)) {
                    SendResult.Delivered -> success
                    is SendResult.Failed -> r.reason
                },
            )
        }
    }

    fun consumeMessage() {
        _message.value = null
    }

    private fun say(text: String) {
        _message.value = text
    }
}

/** Why nothing can be sent right now, or null when the link is ready. */
fun notReadyReason(status: LinkStatus): String? = when (status) {
    is LinkStatus.Ready -> null
    is LinkStatus.Unavailable -> status.reason
    LinkStatus.NoWatch -> "No watch is connected."
    LinkStatus.Searching -> "Still looking for the watch."
    is LinkStatus.AppMissing -> "The metronome is not installed on the watch."
}
