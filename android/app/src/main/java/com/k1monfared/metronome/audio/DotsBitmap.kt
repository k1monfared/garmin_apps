package com.k1monfared.metronome.audio

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import com.k1monfared.metronome.Limits
import com.k1monfared.metronome.Preset
import com.k1monfared.metronome.ui.dotRows

/**
 * Draws the beat dots the way the app does, for the expanded notification: filled for an accent, left half
 * filled for a normal beat, outline for a silent one, and a ring round the beat that played last.
 */
object DotsBitmap {
    private const val CELL = 96
    private const val WIDTH = 8 * CELL
    private const val TEAL = 0xFF139E80.toInt()

    /** Where each dot goes, as cell column and row, in the same rows as the app. */
    fun layout(count: Int): List<Pair<Float, Int>> {
        val rows = dotRows(count)
        val out = mutableListOf<Pair<Float, Int>>()
        rows.forEachIndexed { row, n ->
            val first = (8 - n) / 2f
            repeat(n) { out.add((first + it) to row) }
        }
        return out
    }

    fun render(p: Preset, active: Int): Bitmap {
        val rows = dotRows(p.beats).size
        val bmp = Bitmap.createBitmap(WIDTH, rows * CELL, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = TEAL; style = Paint.Style.FILL }
        val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = TEAL; style = Paint.Style.STROKE; strokeWidth = 7f }
        val r = CELL * 0.30f
        layout(p.beats).forEachIndexed { i, (col, row) ->
            val cx = (col + 0.5f) * CELL
            val cy = (row + 0.5f) * CELL
            when (p.pattern.getOrElse(i) { Limits.BEAT_OFF }) {
                Limits.BEAT_PRIMARY -> c.drawCircle(cx, cy, r, fill)
                Limits.BEAT_SECONDARY -> {
                    c.save()
                    c.clipPath(Path().apply { addRect(RectF(cx - r, cy - r, cx, cy + r), Path.Direction.CW) })
                    c.drawCircle(cx, cy, r, fill)
                    c.restore()
                }
            }
            c.drawCircle(cx, cy, r - 3.5f, line)
            if (i == active) c.drawCircle(cx, cy, r + 8f, line)
        }
        return bmp
    }
}
