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
    val finished: Boolean,
    /** The competition's logo, from the addon (ESPN's league logo); null if it has none. */
    val competitionLogo: String? = null,
    /** Club crests (ESPN), read from the addon's match poster link; null when the addon has none. */
    val homeCrest: String? = null,
    val awayCrest: String? = null
) {
    /** The two teams, as written by the addon. */
    val teams: List<String> get() = title.split(Regex("""\s+(vs?\.?|v)\s+""", RegexOption.IGNORE_CASE)).map { it.trim() }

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
            // Only a match gets the match card: a channel (MBC, Rotana...) keeps its own logo tile.
            val looksLikeMatch = item.poster?.contains("poster.svg?") == true || VERSUS.containsMatchIn(item.name)
            if (!looksLikeMatch) return null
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
            val posterQuery = item.poster?.takeIf { "poster.svg?" in it }?.let { runCatching { android.net.Uri.parse(it) }.getOrNull() }
            fun crest(key: String) = posterQuery?.getQueryParameter(key)?.takeIf { it.startsWith("https://") }
            return LiveMatch(
                title, competition, venue, kickoff, live, score, minute, finished, item.logo?.takeIf { it.isNotBlank() },
                homeCrest = crest("h"), awayCrest = crest("a")
            )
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

        private val SHORT = mapOf(
            "manchester united" to "Man United", "manchester city" to "Man City", "newcastle united" to "Newcastle",
            "tottenham hotspur" to "Spurs", "tottenham" to "Spurs", "wolverhampton wanderers" to "Wolves",
            "brighton & hove albion" to "Brighton", "brighton and hove albion" to "Brighton", "brighton hove albion" to "Brighton",
            "west ham united" to "West Ham", "nottingham forest" to "Nott'm Forest", "sheffield wednesday" to "Sheff Wed",
            "sheffield united" to "Sheff Utd", "west bromwich albion" to "West Brom", "queens park rangers" to "QPR",
            "leeds united" to "Leeds", "leicester city" to "Leicester", "afc bournemouth" to "Bournemouth",
            "paris saint-germain" to "PSG", "paris saint germain" to "PSG", "bayern munich" to "Bayern", "fc bayern münchen" to "Bayern",
            "borussia dortmund" to "Dortmund", "bayer leverkusen" to "Leverkusen", "atlético madrid" to "Atlético",
            "atletico madrid" to "Atlético", "internazionale" to "Inter", "inter milan" to "Inter", "ac milan" to "Milan",
            "real sociedad" to "Sociedad", "athletic club" to "Athletic", "wycombe wanderers" to "Wycombe",
            "huddersfield town" to "Huddersfield", "milton keynes dons" to "MK Dons",
            "coventry city" to "Coventry", "ipswich town" to "Ipswich", "norwich city" to "Norwich", "stoke city" to "Stoke",
            "hull city" to "Hull", "swansea city" to "Swansea", "cardiff city" to "Cardiff", "luton town" to "Luton",
            "derby county" to "Derby", "blackburn rovers" to "Blackburn", "preston north end" to "Preston"
        )

        /** The short name a club goes by on TV (Man United, Spurs); the name as given when it has no common short form. */
        fun shortName(team: String): String {
            val clean = team.replace(Regex("""\s+(FC|AFC|CF)$""", RegexOption.IGNORE_CASE), "").trim()
            return SHORT[clean.lowercase(Locale.UK)] ?: clean
        }

        fun timeLabel(epochSec: Long): String =
            Instant.ofEpochSecond(epochSec).atZone(UK).format(DateTimeFormatter.ofPattern("HH:mm", Locale.UK))
    }
}

/**
 * Noble fork: each competition's own colours, for the pitch behind a match and the panel. Taken from the competitions'
 * brand colours (signed off on screenshots); anything not listed gets a neutral night-pitch green.
 */
