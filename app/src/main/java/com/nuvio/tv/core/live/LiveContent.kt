package com.nuvio.tv.core.live

import com.nuvio.tv.domain.model.Addon

/**
 * Noble fork: knows which items are live TV.
 *
 * Live = anything served by Nabil's IPTV addons (manifest ids starting "com.nabil.iptv", which covers the
 * "com.nabil.iptv.mum" profile too), recognised by the id prefixes those addons declare, plus the fixed
 * "xtl:" and "xtc:" (a channel's streams, used for football matches) prefixes and Stremio's "tv"/"channel" types (when the id is not a film or show id). No addon URL or token is stored in code: the prefixes
 * and base URLs are read at runtime from the installed addons.
 */
object LiveContent {
    private const val LIVE_ADDON_ID_PREFIX = "com.nabil.iptv"
    private val FIXED_PREFIXES = setOf("xtl:", "xtc:")

    /** Prefixes shared with films and shows; never treated as live even if an IPTV addon lists them. */
    private val COMMON_PREFIXES = listOf("tt", "tmdb", "imdb", "tvdb", "kitsu", "mal", "anilist", "trakt", "anidb", "simkl")

    @Volatile private var idPrefixes: Set<String> = FIXED_PREFIXES
    @Volatile private var addonBaseUrls: Set<String> = emptySet()
    /** Noble fork: the installed IPTV addons' base URLs as installed (the TV guide asks them for programmes). */
    @Volatile var liveAddonBaseUrls: List<String> = emptyList()
        private set

    fun isLiveAddonId(addonId: String?): Boolean =
        addonId?.startsWith(LIVE_ADDON_ID_PREFIX, ignoreCase = true) == true

    fun updateInstalledAddons(addons: List<Addon>) {
        val live = addons.filter { isLiveAddonId(it.id) }
        idPrefixes = FIXED_PREFIXES + live.flatMap { it.idPrefixes }
            .map { it.trim() }
            .filter { prefix ->
                prefix.length >= 2 && COMMON_PREFIXES.none { prefix.startsWith(it, ignoreCase = true) }
            }
        addonBaseUrls = live.map { normalize(it.baseUrl) }.toSet()
        liveAddonBaseUrls = live.map { it.baseUrl }
    }

    /** Anything served by the IPTV addons, live or on demand (by the id prefixes they declare). */
    fun isFromIptvAddon(itemId: String?): Boolean {
        val id = itemId ?: return false
        return idPrefixes.any { id.startsWith(it, ignoreCase = true) }
    }

    fun isLiveAddonBaseUrl(baseUrl: String?): Boolean =
        !baseUrl.isNullOrBlank() && normalize(baseUrl) in addonBaseUrls

    fun isLive(itemId: String?, itemType: String? = null, addonBaseUrl: String? = null): Boolean {
        val id = itemId ?: return false
        // Live channel ids from the IPTV addon are always live.
        if (FIXED_PREFIXES.any { id.startsWith(it, ignoreCase = true) }) return true
        // The IPTV addons also serve on-demand films and shows: those are never live.
        if (isFilmOrShowType(itemType)) return false
        // Anything else from the IPTV addons (games, events) counts as live, but only when its type is known
        // and isn't a film or show; an unknown type isn't guessed at.
        if (itemType != null &&
            (isLiveAddonBaseUrl(addonBaseUrl) || idPrefixes.any { id.startsWith(it, ignoreCase = true) })
        ) {
            return true
        }
        // "tv" is also used for TV shows (TMDB, Trakt): only counts as live when the id isn't a film/show id.
        val liveType = itemType != null && (itemType.equals("tv", true) || itemType.equals("channel", true))
        return liveType && !isFilmOrShowId(id)
    }

    private fun isFilmOrShowType(type: String?): Boolean =
        type != null && (type.equals("movie", true) || type.equals("series", true) || type.equals("anime", true))

    private fun isFilmOrShowId(id: String): Boolean =
        id.all { it.isDigit() } || COMMON_PREFIXES.any { id.startsWith(it, ignoreCase = true) }

    private fun normalize(url: String): String =
        url.trim().removeSuffix("/manifest.json").trimEnd('/').lowercase()
}
