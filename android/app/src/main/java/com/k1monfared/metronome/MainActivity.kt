package com.k1monfared.metronome

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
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
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                MainViewModel(FilePresetStore(File(filesDir, "presets.json")), link) as T
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        link.start(this)
        setContent { MetronomeTheme { App(vm) } }
    }

    override fun onDestroy() {
        // A rotation recreates the activity but keeps the view model, so only stop for real exits.
        if (isFinishing) link.stop()
        super.onDestroy()
    }
}