internal data class CompetitionTheme(val base: Color, val accent: Color) {
    companion object {
        private val NEUTRAL = CompetitionTheme(Color(0xFF123B2A), Color(0xFF3DDC84))
        private val THEMES = listOf(
            Regex("champions league", RegexOption.IGNORE_CASE) to CompetitionTheme(Color(0xFF0A1A4F), Color(0xFFC9D3E6)),
            Regex("europa conference|conference league", RegexOption.IGNORE_CASE) to CompetitionTheme(Color(0xFF0B3D1E), Color(0xFF00BE14)),
            Regex("europa league", RegexOption.IGNORE_CASE) to CompetitionTheme(Color(0xFF2A1400), Color(0xFFFF6900)),
            Regex("premier league|^epl$|english premier", RegexOption.IGNORE_CASE) to CompetitionTheme(Color(0xFF37003C), Color(0xFF00FF85)),
            Regex("fa cup", RegexOption.IGNORE_CASE) to CompetitionTheme(Color(0xFF0B1F4B), Color(0xFFE4002B)),
            Regex("carabao|league cup|efl cup", RegexOption.IGNORE_CASE) to CompetitionTheme(Color(0xFF00281A), Color(0xFF00A651)),
            Regex("championship|league one|league two|efl", RegexOption.IGNORE_CASE) to CompetitionTheme(Color(0xFF15204A), Color(0xFF00B2A9)),
            Regex("la ?liga|laliga", RegexOption.IGNORE_CASE) to CompetitionTheme(Color(0xFF2B0B10), Color(0xFFFF4B44)),
            Regex("serie a", RegexOption.IGNORE_CASE) to CompetitionTheme(Color(0xFF06204A), Color(0xFF1E8FFF)),
            Regex("bundesliga", RegexOption.IGNORE_CASE) to CompetitionTheme(Color(0xFF2A0306), Color(0xFFD20515)),
            Regex("ligue 1", RegexOption.IGNORE_CASE) to CompetitionTheme(Color(0xFF091C3E), Color(0xFFDAE025)),
            Regex("world cup|nations league|euro(pean)? championship|qualif|friendl", RegexOption.IGNORE_CASE) to CompetitionTheme(Color(0xFF101B33), Color(0xFFD4AF37)),
        )

        fun of(competition: String?): CompetitionTheme =
            competition?.let { c -> THEMES.firstOrNull { it.first.containsMatchIn(c) }?.second } ?: NEUTRAL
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

/**
 * Noble fork: the match tile, drawn the same way for every match so all tiles line up: when (top centre, see
 * [MatchBadge]), the competition badge, then the two clubs by their short names at one text size.
 */
@Composable
internal fun MatchTileTitle(match: LiveMatch, modifier: Modifier = Modifier) {
    val theme = CompetitionTheme.of(match.competition)
    val names = match.teams.map { LiveMatch.shortName(it) }
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(theme.base, Color(0xFF05060A))))
            .padding(start = 10.dp, end = 10.dp, top = 44.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(Modifier.size(52.dp), contentAlignment = Alignment.Center) {
            if (match.competitionLogo != null) CompetitionBadge(match.competitionLogo, null, 52.dp)
            else Box(Modifier.width(36.dp).height(3.dp).clip(RoundedCornerShape(2.dp)).background(theme.accent))
        }
        Spacer(Modifier.height(18.dp))
        val size = teamNameSize(names)
        names.forEachIndexed { i, team ->
            if (i > 0) Text("v", color = Soft, fontSize = 12.sp, modifier = Modifier.padding(vertical = 2.dp))
            TeamName(team, size, Modifier.fillMaxWidth())
        }
    }
}

/** One text size for every club name; only a name too long even when shortened brings its tile down a step. */
private fun teamNameSize(names: List<String>) = if (names.any { it.length > 15 }) 12.sp else 14.sp

/** One line, never wrapping, so every tile keeps the same shape. */
@Composable
private fun TeamName(name: String, size: androidx.compose.ui.unit.TextUnit, modifier: Modifier = Modifier, lines: Int = 1) {
    Text(
        name, color = Color.White, fontSize = size, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
        maxLines = lines, softWrap = lines > 1, overflow = TextOverflow.Ellipsis, modifier = modifier
    )
}

