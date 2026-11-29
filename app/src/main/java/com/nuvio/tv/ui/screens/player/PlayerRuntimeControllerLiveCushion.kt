package com.nuvio.tv.ui.screens.player

import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** Noble fork: how much live TV the cushion saves up ahead of what's on screen. */
private const val LIVE_CUSHION_TARGET_MS = 20_000L
/** Below this the cushion builds; it stops building once the target is reached (a gap so it doesn't flicker). */
private const val LIVE_CUSHION_LOW_MS = 17_000L
private const val LIVE_CUSHION_SPEED = 0.97f

/**
 * Noble fork: the adaptive live TV cushion. On live TV, while less than about 20 seconds are buffered ahead, the
 * picture plays 3% slower, so a short drop in the feed is covered instead of stalling. It does nothing when the
 * viewer has picked another speed, and goes back to normal speed once the cushion is full.
 */
internal fun PlayerRuntimeController.startLiveCushion() {
    if (!isLivePlayback || !com.nuvio.tv.core.live.LiveChannels.adaptiveBuffer) return
    if (liveCushionJob?.isActive == true) return
    liveCushionJob = scope.launch {
        var building = false
        while (isActive) {
            delay(1_000)
            val player = _exoPlayer ?: continue
            if (_uiState.value.playbackSpeed != 1f || !player.isPlaying) continue
            val ahead = player.bufferedPosition - player.currentPosition
            val shouldBuild = when {
                ahead < LIVE_CUSHION_LOW_MS -> true
                ahead >= LIVE_CUSHION_TARGET_MS -> false
                else -> building
            }
            if (shouldBuild != building) {
                building = shouldBuild
                player.setPlaybackSpeed(if (building) LIVE_CUSHION_SPEED else 1f)
            }
        }
    }
}
