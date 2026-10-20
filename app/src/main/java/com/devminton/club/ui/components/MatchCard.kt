package com.devminton.club.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.devminton.club.data.ClubData
import com.devminton.club.data.MatchKind
import com.devminton.club.data.MatchMode
import com.devminton.club.data.MatchRecord
import com.devminton.club.ui.theme.Cyan
import com.devminton.club.ui.theme.DmType
import com.devminton.club.ui.theme.OnSurface
import com.devminton.club.ui.theme.Peach
import com.devminton.club.ui.theme.SpaceGrotesk
import com.devminton.club.ui.theme.Stroke
import com.devminton.club.ui.theme.SurfaceLowest
import com.devminton.club.ui.theme.TextMuted
import com.devminton.club.ui.theme.Volt

@Composable
@ReadOnlyComposable
fun kindColor(kind: MatchKind): Color = when (kind) {
    MatchKind.RANKED -> Volt
    MatchKind.CHALLENGE -> Cyan
    MatchKind.FRIENDLY -> Peach
}

/** Recent-result card: winners on top, set scores in a recessed scoreboard. */
@Composable
fun MatchCard(match: MatchRecord, data: ClubData, onPlayer: (String) -> Unit, modifier: Modifier = Modifier) {
    val accent = kindColor(match.kind)
    DmCard(modifier.fillMaxWidth(), accent = accent) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            MonoChip(if (match.mode == MatchMode.SINGLES) "Đơn · ${match.mode.code}" else "Đôi · ${match.mode.code}", color = OnSurface)
            Spacer(Modifier.width(8.dp))
            Icon(Icons.Outlined.Schedule, null, tint = TextMuted, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(4.dp))
            Text(relativeTime(match.endedAt), style = DmType.telemetry, color = TextMuted, modifier = Modifier.weight(1f))
            MonoChip(match.kind.label, color = accent)
        }
        Spacer(Modifier.height(12.dp))
        TeamLine(match, data, match.winner, winner = true, onPlayer)
        Spacer(Modifier.height(10.dp))
        Column(
            Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(SurfaceLowest)
                .border(1.dp, Stroke, RoundedCornerShape(12.dp))
                .padding(vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val (w, l) = if (match.winner == 0) match.gamesA to match.gamesB else match.gamesB to match.gamesA
            Text("$w  -  $l", style = DmType.headlineLg, color = Volt)
            Text(
                match.games.joinToString("   ") { if (match.winner == 0) "${it.a}-${it.b}" else "${it.b}-${it.a}" },
                style = DmType.telemetry, color = OnSurface,
            )
        }
        Spacer(Modifier.height(10.dp))
        TeamLine(match, data, 1 - match.winner, winner = false, onPlayer)
    }
}

@Composable
private fun TeamLine(match: MatchRecord, data: ClubData, team: Int, winner: Boolean, onPlayer: (String) -> Unit) {
    val ids = if (team == 0) match.teamA else match.teamB
    val delta = match.eloDelta[ids.first()]
    Row(verticalAlignment = Alignment.CenterVertically) {
        // Overlapping avatars for a doubles pair.
        Box(Modifier.width(if (ids.size > 1) 66.dp else 40.dp)) {
            Avatar(data.player(ids.first()), size = 40.dp)
            if (ids.size > 1) Box(Modifier.align(Alignment.CenterEnd)) { Avatar(data.player(ids[1]), size = 40.dp) }
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    data.names(ids), style = DmType.bodyLg,
                    fontWeight = if (winner) FontWeight.Bold else FontWeight.Normal,
                    color = if (winner) OnSurface else TextMuted,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false).clickableNoRipple { onPlayer(ids.first()) },
                )
                if (winner) {
                    Spacer(Modifier.width(4.dp))
                    Icon(Icons.Outlined.EmojiEvents, null, tint = Volt, modifier = Modifier.size(16.dp))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                if (delta != null) EloDelta(delta, DmType.badge) else Text("Không tính Elo", style = DmType.badge, color = TextMuted)
                Text("· Sân ${match.court}", style = DmType.bodySm, color = TextMuted)
            }
        }
        Text(
            "${if (team == 0) match.gamesA else match.gamesB}",
            fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold,
            style = DmType.headlineXl, color = if (winner) Volt else TextMuted,
        )
    }
}
