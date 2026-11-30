package com.nuvio.tv.ui.screens.live

import com.nuvio.tv.domain.model.Addon
import com.nuvio.tv.domain.model.CatalogDescriptor

/**
 * Noble fork: sorts the IPTV addon's live rows into a few categories for the Live screen, each with headed parts
 * (Football: Today, Top 5 leagues, ...; UK: General, Entertainment, Sports, ...). The addon itself is unchanged: rows
 * are recognised by their ids and names, and anything not recognised still shows, under "More channels".
 */
internal object LiveCategories {
    private const val FOOTBALL = "Football"
    private const val SPORTS = "Sports channels"
    private const val UK = "UK"
    private const val ARABIC = "Arabic"
    private const val MORE = "More channels"
    private val ORDER = listOf(FOOTBALL, SPORTS, UK, ARABIC, MORE)

    private val TOP_FIVE = setOf("fb_pl", "fb_ll", "fb_sa", "fb_bl", "fb_l1")
    private val EUROPE = setOf("fb_ucl", "fb_uel")

    private fun categoryOf(catalog: CatalogDescriptor): String {
        val id = catalog.id.lowercase()
        val name = catalog.name.trim()
        return when {
            id.startsWith("fb_") || name.contains("football", ignoreCase = true) -> FOOTBALL
            id.startsWith("ch_") || name.contains("sport", ignoreCase = true) && !name.startsWith("UK ", ignoreCase = true) -> SPORTS
            id.startsWith("mu_uk_") || name.startsWith("UK ", ignoreCase = true) -> UK
            id.startsWith("mu_") -> ARABIC
            else -> MORE
        }
    }

    /** The heading a row shows under; rows with the same heading are merged into one part. */
    private fun sectionOf(category: String, catalog: CatalogDescriptor): String {
        val id = catalog.id.lowercase()
        val name = catalog.name.trim()
        return when {
            id in TOP_FIVE -> "Top 5 leagues"
            id in EUROPE -> "Champions & Europa League"
            category == UK -> name.removePrefix("UK ").removePrefix("uk ").trim().ifBlank { name }
            else -> name
        }
    }

    fun build(rows: List<Pair<Addon, CatalogDescriptor>>): List<LiveGroup> {
        val byCategory = LinkedHashMap<String, LinkedHashMap<String, MutableList<Pair<Addon, CatalogDescriptor>>>>()
        rows.forEach { row ->
            val category = categoryOf(row.second)
            val section = sectionOf(category, row.second)
            byCategory.getOrPut(category) { LinkedHashMap() }.getOrPut(section) { ArrayList() } += row
        }
        return ORDER.mapNotNull { category ->
            val sections = byCategory[category] ?: return@mapNotNull null
            LiveGroup(
                key = "cat:$category",
                name = category,
                kind = LiveGroup.Kind.CATALOG,
                sections = sections.map { (name, sources) -> LiveSection(name, sources) }
            )
        }
    }
}
