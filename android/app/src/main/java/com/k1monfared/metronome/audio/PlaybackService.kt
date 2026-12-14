package com.k1monfared.metronome.audio

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import com.k1monfared.metronome.MainActivity
import com.k1monfared.metronome.MetronomeApplication
import com.k1monfared.metronome.Player
import com.k1monfared.metronome.FlashSettings
import com.k1monfared.metronome.Preset
import com.k1monfared.metronome.TorchMode
import com.k1monfared.metronome.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.launch

/**
 * Keeps the app alive and shows the metronome in the notification while it plays, the sound comes from
 * [AudioPlayer]. The notification shows the tempo and beats, has icon buttons for play and stop, sound, vibration and lights,
 * and when expanded shows the beat dots with a ring that follows the beat as well as the system allows. After Stop it stays as an ordinary
 * notification that can be swiped away, so Start is still there.
 */
class PlaybackService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val player: Player get() = (application as MetronomeApplication).player
    private var foreground = false
    private val flashStore get() = (application as MetronomeApplication).flashStore

    /** Everything the notification shows. */
    private data class Shown(val playing: Boolean, val beat: Int, val live: Preset, val lights: FlashSettings)

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, getString(R.string.channel_name), NotificationManager.IMPORTANCE_LOW),
        )
        // Redraw on a change, but never faster than the system accepts notification updates. When the system
        // is busy it silently drops updates, so a change of state (play, stop, tempo, buttons) is posted again
        // a moment later, and a dropped one can never leave the notification showing the old state.
        scope.launch {
            var shown: Shown? = null
            var settle: Job? = null
            combine(player.playing, player.beat, player.live, flashStore.settings) { playing, beat, live, lights ->
                Shown(playing, if (playing) beat else -1, live, lights)
            }.conflate().collect { now ->
                val prev = shown
                show(now)
                if (prev == null || prev.copy(beat = now.beat) != now) {
                    settle?.cancel()
                    settle = scope.launch {
                        delay(SETTLE_MS)
                        show(Shown(player.playing.value, if (player.playing.value) player.beat.value else -1, player.live.value, flashStore.settings.value))
                    }
                }
                shown = now
                delay(MIN_GAP_MS)
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> player.stop()
            ACTION_START -> player.start(player.live.value)
            ACTION_SOUND -> player.update(player.live.value.let { it.copy(phone = it.phone.with(!it.phone.beeps, it.phone.vibrates)) })
            ACTION_VIBRATE -> player.update(player.live.value.let { it.copy(phone = it.phone.with(it.phone.beeps, !it.phone.vibrates)) })
            ACTION_LIGHTS -> flashStore.update {
                if (it.anyLight) it.copy(lightUpDots = false, flashScreen = false, torch = TorchMode.OFF)
                else it.copy(lightUpDots = true, flashScreen = true, torch = TorchMode.ACCENT)
            }
            ACTION_DISMISS -> {
                scope.cancel()
                getSystemService(NotificationManager::class.java).cancel(ID)
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
        }
        // Show the change at once instead of waiting for the flows to catch up.
        if (intent?.action in setOf(ACTION_SOUND, ACTION_VIBRATE, ACTION_LIGHTS, ACTION_STOP, ACTION_START)) {
            show(Shown(player.playing.value, if (player.playing.value) player.beat.value else -1, player.live.value, flashStore.settings.value))
        }
        // A service started for the foreground must call startForeground soon, so do it now.
        if (!foreground && player.playing.value) show(Shown(true, player.beat.value, player.live.value, flashStore.settings.value))
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun show(now: Shown) {
        val n = build(now)
        val manager = getSystemService(NotificationManager::class.java)
        if (now.playing) {
            if (!foreground) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    startForeground(ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
                } else {
                    startForeground(ID, n)
                }
                foreground = true
            } else {
                manager.notify(ID, n)
            }
        } else {
            // Keep the notification, but let the system stop treating the service as playing.
            if (foreground) {
                stopForeground(STOP_FOREGROUND_DETACH)
                foreground = false
            }
            manager.notify(ID, n)
        }
    }

    /** Both views have the same round icon buttons. The icons are tinted: teal when on, grey when off. */
    private fun fill(v: RemoteViews, now: Shown, title: String, status: String) {
        val p = now.live
        v.setTextViewText(R.id.title, title)
        v.setTextViewText(R.id.status, status)
        v.setImageViewResource(R.id.play, if (now.playing) R.drawable.ic_stop else R.drawable.ic_play)
        v.setContentDescription(R.id.play, getString(if (now.playing) R.string.stop else R.string.start))
        v.setOnClickPendingIntent(R.id.play, action(if (now.playing) ACTION_STOP else ACTION_START, 1))
        toggle(v, R.id.sound, p.phone.beeps, R.drawable.ic_sound, R.drawable.ic_sound_off, ACTION_SOUND, 5)
        toggle(v, R.id.vibrate, p.phone.vibrates, R.drawable.ic_vibrate, R.drawable.ic_vibrate_off, ACTION_VIBRATE, 6)
        toggle(v, R.id.light, now.lights.anyLight, R.drawable.ic_light, R.drawable.ic_light_off, ACTION_LIGHTS, 7)
        v.setInt(R.id.play, "setColorFilter", ON)
        // An ongoing notification cannot be swiped away, so a stopped one has a close button.
        v.setViewVisibility(R.id.close, if (now.playing) android.view.View.GONE else android.view.View.VISIBLE)
        v.setImageViewResource(R.id.close, R.drawable.ic_close)
        v.setInt(R.id.close, "setColorFilter", OFF)
        v.setOnClickPendingIntent(R.id.close, action(ACTION_DISMISS, 8))
    }

    private fun toggle(v: RemoteViews, id: Int, on: Boolean, onIcon: Int, offIcon: Int, act: String, code: Int) {
        v.setImageViewResource(id, if (on) onIcon else offIcon)
        v.setInt(id, "setColorFilter", if (on) ON else OFF)
        v.setOnClickPendingIntent(id, action(act, code))
    }

    private var dotsKey: Pair<Int, List<Int>>? = null
    private val dotsCache = HashMap<Int, android.graphics.Bitmap>()

    /** The dots picture with the ring on [active], each drawn once for the current beats and pattern. */
    private fun dots(p: Preset, active: Int): android.graphics.Bitmap {
        val key = p.beats to p.pattern.toList()
        if (key != dotsKey) { dotsCache.clear(); dotsKey = key }
        return dotsCache.getOrPut(active) { DotsBitmap.render(p, active) }
    }

    private fun build(now: Shown): Notification {
        val p = now.live
        val title = "${p.bpm} BPM, ${p.beats} ${if (p.beats == 1) "beat" else "beats"}"
        val status = if (now.playing) getString(R.string.playing) else getString(R.string.stopped)
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val small = RemoteViews(packageName, R.layout.notification_small).also {
            fill(it, now, "${p.bpm} BPM", "${p.beats} ${if (p.beats == 1) "beat" else "beats"}, ${if (now.playing) "playing" else "stopped"}")
        }
        val big = RemoteViews(packageName, R.layout.notification_big).also {
            fill(it, now, title, status)
            it.setImageViewBitmap(R.id.dots, dots(p, now.beat))
        }
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(status)
            .setStyle(NotificationCompat.DecoratedCustomViewStyle())
            .setCustomContentView(small)
            .setCustomBigContentView(big)
            .setContentIntent(open)
            .setDeleteIntent(action(ACTION_DISMISS, 4))
            // Ongoing and local only, so Garmin Connect and other watch apps do not copy it to the watch.
            .setOngoing(true)
            .setLocalOnly(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .build()
    }

    private fun action(name: String, code: Int): PendingIntent = PendingIntent.getService(
        this, code, Intent(this, PlaybackService::class.java).setAction(name),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private companion object {
        const val CHANNEL = "playing"
        const val ID = 1
        const val MIN_GAP_MS = 120L
        const val SETTLE_MS = 900L
        const val ON = 0xFF139E80.toInt()
        const val OFF = 0xFF8A8A8A.toInt()
        const val ACTION_STOP = "com.k1monfared.metronome.STOP"
        const val ACTION_START = "com.k1monfared.metronome.START"
        const val ACTION_SOUND = "com.k1monfared.metronome.SOUND"
        const val ACTION_VIBRATE = "com.k1monfared.metronome.VIBRATE"
        const val ACTION_LIGHTS = "com.k1monfared.metronome.LIGHTS"
        const val ACTION_DISMISS = "com.k1monfared.metronome.DISMISS"
    }
}
