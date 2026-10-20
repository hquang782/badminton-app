package com.devminton.club.ui.leaderboard

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import com.devminton.club.ui.components.isWide
import com.devminton.club.ui.components.FormStrip
import androidx.compose.material3.VerticalDivider
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.devminton.club.data.ClubData
import com.devminton.club.data.Elo
import com.devminton.club.data.MatchMode
import com.devminton.club.data.Period
import com.devminton.club.data.RankRow
import com.devminton.club.data.leaderboard
import com.devminton.club.ui.components.Avatar
import com.devminton.club.ui.components.DmCard
import com.devminton.club.ui.components.EloDelta
import com.devminton.club.ui.components.Label
import com.devminton.club.ui.components.MonoChip
import com.devminton.club.ui.components.Segmented
import com.devminton.club.ui.components.percent
import com.devminton.club.ui.components.tierColor
import com.devminton.club.ui.theme.Cyan
import com.devminton.club.ui.theme.DmType
import com.devminton.club.ui.theme.OnSurface
import com.devminton.club.ui.theme.Peach
import com.devminton.club.ui.theme.Stroke
import com.devminton.club.ui.theme.SurfaceContainer
import com.devminton.club.ui.theme.SurfaceLow
import com.devminton.club.ui.theme.TextMuted
import com.devminton.club.ui.theme.Volt

private enum class Board(val label: String, val mode: MatchMode?) {
    ALL("Tổng hợp", null), SINGLES("Đơn", MatchMode.SINGLES), DOUBLES("Đôi", MatchMode.DOUBLES)
}

@Composable
fun LeaderboardScreen(data: ClubData, onPlayer: (String) -> Unit) {
    var board by rememberSaveable { mutableStateOf(Board.ALL) }
    var period by rememberSaveable { mutableStateOf(Period.MONTH) }
    val rows = remember(data, board, period) { data.leaderboard(board.mode, period) }

    if (isWide()) {
        Row(Modifier.fillMaxSize()) {
            Column(Modifier.weight(0.36f).fillMaxHeight().verticalScroll(rememberScrollState()).padding(20.dp)) {
                Header(board, { board = it }, period, { period = it })
                if (rows.size >= 3) Podium(rows.take(3), onPlayer)
            }
            VerticalDivider(color = Stroke)
            LazyColumn(
                Modifier.weight(0.64f).fillMaxHeight().background(SurfaceContainer),
                contentPadding = PaddingValues(20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item {
                    Text("Bảng xếp hạng đầy đủ", style = DmType.headlineSm, color = OnSurface)
                    Text("Thắng-thua & Elo +/- tính trong ${period.label.lowercase()} này", style = DmType.bodySm, color = TextMuted)
                    Spacer(Modifier.height(12.dp))
                    TableHeader()
                }
                itemsIndexed(rows, key = { _, r -> r.player.id }) { i, row ->
                    RankTableRow(i + 1, row) { onPlayer(row.player.id) }
                }
            }
        }
        return
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item { Header(board, { board = it }, period, { period = it }) }
        if (rows.size >= 3) {
            item { Podium(rows.take(3), onPlayer) }
        }
        item {
            Column(Modifier.padding(top = 12.dp)) {
                Text("Bảng xếp hạng đầy đủ", style = DmType.headlineSm, color = OnSurface)
                Text("Số trận & Elo +/- tính trong ${period.label.lowercase()} này", style = DmType.bodySm, color = TextMuted)
            }
        }
        itemsIndexed(if (rows.size >= 3) rows.drop(3) else rows, key = { _, r -> r.player.id }) { i, row ->
            RankRowCard(i + if (rows.size >= 3) 4 else 1, row) { onPlayer(row.player.id) }
        }
    }
}

@Composable
private fun Header(board: Board, onBoard: (Board) -> Unit, period: Period, onPeriod: (Period) -> Unit) {
    Column {
        Text("Bảng xếp hạng CLB", style = DmType.headlineXl, color = OnSurface)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(Volt))
            Spacer(Modifier.width(6.dp))
            Label("Devminton Elo Ladder", color = Volt)
        }
        Text("Cập nhật tự động sau mỗi trận xếp hạng", style = DmType.bodySm, color = TextMuted)
        Spacer(Modifier.height(12.dp))
        Segmented(Board.entries, board, { it.label }, onBoard, Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        Segmented(Period.entries, period, { it.label }, onPeriod, Modifier.fillMaxWidth())
    }
}

// Column widths shared by the tablet table header and rows.
private val RankW = 44.dp
private val RecordW = 76.dp
private val RateW = 64.dp
private val FormW = 132.dp
private val EloW = 64.dp
private val DeltaW = 64.dp

@Composable
private fun TableHeader() {
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Label("Hạng", modifier = Modifier.width(RankW))
        Label("Thành viên", modifier = Modifier.weight(1f))
        Label("T-B", modifier = Modifier.width(RecordW))
        Label("Tỉ lệ", modifier = Modifier.width(RateW))
        Label("Phong độ", modifier = Modifier.width(FormW))
        Label("Elo", modifier = Modifier.width(EloW))
        Label("+/-", modifier = Modifier.width(DeltaW))
    }
}

