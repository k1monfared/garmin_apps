package com.k1monfared.metronome

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** A phone player for tests: records what it was asked to do and plays nothing. */
class FakePlayer : Player {
    private val _playing = MutableStateFlow(false)
    override val playing: StateFlow<Boolean> = _playing
    private val _beat = MutableStateFlow(-1)
    override val beat: StateFlow<Int> = _beat

    val events = kotlinx.coroutines.flow.MutableSharedFlow<BeatEvent>(extraBufferCapacity = 16)
    override val beatEvents: kotlinx.coroutines.flow.SharedFlow<BeatEvent> = events

    private val _live = MutableStateFlow(Preset.default())
    override val live: StateFlow<Preset> = _live
    override fun nudgeTempo(delta: Int) { _live.value = _live.value.let { it.withBpm(it.bpm + delta) } }

    val started = mutableListOf<Preset>()
    val updates = mutableListOf<Preset>()
    var stops = 0
    var tests = 0
    val previews = mutableListOf<Pair<Int, Boolean>>()
    override fun previewTone(tone: Int, accent: Boolean) { previews.add(tone to accent) }
    override fun testVibration(strength: Int): String { tests++; return "Vibrated." }

    override fun start(preset: Preset) { started.add(preset); _playing.value = true }
    override fun update(preset: Preset) { _live.value = preset; if (_playing.value) updates.add(preset) }
    val shifts = mutableListOf<Int>()
    override fun shiftBeat(ms: Int) { shifts.add(ms) }
    override fun stop() { stops++; _playing.value = false }
}
