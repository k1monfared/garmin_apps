package com.k1monfared.metronome.audio

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.content.ContextCompat
import com.k1monfared.metronome.Limits
import com.k1monfared.metronome.Player
import com.k1monfared.metronome.Preset
import com.k1monfared.metronome.withBpm
import com.k1monfared.metronome.BeatEvent
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Plays the metronome on the phone. A thread streams audio to an [AudioTrack] and places each click by
 * counting frames ([BeatClock]), so the tempo does not depend on timers or on the screen being on.
 * While playing, a foreground service keeps the app alive with the screen off.
 */
class AudioPlayer(context: Context) : Player {
    private val app = context.applicationContext
    private val _playing = MutableStateFlow(false)
    override val playing: StateFlow<Boolean> = _playing
    private val _beat = MutableStateFlow(-1)
    override val beat: StateFlow<Int> = _beat

    private val _events = MutableSharedFlow<BeatEvent>(extraBufferCapacity = 16, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    override val beatEvents: SharedFlow<BeatEvent> = _events

    private val _live = MutableStateFlow(Preset.default())
    override val live: StateFlow<Preset> = _live

    @Volatile private var preset: Preset = Preset.default()
    @Volatile private var running = false
    private val pendingShiftFrames = java.util.concurrent.atomic.AtomicInteger(0)
    private var thread: Thread? = null
    private var wakeLock: PowerManager.WakeLock? = null

    private val vibrator: Vibrator? by lazy {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            app.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            app.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    @Synchronized
    override fun start(preset: Preset) {
        if (running) return
        this.preset = preset
        _live.value = preset
        running = true
        _playing.value = true
        ContextCompat.startForegroundService(app, Intent(app, PlaybackService::class.java))
        wakeLock = app.getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "metronome:playing")
            .also { it.acquire(MAX_PLAY_MS) }
        thread = Thread(::loop, "metronome-audio").also { it.priority = Thread.MAX_PRIORITY; it.start() }
    }

    override fun update(preset: Preset) {
        _live.value = preset
        if (running) this.preset = preset
    }

    override fun nudgeTempo(delta: Int) {
        val next = _live.value.let { it.withBpm(it.bpm + delta) }
        _live.value = next
        if (running) preset = next
    }

    override fun shiftBeat(ms: Int) {
        if (running) pendingShiftFrames.addAndGet(ms * SAMPLE_RATE / 1000)
    }

    @Synchronized
    override fun stop() {
        if (!running) return
        running = false
        thread?.join(500)
        thread = null
        _playing.value = false
        _beat.value = -1
        wakeLock?.let { if (it.isHeld) it.release() }
        wakeLock = null
        // The service watches [playing] and turns its notification into a stopped one with a Start button.
    }

    private fun loop() {
        val sr = SAMPLE_RATE
        val chunk = ShortArray(CHUNK_FRAMES)
        val minBytes = AudioTrack.getMinBufferSize(sr, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build(),
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sr)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build(),
            )
            .setBufferSizeInBytes(maxOf(minBytes, CHUNK_FRAMES * 2 * 2))
            .setTransferMode(AudioTrack.MODE_STREAM)
            .setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
            .build()
        val clock = BeatClock(sr)
        val renderer = ClickRenderer()
        // The four tones, each as an accent and as a normal beat, built once.
        val clicks = Array(2) { kind -> Array(ClickSynth.TONE_COUNT) { tone -> ClickSynth.click(tone, kind == 0, sr) } }
        try {
            track.play()
            while (running) {
                val p = preset
                val shift = pendingShiftFrames.getAndSet(0)
                if (shift != 0) clock.shift(shift.toDouble())
                val hits = mutableListOf<ClickRenderer.Hit>()
                clock.advance(CHUNK_FRAMES, p.bpm, p.beats) { offset, beat ->
                    val state = p.pattern.getOrElse(beat) { Limits.BEAT_SECONDARY }
                    _beat.value = beat
                    if (state != Limits.BEAT_OFF) {
                        val accent = state == Limits.BEAT_PRIMARY
                        _events.tryEmit(BeatEvent(beat, accent))
                        val sound = p.phone
                        if (sound.beeps) {
                            val tone = if (accent) sound.primaryTone else sound.secondaryTone
                            hits.add(ClickRenderer.Hit(offset, clicks[if (accent) 0 else 1][tone]))
                        }
                        if (sound.vibrates) buzz(accent, sound.vibration)
                    }
                }
                renderer.render(chunk, hits)
                track.write(chunk, 0, chunk.size)
            }
        } finally {
            try { track.stop() } catch (e: IllegalStateException) { /* never started */ }
            track.release()
        }
    }

    /** Builds the pulse for a beat. */
    private fun effect(v: Vibrator, accent: Boolean, percent: Int): VibrationEffect {
        val amp = (255 * percent / 100 * (if (accent) 3 else 2) / 3).coerceIn(MIN_AMPLITUDE, 255)
        val ms = if (accent) 80L else 50L
        return if (v.hasAmplitudeControl()) VibrationEffect.createOneShot(ms, amp)
        else VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE)
    }

    /**
     * Pulses are long enough for a phone motor to spin up and are tagged as alarm vibration, because untagged
     * ones are dropped when the ringer is silent or touch feedback is off. The call is made on the main thread,
     * some phones ignore it from a background thread. A failure is logged, never thrown into the audio loop.
     */
    private fun buzz(accent: Boolean, percent: Int) {
        val v = vibrator ?: return
        main.post {
            try {
                vibrateWith(v, effect(v, accent, percent))
            } catch (e: Exception) {
                Log.w(TAG, "vibrate failed", e)
            }
        }
    }

    override fun previewTone(tone: Int, accent: Boolean) {
        val samples = ClickSynth.click(tone, accent, SAMPLE_RATE)
        try {
            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build(),
                )
                .setAudioFormat(
                    AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(SAMPLE_RATE).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build(),
                )
                .setBufferSizeInBytes(samples.size * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
            track.write(samples, 0, samples.size)
            track.play()
            // Release once it has played, the click is under 200 ms.
            main.postDelayed({ track.release() }, 400)
        } catch (e: Exception) {
            Log.w(TAG, "preview failed", e)
        }
    }

    override fun testVibration(strength: Int): String {
        val v = vibrator ?: return "This phone has no vibration service."
        if (!v.hasVibrator()) return "This phone reports no vibration motor."
        return try {
            vibrateWith(v, effect(v, true, strength))
            "Vibrated once with the ${settings.vibrationMethod.label} method. Felt nothing? Open Vibration help."
        } catch (e: Exception) {
            Log.w(TAG, "test vibrate failed", e)
            "Vibration was refused: ${e.javaClass.simpleName}."
        }
    }

    private val main = Handler(Looper.getMainLooper())
    private val settings = com.k1monfared.metronome.AppSettings(app)

    /** The label for a buzz, from the app's own vibration method setting. Plain sends none. */
    private fun attributes(): AudioAttributes? = settings.vibrationMethod.usage?.let {
        AudioAttributes.Builder().setUsage(it).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
    }

    private fun vibrateWith(v: Vibrator, effect: VibrationEffect) {
        val a = attributes()
        @Suppress("DEPRECATION")
        if (a != null) v.vibrate(effect, a) else v.vibrate(effect)
    }

    private companion object {
        const val SAMPLE_RATE = 44100
        const val CHUNK_FRAMES = 512
        const val TAG = "metronome"
        const val MIN_AMPLITUDE = 90
        const val MAX_PLAY_MS = 6L * 60 * 60 * 1000
    }
}
