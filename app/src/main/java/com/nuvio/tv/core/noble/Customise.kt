package com.nuvio.tv.core.noble

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject

/**
 * Noble fork (Customise everywhere, 5 Dec 2026): what each view hides and the order its items were moved into,
 * saved on this TV per profile. Nothing here changes the Nuvio account's collections.
 *
 * A view is named by a [scope] (for example "home.rows", "row:<rowKey>", "grid:<folderId>:<tab>", "live.groups");
 * items in it are named by their own stable keys.
 */
object Customise {
    private const val PREFS = "noble_customise"

    @Volatile private var prefs: android.content.SharedPreferences? = null

    private val _changes = MutableStateFlow(0)
    /** Bumps on every change, so screens can re-apply. */
    val changes: StateFlow<Int> = _changes

    fun init(context: Context) {
        prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    }

    private fun key(scope: String): String = "${scope}_p${com.nuvio.tv.core.mum.SimpleMode.activeProfileId}"

    private data class Entry(val hidden: Set<String>, val order: List<String>)

    private fun read(scope: String): Entry {
        val raw = prefs?.getString(key(scope), null) ?: return Entry(emptySet(), emptyList())
        return runCatching {
            val o = JSONObject(raw)
            val h = o.optJSONArray("h") ?: JSONArray()
            val r = o.optJSONArray("o") ?: JSONArray()
            Entry((0 until h.length()).map { h.getString(it) }.toSet(), (0 until r.length()).map { r.getString(it) })
        }.getOrDefault(Entry(emptySet(), emptyList()))
    }

    private fun write(scope: String, entry: Entry) {
        val o = JSONObject()
            .put("h", JSONArray(entry.hidden.toList()))
            .put("o", JSONArray(entry.order))
        prefs?.edit()?.putString(key(scope), o.toString())?.apply()
        _changes.value++
    }

    fun isHidden(scope: String, itemKey: String): Boolean = itemKey in read(scope).hidden

    fun hiddenCount(scope: String): Int = read(scope).hidden.size

    fun setHidden(scope: String, itemKey: String, hidden: Boolean) {
        val e = read(scope)
        write(scope, e.copy(hidden = if (hidden) e.hidden + itemKey else e.hidden - itemKey))
    }

    /** Saves [keys] (the view's items, in the order now shown) as the view's order. */
    fun saveOrder(scope: String, keys: List<String>) {
        write(scope, read(scope).copy(order = keys))
    }

    /** Clears everything saved for [scope]: all items shown again, in the original order. */
    fun reset(scope: String) {
        prefs?.edit()?.remove(key(scope))?.apply()
        _changes.value++
    }

    /**
     * The view's items in their saved order. Items moved by hand come in that order; new items the view has gained
     * since keep their own place after them. Hidden items are dropped unless [keepHidden] (customising).
     */
    fun <T> apply(scope: String, items: List<T>, keepHidden: Boolean = false, keyOf: (T) -> String): List<T> {
        val e = read(scope)
        if (e.hidden.isEmpty() && e.order.isEmpty()) return items
        val rank = e.order.withIndex().associate { it.value to it.index }
        val sorted = if (rank.isEmpty()) items else items.withIndex()
            .sortedWith(compareBy({ rank[keyOf(it.value)] ?: Int.MAX_VALUE }, { it.index }))
            .map { it.value }
        return if (keepHidden) sorted else sorted.filter { keyOf(it) !in e.hidden }
    }

    /** Moves [itemKey] one place by [delta] among [shownKeys] (the view's keys as shown) and saves the order. */
    fun move(scope: String, shownKeys: List<String>, itemKey: String, delta: Int): Boolean {
        val i = shownKeys.indexOf(itemKey)
        val j = i + delta
        if (i < 0 || j !in shownKeys.indices) return false
        val list = shownKeys.toMutableList()
        list.removeAt(i)
        list.add(j, itemKey)
        saveOrder(scope, list)
        return true
    }
}
