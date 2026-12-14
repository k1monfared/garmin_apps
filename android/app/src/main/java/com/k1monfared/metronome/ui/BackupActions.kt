package com.k1monfared.metronome.ui

import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import com.k1monfared.metronome.AppSettings
import com.k1monfared.metronome.Backup
import com.k1monfared.metronome.MainViewModel
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException

/** What the buttons for export, share and import do. Files are chosen with the system file picker. */
class BackupActions(
    val exportPresets: () -> Unit,
    val sharePresets: () -> Unit,
    val sharePreset: (String) -> Unit,
    val importPresets: () -> Unit,
    val exportSettings: () -> Unit,
    val importSettings: () -> Unit,
)

private const val MAX_FILE_BYTES = 2_000_000

/** Reads a small text file, or null when it cannot be read or is too big to be one of ours. */
private fun readText(context: Context, uri: android.net.Uri): String? = try {
    context.contentResolver.openInputStream(uri)?.use { input ->
        val out = ByteArrayOutputStream()
        val buf = ByteArray(8192)
        while (true) {
            val n = input.read(buf)
            if (n < 0) break
            out.write(buf, 0, n)
            if (out.size() > MAX_FILE_BYTES) return@use null
        }
        out.toString(Charsets.UTF_8.name())
    }
} catch (e: IOException) {
    null
} catch (e: SecurityException) {
    null
}

private fun writeText(context: Context, uri: android.net.Uri, text: String): Boolean = try {
    context.contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray(Charsets.UTF_8)) } != null
} catch (e: IOException) {
    false
} catch (e: SecurityException) {
    false
}

@Composable
fun rememberBackup(vm: MainViewModel): BackupActions {
    val context = LocalContext.current
    val saveFile = ActivityResultContracts.CreateDocument("application/json")
    val exportPresets = rememberLauncherForActivityResult(saveFile) { uri ->
        if (uri != null) vm.tell(if (writeText(context, uri, vm.presetsText())) "Presets saved to the file." else "The file could not be written.")
    }
    val exportSettings = rememberLauncherForActivityResult(saveFile) { uri ->
        if (uri != null) {
            val text = Backup.settingsText(vm.flashSettings.value, AppSettings(context).vibrationMethod)
            vm.tell(if (writeText(context, uri, text)) "Settings saved to the file." else "The file could not be written.")
        }
    }
    val importPresets = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val text = readText(context, uri)
            if (text == null) vm.tell("That file could not be read.") else vm.importPresets(text)
        }
    }
    val importSettings = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val text = readText(context, uri)
            val settings = text?.let { Backup.readSettings(it) }
            if (settings == null) {
                vm.tell("That file is not a settings file from this app.")
            } else {
                vm.setFlash { settings.flash }
                AppSettings(context).vibrationMethod = settings.vibrationMethod
                vm.tell("Settings imported.")
            }
        }
    }
    return remember(vm) {
        BackupActions(
            exportPresets = {
                if (vm.presets.value.isEmpty()) vm.tell("There are no saved presets to export.")
                else exportPresets.launch(Backup.PRESETS_FILE)
            },
            sharePresets = {
                if (vm.presets.value.isEmpty()) vm.tell("There are no saved presets to share.")
                else shareFile(context, vm, Backup.PRESETS_FILE, vm.presetsText(), "Share presets")
            },
            sharePreset = { name ->
                val text = vm.presetText(name)
                if (text == null) vm.tell("That preset is gone.")
                else shareFile(context, vm, Backup.presetFileName(name), text, "Share $name")
            },
            importPresets = { importPresets.launch(arrayOf("*/*")) },
            exportSettings = { exportSettings.launch(Backup.SETTINGS_FILE) },
            importSettings = { importSettings.launch(arrayOf("*/*")) },
        )
    }
}

/** Puts [text] in a file in the app's cache and offers it to other apps through the share sheet. */
private fun shareFile(context: Context, vm: MainViewModel, fileName: String, text: String, title: String) {
    try {
        val dir = File(context.cacheDir, "exports").also { it.mkdirs() }
        val file = File(dir, fileName)
        file.writeText(text)
        val uri = FileProvider.getUriForFile(context, context.packageName + ".files", file)
        val send = Intent(Intent.ACTION_SEND)
            .setType("application/json")
            .putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        // The clip data is what the share sheet reads to hand the file to the app that is picked.
        send.clipData = android.content.ClipData.newRawUri(fileName, uri)
        val chooser = Intent.createChooser(send, title)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(chooser)
    } catch (e: Exception) {
        vm.tell("The presets could not be shared.")
    }
}
