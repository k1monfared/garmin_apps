package com.k1monfared.metronome.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.ui.res.painterResource
import com.k1monfared.metronome.R
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.k1monfared.metronome.LinkStatus
import com.k1monfared.metronome.StartTarget
import com.k1monfared.metronome.WatchDevice
import com.k1monfared.metronome.noTargetReason

/**
 * The bottom bar: three round-cornered play buttons, each with a small picture of where it plays: this phone,
 * the watch, or both. A button that is playing turns into its own stop button. Both stops everything when both
 * are playing, and otherwise starts whichever is not. Send and Save sit under them, small.
 */
@Composable
fun StartBar(
    phoneOn: Boolean,
    watchOn: Boolean,
    onStart: (StartTarget) -> Unit,
    onStop: (StartTarget) -> Unit,
    onSend: () -> Unit,
    onSave: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PlayButton(StartTarget.PHONE, phoneOn, "Phone", Modifier.weight(1f), onStart, onStop)
            PlayButton(StartTarget.WATCH, watchOn, "Watch", Modifier.weight(1f), onStart, onStop)
            PlayButton(StartTarget.BOTH, phoneOn && watchOn, "Phone and watch", Modifier.weight(1f), onStart, onStop)
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Play here, on the watch, or both",
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onSend, Modifier.semantics { contentDescription = "Send to watch" }) {
                WatchIcon(color = LocalContentColor.current, size = 18.dp)
                Text("  Send")
            }
            TextButton(onClick = onSave, Modifier.semantics { contentDescription = "Save preset" }) {
                SaveIcon(color = LocalContentColor.current, size = 18.dp)
                Text("  Save")
            }
        }
    }
}

/** A play triangle, or a stop square while [on], beside the picture of the device. Tinted red while it plays. */
@Composable
private fun PlayButton(
    target: StartTarget,
    on: Boolean,
    place: String,
    modifier: Modifier,
    onStart: (StartTarget) -> Unit,
    onStop: (StartTarget) -> Unit,
) {
    val container = if (on) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer
    val content = if (on) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onPrimaryContainer
    Surface(
        onClick = { if (on) onStop(target) else onStart(target) },
        modifier = modifier.heightIn(min = 60.dp).semantics { contentDescription = (if (on) "Stop " else "Play ") + place },
        shape = RoundedCornerShape(20.dp),
        color = container,
        contentColor = content,
    ) {
        Row(Modifier.padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            Icon(painterResource(if (on) R.drawable.ic_stop else R.drawable.ic_play), contentDescription = null, Modifier.size(28.dp))
            Spacer(Modifier.width(8.dp))
            when (target) {
                StartTarget.PHONE -> PhoneIcon(color = content, size = 22.dp)
                StartTarget.WATCH -> WatchIcon(color = content, size = 22.dp)
                StartTarget.BOTH -> {
                    PhoneIcon(color = content, size = 18.dp)
                    Spacer(Modifier.width(2.dp))
                    WatchIcon(color = content, size = 18.dp)
                }
            }
        }
    }
}
