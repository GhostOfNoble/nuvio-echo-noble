package com.nuvio.tv.ui.newlook

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text

/*
 * Noble fork (Customise everywhere, 5 Dec 2026, signed off from the 92/93/96 mock-ups): the pieces every screen uses
 * when you hold OK to hide or move something. What is saved lives in core/noble/Customise.
 */

private val Veil = Color(0xFF0A1022)
private val CustomiseGold = Color(0xFFE8B54E)
private val CustomiseCream = Color(0xFFF4EFE4)

/** A hidden item while customising: frosted, with the hidden mark. The item being moved: a gold edge. */
@Composable
internal fun Modifier.customiseMark(hidden: Boolean, moving: Boolean, radius: androidx.compose.ui.unit.Dp = 12.dp): Modifier {
    if (!hidden && !moving) return this
    val eye = rememberVectorPainter(Icons.Default.VisibilityOff)
    return this.drawWithContent {
        drawContent()
        val r = CornerRadius(radius.toPx())
        if (hidden) {
            drawRoundRect(Veil.copy(alpha = 0.80f), cornerRadius = r)
            drawRoundRect(Color.White.copy(alpha = 0.08f), cornerRadius = r)
            val s = 30.dp.toPx().coerceAtMost(size.minDimension * 0.6f)
            drawCircle(Color.Black.copy(alpha = 0.5f), radius = s * 0.75f)
            translate((size.width - s) / 2f, (size.height - s) / 2f) {
                with(eye) { draw(Size(s, s), colorFilter = ColorFilter.tint(CustomiseCream)) }
            }
        }
        if (moving) {
            drawRoundRect(CustomiseGold, cornerRadius = r, style = Stroke(3.dp.toPx()))
        }
    }
}

/** The key hints shown while customising, top right of the page. */
@Composable
internal fun CustomiseHintBar(moving: Boolean, vertical: Boolean, modifier: Modifier = Modifier) {
    val pill = RoundedCornerShape(50)
    Row(
        modifier = modifier
            .clip(pill)
            .background(Veil.copy(alpha = 0.88f))
            .border(1.dp, Color.White.copy(alpha = 0.12f), pill)
            .padding(horizontal = 18.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(20.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val keys = if (moving) {
            listOf((if (vertical) "▲ ▼" else "◀ ▶") to "Move", "OK" to "Drop here", "Back" to "Done")
        } else {
            listOf("Hold OK" to "Options", "Back" to "Done")
        }
        keys.forEach { (k, label) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.clip(RoundedCornerShape(6.dp)).background(Color.White.copy(alpha = 0.14f))
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) { Text(k, color = CustomiseCream, fontSize = 12.sp) }
                Spacer(Modifier.width(8.dp))
                Text(label, color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp)
            }
        }
    }
}

/** A short label under the page title while customising. */
internal const val CUSTOMISING_LABEL = "Customising · hidden items show frosted"

/**
 * The hold-OK menu. [hidden]: the item is hidden (shown frosted while customising), so it offers Show. [rowLabel]
 * names the row the item is in, when the item has one, for the row's own Hide and Move. [more]: the screen's usual
 * options for the item, if it has any. [anyHidden]: something on the page is hidden, so it offers to show them.
 */
@Composable
internal fun CustomiseMenu(
    title: String,
    hidden: Boolean,
    onHide: () -> Unit,
    onShow: () -> Unit,
    onMove: () -> Unit,
    onDismiss: () -> Unit,
    image: String? = null,
    rowLabel: String? = null,
    rowHidden: Boolean = false,
    onHideRow: (() -> Unit)? = null,
    onShowRow: (() -> Unit)? = null,
    onMoveRow: (() -> Unit)? = null,
    customising: Boolean = false,
    anyHidden: Boolean = false,
    onShowHidden: (() -> Unit)? = null,
    more: (() -> Unit)? = null,
    moreLabel: String = "More options"
) {
    NewLookOptionsMenu(
        title = title,
        subtitle = if (customising) "Customising" else null,
        image = image,
        options = listOfNotNull(
            if (hidden) NewLookOption("Show", onClick = onShow) else NewLookOption("Hide", onClick = onHide),
            NewLookOption("Move", onClick = onMove),
            if (rowLabel != null && rowHidden && onShowRow != null) NewLookOption("Show the row \"$rowLabel\"", onClick = onShowRow) else null,
            if (rowLabel != null && !rowHidden && onHideRow != null) NewLookOption("Hide the row \"$rowLabel\"", onClick = onHideRow) else null,
            if (rowLabel != null && onMoveRow != null) NewLookOption("Move the row \"$rowLabel\"", onClick = onMoveRow) else null,
            if (!customising && anyHidden && onShowHidden != null) NewLookOption("Show hidden items", onClick = onShowHidden) else null,
            more?.let { NewLookOption(moreLabel, onClick = it) }
        ),
        onDismiss = onDismiss
    )
}
