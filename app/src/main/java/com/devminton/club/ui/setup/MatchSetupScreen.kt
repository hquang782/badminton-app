package com.devminton.club.ui.setup

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import com.devminton.club.ui.components.isWide
import com.devminton.club.data.Player
import androidx.compose.material3.VerticalDivider
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.GridCells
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material.icons.outlined.SportsTennis
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.toMutableStateList
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.devminton.club.data.LiveMatch
import com.devminton.club.data.ClubData
import com.devminton.club.data.Elo
import com.devminton.club.data.MatchConfig
import com.devminton.club.data.MatchKind
import com.devminton.club.data.MatchMode
import com.devminton.club.ui.components.Avatar
import com.devminton.club.ui.components.DmCard
import com.devminton.club.ui.components.Label
import com.devminton.club.ui.components.MonoChip
import com.devminton.club.ui.components.Segmented
import com.devminton.club.ui.components.percent
import com.devminton.club.ui.theme.Canvas
import com.devminton.club.ui.theme.CourtOrange
import com.devminton.club.ui.theme.Cyan
import com.devminton.club.ui.theme.DmType
import com.devminton.club.ui.theme.OnSurface
import com.devminton.club.ui.theme.OnVolt
import com.devminton.club.ui.theme.Stroke
import com.devminton.club.ui.theme.SurfaceContainer
import com.devminton.club.ui.theme.SurfaceHigh
import com.devminton.club.ui.theme.SurfaceLow
import com.devminton.club.ui.theme.TextMuted
import com.devminton.club.ui.theme.Volt

@Composable
fun MatchSetupScreen(
    data: ClubData,
    live: LiveMatch?,
    preselect: String?,
    initialMode: MatchMode? = null,
    onResume: () -> Unit,
    onStart: (MatchConfig) -> Unit,
) {
    var mode by rememberSaveable { mutableStateOf(initialMode ?: MatchMode.DOUBLES) }
    var kind by rememberSaveable { mutableStateOf(if (preselect != null) MatchKind.CHALLENGE else MatchKind.RANKED) }
    var court by rememberSaveable { mutableStateOf(1) }
    var bestOf by rememberSaveable { mutableStateOf(1) }
    var points by rememberSaveable { mutableStateOf(21) }
    // Slots: A1, A2, B1, B2 (singles uses A1 and B1 only).
    val slots = rememberSaveable(saver = listSaver(save = { it.toList() }, restore = { it.toMutableStateList() })) {
        mutableStateListOf<String?>(null, null, null, null)
    }
    LaunchedEffect(preselect) { if (preselect != null && preselect !in slots) slots[0] = preselect }
    // Free slots held by members deleted since they were picked.
    LaunchedEffect(data) { slots.indices.forEach { if (slots[it]?.let(data::player) == null) slots[it] = null } }

    val usedSlots = if (mode == MatchMode.SINGLES) listOf(0, 2) else listOf(0, 1, 2, 3)
    fun toggle(id: String) {
        val at = slots.indexOf(id)
        if (at >= 0) { slots[at] = null; return }
        usedSlots.firstOrNull { slots[it] == null }?.let { slots[it] = id }
    }
    // Someone may have left the club since being picked, before the cleanup above has run.
    fun team(side: List<Int>) = side.mapNotNull { slots[it] }.filter { data.player(it) != null }
    val teamA = team(usedSlots.filter { it < 2 })
    val teamB = team(usedSlots.filter { it >= 2 })
    val ready = teamA.size + teamB.size == usedSlots.size

    val players = data.players.sortedByDescending { it.rating(mode) }
    val onMode: (MatchMode) -> Unit = {
        mode = it
        if (it == MatchMode.SINGLES) { slots[1] = null; slots[3] = null }
    }
    val shuffle = {
        val pool = data.players.map { it.id }.shuffled()
        usedSlots.forEachIndexed { i, s -> slots[s] = pool.getOrNull(i) }
    }
    val start = {
        onStart(MatchConfig(mode, kind, court, teamA, teamB, bestOf, points))
        for (i in slots.indices) slots[i] = null
    }
    // Only one match is kept at a time, so starting another throws the current one out.
    var confirmReplace by remember { mutableStateOf(false) }
    val onStartClick = { if (live != null) confirmReplace = true else start() }
    if (confirmReplace && live != null) {
        AlertDialog(
            onDismissRequest = { confirmReplace = false },
            title = { Text("Bỏ trận hiện tại?") },
            text = {
                Text(
                    if (live.state.finished) "Trận trước đã đánh xong nhưng chưa lưu. Bắt đầu trận mới sẽ xóa kết quả đó."
                    else "Đang có trận chưa đánh xong. Bắt đầu trận mới sẽ xóa tỉ số của trận đó."
                )
            },
            confirmButton = {
                TextButton(enabled = ready, onClick = { confirmReplace = false; start() }) { Text("Bỏ và bắt đầu trận mới", color = CourtOrange) }
            },
            dismissButton = { TextButton(onClick = { confirmReplace = false; onResume() }) { Text("Mở trận hiện tại") } },
            containerColor = SurfaceHigh,
        )
    }

    if (isWide()) {
        Row(Modifier.fillMaxSize()) {
            Column(Modifier.weight(0.38f).fillMaxHeight()) {
                Column(
                    Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Title()
                    if (live != null) LiveCard(data, live, onResume)
                    Options(mode, onMode, kind, { kind = it }, bestOf, { bestOf = it }, points, { points = it }, court, { court = it })
                    Teams(data, teamA, teamB, ready, kind, mode)
                }
                StartButton(ready, onStartClick)
            }
            VerticalDivider(color = Stroke)
            Column(Modifier.weight(0.62f).fillMaxHeight().background(SurfaceContainer).padding(start = 20.dp, end = 20.dp, top = 12.dp)) {
                PickHeader(shuffle)
                LazyVerticalGrid(
                    GridCells.Adaptive(240.dp),
                    Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(players, key = { it.id }) { p -> PlayerRow(p, slots.indexOf(p.id), mode) { toggle(p.id) } }
                }
            }
        }
        return
    }

    Column(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item { Title() }
            if (live != null) item { LiveCard(data, live, onResume) }
            item { Options(mode, onMode, kind, { kind = it }, bestOf, { bestOf = it }, points, { points = it }, court, { court = it }) }
            item { Teams(data, teamA, teamB, ready, kind, mode) }
            item { PickHeader(shuffle) }
            items(players, key = { it.id }) { p -> PlayerRow(p, slots.indexOf(p.id), mode) { toggle(p.id) } }
        }
        // Pinned so it stays reachable however long the roster is.
        StartButton(ready, onStartClick)
    }
}

