package com.k1monfared.metronome

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Which device a sound setting belongs to. */
enum class Side { PHONE, WATCH }

/** Where Start plays. */
enum class StartTarget { PHONE, WATCH, BOTH }

/**
 * All the state of the app. The editor draft [current] is always a valid preset, because every edit goes
 * through the clamping helpers. Results of actions end up in [message] for a snackbar.
 */
@OptIn(FlowPreview::class)
class MainViewModel(
    private val store: PresetStore,
    private val watchLink: WatchLink,
    private val player: Player,
    private val selectionStore: SelectionStore = MemorySelectionStore(),
    private val flash: FlashStore = FlashStore(),
    scope: CoroutineScope? = null,
) : ViewModel() {
    private val scope: CoroutineScope = scope ?: viewModelScope

    // What is playing wins, else what was being edited last time, saved or not.
    private val _current = MutableStateFlow(if (player.playing.value) player.live.value else store.loadDraft() ?: Preset.default())
    val current: StateFlow<Preset> = _current

    private val _presets = MutableStateFlow(store.loadAll())
    val presets: StateFlow<List<Preset>> = _presets

    val link: StateFlow<LinkStatus> get() = watchLink.status
    val devices: StateFlow<List<WatchDevice>> get() = watchLink.devices
    val watchStates: StateFlow<Map<Long, WatchState>> get() = watchLink.watchStates

    val phonePlaying: StateFlow<Boolean> get() = player.playing
    val beat: StateFlow<Int> get() = player.beat

    val flashSettings: StateFlow<FlashSettings> get() = flash.settings
    val beatEvents: SharedFlow<BeatEvent> get() = player.beatEvents
    fun setFlash(change: (FlashSettings) -> FlashSettings) = flash.update(change)

    private val _screenPreviews = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    /** One event each time the user picks a screen flash length, so the screen can show it once. */
    val screenPreviews: SharedFlow<Unit> get() = _screenPreviews

    /** Chooses how long the screen flash lasts and shows it once, whether or not the screen flash is on. */
    fun setScreenMs(ms: Int) {
        if (ms !in SCREEN_MS_OPTIONS) return
        flash.update { it.copy(screenMs = ms) }
        _screenPreviews.tryEmit(Unit)
    }

    private val chosen = MutableStateFlow(selectionStore.load())

    /** The watches the user picked. Nothing picked yet means every watch. */
    val selected: StateFlow<Set<Long>> = combine(chosen, watchLink.devices) { c, d -> c ?: d.map { it.id }.toSet() }
        .stateIn(this.scope, SharingStarted.Eagerly, chosen.value ?: emptySet())

    /** Watches this app started and has not stopped. */
    private val startedWatches = MutableStateFlow<Set<Long>>(emptySet())

    /** True when a watch this app started, or a selected watch, is playing. */
    val watchPlaying: StateFlow<Boolean> = combine(startedWatches, watchLink.watchStates, selected) { s, st, sel ->
        s.isNotEmpty() || sel.any { st[it]?.running == true }
    }.stateIn(this.scope, SharingStarted.Eagerly, false)

    /** True when anything this app controls is playing: the phone, or a selected watch. */
    val running: StateFlow<Boolean> = combine(player.playing, watchPlaying) { p, w -> p || w }
        .stateIn(this.scope, SharingStarted.Eagerly, false)

    private val _follow = MutableStateFlow(selectionStore.loadFollow())

    /** True when every change on the phone is sent to the watches by itself, so the phone is the remote control. */
    val followWatch: StateFlow<Boolean> = _follow

    fun setFollowWatch(on: Boolean) {
        _follow.value = on
        selectionStore.saveFollow(on)
    }

    /** Moves the phone's beats later by [ms], or earlier when negative, to land on the beat of another song. */
    fun shiftBeat(ms: Int) = player.shiftBeat(ms)

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message

    init {
        // The player starts from what is shown, or the draft would be overwritten by the player's default.
        player.update(_current.value)
        // The tempo can be changed from the notification, with or without the screen open. Take it over.
        // A watch that reports it stopped, for example when it was stopped on the watch itself, is no longer ours.
        this.scope.launch {
            watchLink.watchStates.collect { st ->
                val stopped = startedWatches.value.filter { st[it]?.running == false }
                if (stopped.isNotEmpty()) startedWatches.value = startedWatches.value - stopped.toSet()
            }
        }
        // With follow on, a changed preset goes to the watches once the changes pause. It says nothing unless a send fails.
        this.scope.launch {
            combine(_current, _follow) { c, f -> c to f }
                .filter { it.second }
                .map { it.first }
                .distinctUntilChanged()
                .debounce(FOLLOW_DELAY_MS)
                .collect { followSend(it) }
        }
        this.scope.launch {
            player.live.collect { p ->
                val c = _current.value
                if (p.bpm != c.bpm || p.phone != c.phone) {
                    _current.value = c.withBpm(p.bpm).copy(phone = p.phone)
                    store.saveDraft(_current.value)
                }
            }
        }
    }

    // Editing

    private fun edit(change: (Preset) -> Preset) {
        _current.value = change(_current.value)
        store.saveDraft(_current.value)
        player.update(_current.value)
    }

    private fun editSound(side: Side, change: (Sound) -> Sound) = edit {
        if (side == Side.PHONE) it.copy(phone = change(it.phone)) else it.copy(watch = change(it.watch))
    }

    fun setBpm(v: Int) = edit { it.withBpm(v) }
    fun setBeats(n: Int) = edit { it.withBeats(n) }
    fun cycleBeat(i: Int) = edit { it.withBeatCycled(i) }
    fun setStep(v: Int) = edit { if (v in Limits.STEPS) it.copy(step = v) else it }

    /** Sound on or off. Either device may have neither sound nor vibration, then only the lights show the beat. */
    fun toggleSound(side: Side) = editSound(side) { toggled(side, it, sound = !it.beeps, vibration = it.vibrates) }
    fun toggleVibration(side: Side) = editSound(side) { toggled(side, it, sound = it.beeps, vibration = !it.vibrates) }

    private fun toggled(@Suppress("UNUSED_PARAMETER") side: Side, s: Sound, sound: Boolean, vibration: Boolean) =
        s.with(sound, vibration)

    fun toggleCircles() = setFlash { it.copy(lightUpDots = !it.lightUpDots) }
    fun toggleScreen() = setFlash { it.copy(flashScreen = !it.flashScreen) }
    /** The camera light button: off, then every beat, then accent beats only, then off again. */
    fun toggleTorch() = setFlash { it.copy(torch = when (it.torch) { TorchMode.OFF -> TorchMode.EVERY; TorchMode.EVERY -> TorchMode.ACCENT; TorchMode.ACCENT -> TorchMode.OFF }) }
    /** Plays a phone sound once, unless the metronome is running: then it is heard on the next beat anyway. */
    private fun preview(tone: Int, accent: Boolean) {
        if (!player.playing.value) player.previewTone(tone, accent)
    }

    /** Hears the current phone sound again, for when the list is closed without choosing. */
    fun previewCurrent(side: Side, accent: Boolean) {
        if (side != Side.PHONE) return
        val s = _current.value.phone
        preview(if (accent) s.primaryTone else s.secondaryTone, accent)
    }

    private fun toneCount(side: Side) = if (side == Side.PHONE) Limits.PHONE_TONES.size else Limits.WATCH_TONES.size

    /** Picking a phone sound plays it once. The watch sounds are built into the watch and cannot be played here. */
    fun setPrimaryTone(side: Side, v: Int) {
        if (v !in 0 until toneCount(side)) return
        editSound(side) { it.copy(primaryTone = v) }
        if (side == Side.PHONE) preview(v, true)
    }

    fun setSecondaryTone(side: Side, v: Int) {
        if (v !in 0 until toneCount(side)) return
        editSound(side) { it.copy(secondaryTone = v) }
        if (side == Side.PHONE) preview(v, false)
    }
    fun setVibration(side: Side, v: Int) = editSound(side) { if (v in Limits.VIBRATIONS) it.copy(vibration = v) else it }

    fun testVibration() = say(player.testVibration(_current.value.phone.vibration))

    // Saved presets

    private fun refresh() {
        _presets.value = store.loadAll()
    }

    /** The name offered in the save dialog. */
    fun suggestedName(): String = _current.value.defaultName()

    /** A blank name falls back to the descriptive default, so saving never fails for lack of one. */
    fun saveCurrent(name: String) {
        val use = name.ifBlank { suggestedName() }
        if (store.save(_current.value.copy(name = use))) {
            refresh()
            say("Saved ${use.trim()}.")
        } else {
            say("The preset could not be saved.")
        }
    }

    fun load(name: String) {
        val p = _presets.value.firstOrNull { it.name == name } ?: return
        _current.value = p
        store.saveDraft(p)
        player.update(p)
    }

    fun delete(name: String) {
        store.delete(name)
        refresh()
    }

    fun rename(old: String, new: String) {
        if (store.rename(old, new)) refresh() else say("That name is empty or already used.")
    }

    // Export and import

    /** The saved presets as the text of an export file. */
    fun presetsText(): String = Backup.presetsText(_presets.value)

    /** One saved preset as the text of an export file, or null when there is none by that name. */
    fun presetText(name: String): String? = _presets.value.firstOrNull { it.name == name }?.let { Backup.presetsText(listOf(it)) }

    /** Adds the presets of an exported file. Saved ones are never overwritten, see [Backup.plan]. */
    fun importPresets(text: String) {
        val incoming = Backup.readPresets(text)
        if (incoming == null) {
            say("That file is not a presets file from this app.")
            return
        }
        val plan = Backup.plan(_presets.value, incoming)
        val saved = plan.toSave.count { store.save(it) }
        refresh()
        say(importSentence(saved, plan.alreadyThere, incoming.isEmpty()))
    }

    /** Tells the user something in the snackbar, for results the screen produces itself. */
    fun tell(text: String) = say(text)

    // Choosing watches

    private fun choose(ids: Set<Long>) {
        chosen.value = ids
        selectionStore.save(ids)
    }

    fun toggleWatch(id: Long) = choose(if (id in selected.value) selected.value - id else selected.value + id)
    fun selectAllWatches() = choose(devices.value.map { it.id }.toSet())

    // Playing

    /** The Start button: stops everything when something is playing, otherwise starts on the phone. */
    fun toggleStart() {
        if (running.value) stopAll() else startWith(StartTarget.PHONE)
    }

    fun startWith(target: StartTarget) {
        val p = _current.value
        when (target) {
            StartTarget.PHONE -> player.start(p)
            StartTarget.WATCH -> scope.launch { startOnWatches(p) }
            StartTarget.BOTH -> scope.launch {
                // Starts whichever is not playing yet. The watches first. The phone starts when their answer is in,
                // which is as close to together as Bluetooth allows, the two are not beat synchronised.
                if (!watchPlaying.value) startOnWatches(p)
                if (!player.playing.value) player.start(p)
            }
        }
    }

    private suspend fun startOnWatches(p: Preset) {
        val targets = readyTargets() ?: return
        val ids = targets.map { it.id }.toSet()
        val presetResults = watchLink.send(p.toWire(), ids)
        val delivered = presetResults.filterValues { it is SendResult.Delivered }.keys
        val startResults = if (delivered.isEmpty()) emptyMap() else watchLink.send(startMessage(), delivered)
        startedWatches.value = startedWatches.value + startResults.filterValues { it is SendResult.Delivered }.keys
        val failedPreset = presetResults.filterValues { it is SendResult.Failed }
        say(describeSend("Started on", startResults + failedPreset, devices.value))
    }

    fun stopAll() {
        player.stop()
        stopWatches()
    }

    fun stopPhone() = player.stop()

    /** Stops the watches this app started and the selected watches that report playing. */
    fun stopWatches() {
        val running = selected.value.filter { watchStates.value[it]?.running == true }.toSet()
        val ids = (startedWatches.value + running).filter { id -> devices.value.any { it.id == id && it.canReceive } }.toSet()
        startedWatches.value = emptySet()
        if (ids.isEmpty()) return
        scope.launch { say(describeSend("Stopped on", watchLink.send(stopMessage(), ids), devices.value)) }
    }

    // Sending a preset

    fun sendCurrent() = sendPresetData(_current.value)

    fun sendPreset(name: String) {
        val p = _presets.value.firstOrNull { it.name == name } ?: return
        sendPresetData(p)
    }

    private suspend fun followSend(p: Preset) {
        if (!p.isValid()) return
        val reason = noTargetReason(link.value, devices.value, selected.value)
        if (reason != null) return
        val targets = targetsFor(devices.value, selected.value)
        val results = watchLink.send(p.toWire(), targets.map { it.id }.toSet())
        if (results.values.any { it is SendResult.Failed }) say(describeSend("Sent to", results, devices.value))
    }

    private fun sendPresetData(p: Preset) {
        if (!p.isValid()) {
            say("That preset is not valid.")
            return
        }
        val targets = readyTargets() ?: return
        scope.launch { say(describeSend("Sent to", watchLink.send(p.toWire(), targets.map { it.id }.toSet()), devices.value)) }
    }

    /** The watches to send to, or null after telling the user why there are none. */
    private fun readyTargets(): List<WatchDevice>? {
        val reason = noTargetReason(link.value, devices.value, selected.value)
        if (reason != null) {
            say(reason)
            return null
        }
        return targetsFor(devices.value, selected.value)
    }

    fun consumeMessage() {
        _message.value = null
    }

    private fun say(text: String) {
        _message.value = text
    }
}

private const val FOLLOW_DELAY_MS = 400L

/** One sentence for the result of a presets import. */
fun importSentence(saved: Int, alreadyThere: Int, fileWasEmpty: Boolean): String {
    if (fileWasEmpty) return "That file has no valid presets."
    val added = if (saved == 1) "Imported 1 preset." else "Imported $saved presets."
    return if (alreadyThere > 0) "$added $alreadyThere already saved." else added
}
