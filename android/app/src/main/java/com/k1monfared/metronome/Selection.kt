package com.k1monfared.metronome

import android.content.Context

/** Remembers which watches the user chose. Null means never chosen, which counts as all watches. */
interface SelectionStore {
    fun load(): Set<Long>?
    fun save(ids: Set<Long>)
    fun loadFollow(): Boolean = false
    fun saveFollow(on: Boolean) {}
}

class MemorySelectionStore(private var ids: Set<Long>? = null) : SelectionStore {
    override fun load() = ids
    private var follow = false
    override fun save(ids: Set<Long>) { this.ids = ids }
    override fun loadFollow() = follow
    override fun saveFollow(on: Boolean) { follow = on }
}

class PrefsSelectionStore(context: Context) : SelectionStore {
    private val prefs = context.applicationContext.getSharedPreferences("watches", Context.MODE_PRIVATE)

    override fun load(): Set<Long>? =
        prefs.getStringSet(KEY, null)?.mapNotNull { it.toLongOrNull() }?.toSet()

    override fun save(ids: Set<Long>) {
        prefs.edit().putStringSet(KEY, ids.map { it.toString() }.toSet()).apply()
    }

    override fun loadFollow() = prefs.getBoolean(FOLLOW, false)
    override fun saveFollow(on: Boolean) { prefs.edit().putBoolean(FOLLOW, on).apply() }

    private companion object {
        const val FOLLOW = "follow"
        const val KEY = "selected"
    }
}