/** The big panel on the left for a match: competition, teams, live score or kick-off, stadium, and what OK does. */
@Composable
internal fun MatchInfoPanel(match: LiveMatch, reminderSet: Boolean, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(20.dp)
    val theme = CompetitionTheme.of(match.competition)
    Column(modifier = modifier.width(230.dp)) {
        Spacer(Modifier.height(16.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .glassSurface(shape, glints = false, shadow = false)
                .clip(shape)
                // Noble fork: the competition's own colour at the top, fading into the glass.
                .background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(theme.base.copy(alpha = 0.92f), Color.Black.copy(alpha = 0.30f))))
                .padding(horizontal = 20.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (match.competitionLogo != null) {
                CompetitionBadge(match.competitionLogo, match.competition, 60.dp)
                Spacer(Modifier.height(8.dp))
            }
            match.competition?.let {
                Text(
                    it.uppercase(), color = theme.accent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(16.dp))
            // Home and away side by side: crest over the short name, like a scoreboard.
            val names = match.teams.map { LiveMatch.shortName(it) }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                val size = teamNameSize(names)
                names.getOrNull(0)?.let { PanelTeam(it, match.homeCrest, size, Modifier.weight(1f)) }
                if (names.size > 1) {
                    Text("v", color = Soft, fontSize = 13.sp, modifier = Modifier.padding(top = 23.dp, start = 4.dp, end = 4.dp))
                    PanelTeam(names[1], match.awayCrest, size, Modifier.weight(1f))
                }
            }
            Spacer(Modifier.height(20.dp))
            when {
                match.live -> {
                    Box(
                        modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(LiveRed)
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        Text("LIVE" + (match.minute?.let { "  $it" } ?: ""), color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                    match.score?.let {
                        Spacer(Modifier.height(6.dp))
                        Text(it, color = Color.White, fontSize = 36.sp, fontWeight = FontWeight.Bold)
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
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Stadium, contentDescription = null, tint = Soft, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(it, color = Soft, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Spacer(Modifier.height(12.dp))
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

/** One side of the match in the panel: the club's crest (or its initials) over its short name. */
@Composable
private fun PanelTeam(name: String, crest: String?, size: androidx.compose.ui.unit.TextUnit, modifier: Modifier = Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(64.dp).clip(androidx.compose.foundation.shape.CircleShape).background(Color(0x1FFFFFFF)),
            contentAlignment = Alignment.Center
        ) {
            if (crest != null) coil3.compose.AsyncImage(model = sharpImage(crest), contentDescription = null, modifier = Modifier.size(52.dp))
            else Text(name.split(" ").mapNotNull { it.firstOrNull() }.take(2).joinToString(""), color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(8.dp))
        TeamName(name, size, Modifier.fillMaxWidth())
    }
}

/** Noble fork: a competition logo on a light badge, so dark logos (Premier League, Champions League) still show. */
@Composable
private fun CompetitionBadge(url: String, description: String?, size: androidx.compose.ui.unit.Dp) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.24f))
            .background(Color(0xFFF4F4F6))
            .padding(size * 0.12f),
        contentAlignment = Alignment.Center
    ) {
        coil3.compose.AsyncImage(model = sharpImage(url), contentDescription = description, modifier = Modifier.fillMaxSize())
    }
}

/**
 * Noble fork (noble.24 re-test: crests looked low resolution): decode club crests and competition logos at their full
 * size (ESPN serves 500 px) and let the screen scale them down smoothly, rather than a small first decode.
 */
@Composable
private fun sharpImage(url: String): coil3.request.ImageRequest {
    val context = androidx.compose.ui.platform.LocalContext.current
    return androidx.compose.runtime.remember(url) {
        coil3.request.ImageRequest.Builder(context).data(url).size(coil3.size.Size.ORIGINAL).build()
    }
}
