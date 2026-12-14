package com.k1monfared.metronome.audio

import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.k1monfared.metronome.BeatEvent
import com.k1monfared.metronome.FlashSettings
import com.k1monfared.metronome.Player
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * Blinks the camera light on the beat. It lives with the application, not the screen, so it keeps going with
 * the screen off. Turning the torch needs no permission. Each blink is short so the light does not get hot.
 */
class Flashlight(context: Context, private val player: Player, private val settings: StateFlow<FlashSettings>) {
    private val manager = context.applicationContext.getSystemService(CameraManager::class.java)
    private val main = Handler(Looper.getMainLooper())
    private val id: String? = try {
        manager?.cameraIdList?.firstOrNull { cam ->
            val c = manager.getCameraCharacteristics(cam)
            c.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true &&
                c.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
        }
    } catch (e: Exception) {
        null
    }
    private val off = Runnable { set(false) }

    fun watch(scope: CoroutineScope) {
        if (id == null) return
        scope.launch { player.beatEvents.collect { onBeat(it) } }
        scope.launch { player.playing.collect { if (!it) { main.removeCallbacks(off); set(false) } } }
    }

    private fun onBeat(e: BeatEvent) {
        if (!settings.value.torchFor(e.accent)) return
        main.removeCallbacks(off)
        set(true)
        main.postDelayed(off, BLINK_MS)
    }

    private fun set(on: Boolean) {
        try {
            manager?.setTorchMode(id ?: return, on)
        } catch (e: Exception) {
            Log.w("metronome", "torch failed", e)
        }
    }

    private companion object {
        const val BLINK_MS = 60L
    }
}
