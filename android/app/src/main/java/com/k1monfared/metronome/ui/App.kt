package com.k1monfared.metronome.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.getValue
import androidx.compose.ui.composed
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import com.k1monfared.metronome.FlashSettings
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.k1monfared.metronome.MainViewModel
import com.k1monfared.metronome.StartTarget

private sealed interface Dialog {
    data object Save : Dialog
    data class Rename(val name: String) : Dialog
    data class Delete(val name: String) : Dialog
}

private const val SCREEN_FLASH_ALPHA = 0.6f
private const val EDITOR = 0
private const val WATCH = 1
private const val PRESETS = 2
private const val SETTINGS = 3
private const val PAGES = 4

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
    val watchPlaying by vm.watchPlaying.collectAsStateWithLifecycle()
    val beat by vm.beat.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    val flashSettings by vm.flashSettings.collectAsStateWithLifecycle()
    val flash = remember { BeatFlash() }
    val backup = rememberBackup(vm)
    LaunchedEffect(Unit) {
        vm.beatEvents.collect { e ->
            val s = vm.flashSettings.value
            // One job for each beat, so a new pulse starts at once even when the last one is still fading.
            // The circles only need the color. The screen overlay pulses only when the screen flash is on.
            if (s.flashScreen) launch { flash.fire(Color(s.colorFor(e.accent)), s.screenMs) }
            else if (s.lightUpDots) { flash.color = Color(s.colorFor(e.accent)) }
        }
    }

    // Picking a screen flash length in Settings shows it once in the accent color.
    LaunchedEffect(Unit) {
        vm.screenPreviews.collect {
            val s = vm.flashSettings.value
            launch { flash.fire(Color(s.accentColor), s.screenMs) }
        }
    }

    val pager = rememberPagerState(initialPage = EDITOR) { PAGES }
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

    Box(Modifier.fillMaxSize()) {
    Scaffold(
        contentWindowInsets = WindowInsets(0),
        snackbarHost = { SnackbarHost(snackbar, Modifier.navigationBarsPadding()) },
        topBar = {
            Column(Modifier.statusBarsPadding()) {
                PrimaryTabRow(selectedTabIndex = tab) {
                    Tab(selected = tab == EDITOR, onClick = { go(EDITOR) }, text = { Text("Metronome", maxLines = 1, style = MaterialTheme.typography.labelMedium, softWrap = false) })
                    Tab(selected = tab == WATCH, onClick = { go(WATCH) }, text = { Text("Watch", maxLines = 1, style = MaterialTheme.typography.labelMedium, softWrap = false) })
                    Tab(selected = tab == PRESETS, onClick = { go(PRESETS) }, text = { Text("Presets", maxLines = 1, style = MaterialTheme.typography.labelMedium, softWrap = false) })
                    Tab(selected = tab == SETTINGS, onClick = { go(SETTINGS) }, text = { Text("Settings", maxLines = 1, style = MaterialTheme.typography.labelMedium, softWrap = false) })
                }
            }
        },
        bottomBar = {
            if (tab != PRESETS && tab != SETTINGS) {
                StartBar(
                    phoneOn = phonePlaying,
                    watchOn = watchPlaying,
                    onStart = { vm.startWith(it) },
                    onStop = { t -> when (t) { StartTarget.PHONE -> vm.stopPhone(); StartTarget.WATCH -> vm.stopWatches(); StartTarget.BOTH -> vm.stopAll() } },
                    onSend = { vm.sendCurrent() },
                    onSave = { dialog = Dialog.Save },
                    modifier = Modifier.navigationBarsPadding(),
                )
            }
        },
    ) { inner ->
        // Each page fills the space and starts at the top, so content appearing or going never moves the rest.
        val body = Modifier.fillMaxSize()
        // A pager, so a swipe changes the tab and vertical scrolling inside a tab still works.
        // Scrolling by finger is off. The swipe is read by swipeToChangeTab, which watches the touches after
        // everything inside has had its say, so nothing inside can swallow it.
        HorizontalPager(
            state = pager,
            userScrollEnabled = false,
            modifier = Modifier.padding(inner).fillMaxSize().swipeToChangeTab(pages = PAGES, current = { pager.currentPage }, go = ::go),
        ) { page ->
          when (page) {
            EDITOR -> EditorScreen(
                vm, current, if (phonePlaying) beat else -1,
                if (flashSettings.lightUpDots) flash else null, flashSettings, body,
            )
            WATCH -> WatchScreen(vm, current, link, devices, states, selected, body)
            SETTINGS -> SettingsScreen(vm, flashSettings, backup, body)
            else -> PresetsScreen(
                presets = presets,
                backup = backup,
                onLoad = { vm.load(it); scope.launch { pager.animateScrollToPage(EDITOR) } },
                onSend = { vm.sendPreset(it) },
                onShare = backup.sharePreset,
                onRename = { dialog = Dialog.Rename(it) },
                onDelete = { dialog = Dialog.Delete(it) },
                modifier = body,
            )
          }
        }
    }

    // Drawn over everything and never touched: it has no pointer handling, so taps go through.
    // Nothing shows while the pulse is at zero, so it is always there for the length preview.
    Box(Modifier.fillMaxSize().drawBehind { drawRect(flash.color, alpha = flash.pulse.value * SCREEN_FLASH_ALPHA) })
    }

    when (val d = dialog) {
        Dialog.Save -> NameDialog("Save preset", vm.suggestedName(), "Save", { dialog = null }) { vm.saveCurrent(it); dialog = null }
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

/**
 * Changes tab on a clear sideways swipe, wherever it starts except on the tempo slider (which claims its
 * touches). It watches in the final pass, after the children, so a vertical scroll cannot swallow it.
 */
private fun Modifier.swipeToChangeTab(pages: Int, current: () -> Int, go: (Int) -> Unit): Modifier = composed {
    val minimum = with(LocalDensity.current) { 72.dp.toPx() }
    pointerInput(pages) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Final)
            // A vertical scroll also marks moves as used, so only the slider's claim counts, not "used".
            var used = SidewaysDrag.claimed
            var last = down.position
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Final)
                if (event.changes.size > 1) used = true
                val c = event.changes.firstOrNull() ?: break
                last = c.position
                if (!c.pressed) break
            }
            val dx = last.x - down.position.x
            val dy = last.y - down.position.y
            if (!used && abs(dx) > minimum && abs(dx) > 2 * abs(dy)) {
                val next = current() + if (dx < 0) 1 else -1
                if (next in 0 until pages) go(next)
            }
        }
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
