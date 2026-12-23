package com.devminton.club.ui.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.LazyGridItemSpanScope
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Diamond
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.SportsTennis
import androidx.compose.material.icons.outlined.SportsKabaddi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import com.devminton.club.data.cloud.UserProfile
import com.devminton.club.ui.components.ProfileDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.devminton.club.data.ClubData
import com.devminton.club.data.Elo
import com.devminton.club.data.MatchMode
import com.devminton.club.data.MatchRecord
import com.devminton.club.data.Relation
import com.devminton.club.data.eloHistory
import com.devminton.club.data.matchesOf
import com.devminton.club.data.overallRank
import com.devminton.club.data.partnersOf
import com.devminton.club.data.rivalsOf
import com.devminton.club.data.statsFor
import com.devminton.club.ui.components.Avatar
import com.devminton.club.ui.components.DmCard
import com.devminton.club.ui.components.EloDelta
import com.devminton.club.ui.components.FormStrip
import com.devminton.club.ui.components.Label
import com.devminton.club.ui.components.MonoChip
import com.devminton.club.ui.components.SectionHeader
import com.devminton.club.ui.components.Sparkline
import com.devminton.club.ui.components.percent
import com.devminton.club.ui.components.relativeTime
import com.devminton.club.ui.components.tierColor
import com.devminton.club.ui.theme.Cyan
import com.devminton.club.ui.theme.DmType
import com.devminton.club.ui.theme.Loss
import com.devminton.club.ui.theme.OnSurface
import com.devminton.club.ui.theme.OnVolt
import com.devminton.club.ui.theme.Peach
import com.devminton.club.ui.theme.Stroke
import com.devminton.club.ui.theme.SurfaceContainer
import com.devminton.club.ui.theme.SurfaceHigh
import com.devminton.club.ui.theme.TextMuted
import com.devminton.club.ui.theme.Volt
import com.devminton.club.ui.theme.Win

