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
import com.k1monfared.metronome.Preset
import com.k1monfared.metronome.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.launch

/**
 * Keeps the app alive and shows the metronome in the notification while it plays, the sound comes from
 * [AudioPlayer]. The notification shows the tempo and beats, has Stop (Start when stopped) and tempo buttons,
 * and when expanded shows the beat dots with a ring that follows the beat. After Stop it stays as an ordinary
 * notification that can be swiped away, so Start is still there.
 */
class PlaybackService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val player: Player get() = (application as MetronomeApplication).player
    private var foreground = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, getString(R.string.channel_name), NotificationManager.IMPORTANCE_LOW),
        )
        // Redraw on a change, but never faster than the system accepts notification updates.
        scope.launch {
            combine(player.playing, player.beat, player.live) { playing, beat, live -> Triple(playing, beat, live) }
                .conflate()
                .collect { (playing, beat, live) ->
                    show(playing, if (playing) beat else -1, live)
                    delay(MIN_GAP_MS)
                }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> player.stop()
            ACTION_START -> player.start(player.live.value)
            ACTION_SLOWER -> player.nudgeTempo(-TEMPO_STEP)
            ACTION_FASTER -> player.nudgeTempo(TEMPO_STEP)
            ACTION_DISMISS -> {
                scope.cancel()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
        }
        // A service started for the foreground must call startForeground soon, so do it now.
        if (!foreground && player.playing.value) show(true, player.beat.value, player.live.value)
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun show(playing: Boolean, beat: Int, p: Preset) {
        val n = build(playing, beat, p)
        val manager = getSystemService(NotificationManager::class.java)
        if (playing) {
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

    private fun build(playing: Boolean, beat: Int, p: Preset): Notification {
        val title = "${p.bpm} BPM, ${p.beats} ${if (p.beats == 1) "beat" else "beats"}"
        val status = if (playing) getString(R.string.playing) else getString(R.string.stopped)
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val big = RemoteViews(packageName, R.layout.notification_big).apply {
            setTextViewText(R.id.title, title)
            setTextViewText(R.id.status, status)
            setImageViewBitmap(R.id.dots, DotsBitmap.render(p, beat))
        }
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(status)
            .setStyle(NotificationCompat.DecoratedCustomViewStyle())
            .setCustomBigContentView(big)
            .setContentIntent(open)
            .addAction(0, getString(if (playing) R.string.stop else R.string.start), action(if (playing) ACTION_STOP else ACTION_START, 1))
            .addAction(0, "-$TEMPO_STEP", action(ACTION_SLOWER, 2))
            .addAction(0, "+$TEMPO_STEP", action(ACTION_FASTER, 3))
            .setDeleteIntent(action(ACTION_DISMISS, 4))
            .setOngoing(playing)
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
        const val MIN_GAP_MS = 250L
        const val TEMPO_STEP = 5
        const val ACTION_STOP = "com.k1monfared.metronome.STOP"
        const val ACTION_START = "com.k1monfared.metronome.START"
        const val ACTION_SLOWER = "com.k1monfared.metronome.SLOWER"
        const val ACTION_FASTER = "com.k1monfared.metronome.FASTER"
        const val ACTION_DISMISS = "com.k1monfared.metronome.DISMISS"
    }
}
