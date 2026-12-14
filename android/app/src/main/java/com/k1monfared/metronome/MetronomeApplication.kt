package com.k1monfared.metronome

import android.app.Application
import com.k1monfared.metronome.audio.AudioPlayer
import com.k1monfared.metronome.audio.Flashlight
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/** Holds the player so it outlives the activity, the service stops it from the notification. */
class MetronomeApplication : Application() {
    val player: Player by lazy { AudioPlayer(this) }

    /** How the phone lights up on the beat, kept across runs. */
    val flashStore: FlashStore by lazy { FlashStore(getSharedPreferences("flash", MODE_PRIVATE)) }

    /** Whether the screen stays on, kept across runs. */
    val screenStore: ScreenStore by lazy { ScreenStore(getSharedPreferences("screen", MODE_PRIVATE)) }

    override fun onCreate() {
        super.onCreate()
        // The camera light follows the beat for as long as the app lives, also with the screen off.
        Flashlight(this, player, flashStore.settings).watch(CoroutineScope(SupervisorJob() + Dispatchers.Main))
    }
}