@Composable
fun ProfileScreen(
    data: ClubData,
    playerId: String,
    /** Null when shown as the detail pane next to the member list. */
    onBack: (() -> Unit)?,
    onPlayer: (String) -> Unit,
    onChallenge: (String) -> Unit,
    /** Null unless this is me: everyone edits only their own details. */
    onEdit: ((UserProfile) -> Unit)?,
    /** Whether I may remove this member (I own the club and it isn't me). */
    canDelete: Boolean,
    onDelete: (() -> Unit)?,
) {
    val player = data.player(playerId) ?: run {
        Text("Không tìm thấy thành viên", color = TextMuted, modifier = Modifier.padding(24.dp)); return
    }
    val stats = remember(data, playerId) { data.statsFor(playerId) }
    val singles = remember(data, playerId) { data.statsFor(playerId, MatchMode.SINGLES) }
    val doubles = remember(data, playerId) { data.statsFor(playerId, MatchMode.DOUBLES) }
    val history = remember(data, playerId) { data.eloHistory(playerId).takeLast(30) }
    val partner = remember(data, playerId) { data.partnersOf(playerId).firstOrNull() }
    val rivals = remember(data, playerId) { data.rivalsOf(playerId).take(3) }
    val recent = remember(data, playerId) { data.matchesOf(playerId).asReversed().take(5) }
    val tier = Elo.tier(player.elo)
    var editing by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }

    if (editing && onEdit != null) {
        val mine = UserProfile(player.name, player.nickname, player.style, player.racket)
        ProfileDialog(mine, onDismiss = { editing = false }, onSave = { onEdit(it); editing = false })
    }
    if (deleting) {
        AlertDialog(
            onDismissRequest = { deleting = false },
            title = { Text(if (onDelete != null) "Xóa ${player.name}?" else "Chưa thể xóa", style = DmType.headlineSm) },
            text = {
                Text(
                    if (onDelete != null) "Thành viên sẽ bị xóa khỏi CLB và bảng xếp hạng. Trận cũ vẫn được giữ, nhưng nếu vào lại thì Elo bắt đầu từ 1500."
                    else "${player.shortName} đang thi đấu trong trận chưa kết thúc. Hãy kết thúc hoặc hủy trận trước khi xóa.",
                )
            },
            confirmButton = {
                if (onDelete != null) TextButton(onClick = { deleting = false; onDelete() }) { Text("Xóa", color = Loss) }
                else TextButton(onClick = { deleting = false }) { Text("Đã hiểu") }
            },
            dismissButton = { if (onDelete != null) TextButton(onClick = { deleting = false }) { Text("Hủy") } },
            containerColor = SurfaceHigh,
        )
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        // Cards pair up in two columns when the pane is wide (tablets); headers span the full row.
        LazyVerticalGrid(
            GridCells.Fixed(if (maxWidth >= 640.dp) 2 else 1),
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(span = fullSpan) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (onBack != null) IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Quay lại", tint = OnSurface) }
                    Text("Hồ sơ thành viên", style = DmType.headlineSm, color = OnSurface, modifier = Modifier.weight(1f))
                    if (onEdit != null) IconButton(onClick = { editing = true }) { Icon(Icons.Outlined.Edit, "Sửa thông tin", tint = OnSurface) }
                    if (canDelete) IconButton(onClick = { deleting = true }) { Icon(Icons.Outlined.Delete, "Xóa thành viên", tint = Loss) }
                }
            }
            item(span = fullSpan) {
                DmCard(Modifier.fillMaxWidth(), border = tierColor(tier).copy(alpha = 0.4f), contentPadding = 20.dp) {
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        Avatar(player, size = 104.dp)
                        Spacer(Modifier.height(8.dp))
                        MonoChip("Hạng #${data.overallRank(playerId)} CLB", color = tierColor(tier), filled = true)
                        Spacer(Modifier.height(8.dp))
                        Text(player.name, style = DmType.headlineXl, color = OnSurface)
                        if (player.nickname.isNotBlank()) MonoChip(player.nickname, color = Cyan)
                        Spacer(Modifier.height(12.dp))
                        Row(
                            Modifier.clip(RoundedCornerShape(10.dp)).border(1.dp, tierColor(tier), RoundedCornerShape(10.dp))
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Outlined.Diamond, null, tint = tierColor(tier), modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text(tier.label.uppercase(), style = DmType.badge, color = tierColor(tier))
                                Text("${player.elo} ELO", style = DmType.telemetry, color = OnSurface)
                            }
                        }
                        if (player.style.isNotBlank()) InfoLine("Lối chơi", player.style)
                        if (player.racket.isNotBlank()) InfoLine("Vợt yêu thích", player.racket)
                    }
                }
            }
            item(span = fullSpan) { SectionHeader(Icons.Outlined.BarChart, "Chỉ số thể thao cốt lõi") }
            item {
                DmCard(Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Label("Tỉ lệ thắng", modifier = Modifier.weight(1f))
                        MonoChip("${stats.played} trận", color = Cyan)
                    }
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(percent(stats.winRate), style = DmType.headlineXl, color = OnSurface, modifier = Modifier.weight(1f))
                        Column(horizontalAlignment = Alignment.End) {
                            Text("${stats.wins} THẮNG", style = DmType.telemetry, color = Volt)
                            Text("${stats.losses} THUA", style = DmType.telemetry, color = TextMuted)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { stats.winRate }, color = Volt, trackColor = SurfaceHigh, strokeCap = StrokeCap.Round,
                        modifier = Modifier.fillMaxWidth().height(8.dp),
                    )
                }
            }
            item {
                DmCard(Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Label("Phong độ gần đây", modifier = Modifier.weight(1f))
                        if (stats.streak >= 3) MonoChip("Phong độ cao", color = Peach)
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "${kotlin.math.abs(stats.streak)}", style = DmType.headlineXl,
                            color = if (stats.streak >= 0) Win else Loss,
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(if (stats.streak >= 0) "trận thắng liên tiếp" else "trận thua liên tiếp", style = DmType.bodyMd, color = TextMuted)
                    }
                    Text("Kỷ lục chuỗi thắng: ${stats.bestStreak} trận", style = DmType.bodySm, color = TextMuted)
                    Spacer(Modifier.height(10.dp))
                    FormStrip(stats.form)
                }
            }
            item(span = fullSpan) {
                DmCard(Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Label("Điểm Elo tích lũy", modifier = Modifier.weight(1f))
                        EloDelta(history.last() - history.first(), DmType.badge, showIcon = true)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("${player.elo}", style = DmType.headlineXl, color = OnSurface)
                        Spacer(Modifier.width(12.dp))
                        Sparkline(history, Modifier.weight(1f).height(56.dp))
                    }
                    Text("Biểu đồ ${history.size - 1} trận gần nhất · khởi điểm ${history.first()} Elo", style = DmType.bodySm, color = TextMuted)
                }
            }
            item(span = fullSpan) { SectionHeader(Icons.Outlined.SportsTennis, "Phân loại thể thức") }
            item { ModeCard(Icons.Outlined.Person, "Đánh Đơn", data.overallRank(playerId, MatchMode.SINGLES), player.eloSingles, singles.played, singles.wins, singles.winRate) }
            item { ModeCard(Icons.Outlined.People, "Đánh Đôi", data.overallRank(playerId, MatchMode.DOUBLES), player.eloDoubles, doubles.played, doubles.wins, doubles.winRate) }

            item(span = fullSpan) { SectionHeader(Icons.Outlined.SportsKabaddi, "Đối đầu & ghép đôi") }
            item {
                if (partner != null) RelationCard(data, partner, Icons.Outlined.Favorite, "Đồng đội ăn ý nhất", Volt, onPlayer)
                else Text("Chưa có trận đôi nào.", style = DmType.bodyMd, color = TextMuted)
            }
            items(rivals) { RelationCard(data, it, Icons.Outlined.Bolt, "Đối thủ · ${it.played} lần chạm trán", Cyan, onPlayer, headToHead = true) }

            item(span = fullSpan) { SectionHeader(Icons.Outlined.History, "Lịch sử trận gần nhất") }
            if (recent.isEmpty()) item(span = fullSpan) { Text("Chưa thi đấu trận nào.", style = DmType.bodyMd, color = TextMuted) }
            items(recent, key = { it.id }) { RecentMatch(data, playerId, it) }
            item(span = fullSpan) {
                Button(
                    onClick = { onChallenge(playerId) },
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Volt, contentColor = OnVolt),
                ) {
                    Icon(Icons.Outlined.SportsTennis, null)
                    Spacer(Modifier.width(8.dp))
                    Text("Thách đấu", style = DmType.headlineSm)
                }
            }
        }
    }
}

