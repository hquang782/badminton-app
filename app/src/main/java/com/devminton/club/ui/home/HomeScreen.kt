package com.devminton.club.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.MilitaryTech
import androidx.compose.material.icons.outlined.ShowChart
import androidx.compose.material.icons.outlined.SportsTennis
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.devminton.club.data.ClubData
import com.devminton.club.data.MatchMode
import com.devminton.club.data.Player
import com.devminton.club.data.startOfToday
import com.devminton.club.data.statsFor
import com.devminton.club.ui.components.Avatar
import com.devminton.club.ui.components.DmCard
import com.devminton.club.ui.components.EloDelta
import com.devminton.club.ui.components.Label
import com.devminton.club.ui.components.MatchCard
import com.devminton.club.ui.components.MonoChip
import com.devminton.club.ui.components.SectionHeader
import com.devminton.club.ui.components.Segmented
import com.devminton.club.ui.theme.Cyan
import com.devminton.club.ui.theme.DmType
import com.devminton.club.ui.theme.OnSurface
import com.devminton.club.ui.theme.OnSurfaceVariant
import com.devminton.club.ui.theme.OnVolt
import com.devminton.club.ui.theme.Peach
import com.devminton.club.ui.theme.Stroke
import com.devminton.club.ui.theme.SurfaceContainer
import com.devminton.club.ui.theme.SurfaceLow
import com.devminton.club.ui.theme.TextMuted
import com.devminton.club.ui.theme.Volt
import java.util.Calendar

private enum class FeedFilter(val label: String, val mode: MatchMode?) {
    ALL("Tất cả", null), SINGLES("Đơn (1v1)", MatchMode.SINGLES), DOUBLES("Đôi (2v2)", MatchMode.DOUBLES)
}

@Composable
fun HomeScreen(data: ClubData, hasLiveMatch: Boolean, onQuickMatch: () -> Unit, onPlayer: (String) -> Unit) {
    var filter by rememberSaveable { mutableStateOf(FeedFilter.ALL) }
    val today = remember(data) { startOfToday() }
    val todayMatches = remember(data) { data.matches.filter { it.endedAt >= today } }
    val yesterdayCount = remember(data) { data.matches.count { it.endedAt in (today - 86_400_000)..<today } }
    val activeToday = remember(todayMatches) { todayMatches.flatMap { it.teamA + it.teamB }.toSet() }
    val topStreak = remember(data) {
        data.players.map { it to data.statsFor(it.id).streak }.maxByOrNull { it.second }?.takeIf { it.second > 0 }
    }
    val honours = remember(todayMatches) {
        todayMatches.flatMap { m -> m.eloDelta.entries }.groupBy({ it.key }, { it.value })
            .mapValues { it.value.sum() }.filterValues { it > 0 }
            .entries.sortedByDescending { it.value }.take(5)
            .mapNotNull { e -> data.player(e.key)?.let { it to e.value } }
    }
    val feed = remember(data, filter) {
        data.matches.filter { filter.mode == null || it.mode == filter.mode }.sortedByDescending { it.endedAt }.take(20)
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { ClubHeader() }
        item {
            TelemetryCard(
                todayCount = todayMatches.size,
                diff = todayMatches.size - yesterdayCount,
                members = data.players.size,
                active = activeToday.size,
                topStreak = topStreak,
            )
        }
        item { QuickMatchButton(hasLiveMatch, onQuickMatch) }
        if (honours.isNotEmpty()) {
            item { SectionHeader(Icons.Outlined.MilitaryTech, "Vinh danh hôm nay") }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(honours.size) { i ->
                        val (p, gain) = honours[i]
                        HonourChip(i + 1, p, gain) { onPlayer(p.id) }
                    }
                }
            }
        }
        item {
            SectionHeader(Icons.Outlined.History, "Kết quả gần đây") {
                MonoChip("Live feed", color = Cyan)
            }
            Segmented(FeedFilter.entries, filter, { it.label }, { filter = it }, Modifier.fillMaxWidth())
        }
        if (feed.isEmpty()) {
            item {
                Text("Chưa có trận nào. Bấm \"Tạo trận đấu mới\" để bắt đầu!", style = DmType.bodyMd, color = TextMuted, modifier = Modifier.padding(vertical = 24.dp))
            }
        }
        items(feed, key = { it.id }) { MatchCard(it, data, onPlayer) }
        item { Spacer(Modifier.height(8.dp)) }
    }
}