@Composable
private fun Title() {
    Column {
        Text("Tạo trận đấu", style = DmType.headlineXl, color = OnSurface)
        Text("Chọn thể thức, sân và người chơi", style = DmType.bodyMd, color = TextMuted)
    }
}

@Composable
private fun LiveCard(data: ClubData, live: LiveMatch, onResume: () -> Unit) {
    DmCard(Modifier.fillMaxWidth(), border = Volt.copy(alpha = 0.5f), onClick = onResume) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                MonoChip("Đang diễn ra · Sân ${live.state.config.court}")
                Spacer(Modifier.height(6.dp))
                Text(
                    "${data.names(live.state.config.teamA)}  ${live.state.a} - ${live.state.b}  ${data.names(live.state.config.teamB)}",
                    style = DmType.bodyLg, color = OnSurface,
                )
            }
            Icon(Icons.Outlined.PlayArrow, null, tint = Volt)
        }
    }
}

@Composable
private fun Options(
    mode: MatchMode, onMode: (MatchMode) -> Unit,
    kind: MatchKind, onKind: (MatchKind) -> Unit,
    bestOf: Int, onBestOf: (Int) -> Unit,
    points: Int, onPoints: (Int) -> Unit,
    court: Int, onCourt: (Int) -> Unit,
) {
    Column {
        Label("Thể thức")
        Spacer(Modifier.height(6.dp))
        Segmented(MatchMode.entries, mode, { "${it.label} ${it.code}" }, onMode, Modifier.fillMaxWidth())
        Spacer(Modifier.height(12.dp))
        Label("Loại trận")
        Spacer(Modifier.height(6.dp))
        Segmented(MatchKind.entries, kind, { it.label }, onKind, Modifier.fillMaxWidth())
        Spacer(Modifier.height(12.dp))
        Label("Số set")
        Spacer(Modifier.height(6.dp))
        Segmented(listOf(1, 3, 5), bestOf, { if (it == 1) "1 set" else "Bo$it" }, onBestOf, Modifier.fillMaxWidth())
        Text(
            (if (bestOf == 1) "1 set duy nhất" else "Best of $bestOf · thắng ${bestOf / 2 + 1} set") +
                if (kind.rated) " · tính điểm Elo" else " · giao hữu, không tính Elo",
            style = DmType.bodySm, color = TextMuted, modifier = Modifier.padding(top = 6.dp),
        )
        Spacer(Modifier.height(12.dp))
        Label("Số điểm mỗi set")
        Spacer(Modifier.height(6.dp))
        Segmented(listOf(11, 15, 21), points, { "$it điểm" }, onPoints, Modifier.fillMaxWidth())
        val cap = MatchConfig(mode, kind, court, emptyList(), emptyList(), bestOf, points).pointCap
        Text(
            "Cách 2 điểm, tối đa $cap · nghỉ giữa set ở điểm ${points / 2 + 1}",
            style = DmType.bodySm, color = TextMuted, modifier = Modifier.padding(top = 6.dp),
        )
        Spacer(Modifier.height(12.dp))
        Label("Sân số")
        Spacer(Modifier.height(6.dp))
        Segmented((1..6).toList(), court, { "%02d".format(it) }, onCourt, Modifier.fillMaxWidth())
    }
}

