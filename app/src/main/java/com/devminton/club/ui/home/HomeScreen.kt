package com.devminton.club.ui.home

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import com.devminton.club.ui.components.isWide
import androidx.compose.material3.VerticalDivider
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.devminton.club.data.LiveMatch
import com.devminton.club.R
import com.devminton.club.data.ClubData
import com.devminton.club.data.MatchMode
import com.devminton.club.data.Player
import com.devminton.club.data.ShuttleDay
import com.devminton.club.data.cloud.ClubInfo
import com.devminton.club.data.shuttlesOn
import com.devminton.club.data.startOfToday
import com.devminton.club.data.statsFor
import com.devminton.club.ui.components.Avatar
import com.devminton.club.ui.components.EloDelta
import com.devminton.club.ui.components.MatchCard
import com.devminton.club.ui.components.Segmented
import com.devminton.club.ui.members.InviteCard
import com.devminton.club.ui.shuttles.tubes
import com.devminton.club.ui.theme.AccentWash
import com.devminton.club.ui.theme.Canvas
import com.devminton.club.ui.theme.DmType
import com.devminton.club.ui.theme.OnSurface
import com.devminton.club.ui.theme.OnVolt
import com.devminton.club.ui.theme.Stroke
import com.devminton.club.ui.theme.SurfaceContainer
import com.devminton.club.ui.theme.SurfaceLow
import com.devminton.club.ui.theme.TextMuted
import com.devminton.club.ui.theme.Volt
import com.devminton.club.ui.theme.Win

private enum class FeedFilter(val label: String, val mode: MatchMode?) {
    ALL("Tất cả", null), SINGLES("Đơn", MatchMode.SINGLES), DOUBLES("Đôi", MatchMode.DOUBLES)
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(
    data: ClubData,
    clubName: String,
    /** Set while I own a club nobody else has joined yet. */
    invite: ClubInfo?,
    me: Player?,
    onAccount: () -> Unit,
    live: LiveMatch?,
    onNewMatch: (MatchMode?) -> Unit,
    onResume: () -> Unit,
    onPlayer: (String) -> Unit,
    onShuttles: (Int) -> Unit,
    onShuttleHistory: () -> Unit,
) {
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
    val shuttles = remember(data) { data.shuttlesOn(today) }
    val feed = remember(data, filter) {
        data.matches.filter { filter.mode == null || it.mode == filter.mode }.sortedByDescending { it.endedAt }.take(20)
    }

    if (isWide()) {
        Row(Modifier.fillMaxSize()) {
            LazyColumn(
                Modifier.weight(0.4f).fillMaxHeight(),
                contentPadding = PaddingValues(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item { ClubHeader(clubName, me, onAccount) }
                if (invite != null) item { InviteCard(invite) }
                if (live != null) item { LiveBanner(data, live, onResume) }
                item { NewMatchActions(onNewMatch) }
                item { TodayStats(todayMatches.size, todayMatches.size - yesterdayCount, activeToday.size, data.players.size, topStreak) }
                item { ShuttleCard(shuttles, onShuttles, onShuttleHistory) }
                if (honours.isNotEmpty()) {
                    item { SmallHeader(Icons.Outlined.LocalFireDepartment, "Vinh danh hôm nay") }
                    items(honours.size) { i ->
                        val (p, gain) = honours[i]
                        HonourChip(p, gain, Modifier.fillMaxWidth()) { onPlayer(p.id) }
                    }
                }
            }
            VerticalDivider(color = Stroke)
            LazyVerticalGrid(
                GridCells.Adaptive(340.dp),
                Modifier.weight(0.6f).fillMaxHeight().background(SurfaceContainer),
                contentPadding = PaddingValues(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f)) { SmallHeader(Icons.Outlined.History, "Kết quả gần đây") }
                        Segmented(FeedFilter.entries, filter, { it.label }, { filter = it }, Modifier.width(320.dp))
                    }
                }
                if (feed.isEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Text("Chưa có trận nào. Bấm \"Tạo trận đấu mới\" để bắt đầu!", style = DmType.bodyMd, color = TextMuted, modifier = Modifier.padding(vertical = 24.dp))
                    }
                }
                items(feed, key = { it.id }) { MatchCard(it, data, onPlayer) }
            }
        }
        return
    }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize(),
            // Bottom padding keeps the last card clear of the FAB.
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item { ClubHeader(clubName, me, onAccount) }
            if (invite != null) item { InviteCard(invite) }
            if (live != null) item { LiveBanner(data, live, onResume) }
            item { NewMatchActions(onNewMatch) }
            item { TodayStats(todayMatches.size, todayMatches.size - yesterdayCount, activeToday.size, data.players.size, topStreak) }
            item { ShuttleCard(shuttles, onShuttles, onShuttleHistory) }
            if (honours.isNotEmpty()) {
                item { SmallHeader(Icons.Outlined.LocalFireDepartment, "Vinh danh hôm nay") }
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(honours.size) { i ->
                            val (p, gain) = honours[i]
                            HonourChip(p, gain) { onPlayer(p.id) }
                        }
                    }
                }
            }
            stickyHeader {
                Column(Modifier.background(Canvas).padding(vertical = 4.dp)) {
                    SmallHeader(Icons.Outlined.History, "Kết quả gần đây")
                    Spacer(Modifier.height(8.dp))
                    Segmented(FeedFilter.entries, filter, { it.label }, { filter = it }, Modifier.fillMaxWidth())
                }
            }
            if (feed.isEmpty()) {
                item {
                    Text("Chưa có trận nào. Bấm \"Tạo trận đấu mới\" để bắt đầu!", style = DmType.bodyMd, color = TextMuted, modifier = Modifier.padding(vertical = 24.dp))
                }
            }
            items(feed, key = { it.id }) { MatchCard(it, data, onPlayer) }
        }
        FloatingActionButton(
            onClick = { if (live != null) onResume() else onNewMatch(null) },
            containerColor = Volt, contentColor = OnVolt, shape = CircleShape,
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
        ) {
            Icon(if (live != null) Icons.AutoMirrored.Filled.ArrowForward else Icons.Filled.Add, if (live != null) "Tiếp tục trận" else "Tạo trận mới")
        }
    }
}

