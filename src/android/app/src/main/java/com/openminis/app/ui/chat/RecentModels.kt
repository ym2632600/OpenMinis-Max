package com.openminis.app.ui.chat

import android.content.Context
import com.openminis.app.data.model.ModelEntry

/**
 * D8 "Recent Used": the last few distinct models the user picked in the model
 * picker. Purely local (one new SharedPreferences key, model ids only). The
 * list logic is pure so it is unit tested; the picker shows the section only
 * for an empty search and only for ids that still exist in the current config.
 */
internal object RecentModels {
    const val CAP = 5
    private const val PREFS = "recent_models"
    private const val KEY = "ids"
    private const val SEP = "\n"

    /** Puts [id] first, removes an older copy, keeps at most [cap]. */
    fun push(current: List<String>, id: String, cap: Int = CAP): List<String> {
        if (id.isBlank()) return current
        return (listOf(id) + current.filterNot { it == id }).take(cap)
    }

    /** Recent ids that still resolve to a visible entry, in recency order, deduplicated. */
    fun resolve(ids: List<String>, entries: List<ModelEntry>, cap: Int = CAP): List<ModelEntry> {
        val byId = entries.asSequence().filter { !it.isHidden }.associateBy { it.id }
        return ids.asSequence().distinct().mapNotNull { byId[it] }.take(cap).toList()
    }

    fun load(context: Context): List<String> =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY, "").orEmpty()
            .split(SEP).filter { it.isNotBlank() }

    fun record(context: Context, id: String) {
        val next = push(load(context), id)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY, next.joinToString(SEP)).apply()
    }
}
