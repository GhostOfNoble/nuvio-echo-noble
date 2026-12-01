package com.nuvio.tv.core.noble

import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.SystemClock
import android.util.Log
import android.widget.Toast
import com.nuvio.tv.R

/**
 * Noble fork (noble.21 feedback, slow start): times one cold start, app open to Home on screen, in the stages the code
 * waits on. With the play timer on (Settings > Live TV > Speed), Home shows it as a note when it first appears.
 * Nothing is sent anywhere.
 */
object StartupTimer {
    private const val TAG = "NobleStartup"

    @Volatile private var reported = false
    @Volatile private var portalDoneAt = 0L
    @Volatile private var pickedAt = 0L
    @Volatile private var gateAt = 0L
    @Volatile private var gateByTimeout = false
    @Volatile private var settledAt = 0L
    @Volatile private var sourcesAt = 0L
    @Volatile private var settledByCap = false

    private fun now() = SystemClock.elapsedRealtime()

    private fun processStart(): Long =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) Process.getStartElapsedRealtime() else 0L

    /** The launch Portal finished (or was skipped). */
    fun onPortalDone() { if (portalDoneAt == 0L) portalDoneAt = now() }

    /** A profile was picked on Who's watching. */
    fun onProfilePicked() { if (pickedAt == 0L) pickedAt = now() }

    /** Home's loading gate let go: catalogs and Continue Watching in, or its 5 s limit. */
    fun onHomeGate(timeout: Boolean) {
        if (gateAt != 0L) return
        gateAt = now()
        gateByTimeout = timeout
    }

    /** Home's built-in rows and smart highlights have loaded. */
    fun onHomeSources() { if (sourcesAt == 0L) sourcesAt = now() }

    /** Home's rows stopped moving, or its 4.5 s limit. */
    fun onHomeSettled(cap: Boolean) {
        if (settledAt != 0L) return
        settledAt = now()
        settledByCap = cap
    }

    /** Home is on screen. */
    fun onHomeShown() {
        if (reported) return
        reported = true
        val end = now()
        val start = processStart().takeIf { it > 0L } ?: return
        fun s(ms: Long) = String.format(java.util.Locale.UK, "%.1f", ms.coerceAtLeast(0L) / 1000.0)
        val portal = portalDoneAt.takeIf { it > 0L } ?: start
        // Without Who's watching, Home's wait starts when the Portal ends.
        val picked = pickedAt.takeIf { it > 0L } ?: portal
        val gate = gateAt.takeIf { it > 0L } ?: picked
        val settled = settledAt.takeIf { it > 0L } ?: gate
        val text = buildString {
            append("Start ${s(end - start)} s. Portal ${s(portal - start)} s")
            if (pickedAt > 0L) append(", Who's watching ${s(picked - portal)} s")
            append(", catalogs ${s(gate - picked)} s")
            if (gateByTimeout) append(" (5 s limit)")
            append(", rows ${s(settled - gate)} s")
            if (sourcesAt > 0L) append(" (sources in at ${s(sourcesAt - gate)} s)")
            if (settledByCap) append(" (4.5 s limit)")
            append(", draw ${s(end - settled)} s")
        }
        Log.i(TAG, text)
        val context = PlayTimer.context ?: return
        if (!PlayTimer.enabled) return
        Handler(Looper.getMainLooper()).post { Toast.makeText(context, text, Toast.LENGTH_LONG).show() }
    }
}