@Composable
private fun TodayStats(todayCount: Int, diff: Int, active: Int, members: Int, topStreak: Pair<Player, Int>?) {
    // Equal-height tiles even when a label wraps at large font scales.
    Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        QuickStat("Trận hôm nay", Modifier.weight(1f)) {
            Text("$todayCount", style = DmType.headlineSm, color = OnSurface)
            Spacer(Modifier.width(4.dp))
            EloDelta(diff, DmType.badge)
        }
        QuickStat("Đang chơi", Modifier.weight(1f)) {
            Text("$active", style = DmType.headlineSm, color = OnSurface)
            Text("/$members", style = DmType.telemetry, color = TextMuted)
        }
        QuickStat("Chuỗi thắng", Modifier.weight(1f)) {
            if (topStreak == null) {
                Text("—", style = DmType.headlineSm, color = TextMuted)
            } else {
                Column {
                    Text(topStreak.first.shortName, style = DmType.bodyMd, fontWeight = FontWeight.SemiBold, color = OnSurface, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text("${topStreak.second} trận", style = DmType.badge, color = Volt)
                }
            }
        }
    }
}

/** Today's shuttle count with -/+ to record it; the rest of the card opens the statistics. */
@Composable
private fun ShuttleCard(day: ShuttleDay, onChange: (Int) -> Unit, onHistory: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(SurfaceLow)
            .border(1.dp, Stroke, RoundedCornerShape(12.dp)).clickable(onClick = onHistory).padding(start = 12.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(40.dp).clip(CircleShape).background(AccentWash), contentAlignment = Alignment.Center) {
            Icon(painterResource(R.drawable.ic_shuttle), null, tint = Volt, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("Cầu dùng hôm nay", style = DmType.bodySm, color = TextMuted)
            Row(verticalAlignment = Alignment.Bottom) {
                Text("${day.total}", style = DmType.headlineSm, color = OnSurface)
                Spacer(Modifier.width(4.dp))
                Text("quả · ≈ ${tubes(day.tubes)} ống", style = DmType.telemetry, color = TextMuted, maxLines = 1)
            }
            Text("Xem thống kê ›", style = DmType.badge, color = Volt)
        }
        IconButton(onClick = { onChange(-1) }, enabled = day.total > 0) { Icon(Icons.Outlined.Remove, "Bớt 1 quả cầu") }
        Box(
            Modifier.size(48.dp).clip(CircleShape).background(Volt).clickable { onChange(1) },
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.Add, "Thêm 1 quả cầu", tint = OnVolt)
        }
    }
}

