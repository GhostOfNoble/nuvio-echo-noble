package com.nuvio.tv.core.intro

import android.os.SystemClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Whether the playback intro is on screen. The intro is drawn above the whole app so it can
 * start the moment media is opened (on the source screen when it auto-plays) and carry on,
 * unbroken, into the player. While "Playback intro" is on, everything that starts playing media
 * starts it: opening the player, next episode (by hand or automatically), picking an episode,
 * a source or a quality.
 */
object PlaybackIntroState {
    private val _active = MutableStateFlow(false)
    val active: StateFlow<Boolean> = _active.asStateFlow()

    @Volatile
    private var handedOffAtMs = 0L

    /** Starts the intro unless one is already playing. */
    fun start() {
        if (_active.value) return
        _active.value = true
    }

    /**
     * Noble fork (noble.21 feedback): the Night Portal waits for the stream. Opening a title only arms it; it plays
     * when the picture is ready (the player's first play), so it sits between the loading screen and the film.
     */
    private val _armed = MutableStateFlow(false)
    val armed: StateFlow<Boolean> = _armed.asStateFlow()

    /** The stream has started: plays the intro if one is waiting for it. */
    fun startIfArmed() {
        if (!_armed.value) return
        // Active first, so the player's hold never sees neither (it would let go of playback for a moment).
        start()
        _armed.value = false
    }

    fun disarm() {
        _armed.value = false
    }

    /**
     * Arms the intro for a title that's about to open in the player (the source screen
     * auto-playing it), so the player opening next doesn't arm it a second time.
     */
    fun startBeforePlayer() {
        handedOffAtMs = SystemClock.elapsedRealtime()
        _armed.value = true
    }

    /** Noble fork: whether the next player opening may play the intro (a first-time film or show start). */
    @Volatile
    private var nextOpenAllowed = false

    fun allowNextPlayerOpen(allowed: Boolean) {
        nextOpenAllowed = allowed
    }

    /** For the player opening: arms the intro (it plays once the stream starts) unless the screen that opened it did. */
    fun startOnPlayerOpen() {
        val allowed = nextOpenAllowed
        nextOpenAllowed = false
        val handedOff = handedOffAtMs
        handedOffAtMs = 0L
        if (handedOff != 0L && SystemClock.elapsedRealtime() - handedOff < HANDOFF_WINDOW_MS) return
        if (!allowed) {
            _armed.value = false
            return
        }
        _armed.value = true
    }

    fun finish() {
        _active.value = false
    }

    /** Longest a source screen's intro waits for its player before it no longer counts. */
    private const val HANDOFF_WINDOW_MS = 30_000L
}
