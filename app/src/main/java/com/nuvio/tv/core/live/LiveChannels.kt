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
    private const val KEY_START_IN_LAST = "start_in_last"
    private const val KEY_ADAPTIVE_BUFFER = "adaptive_buffer"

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

    // ── Last channel ─────────────────────────────────────────────────────────────────────────

    fun onChannelStarted(channel: LiveChannel) {
        val p = prefs ?: return
        val last = LiveChannel.fromJson(p.getString(KEY_LAST, null))
        if (last?.id == channel.id) return
        p.edit()
            .putString(KEY_PREVIOUS, last?.toJson())
            .putString(KEY_LAST, channel.toJson())
            .apply()
    }

    fun lastChannel(): LiveChannel? = LiveChannel.fromJson(prefs?.getString(KEY_LAST, null))

    fun previousChannel(): LiveChannel? = LiveChannel.fromJson(prefs?.getString(KEY_PREVIOUS, null))

    @Volatile private var startupChannelClaimed = false

    /** True once per app start: the startup jump to the last channel happens only once. */
    @Synchronized
    fun claimStartupChannel(): Boolean {
        if (startupChannelClaimed) return false
        startupChannelClaimed = true
        return true
    }

    var adaptiveBuffer: Boolean
        get() = prefs?.getBoolean(KEY_ADAPTIVE_BUFFER, true) ?: true
        set(value) {
            prefs?.edit()?.putBoolean(KEY_ADAPTIVE_BUFFER, value)?.apply()
        }

    var startInLastChannel: Boolean
        get() = prefs?.getBoolean(KEY_START_IN_LAST, false) ?: false
        set(value) {
            prefs?.edit()?.putBoolean(KEY_START_IN_LAST, value)?.apply()
        }

    private val TAGS = Regex(
        "\\b(uhd|fhd|hd|sd|4k|8k|hevc|h265|h264|raw|backup|hls|ts|50fps|60fps)\\b|[\\[\\(].*?[\\]\\)]|[|:•·\\-_]",
        RegexOption.IGNORE_CASE
    )

    private fun nameKey(name: String): String =
        name.replace(TAGS, " ")
            .lowercase().replace(Regex("\\s+"), " ").trim()
}