@Composable
private fun ClubHeader(clubName: String, me: Player?, onAccount: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Image(painterResource(R.drawable.logo), "Devminton", Modifier.size(44.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(clubName, style = DmType.headlineSm, color = OnSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("Quản lý chỉ số  CLB cầu lông", style = DmType.bodySm, color = TextMuted)
        }
        IconButton(onClick = onAccount) { Avatar(me, size = 40.dp) }
    }
}

@Composable
private fun LiveBanner(data: ClubData, live: LiveMatch, onResume: () -> Unit) {
    val s = live.state
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(AccentWash)
            .border(1.dp, Volt.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
            .clickable(onClick = onResume).padding(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(Volt))
            Spacer(Modifier.width(6.dp))
            Text(
                if (s.finished) "Trận đã xong · Sân ${s.config.court}" else "Đang diễn ra · Sân ${s.config.court} · Set ${s.gameNumber}",
                style = DmType.badge, color = Volt,
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(data.names(s.config.teamA), style = DmType.bodyLg, fontWeight = FontWeight.SemiBold, color = OnSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("vs ${data.names(s.config.teamB)}", style = DmType.bodyMd, color = TextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text("${s.a} - ${s.b}", style = DmType.headlineSm, color = OnSurface, modifier = Modifier.padding(horizontal = 12.dp))
            Row(
                Modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(12.dp)).background(Volt)
                    .clickable(onClick = onResume).padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(if (s.finished) "Lưu" else "Ghi điểm", style = DmType.bodyMd, fontWeight = FontWeight.SemiBold, color = OnVolt)
                Spacer(Modifier.width(4.dp))
                Icon(Icons.AutoMirrored.Filled.ArrowForward, null, tint = OnVolt, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun NewMatchActions(onNewMatch: (MatchMode?) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 60.dp).clip(RoundedCornerShape(16.dp)).background(Volt)
                .clickable { onNewMatch(null) },
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Outlined.AddCircleOutline, null, tint = OnVolt, modifier = Modifier.size(26.dp))
            Spacer(Modifier.width(10.dp))
            Text("Tạo trận đấu mới", style = DmType.headlineSm, color = OnVolt)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            QuickModeButton("Tạo Đơn (1v1)", Modifier.weight(1f)) { onNewMatch(MatchMode.SINGLES) }
            QuickModeButton("Tạo Đôi (2v2)", Modifier.weight(1f)) { onNewMatch(MatchMode.DOUBLES) }
        }
    }
}

@Composable
private fun QuickModeButton(label: String, modifier: Modifier, onClick: () -> Unit) {
    Row(
        modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(12.dp)).background(SurfaceContainer)
            .border(1.dp, Stroke, RoundedCornerShape(12.dp)).clickable(onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.Bolt, null, tint = Volt, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, style = DmType.bodyMd, fontWeight = FontWeight.SemiBold, color = OnSurface)
    }
}

@Composable
private fun QuickStat(label: String, modifier: Modifier, value: @Composable RowScope.() -> Unit) {
    Column(
        modifier.fillMaxHeight().clip(RoundedCornerShape(12.dp)).background(SurfaceLow)
            .border(1.dp, Stroke, RoundedCornerShape(12.dp)).padding(12.dp)
    ) {
        Text(label, style = DmType.bodySm, color = TextMuted, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.Bottom, content = value)
    }
}

@Composable
private fun SmallHeader(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String) {
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = Volt, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Text(title, style = DmType.bodyLg, fontWeight = FontWeight.Bold, color = OnSurface)
    }
}

@Composable
private fun HonourChip(player: Player, gain: Int, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Row(
        modifier.clip(RoundedCornerShape(12.dp)).background(SurfaceLow)
            .border(1.dp, Stroke, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick).padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Avatar(player, size = 36.dp)
        Spacer(Modifier.width(8.dp))
        Column {
            Text(player.shortName, style = DmType.bodyMd, fontWeight = FontWeight.SemiBold, color = OnSurface)
            Text("+$gain Elo", style = DmType.badge, color = Win)
        }
    }
}
