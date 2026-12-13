package com.k1monfared.metronome

import android.content.Context

/** Remembers which watches the user chose. Null means never chosen, which counts as all watches. */
interface SelectionStore {
    fun load(): Set<Long>?
    fun save(ids: Set<Long>)
}

class MemorySelectionStore(private var ids: Set<Long>? = null) : SelectionStore {
    override fun load() = ids
    override fun save(ids: Set<Long>) { this.ids = ids }
}

class PrefsSelectionStore(context: Context) : SelectionStore {
    private val prefs = context.applicationContext.getSharedPreferences("watches", Context.MODE_PRIVATE)

    override fun load(): Set<Long>? =
        prefs.getStringSet(KEY, null)?.mapNotNull { it.toLongOrNull() }?.toSet()

    override fun save(ids: Set<Long>) {
        prefs.edit().putStringSet(KEY, ids.map { it.toString() }.toSet()).apply()
    }

    private companion object {
        const val KEY = "selected"
    }
}