@Composable
private fun ClubHeader() {
    val season = Calendar.getInstance().get(Calendar.YEAR)
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(44.dp).clip(CircleShape).background(Volt),
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Outlined.SportsTennis, null, tint = OnVolt) }
        Spacer(Modifier.width(12.dp))
        Text("Devminton\nClub", style = DmType.headlineSm, color = OnSurface, modifier = Modifier.weight(1f))
        Row(
            Modifier.clip(RoundedCornerShape(50)).border(1.dp, Stroke, RoundedCornerShape(50)).padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(Cyan))
            Spacer(Modifier.width(6.dp))
            Text("Mùa giải $season", style = DmType.telemetry, color = OnSurfaceVariant)
        }
    }
}

@Composable
private fun TelemetryCard(todayCount: Int, diff: Int, members: Int, active: Int, topStreak: Pair<Player, Int>?) {
    DmCard(
        Modifier.fillMaxWidth(),
        border = Volt.copy(alpha = 0.25f),
        background = SurfaceLow,
        contentPadding = 20.dp,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.ShowChart, null, tint = Volt, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Label("Telemetry hôm nay", color = Volt)
        }
        Spacer(Modifier.height(8.dp))
        Text(if (todayCount > 0) "Sân đấu sôi động" else "Sân đang chờ bạn", style = DmType.headlineXl, color = OnSurface)
        Text("Các tay vợt đã sẵn sàng cho bảng xếp hạng Elo tuần này.", style = DmType.bodyMd, color = TextMuted)
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MiniStat("Trận đã đấu", Icons.Outlined.SportsTennis, Volt, Modifier.weight(1f)) {
                Text("$todayCount", style = DmType.headlineSm, color = OnSurface)
                Spacer(Modifier.width(4.dp))
                EloDelta(diff, DmType.badge)
            }
            MiniStat("Thành viên", Icons.Outlined.Groups, Cyan, Modifier.weight(1f)) {
                Text("$members", style = DmType.headlineSm, color = OnSurface)
                Spacer(Modifier.width(4.dp))
                Text("$active on", style = DmType.badge, color = Cyan)
            }
            MiniStat("Top streak", Icons.Outlined.LocalFireDepartment, Peach, Modifier.weight(1f)) {
                Text(topStreak?.first?.shortName ?: "—", style = DmType.bodyMd, color = OnSurface, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                if (topStreak != null) {
                    Spacer(Modifier.width(4.dp))
                    Text("${topStreak.second}W", style = DmType.badge, color = Volt)
                }
            }
        }
    }
}

@Composable
private fun MiniStat(
    label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, tint: androidx.compose.ui.graphics.Color,
    modifier: Modifier, value: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit,
) {
    Column(
        modifier.clip(RoundedCornerShape(12.dp)).background(SurfaceContainer)
            .border(1.dp, Stroke, RoundedCornerShape(12.dp)).padding(10.dp)
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Text(label.uppercase(), style = DmType.badge, color = TextMuted, modifier = Modifier.weight(1f))
            Icon(icon, null, tint = tint, modifier = Modifier.size(16.dp))
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically, content = value)
    }
}

@Composable
private fun QuickMatchButton(hasLiveMatch: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Brush.horizontalGradient(listOf(Volt, Volt.copy(alpha = 0.85f))))
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.AddCircleOutline, null, tint = OnVolt, modifier = Modifier.size(28.dp))
        Spacer(Modifier.width(12.dp))
        Text(
            if (hasLiveMatch) "Tiếp tục trận đang đấu" else "Tạo trận đấu mới",
            style = DmType.headlineSm, color = OnVolt, modifier = Modifier.weight(1f),
        )
        Text(
            if (hasLiveMatch) "LIVE" else "QUICK MATCH", style = DmType.badge, color = OnVolt,
            modifier = Modifier.clip(RoundedCornerShape(50)).border(1.dp, OnVolt.copy(alpha = 0.4f), RoundedCornerShape(50))
                .padding(horizontal = 12.dp, vertical = 6.dp),
        )
    }
}

@Composable
private fun HonourChip(rank: Int, player: Player, gain: Int, onClick: () -> Unit) {
    Row(
        Modifier.clip(RoundedCornerShape(12.dp)).background(SurfaceLow)
            .border(1.dp, if (rank == 1) Volt.copy(alpha = 0.5f) else Stroke, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick).padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("#$rank", style = DmType.telemetry, color = if (rank == 1) Volt else TextMuted)
        Spacer(Modifier.width(8.dp))
        Avatar(player, size = 36.dp)
        Spacer(Modifier.width(8.dp))
        Column {
            Text(player.shortName, style = DmType.bodyMd, color = OnSurface)
            EloDelta(gain, DmType.badge, showIcon = true)
        }
    }
}
