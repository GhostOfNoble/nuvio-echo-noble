package com.nuvio.tv.core.live

import android.content.Context
import com.nuvio.tv.domain.model.CatalogRow
import org.json.JSONObject

/** Noble fork: one live channel as the zapper needs it. */
data class LiveChannel(
    val id: String,
    val type: String,
    val name: String,
    val poster: String?,
    val logo: String?,
    val addonBaseUrl: String?
) {
    fun toJson(): String = JSONObject()
        .put("id", id).put("type", type).put("name", name)
        .put("poster", poster ?: "").put("logo", logo ?: "").put("addon", addonBaseUrl ?: "")
        .toString()

    companion object {
        fun fromJson(json: String?): LiveChannel? = runCatching {
            val o = JSONObject(json ?: return null)
            LiveChannel(
                id = o.getString("id"),
                type = o.getString("type"),
                name = o.optString("name"),
                poster = o.optString("poster").takeIf { it.isNotBlank() },
                logo = o.optString("logo").takeIf { it.isNotBlank() },
                addonBaseUrl = o.optString("addon").takeIf { it.isNotBlank() }
            )
        }.getOrNull()
    }
}

/**
 * Noble fork: the channel lists live TV can zap through. Every catalog row of live channels that the app loads is
 * remembered (most recent first), so the player knows the channel above and below the one playing, the list Left
 * opens, the other copies of the same channel, and the last channel watched. Nothing here is sent anywhere; the last
 * two channels are kept on the TV so the app can start straight into the last one.
 */
object LiveChannels {
    private const val MAX_ROWS = 40
    private const val PREFS = "noble_live_channels"
    private const val KEY_LAST = "last"
    private const val KEY_PREVIOUS = "previous"
    private const val KEY_LAST_GROUP = "last_group"
    private const val KEY_START_IN_LAST = "start_in_last"
    private const val KEY_ADAPTIVE_BUFFER = "adaptive_buffer"
    private const val KEY_FAVOURITES = "favourites"
    private const val KEY_COUNTS = "play_counts"
    private const val KEY_RECENT = "recent"
    /** Noble fork (noble.22 test): Recent keeps the last 10 channels played, newest first, across sessions. */
    private const val MAX_RECENT = 10
    private const val KEY_SHOW_FAVOURITES = "show_favourites"
    private const val KEY_SHOW_MOST_WATCHED = "show_most_watched"

    private val lock = Any()
    /** Catalog key to its channels, most recently loaded last. */
    private val rows = LinkedHashMap<String, List<LiveChannel>>()

    @Volatile private var prefs: android.content.SharedPreferences? = null

    fun init(context: Context) {
        prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    }

    fun record(row: CatalogRow, skip: Int) {
        val channels = row.items
            .filter { LiveContent.isLive(it.id, it.rawType, row.addonBaseUrl) }
            .map {
                LiveChannel(
                    id = it.id,
                    type = it.rawType,
                    name = it.name,
                    poster = it.poster,
                    logo = it.logo,
                    addonBaseUrl = row.addonBaseUrl
                )
            }
        if (channels.isEmpty()) return
        val key = listOf(row.addonBaseUrl, row.catalogId, row.rawType, row.extraArgs.toSortedMap().toString())
            .joinToString("|")
        synchronized(lock) {
            val merged = if (skip > 0) {
                ((rows[key] ?: emptyList()) + channels).distinctBy { it.id }
            } else {
                channels
            }
            rows.remove(key)
            rows[key] = merged
            while (rows.size > MAX_ROWS) rows.remove(rows.keys.first())
        }
    }

    /** The most recently loaded list that holds [id]. */
    fun listFor(id: String): List<LiveChannel> = synchronized(lock) {
        rows.values.reversed().firstOrNull { list -> list.any { it.id == id } } ?: emptyList()
    }

    fun find(id: String): LiveChannel? = synchronized(lock) {
        rows.values.reversed().firstNotNullOfOrNull { list -> list.firstOrNull { it.id == id } }
    }

