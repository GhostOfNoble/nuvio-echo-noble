package com.nuvio.tv.ui.screens.live

import com.nuvio.tv.domain.model.Addon
import com.nuvio.tv.domain.model.CatalogDescriptor

/**
 * Noble fork: the Live screen's groups on the left. For now each of the IPTV addon's live rows is its own group,
 * in the addon's order and with the addon's names (the app-made categories were taken out on 30 Nov until the
 * grouping is decided).
 */
internal object LiveCategories {
    fun build(rows: List<Pair<Addon, CatalogDescriptor>>): List<LiveGroup> = rows.map { row ->
        val (addon, catalog) = row
        LiveGroup(
            key = "${addon.baseUrl}|${catalog.id}",
            name = catalog.name.trim(),
            kind = LiveGroup.Kind.CATALOG,
            sections = listOf(LiveSection(catalog.name.trim(), listOf(row)))
        )
    }
}
