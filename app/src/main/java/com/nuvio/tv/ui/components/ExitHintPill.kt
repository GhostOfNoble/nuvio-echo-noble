package com.nuvio.tv.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import com.nuvio.tv.R
import com.nuvio.tv.ui.theme.Mosaic
import com.nuvio.tv.ui.theme.isMosaic
import com.nuvio.tv.ui.theme.zelligeSquares

/**
 * Noble fork (noble.26): "Press back again to exit" drawn by the app, in the theme, instead of an Android toast (the
 * system draws a toast with the app's fixed icon, which never followed the theme).
 */
@Composable
internal fun ExitHintPill(visible: Boolean, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize().padding(bottom = 48.dp), contentAlignment = Alignment.BottomCenter) {
        AnimatedVisibility(visible = visible, enter = fadeIn(tween(120)), exit = fadeOut(tween(200))) {
            val shape = RoundedCornerShape(50)
            val mosaic = isMosaic
            val edge = if (mosaic) Mosaic.Gold.copy(alpha = 0.7f) else Color.White.copy(alpha = 0.25f)
            Row(
                modifier = Modifier
                    .clip(shape)
                    .background(if (mosaic) Mosaic.variant.deep.copy(alpha = 0.94f) else Color(0xF0202020))
                    .border(1.dp, edge, shape)
                    .padding(start = 12.dp, end = 20.dp, top = 9.dp, bottom = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (mosaic) {
                    // The theme's mark: the zellige star in gold with the white play button.
                    Canvas(Modifier.size(26.dp)) {
                        val c = center
                        val r = size.minDimension * 0.46f
                        val gold = Brush.linearGradient(Mosaic.GoldRing, start = Offset.Zero, end = Offset(size.width, size.height))
                        zelligeSquares(c, r).forEach { drawPath(it, gold, style = Stroke(width = r * 0.11f)) }
                        val t = r * 0.32f
                        drawPath(Path().apply {
                            moveTo(c.x - t * 0.55f, c.y - t * 0.75f)
                            lineTo(c.x + t * 0.85f, c.y)
                            lineTo(c.x - t * 0.55f, c.y + t * 0.75f)
                            close()
                        }, Color.White)
                    }
                    Spacer(Modifier.width(10.dp))
                }
                Text(
                    text = stringResource(R.string.confirm_exit_toast),
                    color = if (mosaic) Mosaic.Cream else Color.White,
                    fontSize = 16.sp
                )
            }
        }
    }
}
