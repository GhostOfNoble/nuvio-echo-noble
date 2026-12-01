package com.nuvio.tv.core.noble

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.widget.Toast
import com.nuvio.tv.R

/**
 * Noble fork: the play timer for the speed pass. With it on (Settings > Noble), each Play shows how long it took to
 * the first picture, split into finding the sources, opening the link, and the player's own start. Nothing is sent
 * anywhere; it's a note on screen for Nabil to read off.
 */
object PlayTimer {
    private const val PREFS = "noble_play_timer"
    private const val KEY_ON = "on"

    @Volatile private var appContext: Context? = null
    internal val context: Context? get() = appContext
    @Volatile private var startedAt = 0L
    @Volatile private var sourceAt = 0L
    @Volatile private var playerAt = 0L

    fun init(context: Context) {
        appContext = context.applicationContext
    }

    var enabled: Boolean
        get() = appContext?.getSharedPreferences(PREFS, Context.MODE_PRIVATE)?.getBoolean(KEY_ON, false) ?: false
        set(value) {
            appContext?.getSharedPreferences(PREFS, Context.MODE_PRIVATE)?.edit()?.putBoolean(KEY_ON, value)?.apply()
        }

    /** Play pressed: the sources screen opened. */
    fun onPlayPressed() {
        startedAt = SystemClock.elapsedRealtime()
        sourceAt = 0L
        playerAt = 0L
    }

    /** A source was picked (or chosen by hand). */
    fun onSourceChosen() {
        if (startedAt > 0L && sourceAt == 0L) sourceAt = SystemClock.elapsedRealtime()
    }

    /** The player handed the link to the video engine. */
    fun onPlayerLoading() {
        if (startedAt > 0L && playerAt == 0L) playerAt = SystemClock.elapsedRealtime()
    }

    /** The first picture is on screen. */
    fun onFirstFrame() {
        val start = startedAt
        if (start == 0L) return
        startedAt = 0L
        val context = appContext ?: return
        if (!enabled) return
        val now = SystemClock.elapsedRealtime()
        fun secs(ms: Long) = String.format(java.util.Locale.UK, "%.1f", ms / 1000.0)
        val source = sourceAt.takeIf { it > 0L } ?: start
        val player = playerAt.takeIf { it > 0L } ?: source
        val text = context.getString(
            R.string.noble_play_timer_result,
            secs(now - start),
            secs(source - start),
            secs(player - source),
            secs(now - player)
        )
        Handler(Looper.getMainLooper()).post { Toast.makeText(context, text, Toast.LENGTH_LONG).show() }
    }
}
