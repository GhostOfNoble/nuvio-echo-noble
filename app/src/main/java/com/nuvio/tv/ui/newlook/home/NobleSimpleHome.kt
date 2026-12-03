package com.nuvio.tv.ui.newlook.home

import com.nuvio.tv.core.live.LiveChannel
import com.nuvio.tv.core.live.LiveChannels
import com.nuvio.tv.core.live.LiveContent
import com.nuvio.tv.ui.screens.home.ContinueWatchingItem
import com.nuvio.tv.ui.screens.home.HeroPreview
import com.nuvio.tv.ui.screens.home.ModernCarouselItem
import com.nuvio.tv.ui.screens.home.ModernPayload
import com.nuvio.tv.ui.util.asStable

/**
 * Noble fork: Home in Mum mode. Only what comes from the IPTV addon (its channels, categories and on-demand rows),
 * with her Favourites and Most watched channels on top, and Continue Watching kept to IPTV titles. No hero, no
 * built-in rows (Top 20 and the like), no other addons' rows.
 */
internal fun simpleModeRows(
    rows: List<NewLookRow>,
    favouritesTitle: String,
    mostWatchedTitle: String
): List<NewLookRow> {
    val out = ArrayList<NewLookRow>()
    if (LiveChannels.showFavouritesRow) {
        LiveChannels.favourites().takeIf { it.isNotEmpty() }?.let { out += channelRow(FAVOURITES_KEY, favouritesTitle, it) }
    }
    if (LiveChannels.showMostWatchedRow) {
        LiveChannels.mostWatched().takeIf { it.isNotEmpty() }?.let { out += channelRow(MOST_WATCHED_KEY, mostWatchedTitle, it) }
    }
    for (row in rows) {
        when {
            row.kind == RowKind.WIDE -> {
                val items = row.items.filter { item ->
                    when (val payload = item.payload) {
                        is ModernPayload.ContinueWatching -> LiveContent.isFromIptvAddon(payload.item.contentIdOrNull())
                        is ModernPayload.Catalog -> LiveContent.isFromIptvAddon(payload.itemId)
                        else -> false
                    }
                }
                if (items.isNotEmpty()) out += row.copy(items = items)
            }
            row.builtIn != null || row.smart != null -> Unit
            // Her categories and channel groups (collections set up for her profile).
            row.collection -> out += row
            isIptvRow(row) -> out += row.copy(kind = RowKind.POSTER)
        }
    }
    return out
}

/**
 * Noble fork: Home's default order puts the IPTV rows first. Built-in rows (Trending, Top 20, For you, Because you
 * watched) and Smart Highlights move to just after the last IPTV row, keeping their own order. Only used while the
 * user hasn't set their own row order.
 */
/** Noble fork (noble.26): Continue Watching moved to the top, the other rows in their order. */
internal fun continueWatchingFirst(rows: List<NewLookRow>): List<NewLookRow> {
    val cw = rows.indexOfFirst { it.key == com.nuvio.tv.ui.screens.home.MODERN_CONTINUE_WATCHING_ROW_KEY }
    if (cw <= 0) return rows
    return listOf(rows[cw]) + rows.filterIndexed { i, _ -> i != cw }
}

internal fun iptvFirstRows(rows: List<NewLookRow>): List<NewLookRow> {
    fun movable(row: NewLookRow) = row.builtIn != null || row.smart != null
    val lastIptv = rows.indexOfLast { !movable(it) && isIptvRow(it) }
    if (lastIptv < 0) return rows
    val moved = rows.take(lastIptv + 1).filter(::movable)
    if (moved.isEmpty()) return rows
    return rows.take(lastIptv + 1).filterNot(::movable) + moved + rows.drop(lastIptv + 1)
}

/**
 * A row from the IPTV addon: by the addon's id when the row knows it, otherwise by its titles (IPTV ids, or the
 * IPTV addon's address). A row still loading counts when its addon is the IPTV one.
 */
private fun isIptvRow(row: NewLookRow): Boolean {
    if (LiveContent.isLiveAddonId(row.source?.addonId)) return true
    return row.items.any { item ->
        val payload = item.payload as? ModernPayload.Catalog ?: return@any false
        LiveContent.isFromIptvAddon(payload.itemId) || LiveContent.isLiveAddonBaseUrl(payload.addonBaseUrl)
    }
}

private fun ContinueWatchingItem.contentIdOrNull(): String? = when (this) {
    is ContinueWatchingItem.InProgress -> progress.contentId
    is ContinueWatchingItem.NextUp -> info.contentId
    else -> null
}

private const val FAVOURITES_KEY = "noble_favourites"
private const val MOST_WATCHED_KEY = "noble_most_watched"

private fun channelRow(key: String, title: String, channels: List<LiveChannel>) = NewLookRow(
    key = key,
    title = title,
    kind = RowKind.POSTER,
    items = channels.map { channel ->
        val itemKey = "${key}_${channel.id}"
        val image = channel.poster ?: channel.logo
        ModernCarouselItem(
            key = itemKey,
            title = channel.name,
            subtitle = null,
            imageUrl = image,
            heroPreview = HeroPreview(
                title = channel.name,
                logo = channel.logo,
                description = null,
                contentTypeText = null,
                yearText = null,
                imdbText = null,
                genres = emptyList<String>().asStable(),
                poster = channel.poster,
                backdrop = null,
                imageUrl = image
            ),
            payload = ModernPayload.Catalog(
                focusKey = itemKey,
                itemId = channel.id,
                itemType = channel.type,
                addonBaseUrl = channel.addonBaseUrl.orEmpty(),
                trailerTitle = channel.name,
                trailerReleaseInfo = null,
                trailerApiType = channel.type
            )
        )
    }
)

/** The channel behind a Home card, for holding OK to add or remove a favourite; null if it isn't a live channel. */
internal fun liveChannelOf(item: ModernCarouselItem): LiveChannel? {
    val payload = item.payload as? ModernPayload.Catalog ?: return null
    if (!LiveContent.isLive(payload.itemId, payload.itemType, payload.addonBaseUrl.ifBlank { null })) return null
    return LiveChannels.find(payload.itemId) ?: LiveChannel(
        id = payload.itemId,
        type = payload.itemType,
        name = item.title,
        poster = item.metaPreview?.poster ?: item.imageUrl,
        logo = item.metaPreview?.logo,
        addonBaseUrl = payload.addonBaseUrl.ifBlank { null }
    )
}