/** One leaderboard line laid out as table columns (tablet). */
@Composable
private fun RankTableRow(rank: Int, row: RankRow, onClick: () -> Unit) {
    val tier = Elo.tier(row.rating)
    val medal = when (rank) { 1 -> Volt; 2 -> Cyan; 3 -> Peach; else -> null }
    DmCard(Modifier.fillMaxWidth(), onClick = onClick, contentPadding = 12.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(RankW)) {
                Box(Modifier.size(28.dp).clip(CircleShape).background(medal ?: SurfaceContainer), contentAlignment = Alignment.Center) {
                    Text("$rank", style = DmType.telemetry, color = if (medal != null) Color.White else OnSurface)
                }
            }
            Avatar(row.player, size = 36.dp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(row.player.name, style = DmType.bodyMd, color = OnSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(tier.label, style = DmType.badge, color = tierColor(tier))
            }
            Text("${row.stats.wins}-${row.stats.losses}", style = DmType.telemetry, color = OnSurface, modifier = Modifier.width(RecordW))
            Text("%.0f%%".format(row.stats.winRate * 100), style = DmType.telemetry, color = OnSurface, modifier = Modifier.width(RateW))
            Box(Modifier.width(FormW)) { FormStrip(row.stats.form.takeLast(5)) }
            Text("${row.rating}", style = DmType.bodyLg, color = OnSurface, modifier = Modifier.width(EloW))
            Box(Modifier.width(DeltaW)) { EloDelta(row.stats.eloGain, DmType.badge, showIcon = true) }
        }
    }
}

@Composable
private fun Podium(top: List<RankRow>, onPlayer: (String) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(top = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        PodiumColumn(top[1], 2, Cyan, 150.dp, Modifier.weight(1f), onPlayer)
        PodiumColumn(top[0], 1, Volt, 190.dp, Modifier.weight(1.15f), onPlayer)
        PodiumColumn(top[2], 3, Peach, 130.dp, Modifier.weight(1f), onPlayer)
    }
}

@Composable
private fun PodiumColumn(row: RankRow, rank: Int, color: Color, height: Dp, modifier: Modifier, onPlayer: (String) -> Unit) {
    val tier = Elo.tier(row.rating)
    Column(modifier.clickable { onPlayer(row.player.id) }, horizontalAlignment = Alignment.CenterHorizontally) {
        if (rank == 1) Icon(Icons.Outlined.WorkspacePremium, null, tint = Volt, modifier = Modifier.size(28.dp))
        Box(contentAlignment = Alignment.BottomEnd) {
            Avatar(row.player, size = if (rank == 1) 76.dp else 60.dp, ring = color)
            Text(
                "#$rank", style = DmType.badge, color = com.devminton.club.ui.theme.Canvas,
                modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(color).padding(horizontal = 6.dp, vertical = 2.dp),
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(row.player.shortName, style = DmType.bodyLg, color = OnSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text("● ${tier.label.uppercase()}", style = DmType.badge, color = tierColor(tier))
        if (row.stats.streak >= 2) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.LocalFireDepartment, null, tint = Peach, modifier = Modifier.size(12.dp))
                Text("${row.stats.streak}W STREAK", style = DmType.badge, color = Peach)
            }
        }
        Spacer(Modifier.height(6.dp))
        Column(
            Modifier.fillMaxWidth().height(height)
                .clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp))
                .background(Brush.verticalGradient(listOf(color.copy(alpha = 0.22f), SurfaceLow)))
                .border(if (rank == 1) 2.dp else 1.dp, color.copy(alpha = 0.6f), RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp))
                .padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("${row.rating}", style = DmType.headlineLg, color = if (rank == 1) Volt else OnSurface)
            Text("ELO", style = DmType.badge, color = TextMuted)
            Spacer(Modifier.height(8.dp))
            Text("WR ${percent(row.stats.winRate)}", style = DmType.badge, color = OnSurface, textAlign = TextAlign.Center)
            Text("${row.stats.played} trận", style = DmType.badge, color = TextMuted)
            if (rank == 1) {
                Spacer(Modifier.weight(1f))
                Text("MVP LEADER", style = DmType.badge, color = Volt)
            }
        }
    }
}

@Composable
private fun RankRowCard(rank: Int, row: RankRow, onClick: () -> Unit) {
    val tier = Elo.tier(row.rating)
    DmCard(Modifier.fillMaxWidth(), accent = tierColor(tier), onClick = onClick, contentPadding = 12.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("#$rank", style = DmType.headlineSm, color = OnSurface, modifier = Modifier.width(44.dp))
            Avatar(row.player, size = 44.dp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(row.player.name, style = DmType.bodyLg, color = OnSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    MonoChip(tier.label, color = tierColor(tier))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "${row.stats.wins}/${row.stats.played} thắng · ${"%.0f".format(row.stats.winRate * 100)}%",
                        style = DmType.bodySm, color = TextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text("${row.rating}", style = DmType.headlineSm, color = OnSurface)
                EloDelta(row.stats.eloGain, DmType.badge, showIcon = true)
            }
        }
    }
}
