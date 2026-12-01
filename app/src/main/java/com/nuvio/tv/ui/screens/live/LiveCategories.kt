package com.nuvio.tv.ui.screens.live

import com.nuvio.tv.domain.model.Addon
import com.nuvio.tv.domain.model.CatalogDescriptor

/**
 * Noble fork: the Live screen's categories on the left.
 *
 * The IPTV addon names each live row "Category › Group" (for example "Sports channels › Sky Sports"). Rows that share
 * a category become one entry on the left, in the addon's order, and each group is a heading inside it. A row without
 * the "›" is a category of its own, as before. This keeps the provider's own groups as the foundation (new channels land
 * in the right place by themselves) with a short, Sky-style list of categories on top.
 */
internal object LiveCategories {
    private val SEPARATORS = listOf(" › ", " > ")

    /** Rows that live in the IPTV collection on Home (Today, Manchester United), not in Live TV. */
    private val HOME_ONLY = setOf("fb_today", "fb_my")

    /** Noble fork (noble.22 test): categories left out of Live TV (football matches live in Today's Games on Home). */
    private val HIDDEN = setOf("football")

    /** Categories that go to the bottom of the list (rarely used). */
    private val LAST = setOf("events & ppv")

    /** "Sports channels › Sky Sports" -> ("Sports channels", "Sky Sports"); "4K Sports" -> ("4K Sports", null). */
    fun split(name: String): Pair<String, String?> {
        val trimmed = name.trim()
        for (sep in SEPARATORS) {
            val at = trimmed.indexOf(sep)
            if (at > 0) {
                val category = trimmed.substring(0, at).trim()
                val group = trimmed.substring(at + sep.length).trim()
                if (category.isNotEmpty() && group.isNotEmpty()) return category to group
            }
        }
        return trimmed to null
    }

    fun build(rows: List<Pair<Addon, CatalogDescriptor>>): List<LiveGroup> {
        // Category name -> its groups (name -> rows), both in the order the addon lists them.
        val categories = LinkedHashMap<String, LinkedHashMap<String, MutableList<Pair<Addon, CatalogDescriptor>>>>()
        rows.filterNot { it.second.id in HOME_ONLY }.forEach { row ->
            val (category, group) = split(row.second.name)
            categories.getOrPut(category) { LinkedHashMap() }
                .getOrPut(group ?: category) { mutableListOf() }
                .add(row)
        }
        val ordered = categories.entries
            .filterNot { it.key.lowercase() in HIDDEN }
            .sortedBy { if (it.key.lowercase() in LAST) 1 else 0 } // stable: the addon's order otherwise
        return ordered.map { (category, groups) ->
            val first = groups.values.first().first()
            LiveGroup(
                // One row on its own keeps its old key, so the last group and saved lists carry over.
                key = if (groups.size == 1 && groups.values.first().size == 1) {
                    "${first.first.baseUrl}|${first.second.id}"
                } else {
                    "category|$category"
                },
                name = category,
                kind = LiveGroup.Kind.CATALOG,
                sections = groups.map { (group, sources) -> LiveSection(group, sources) }
            )
        }
    }
}
