package com.k1monfared.metronome.audio

/** Writes clicks into fixed size chunks, carrying a click that runs past the end of a chunk into the next. */
class ClickRenderer {
    private var active: ShortArray? = null
    private var pos = 0

    /** A click to start at [offset] frames into the chunk. */
    class Hit(val offset: Int, val click: ShortArray)

    fun render(out: ShortArray, hits: List<Hit>) {
        out.fill(0)
        var from = 0
        for (hit in hits.sortedBy { it.offset }) {
            copyActive(out, from, hit.offset)
            active = hit.click
            pos = 0
            from = hit.offset
        }
        copyActive(out, from, out.size)
    }

    private fun copyActive(out: ShortArray, from: Int, to: Int) {
        val click = active ?: return
        val n = minOf(to - from, click.size - pos)
        if (n > 0) {
            System.arraycopy(click, pos, out, from, n)
            pos += n
        }
        if (pos >= click.size) active = null
    }
}
