package com.k1monfared.metronome.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp

/** How long options take to appear and disappear. Leaving is a little quicker than arriving. */
object OptionMotion {
    const val ENTER_MS = 200
    const val EXIT_MS = 150
}

/** Fades and expands [content] in, and fades and shrinks it out, so what is below it slides instead of jumping. */
@Composable
fun Reveal(visible: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = fadeIn(tween(OptionMotion.ENTER_MS)) + expandVertically(tween(OptionMotion.ENTER_MS)),
        exit = fadeOut(tween(OptionMotion.EXIT_MS)) + shrinkVertically(tween(OptionMotion.EXIT_MS)),
    ) { content() }
}

/** Options that belong to the toggle above them: a lightly tinted block with a thin rule on its left edge. */
@Composable
fun OptionGroup(visible: Boolean, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val tint = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
    val rule = MaterialTheme.colorScheme.outlineVariant
    Reveal(visible, modifier) {
        Column(
            Modifier
                .fillMaxWidth()
                .background(tint, RoundedCornerShape(8.dp))
                .drawBehind { drawLine(rule, Offset(1.dp.toPx(), 0f), Offset(1.dp.toPx(), size.height), strokeWidth = 2.dp.toPx()) }
                .padding(start = 12.dp, top = 8.dp, end = 8.dp, bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            content = content,
        )
    }
}
