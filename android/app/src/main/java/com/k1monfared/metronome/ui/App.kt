package com.k1monfared.metronome.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.k1monfared.metronome.MainViewModel

private sealed interface Dialog {
    data object Save : Dialog
    data object Start : Dialog
    data class Rename(val name: String) : Dialog
    data class Delete(val name: String) : Dialog
}

private const val EDITOR = 0
private const val WATCH = 1
private const val PRESETS = 2

@Composable
fun App(vm: MainViewModel) {
    val current by vm.current.collectAsStateWithLifecycle()
    val presets by vm.presets.collectAsStateWithLifecycle()
    val link by vm.link.collectAsStateWithLifecycle()
    val devices by vm.devices.collectAsStateWithLifecycle()
    val states by vm.watchStates.collectAsStateWithLifecycle()
    val selected by vm.selected.collectAsStateWithLifecycle()
    val running by vm.running.collectAsStateWithLifecycle()
    val phonePlaying by vm.phonePlaying.collectAsStateWithLifecycle()
    val beat by vm.beat.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()

    val pager = rememberPagerState(initialPage = EDITOR) { 3 }
    val scope = rememberCoroutineScope()
    val tab = pager.currentPage
    fun go(page: Int) { scope.launch { pager.animateScrollToPage(page) } }
    var dialog by remember { mutableStateOf<Dialog?>(null) }
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(message) {
        message?.let {
            snackbar.showSnackbar(it)
            vm.consumeMessage()
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        snackbarHost = { SnackbarHost(snackbar, Modifier.navigationBarsPadding()) },
        topBar = {
            Column(Modifier.statusBarsPadding()) {
                PrimaryTabRow(selectedTabIndex = tab) {
                    Tab(selected = tab == EDITOR, onClick = { go(EDITOR) }, text = { Text("Metronome") })
                    Tab(selected = tab == WATCH, onClick = { go(WATCH) }, text = { Text("Watch") })
                    Tab(selected = tab == PRESETS, onClick = { go(PRESETS) }, text = { Text("Presets") })
                }
            }
        },
        bottomBar = {
            if (tab != PRESETS) {
                StartBar(
                    running = running,
                    onStart = { vm.toggleStart() },
                    onMore = { dialog = Dialog.Start },
                    onSend = { vm.sendCurrent() },
                    onSave = { dialog = Dialog.Save },
                    modifier = Modifier.navigationBarsPadding(),
                )
            }
        },
    ) { inner ->
        val body = Modifier
        // A pager, so a swipe changes the tab and vertical scrolling inside a tab still works.
        HorizontalPager(state = pager, modifier = Modifier.padding(inner)) { page ->
          when (page) {
            EDITOR -> EditorScreen(vm, current, if (phonePlaying) beat else -1, body)
            WATCH -> WatchScreen(vm, current, link, devices, states, selected, body)
            else -> PresetsScreen(
                presets = presets,
                onLoad = { vm.load(it); scope.launch { pager.animateScrollToPage(EDITOR) } },
                onSend = { vm.sendPreset(it) },
                onRename = { dialog = Dialog.Rename(it) },
                onDelete = { dialog = Dialog.Delete(it) },
                modifier = body,
            )
          }
        }
    }

    when (val d = dialog) {
        Dialog.Save -> NameDialog("Save preset", vm.suggestedName(), "Save", { dialog = null }) { vm.saveCurrent(it); dialog = null }
        Dialog.Start -> StartDialog(
            link = link,
            devices = devices,
            selected = selected,
            onPick = { dialog = null; vm.startWith(it) },
            onToggleWatch = { vm.toggleWatch(it) },
            onAllWatches = { vm.selectAllWatches() },
            onDismiss = { dialog = null },
        )
        is Dialog.Rename -> NameDialog("Rename preset", d.name, "Rename", { dialog = null }) { vm.rename(d.name, it); dialog = null }
        is Dialog.Delete -> AlertDialog(
            onDismissRequest = { dialog = null },
            title = { Text("Delete ${d.name}?") },
            text = { Text("This cannot be undone.") },
            confirmButton = { TextButton(onClick = { vm.delete(d.name); dialog = null }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { dialog = null }) { Text("Cancel") } },
        )
        null -> {}
    }
}

@Composable
private fun NameDialog(title: String, initial: String, confirm: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text("Name") },
                singleLine = true,
            )
        },
        confirmButton = { TextButton(onClick = { onConfirm(text) }) { Text(confirm) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