    /** The channel [step] places from [id] in its list, wrapping round; null if the list isn't known. */
    fun neighbour(id: String, step: Int): LiveChannel? {
        val list = listFor(id)
        if (list.size < 2) return null
        val index = list.indexOfFirst { it.id == id }
        if (index < 0) return null
        return list[Math.floorMod(index + step, list.size)]
    }

    /** Other copies of the same channel (same name once quality and region tags are ignored), in any list. */
    fun copiesOf(id: String): List<LiveChannel> {
        val current = find(id) ?: return emptyList()
        val key = nameKey(current.name)
        if (key.isBlank()) return emptyList()
        return synchronized(lock) {
            rows.values.flatten().filter { it.id != id && nameKey(it.name) == key }.distinctBy { it.id }
        }
    }

    // ── Per profile ──────────────────────────────────────────────────────────────────────────
    // Noble fork: the last channel, favourites, most watched and the live options are kept per profile, so one
    // profile's viewing never changes another's.

    private fun key(name: String): String = "${name}_p${com.nuvio.tv.core.mum.SimpleMode.activeProfileId}"

    // ── Last channel ─────────────────────────────────────────────────────────────────────────

    fun onChannelStarted(channel: LiveChannel) {
        val p = prefs ?: return
        addRecent(channel)
        groupOf(channel.id)?.let { setLastGroup(it) }
        val last = LiveChannel.fromJson(p.getString(key(KEY_LAST), null))
        if (last?.id == channel.id) return
        p.edit()
            .putString(key(KEY_PREVIOUS), last?.toJson())
            .putString(key(KEY_LAST), channel.toJson())
            .apply()
    }

    /** Puts [channel] at the top of Recent (the last [MAX_RECENT] channels played, saved per profile). */
    fun addRecent(channel: LiveChannel) {
        val p = prefs ?: return
        synchronized(lock) {
            val list = (listOf(channel) + recent().filter { it.id != channel.id }).take(MAX_RECENT)
            val array = org.json.JSONArray()
            list.forEach { array.put(it.toJson()) }
            p.edit().putString(key(KEY_RECENT), array.toString()).apply()
        }
    }

    /** The last channels played, newest first; empty until one has been played since this was added. */
    fun recent(): List<LiveChannel> {
        val raw = prefs?.getString(key(KEY_RECENT), null) ?: return emptyList()
        return runCatching {
            val array = org.json.JSONArray(raw)
            (0 until array.length()).mapNotNull { LiveChannel.fromJson(array.optString(it)) }
        }.getOrDefault(emptyList())
    }

    /** The group (addon base URL | catalog id) the last channel was played from, for the Live screen to open on. */
    fun lastGroup(): String? = prefs?.getString(key(KEY_LAST_GROUP), null)

    fun setLastGroup(groupKey: String) {
        prefs?.edit()?.putString(key(KEY_LAST_GROUP), groupKey)?.apply()
    }

    /** The group (addon base URL | catalog id) of the list most recently loaded that holds [id]. */
    fun groupOf(id: String): String? = synchronized(lock) {
        rows.entries.reversed().firstOrNull { (_, list) -> list.any { it.id == id } }
            ?.key?.split("|")?.takeIf { it.size >= 2 }?.let { "${it[0]}|${it[1]}" }
    }

    fun lastChannel(): LiveChannel? = LiveChannel.fromJson(prefs?.getString(key(KEY_LAST), null))

    fun previousChannel(): LiveChannel? = LiveChannel.fromJson(prefs?.getString(key(KEY_PREVIOUS), null))

    @Volatile private var startupChannelClaimed = false

    /** True once per app start: the startup jump to the last channel happens only once. */
    @Synchronized
    fun claimStartupChannel(): Boolean {
        if (startupChannelClaimed) return false
        startupChannelClaimed = true
        return true
    }

    var adaptiveBuffer: Boolean
        get() = prefs?.getBoolean(key(KEY_ADAPTIVE_BUFFER), true) ?: true
        set(value) {
            prefs?.edit()?.putBoolean(key(KEY_ADAPTIVE_BUFFER), value)?.apply()
        }

    var startInLastChannel: Boolean
        get() = prefs?.getBoolean(key(KEY_START_IN_LAST), false) ?: false
        set(value) {
            prefs?.edit()?.putBoolean(key(KEY_START_IN_LAST), value)?.apply()
        }

