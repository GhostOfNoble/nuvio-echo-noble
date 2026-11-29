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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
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
import com.nuvio.tv.core.live.LiveGuide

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
    bannerLogo: String?,
    /** Noble fork (TV guide): the schedule panel beside the list has the keys, at this programme. */
    guideFocused: Boolean = false,
    guideIndex: Int = 0
) {
    // Redraw when programmes arrive or reminders change.
    val guideUpdates by LiveGuide.updates.collectAsState()
    val currentChannel = entries.firstOrNull { it.channel.id == currentId }?.channel ?: LiveChannels.find(currentId)
    LaunchedEffect(currentId) { currentChannel?.let { LiveGuide.load(it) } }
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
                        modifier = Modifier.size(width = 96.dp, height = 60.dp).clip(RoundedCornerShape(10.dp))
                    )
                    Spacer(Modifier.width(18.dp))
                }
                Column {
                    val number = remember(currentId) {
                        LiveChannels.listFor(currentId).indexOfFirst { it.id == currentId }.takeIf { it >= 0 }?.plus(1)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (number != null) {
                            Text("$number", color = Color(0xFFFFC233), fontSize = 22.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.width(12.dp))
                        }
                        Text(
                            liveDisplayName(bannerName),
                            color = Color.White,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = 560.dp)
                        )
                        Spacer(Modifier.width(18.dp))
                        Text(nowClock(), color = Muted, fontSize = 18.sp)
                    }
                    val (cur, next) = remember(guideUpdates, currentId) { LiveGuide.nowAndNext(currentId) }
                    if (cur != null) {
                        Text(
                            "Now: ${cur.title}  ·  until ${clock(cur.end)}",
                            color = Color.White,
                            fontSize = 16.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = 640.dp)
                        )
                        val total = (cur.end - cur.start).coerceAtLeast(1)
                        val done = (LiveGuide.nowSec() - cur.start).coerceIn(0, total)
                        Box(
                            Modifier.padding(vertical = 5.dp).width(240.dp).height(3.dp).clip(RoundedCornerShape(2.dp))
                                .background(Color(0x33FFFFFF))
                        ) {
                            Box(Modifier.fillMaxHeight().fillMaxWidth(done.toFloat() / total).background(Color(0xFFFFC233)))
                        }
                    }
                    if (next != null) {
                        Text(
                            "Next: ${next.title}  ·  ${clock(next.start)}",
                            color = Muted,
                            fontSize = 14.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = 640.dp)
                        )
                    }
                    Text(
                        "▲ ▼ channel   ◀ list and guide",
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
            Row {
            Box(
                Modifier
                    .fillMaxHeight()
                    .width(420.dp)
                    .background(Panel)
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
                                    .height(60.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AsyncImage(
                                    model = entry.channel.logo ?: entry.channel.poster,
                                    contentDescription = null,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.size(width = 56.dp, height = 36.dp)
                                )
                                Spacer(Modifier.width(14.dp))
                                LaunchedEffect(entry.channel.id) { LiveGuide.load(entry.channel) }
                                val onNow = remember(guideUpdates, entry.channel.id) { LiveGuide.nowAndNext(entry.channel.id).first }
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        (channelNumber(entries, index)?.let { "$it  " } ?: "") + liveDisplayName(entry.channel.name),
                                        color = if (selected) Color.Black else Color.White,
                                        fontSize = 17.sp,
                                        fontWeight = if (playing) FontWeight.Bold else FontWeight.Normal,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (onNow != null) {
                                        Text(
                                            onNow.title,
                                            color = if (selected) Color(0xFF3A3F4B) else Muted,
                                            fontSize = 13.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                if (playing) {
                                    Text("● LIVE", color = if (selected) Color(0xFFB00020) else Color(0xFFFF5A5F), fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            }
            entries.getOrNull(selectedIndex)?.channel?.let { channel ->
                GuidePanel(channel, guideFocused, guideIndex, guideUpdates)
            }
            }
        }
    }
}

/** Noble fork: the selected channel's programmes, beside the list. Right moves in; OK sets a reminder. */
@Composable
private fun GuidePanel(channel: LiveChannel, focused: Boolean, index: Int, updates: Int) {
    val programmes = remember(updates, channel.id) { LiveGuide.upcoming(channel.id) }
    Column(
        Modifier
            .fillMaxHeight()
            .width(460.dp)
            .background(Color(0xE60B0C12))
            .padding(horizontal = 24.dp, vertical = 32.dp)
    ) {
        Text(liveDisplayName(channel.name), color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        Text(
            if (focused) "OK sets a reminder (switches over when it starts)   ◀ back" else "▶ see what's on",
            color = Muted,
            fontSize = 13.sp
        )
        Spacer(Modifier.height(14.dp))
        if (programmes.isEmpty()) {
            Text("No guide for this channel.", color = Muted, fontSize = 15.sp)
            return@Column
        }
        val listState = rememberLazyListState()
        LaunchedEffect(index, focused) { if (focused) listState.animateScrollToItem((index - 2).coerceAtLeast(0)) }
        LazyColumn(state = listState) {
            itemsIndexed(programmes) { i, p ->
                val selected = focused && i == index
                val reminder = LiveGuide.hasReminder(channel.id, p)
                val on = p.isOnAt(LiveGuide.nowSec())
                Column(
                    Modifier
                        .padding(vertical = 3.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (selected) Highlight else Color.Transparent)
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            if (on) "Now" else clock(p.start),
                            color = if (selected) Color.Black else if (on) Color(0xFFFFC233) else Muted,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.width(56.dp)
                        )
                        Text(
                            p.title,
                            color = if (selected) Color.Black else Color.White,
                            fontSize = 16.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (reminder) Text("⏰", fontSize = 14.sp)
                    }
                    if (selected && p.description.isNotBlank()) {
                        Text(
                            p.description,
                            color = Color(0xFF3A3F4B),
                            fontSize = 13.sp,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(start = 56.dp, top = 2.dp)
                        )
                    }
                }
            }
        }
    }
}

private fun clock(epochSec: Long): String =
    java.time.Instant.ofEpochSecond(epochSec).atZone(java.time.ZoneId.systemDefault())
        .format(java.time.format.DateTimeFormatter.ofPattern("HH:mm"))

/**
 * Noble fork: the channel's name without the addon's "⚽ On now ·" / "LIVE ⚽ ·" lead-in (the guide already says
 * what's on).
 */
internal fun liveDisplayName(name: String): String {
    var out = name.trim()
    val lead = Regex("^[^\\p{L}\\p{N}]*(?:LIVE|On now)[^\\p{L}\\p{N}]*·\\s*", RegexOption.IGNORE_CASE)
    while (true) {
        val next = out.replace(lead, "")
        if (next == out) break
        out = next.trim()
    }
    return out.ifBlank { name }
}

private fun nowClock(): String =
    java.time.LocalTime.now().format(java.time.format.DateTimeFormatter.ofPattern("HH:mm"))

/** A channel's number: its place in the "Channels" part of the list (1 up); none for the other parts. */
private fun channelNumber(entries: List<LiveMenuEntry>, index: Int): Int? {
    val start = entries.indexOfFirst { it.section == "Channels" }
    if (start < 0 || index < start) return null
    val end = entries.indexOfFirst { it.section != null && it.section != "Channels" && entries.indexOf(it) > start }
    if (end in 1..index) return null
    return index - start + 1
}
