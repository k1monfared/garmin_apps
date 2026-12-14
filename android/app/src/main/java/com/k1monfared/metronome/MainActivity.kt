package com.k1monfared.metronome

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.k1monfared.metronome.ui.App
import com.k1monfared.metronome.ui.MetronomeTheme
import java.io.File

class MainActivity : ComponentActivity() {
    private val link by lazy { GarminWatchLink(applicationContext) }

    private val vm: MainViewModel by viewModels {
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T = MainViewModel(
                FilePresetStore(File(filesDir, "presets.json")),
                link,
                (application as MetronomeApplication).player,
                PrefsSelectionStore(applicationContext),
                (application as MetronomeApplication).flashStore,
            ) as T
        }
    }

    private val askNotifications =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { /* playing works either way */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // The notification that keeps the metronome alive with the screen off needs this on Android 13 and later.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        link.start(this)
        setContent { MetronomeTheme { App(vm) } }
    }

    override fun onDestroy() {
        // A rotation recreates the activity but keeps the view model, so only stop for real exits.
        // The phone metronome keeps playing in its service, the link is only needed on screen.
        if (isFinishing) link.stop()
        super.onDestroy()
    }
}