    // ── Favourites and most watched (for Mum mode's Home) ───────────────────────────────────

    private val _changes = kotlinx.coroutines.flow.MutableStateFlow(0)
    /** Bumps whenever favourites or play counts change, so Home can redraw its rows. */
    val changes: kotlinx.coroutines.flow.StateFlow<Int> = _changes

    var showFavouritesRow: Boolean
        get() = prefs?.getBoolean(key(KEY_SHOW_FAVOURITES), false) ?: false
        set(value) {
            prefs?.edit()?.putBoolean(key(KEY_SHOW_FAVOURITES), value)?.apply()
            _changes.value++
        }

    var showMostWatchedRow: Boolean
        get() = prefs?.getBoolean(key(KEY_SHOW_MOST_WATCHED), true) ?: true
        set(value) {
            prefs?.edit()?.putBoolean(key(KEY_SHOW_MOST_WATCHED), value)?.apply()
            _changes.value++
        }

    fun favourites(): List<LiveChannel> {
        val raw = prefs?.getString(key(KEY_FAVOURITES), null) ?: return emptyList()
        return runCatching {
            val arr = org.json.JSONArray(raw)
            (0 until arr.length()).mapNotNull { LiveChannel.fromJson(arr.getString(it)) }
        }.getOrDefault(emptyList())
    }

    fun isFavourite(id: String): Boolean = favourites().any { it.id == id }

    /** Adds or removes a favourite; true when it is now a favourite. */
    fun toggleFavourite(channel: LiveChannel): Boolean {
        val current = favourites()
        val now = if (current.any { it.id == channel.id }) current.filterNot { it.id == channel.id } else current + channel
        val arr = org.json.JSONArray()
        now.forEach { arr.put(it.toJson()) }
        prefs?.edit()?.putString(key(KEY_FAVOURITES), arr.toString())?.apply()
        _changes.value++
        return now.any { it.id == channel.id }
    }

    /** Counts a channel as watched (the player calls this after a minute on it, so zapping past doesn't count). */
    fun countWatched(channel: LiveChannel) {
        val p = prefs ?: return
        val obj = runCatching { org.json.JSONObject(p.getString(key(KEY_COUNTS), null) ?: "{}") }
            .getOrDefault(org.json.JSONObject())
        val entry = obj.optJSONObject(channel.id) ?: org.json.JSONObject()
        entry.put("n", entry.optInt("n") + 1).put("ch", channel.toJson()).put("at", System.currentTimeMillis())
        obj.put(channel.id, entry)
        // Keep the 60 most played, so the store stays small.
        if (obj.length() > 60) {
            val keys = obj.keys().asSequence().toList().sortedBy { obj.getJSONObject(it).optInt("n") }
            keys.take(obj.length() - 60).forEach { obj.remove(it) }
        }
        p.edit().putString(key(KEY_COUNTS), obj.toString()).apply()
        _changes.value++
    }

    /** Channels this profile has started most often (at least twice), most played first. */
    fun mostWatched(limit: Int = 15): List<LiveChannel> {
        val raw = prefs?.getString(key(KEY_COUNTS), null) ?: return emptyList()
        return runCatching {
            val obj = org.json.JSONObject(raw)
            obj.keys().asSequence()
                .map { obj.getJSONObject(it) }
                .filter { it.optInt("n") >= 2 }
                .sortedWith(compareByDescending<org.json.JSONObject> { it.optInt("n") }.thenByDescending { it.optLong("at") })
                .mapNotNull { LiveChannel.fromJson(it.optString("ch")) }
                .take(limit)
                .toList()
        }.getOrDefault(emptyList())
    }

    private val TAGS = Regex(
        "\\b(uhd|fhd|hd|sd|4k|8k|hevc|h265|h264|raw|backup|hls|ts|50fps|60fps)\\b|[\\[\\(].*?[\\]\\)]|[|:•·\\-_]",
        RegexOption.IGNORE_CASE
    )

    private fun nameKey(name: String): String =
        name.replace(TAGS, " ")
            .lowercase().replace(Regex("\\s+"), " ").trim()
}
