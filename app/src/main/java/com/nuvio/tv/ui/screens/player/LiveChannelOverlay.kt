package com.nuvio.tv.ui.screens.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import com.nuvio.tv.core.live.LiveChannel
import com.nuvio.tv.core.live.LiveChannels

/** Noble fork: one row of the live channel list. [section] starts a new heading above it. */
internal data class LiveMenuEntry(val channel: LiveChannel, val section: String?)

/** The list Left opens on live TV: last channel, this list's channels, then other copies of this channel. */
internal fun buildLiveMenu(currentId: String): Pair<List<LiveMenuEntry>, Int> {
    val entries = mutableListOf<LiveMenuEntry>()
    LiveChannels.previousChannel()?.takeIf { it.id != currentId }?.let {
        entries += LiveMenuEntry(it, "Last channel")
    }
    val list = LiveChannels.listFor(currentId)
    val listStart = entries.size
    list.forEachIndexed { i, channel -> entries += LiveMenuEntry(channel, if (i == 0) "Channels" else null) }
    LiveChannels.copiesOf(currentId).forEachIndexed { i, channel ->
        entries += LiveMenuEntry(channel, if (i == 0) "Other copies of this channel" else null)
    }
    val currentIndex = list.indexOfFirst { it.id == currentId }.let { if (it >= 0) listStart + it else 0 }
    return entries to currentIndex
}

private val Panel = Color(0xF20B0C12)
private val Highlight = Color(0xFFE6E9F0)
private val Muted = Color(0xFF9AA3B8)

@Composable
internal fun LiveChannelOverlays(
    listOpen: Boolean,
    entries: List<LiveMenuEntry>,
    selectedIndex: Int,
    currentId: String,
    bannerVisible: Boolean,
    bannerName: String,
    bannerLogo: String?
) {
    Box(Modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = bannerVisible && !listOpen,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomStart)
        ) {
            Row(
                modifier = Modifier
                    .padding(start = 48.dp, bottom = 40.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(Panel)
                    .padding(horizontal = 22.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!bannerLogo.isNullOrBlank()) {
                    AsyncImage(
                        model = bannerLogo,
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size(width = 64.dp, height = 40.dp)
                    )
                    Spacer(Modifier.width(16.dp))
                }
                Column {
                    Text(bannerName, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    Text(
                        "▲ ▼ change channel   ◀ channel list",
                        color = Muted,
                        fontSize = 14.sp
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = listOpen,
            enter = slideInHorizontally { -it },
            exit = slideOutHorizontally { -it },
            modifier = Modifier.align(Alignment.CenterStart)
        ) {
            val listState = rememberLazyListState()
            LaunchedEffect(selectedIndex, entries.size) {
                if (entries.isNotEmpty()) listState.animateScrollToItem((selectedIndex - 3).coerceAtLeast(0))
            }
            Box(
                Modifier
                    .fillMaxHeight()
                    .width(420.dp)
                    .background(Brush.horizontalGradient(listOf(Panel, Panel, Color.Transparent)))
            ) {
                if (entries.isEmpty()) {
                    Text(
                        "Open a channel list first to zap through it.",
                        color = Muted,
                        fontSize = 16.sp,
                        modifier = Modifier.padding(32.dp)
                    )
                } else {
                    LazyColumn(state = listState, modifier = Modifier.padding(vertical = 32.dp)) {
                        itemsIndexed(entries) { index, entry ->
                            entry.section?.let {
                                Text(
                                    it.uppercase(),
                                    color = Muted,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(start = 32.dp, top = 14.dp, bottom = 6.dp)
                                )
                            }
                            val selected = index == selectedIndex
                            val playing = entry.channel.id == currentId
                            Row(
                                modifier = Modifier
                                    .padding(horizontal = 20.dp, vertical = 2.dp)
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (selected) Highlight else Color.Transparent)
                                    .padding(horizontal = 12.dp)
                                    .height(52.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AsyncImage(
                                    model = entry.channel.logo ?: entry.channel.poster,
                                    contentDescription = null,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.size(width = 56.dp, height = 36.dp)
                                )
                                Spacer(Modifier.width(14.dp))
                                Text(
                                    entry.channel.name,
                                    color = if (selected) Color.Black else Color.White,
                                    fontSize = 17.sp,
                                    fontWeight = if (playing) FontWeight.Bold else FontWeight.Normal,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (playing) {
                                    Text("● LIVE", color = if (selected) Color(0xFFB00020) else Color(0xFFFF5A5F), fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
