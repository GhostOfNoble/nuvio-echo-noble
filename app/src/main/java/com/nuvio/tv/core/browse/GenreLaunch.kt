package com.nuvio.tv.core.browse

/**
 * Noble fork: Search's "Browse by genre" tiles open the Genres screen at a genre. The tile leaves the genre here and
 * the Genres screen takes it as it opens.
 */
object GenreLaunch {
    @Volatile private var pending: String? = null

    fun open(genreId: String) {
        pending = genreId
    }

    fun take(): String? = pending.also { pending = null }
}
