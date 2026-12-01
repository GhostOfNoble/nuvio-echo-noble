package com.nuvio.tv.ui.newlook

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text

/**
 * Noble fork: the one page template every section uses (Search, Live, Calendar, Library, Settings), so titles,
 * labels and edges sit in the same place in the same style everywhere. Home is the exception: its artwork runs to the
 * top, as on other TV apps.
 */
object NoblePage {
    /** Where a page's content starts, from the edge of the area beside the menu. */
    val Start = 44.dp
    /** The title's top. */
    val TitleTop = 20.dp
    /** The title row's height. */
    val TitleHeight = 32.dp
    /** Where content under the title starts. */
    val ContentTop = 70.dp
    /** Space left at the bottom of a page. */
    val Bottom = 24.dp
    /** Width of a list column (Search's lists, Live's categories, Settings' sections). */
    val ListWidth = 176.dp
    /** Gap between columns. */
    val ColumnGap = 14.dp

    val Title = Color.White
    /** Section labels: readable, but quieter than content. */
    val Label = Color(0xFFC9CEDA)
}

/** A page's title: the white bar, then the name, 22 sp. */
@Composable
fun NoblePageTitle(text: String, modifier: Modifier = Modifier) {
    if (com.nuvio.tv.ui.theme.isMosaic) {
        // Noble fork, Mosaic: a small gold star in place of the bar, and the title in the wordmark's carved capitals.
        Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
            com.nuvio.tv.ui.theme.MosaicStarMarker(size = 14.dp)
            Spacer(Modifier.width(10.dp))
            Text(
                text.uppercase(),
                color = com.nuvio.tv.ui.theme.Mosaic.Cream,
                fontSize = 22.sp,
                fontFamily = com.nuvio.tv.ui.theme.Mosaic.TitleFamily,
                letterSpacing = 2.5.sp,
                maxLines = 1
            )
        }
        return
    }
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(width = 4.dp, height = 22.dp).clip(RoundedCornerShape(2.dp)).background(NoblePage.Title))
        Spacer(Modifier.width(9.dp))
        Text(text, color = NoblePage.Title, fontSize = 22.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}

/** A label over a list or a part of a page (CATEGORIES, Recent, ...). */
@Composable
fun NobleSectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(),
        color = NoblePage.Label,
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 1.2.sp,
        maxLines = 1,
        modifier = modifier
    )
}
