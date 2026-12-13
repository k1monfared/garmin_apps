package com.k1monfared.metronome

import android.app.Application
import com.k1monfared.metronome.audio.AudioPlayer

/** Holds the player so it outlives the activity, the service stops it from the notification. */
class MetronomeApplication : Application() {
    val player: Player by lazy { AudioPlayer(this) }
}
