package com.nuvio.tv.ui.screens.collection

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stadium
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import com.nuvio.tv.core.live.LiveChannel
import com.nuvio.tv.core.live.LiveContent
import com.nuvio.tv.core.live.Programme
import com.nuvio.tv.domain.model.MetaPreview
import com.nuvio.tv.ui.newlook.glassSurface
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Noble fork: a football match from the IPTV addon, as the Discover-style collection shows it.
 *
 * What the addon sends for a match (a catalog item):
 *  - `name`: "Coventry City vs Ipswich Town · 20:00", or "🔴 1–0 · 63' · Coventry City vs Ipswich Town" while it's on
 *    (the teams are the part with "vs" in it; the rest is for apps that only show the name)
 *  - `description`: "Premier League · Coventry Building Society Arena" (competition, then the stadium)
 *  - `released`: kick-off, ISO 8601 ("2026-12-01T20:00:00Z")
 *  - `status`: "LIVE 63' · 1–0" while it's on, "FT · 2–1" when it's over, empty before kick-off
 * Older addon items ("Serie A · kick-off 16:30 UK time") still read: competition and kick-off today.
 */
data class LiveMatch(
    val title: String,
    val competition: String?,
    val venue: String?,
    /** Kick-off, epoch seconds; null if unknown. */
    val kickoff: Long?,
    val live: Boolean,
    /** "1–0" while live or after. */
    val score: String?,
    /** "63'" while live. */
    val minute: String?,
    val finished: Boolean
) {
    /** The reminder's programme: kick-off for two hours. */
    fun programme(): Programme? = kickoff?.let { Programme(title, competition.orEmpty(), it, it + 2 * 3600) }

    companion object {
        private val UK = ZoneId.of("Europe/London")
        private val TRAILING_TIME = Regex("""\s*·\s*\d{1,2}:\d{2}\s*$""")
        private val VERSUS = Regex("""\s(vs?\.?|v)\s""", RegexOption.IGNORE_CASE)
        private val OLD_KICKOFF = Regex("""kick-off\s+(\d{1,2}):(\d{2})""", RegexOption.IGNORE_CASE)

        /** A match, if [item] is a live item from the IPTV addon; null for anything else. */
        fun of(item: MetaPreview, addonBaseUrl: String?): LiveMatch? {
            if (!LiveContent.isLive(item.id, item.rawType, addonBaseUrl)) return null
            val parts = item.description.orEmpty().split(" · ").map { it.trim() }.filter { it.isNotEmpty() }
            val oldKickoff = parts.firstNotNullOfOrNull { OLD_KICKOFF.find(it) }
            val competition = parts.firstOrNull()
            val venue = parts.getOrNull(1)?.takeIf { oldKickoff == null }
            val kickoff = item.released?.let { runCatching { Instant.parse(it).epochSecond }.getOrNull() }
                ?: oldKickoff?.let { m ->
                    LocalDate.now(UK).atTime(m.groupValues[1].toInt(), m.groupValues[2].toInt()).atZone(UK).toEpochSecond()
                }
            val status = item.status.orEmpty().trim()
            val live = status.startsWith("LIVE", ignoreCase = true) ||
                item.name.startsWith("LIVE", ignoreCase = true) || item.name.startsWith("🔴")
            val finished = status.startsWith("FT", ignoreCase = true)
            val statusParts = status.split("·").map { it.trim() }
            val score = statusParts.getOrNull(1)?.takeIf { it.isNotEmpty() }
            val minute = statusParts.getOrNull(0)?.removePrefix("LIVE")?.removePrefix("live")?.trim()?.takeIf { live && it.isNotEmpty() }
            val title = item.name.split(" · ").map { it.trim() }.firstOrNull { VERSUS.containsMatchIn(it) }
                ?: item.name.removePrefix("LIVE · ").replace(TRAILING_TIME, "").trim()
            return LiveMatch(title, competition, venue, kickoff, live, score, minute, finished)
        }

        fun channelOf(item: MetaPreview, addonBaseUrl: String?): LiveChannel =
            LiveChannel(item.id, item.rawType, item.name, item.poster, item.logo, addonBaseUrl)

        fun dayLabel(epochSec: Long): String {
            val day = Instant.ofEpochSecond(epochSec).atZone(UK).toLocalDate()
            val today = LocalDate.now(UK)
            return when (day) {
                today -> "Today"
                today.plusDays(1) -> "Tomorrow"
                else -> day.format(DateTimeFormatter.ofPattern("EEE d MMM", Locale.UK))
            }
        }

        fun timeLabel(epochSec: Long): String =
            Instant.ofEpochSecond(epochSec).atZone(UK).format(DateTimeFormatter.ofPattern("HH:mm", Locale.UK))
    }
}