@Composable
private fun Teams(data: ClubData, teamA: List<String>, teamB: List<String>, ready: Boolean, kind: MatchKind, mode: MatchMode) {
    Column {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            TeamSlotCard("Đội A", Volt, teamA, data, Modifier.weight(1f))
            Text("VS", style = DmType.telemetry, color = TextMuted)
            TeamSlotCard("Đội B", Cyan, teamB, data, Modifier.weight(1f))
        }
        if (ready && kind.rated) {
            val pa = Elo.expected(teamA.map { data.player(it)!!.rating(mode).toDouble() }.average(), teamB.map { data.player(it)!!.rating(mode).toDouble() }.average())
            Text(
                "Dự đoán: Đội A ${percent(pa.toFloat())} · Đội B ${percent(1 - pa.toFloat())}",
                style = DmType.telemetry, color = TextMuted, modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}

@Composable
private fun PickHeader(onShuffle: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Label("Chọn người chơi", modifier = Modifier.weight(1f))
        TextButton(onClick = onShuffle) {
            Icon(Icons.Outlined.Shuffle, null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("Ngẫu nhiên", style = DmType.telemetry)
        }
    }
}

/** [at] is the player's slot index (A1, A2, B1, B2) or -1 when not picked. */
@Composable
private fun PlayerRow(p: Player, at: Int, mode: MatchMode, onClick: () -> Unit) {
    val color = when { at < 0 -> Stroke; at < 2 -> Volt; else -> Cyan }
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
            .background(if (at >= 0) color.copy(alpha = 0.08f) else SurfaceLow)
            .border(1.dp, color.copy(alpha = if (at >= 0) 0.6f else 1f), RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Avatar(p, size = 36.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(p.name, style = DmType.bodyLg, color = OnSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("${p.rating(mode)} Elo ${mode.label.lowercase()}", style = DmType.badge, color = TextMuted)
        }
        if (at >= 0) MonoChip(if (at < 2) "Đội A" else "Đội B", color = color)
    }
}

@Composable
private fun StartButton(ready: Boolean, onClick: () -> Unit) {
    Box(Modifier.fillMaxWidth().background(Canvas).padding(horizontal = 16.dp, vertical = 10.dp)) {
        Button(
            onClick = onClick,
            enabled = ready,
            modifier = Modifier.fillMaxWidth().height(60.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Volt, contentColor = OnVolt, disabledContainerColor = SurfaceContainer),
        ) {
            Icon(Icons.Outlined.SportsTennis, null)
            Spacer(Modifier.width(8.dp))
            Text(if (ready) "BẮT ĐẦU TRẬN ĐẤU" else "Chọn đủ người chơi", style = DmType.headlineSm)
        }
    }
}

@Composable
private fun TeamSlotCard(title: String, color: Color, ids: List<String>, data: ClubData, modifier: Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(12.dp)).background(SurfaceLow)
            .border(1.dp, color.copy(alpha = 0.4f), RoundedCornerShape(12.dp)).padding(12.dp)
    ) {
        Label(title, color = color)
        Spacer(Modifier.height(6.dp))
        if (ids.isEmpty()) Text("—", style = DmType.bodyMd, color = TextMuted)
        ids.forEach { Text(data.player(it)?.shortName ?: "?", style = DmType.bodyMd, color = OnSurface, maxLines = 1) }
    }
}

