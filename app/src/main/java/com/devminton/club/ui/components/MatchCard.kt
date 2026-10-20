package com.devminton.club.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.devminton.club.data.ClubData
import com.devminton.club.data.MatchKind
import com.devminton.club.data.MatchMode
import com.devminton.club.data.MatchRecord
import com.devminton.club.ui.theme.Cyan
import com.devminton.club.ui.theme.DmType
import com.devminton.club.ui.theme.OnSurface
import com.devminton.club.ui.theme.SpaceGrotesk
import com.devminton.club.ui.theme.TextMuted
import com.devminton.club.ui.theme.Volt

@Composable
@ReadOnlyComposable
fun kindColor(kind: MatchKind): Color = when (kind) {
    MatchKind.RANKED -> Volt
    MatchKind.CHALLENGE -> Cyan
    MatchKind.FRIENDLY -> TextMuted
}

/** Compact result card: one row per team with per-game scores and games won, winner highlighted. */
@Composable
fun MatchCard(match: MatchRecord, data: ClubData, onPlayer: (String) -> Unit, modifier: Modifier = Modifier) {
    val accent = kindColor(match.kind)
    DmCard(modifier.fillMaxWidth(), accent = accent, contentPadding = 14.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            MonoChip(match.kind.label, color = accent)
            Spacer(Modifier.width(8.dp))
            Text(
                "${relativeTime(match.endedAt)} · Sân ${match.court}", style = DmType.bodySm, color = TextMuted,
                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
            )
            Text(if (match.mode == MatchMode.SINGLES) "ĐƠN" else "ĐÔI", style = DmType.badge, color = TextMuted)
        }
        Spacer(Modifier.height(10.dp))
        TeamRow(match, data, match.winner, onPlayer)
        Spacer(Modifier.height(6.dp))
        TeamRow(match, data, 1 - match.winner, onPlayer)
    }
}

@Composable
private fun TeamRow(match: MatchRecord, data: ClubData, team: Int, onPlayer: (String) -> Unit) {
    val ids = if (team == 0) match.teamA else match.teamB
    val winner = team == match.winner
    val delta = match.eloDelta[ids.first()]
    Row(Modifier.fillMaxWidth().heightIn(min = 40.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            ids.forEach { Avatar(data.player(it), size = 28.dp) }
        }
        Spacer(Modifier.width(10.dp))
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            Text(
                data.names(ids), style = DmType.bodyLg,
                fontWeight = if (winner) FontWeight.Bold else FontWeight.Normal,
                color = if (winner) Volt else OnSurface,
                maxLines = 2, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false).clickableNoRipple { onPlayer(ids.first()) },
            )
            if (delta != null) {
                Spacer(Modifier.width(6.dp))
                EloDelta(delta, DmType.badge)
            }
        }
        Spacer(Modifier.width(8.dp))
        match.games.forEach { g ->
            val mine = if (team == 0) g.a else g.b
            Text(
                "$mine", style = DmType.telemetry, textAlign = TextAlign.End,
                color = if (g.winner == team) OnSurface else TextMuted,
                fontWeight = if (g.winner == team) FontWeight.Bold else FontWeight.Normal,
                modifier = Modifier.width(26.dp),
            )
        }
        Text(
            "${if (team == 0) match.gamesA else match.gamesB}",
            fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold, textAlign = TextAlign.End,
            style = DmType.headlineSm, color = if (winner) Volt else TextMuted,
            modifier = Modifier.width(28.dp),
        )
    }
}