private val fullSpan: LazyGridItemSpanScope.() -> GridItemSpan = { GridItemSpan(maxLineSpan) }

@Composable
private fun InfoLine(label: String, value: String) {
    Row(
        Modifier.padding(top = 8.dp).clip(RoundedCornerShape(50)).background(SurfaceContainer)
            .border(1.dp, Stroke, RoundedCornerShape(50)).padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Text("$label: ", style = DmType.bodySm, color = TextMuted)
        Text(value, style = DmType.bodySm, color = Volt)
    }
}

@Composable
private fun ModeCard(icon: ImageVector, title: String, rank: Int, elo: Int, played: Int, wins: Int, winRate: Float) {
    DmCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).border(1.dp, Cyan.copy(alpha = 0.5f), RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center,
            ) { Icon(icon, null, tint = Cyan) }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = DmType.headlineSm, color = OnSurface)
                Text("Xếp hạng CLB: #$rank · $elo Elo", style = DmType.badge, color = TextMuted)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(percent(winRate), style = DmType.headlineSm, color = Cyan)
                Text("TỈ LỆ THẮNG", style = DmType.badge, color = TextMuted)
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(SurfaceContainer).padding(10.dp)) {
            MiniNum("Tổng trận", "$played", OnSurface, Modifier.weight(1f))
            MiniNum("Thắng", "$wins", Volt, Modifier.weight(1f))
            MiniNum("Thua", "${played - wins}", OnSurface, Modifier.weight(1f))
        }
    }
}

@Composable
private fun MiniNum(label: String, value: String, color: Color, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label.uppercase(), style = DmType.badge, color = TextMuted)
        Text(value, style = DmType.headlineSm, color = color)
    }
}

@Composable
private fun RelationCard(
    data: ClubData, rel: Relation, icon: ImageVector, title: String, color: Color,
    onPlayer: (String) -> Unit, headToHead: Boolean = false,
) {
    val other = data.player(rel.otherIds.first())
    DmCard(Modifier.fillMaxWidth(), accent = color, onClick = { other?.let { onPlayer(it.id) } }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = color, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Label(title, color = color, modifier = Modifier.weight(1f))
            if (!headToHead) Text("${rel.played} trận chung", style = DmType.badge, color = TextMuted)
        }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Avatar(other, size = 48.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(other?.name ?: "?", style = DmType.bodyLg, color = OnSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(other?.style ?: "", style = DmType.bodySm, color = TextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Column(horizontalAlignment = Alignment.End) {
                if (headToHead) {
                    Text("${rel.wins} - ${rel.played - rel.wins}", style = DmType.headlineLg, color = OnSurface)
                    Text("TỈ SỐ ĐỐI ĐẦU", style = DmType.badge, color = TextMuted)
                } else {
                    Text(percent(rel.winRate), style = DmType.headlineLg, color = Volt)
                    Text("${rel.wins} THẮNG - ${rel.played - rel.wins} THUA", style = DmType.badge, color = TextMuted)
                }
            }
        }
    }
}

@Composable
private fun RecentMatch(data: ClubData, playerId: String, m: MatchRecord) {
    val won = m.won(playerId)
    val mine = m.teamOf(playerId)
    DmCard(Modifier.fillMaxWidth(), accent = if (won) Win else Loss, contentPadding = 12.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            MonoChip(if (won) "Thắng" else "Thua", color = if (won) Win else Loss)
            Spacer(Modifier.width(8.dp))
            Text(
                "${data.names(if (mine == 0) m.teamA else m.teamB)} vs ${data.names(m.opponentsOf(playerId))}",
                style = DmType.bodyMd, color = OnSurface, modifier = Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    m.games.joinToString(", ") { if (mine == 0) "${it.a}-${it.b}" else "${it.b}-${it.a}" },
                    style = DmType.telemetry, color = OnSurface,
                )
                Text("${m.mode.label} · Sân ${m.court} · ${relativeTime(m.endedAt)} · ${m.durationMin} phút", style = DmType.bodySm, color = TextMuted)
            }
            val d = m.eloDelta[playerId]
            if (d != null) EloDelta(d, DmType.telemetry) else Text("Giao hữu", style = DmType.badge, color = TextMuted)
        }
    }
}
