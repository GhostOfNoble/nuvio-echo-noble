@file:OptIn(ExperimentalTvMaterial3Api::class)

package com.nuvio.tv.ui.screens.settings

import androidx.compose.foundation.layout.offset
import com.nuvio.tv.ui.theme.NuvioTheme

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.ui.graphics.Color
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Icon

private const val INDICATOR_FADE_MS = 150
private val IndicatorIconSize = NuvioTheme.spacing.xxl
private val IndicatorEdgeInset = NuvioTheme.spacing.xxs

/**
 * Noble fork (noble.22 test): a thin scroll bar on the right edge instead of up/down arrows, which sat over the text.
 * Drawn only (read in the draw phase), so scrolling doesn't recompose it.
 */
@Composable
internal fun BoxScope.SettingsVerticalScrollIndicators(
    state: ScrollableState,
    modifier: Modifier = Modifier
) {
    val thumbColor = if (com.nuvio.tv.ui.theme.isMosaic) com.nuvio.tv.ui.theme.Mosaic.Gold.copy(alpha = 0.7f)
        else Color.White.copy(alpha = 0.45f)
    val trackColor = Color.White.copy(alpha = 0.08f)
    // Noble fork (noble.25): lazy lists only estimate how much is visible, so the thumb grew and shrank
    // while scrolling (noble.24 test). The first length measured for this list is kept from then on.
    val fixedLength = androidx.compose.runtime.remember(state) { floatArrayOf(-1f) }
    androidx.compose.foundation.Canvas(
        modifier
            .align(Alignment.TopEnd)
            // Noble fork (noble.23 test): the bar sits in a fixed strip just outside the content, in the
            // panel's margin, so it is in the same place on every Settings page and never over a box.
            .offset(x = ScrollBarGutterOffset)
            .fillMaxHeight()
            .width(ScrollBarWidth)
            .padding(vertical = ScrollBarInset)
    ) {
        val (start, measured) = scrollThumb(state) ?: return@Canvas
        if (fixedLength[0] < 0f) fixedLength[0] = measured
        val length = fixedLength[0]
        val radius = androidx.compose.ui.geometry.CornerRadius(size.width / 2f)
        drawRoundRect(trackColor, cornerRadius = radius)
        val minThumb = size.width * 6f
        val h = (size.height * length).coerceAtLeast(minThumb).coerceAtMost(size.height)
        val top = (size.height - h) * start
        drawRoundRect(
            thumbColor,
            topLeft = androidx.compose.ui.geometry.Offset(0f, top),
            size = androidx.compose.ui.geometry.Size(size.width, h),
            cornerRadius = radius
        )
    }
}

/** Where the thumb sits (0 top..1 bottom) and how much of the bar it fills, or null when nothing scrolls. */
private fun scrollThumb(state: ScrollableState): Pair<Float, Float>? {
    if (!state.canScrollBackward && !state.canScrollForward) return null
    return when (state) {
        is androidx.compose.foundation.ScrollState -> {
            val max = state.maxValue.toFloat()
            val viewport = state.viewportSize.toFloat()
            if (max <= 0f || viewport <= 0f) null
            else (state.value / max).coerceIn(0f, 1f) to (viewport / (viewport + max))
        }
        is androidx.compose.foundation.lazy.LazyListState -> {
            val info = state.layoutInfo
            val total = info.totalItemsCount
            val visible = info.visibleItemsInfo
            if (total <= 0 || visible.isEmpty()) null
            else {
                val shown = visible.size.toFloat()
                val first = state.firstVisibleItemIndex +
                    state.firstVisibleItemScrollOffset / (visible.first().size.coerceAtLeast(1)).toFloat()
                val span = (total - shown).coerceAtLeast(1f)
                // Rows differ in height, so the item count only estimates the position. The thumb reaches
                // the ends only when the list really can't scroll further (noble.23 test: it hit the bottom early).
                val estimate = (first / span).coerceIn(0f, 1f)
                val pos = when {
                    !state.canScrollForward -> 1f
                    !state.canScrollBackward -> 0f
                    else -> estimate.coerceIn(0.03f, 0.95f)
                }
                pos to (shown / total).coerceIn(0f, 1f)
            }
        }
        else -> (if (state.canScrollBackward) 1f else 0f) to 0.3f
    }
}

private val ScrollBarWidth = 3.dp
private val ScrollBarGutterOffset = 12.dp
private val ScrollBarInset = 12.dp

@Composable
internal fun BoxScope.SettingsHorizontalScrollIndicators(
    state: ScrollableState,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = state.canScrollBackward,
        modifier = modifier
            .align(Alignment.CenterStart)
            .padding(start = IndicatorEdgeInset),
        enter = fadeIn(animationSpec = tween(INDICATOR_FADE_MS)),
        exit = fadeOut(animationSpec = tween(INDICATOR_FADE_MS))
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
            contentDescription = null,
            tint = NuvioTheme.colors.TextSecondary.copy(alpha = 0.55f),
            modifier = Modifier.size(IndicatorIconSize)
        )
    }
    AnimatedVisibility(
        visible = state.canScrollForward,
        modifier = modifier
            .align(Alignment.CenterEnd)
            .padding(end = IndicatorEdgeInset),
        enter = fadeIn(animationSpec = tween(INDICATOR_FADE_MS)),
        exit = fadeOut(animationSpec = tween(INDICATOR_FADE_MS))
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = NuvioTheme.colors.TextSecondary.copy(alpha = 0.55f),
            modifier = Modifier.size(IndicatorIconSize)
        )
    }
}