private val LiveRed = Color(0xFFE5243B)
private val Gold = Color(0xFFFFC233)
private val Soft = Color(0xFFC9CEDA)

/** On a match tile: LIVE, or when it kicks off. */
@Composable
internal fun MatchBadge(match: LiveMatch, modifier: Modifier = Modifier) {
    val text = when {
        match.live -> "LIVE" + (match.score?.let { "  $it" } ?: "")
        match.finished -> "FT" + (match.score?.let { "  $it" } ?: "")
        match.kickoff != null -> "${LiveMatch.dayLabel(match.kickoff)} · ${LiveMatch.timeLabel(match.kickoff)}"
        else -> return
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (match.live) LiveRed else Color(0xE60E0F14))
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(text, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
    }
}

/** On a match tile with no picture from the addon: the teams, so the tile still says what it is. */
@Composable
internal fun MatchTileTitle(match: LiveMatch, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC000000))))
            .padding(horizontal = 12.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        match.title.split(Regex("""\s+(vs|v)\s+""", RegexOption.IGNORE_CASE)).forEachIndexed { i, team ->
            if (i > 0) Text("v", color = Soft, fontSize = 11.sp)
            Text(team, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 2)
        }
    }
}

/** The big panel on the left for a match: competition, teams, live score or kick-off, stadium, and what OK does. */
@Composable
internal fun MatchInfoPanel(match: LiveMatch, reminderSet: Boolean, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(20.dp)
    Column(modifier = modifier.width(230.dp)) {
        Spacer(Modifier.height(16.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .glassSurface(shape, glints = false, shadow = false)
                .clip(shape)
                .background(Color.Black.copy(alpha = 0.28f))
                .padding(horizontal = 18.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            match.competition?.let {
                Text(it.uppercase(), color = Gold, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                Spacer(Modifier.height(10.dp))
            }
            val teams = match.title.split(Regex("""\s+(vs|v)\s+""", RegexOption.IGNORE_CASE))
            teams.forEachIndexed { i, team ->
                if (i > 0) Text("v", color = Soft, fontSize = 13.sp)
                Text(
                    team,
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(18.dp))
            when {
                match.live -> {
                    Box(
                        modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(LiveRed)
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        Text("LIVE" + (match.minute?.let { "  $it" } ?: ""), color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                    match.score?.let {
                        Spacer(Modifier.height(8.dp))
                        Text(it, color = Color.White, fontSize = 40.sp, fontWeight = FontWeight.Bold)
                    }
                }
                match.finished -> {
                    Text("Full time", color = Soft, fontSize = 14.sp)
                    match.score?.let { Text(it, color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Bold) }
                }
                match.kickoff != null -> {
                    Text(LiveMatch.dayLabel(match.kickoff), color = Soft, fontSize = 15.sp)
                    Text(LiveMatch.timeLabel(match.kickoff), color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Bold)
                    Text("Kick-off, UK time", color = Soft, fontSize = 12.sp)
                }
            }
            match.venue?.let {
                Spacer(Modifier.height(16.dp))
                Icon(Icons.Filled.Stadium, contentDescription = null, tint = Soft, modifier = Modifier.size(18.dp))
                Spacer(Modifier.height(4.dp))
                Text(it, color = Soft, fontSize = 13.sp, maxLines = 2, textAlign = TextAlign.Center)
            }
            Spacer(Modifier.weight(1f))
            val (icon, hint) = when {
                match.live -> Icons.Filled.PlayArrow to "OK  Watch now"
                match.finished -> null to null
                reminderSet -> Icons.Filled.NotificationsActive to "Reminder set"
                else -> Icons.Outlined.NotificationsNone to "OK  Remind me"
            }
            if (hint != null) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(18.dp))
                        .background(if (match.live) Color(0xFFE6E9F0) else Color(0x26FFFFFF))
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val c = if (match.live) Color(0xFF0B0C12) else if (reminderSet) Gold else Color.White
                    if (icon != null) Icon(icon, contentDescription = null, tint = c, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(hint, color = c, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}
