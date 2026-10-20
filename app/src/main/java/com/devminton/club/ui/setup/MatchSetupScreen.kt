package com.devminton.club.ui.setup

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material.icons.outlined.SportsTennis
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.devminton.club.LiveUi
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
import com.devminton.club.ui.theme.Cyan
import com.devminton.club.ui.theme.DmType
import com.devminton.club.ui.theme.OnSurface
import com.devminton.club.ui.theme.OnVolt
import com.devminton.club.ui.theme.Stroke
import com.devminton.club.ui.theme.SurfaceContainer
import com.devminton.club.ui.theme.SurfaceLow
import com.devminton.club.ui.theme.TextMuted
import com.devminton.club.ui.theme.Volt

@Composable
fun MatchSetupScreen(
    data: ClubData,
    live: LiveUi?,
    preselect: String?,
    initialMode: MatchMode? = null,
    onResume: () -> Unit,
    onStart: (MatchConfig) -> Unit,
) {
    var mode by rememberSaveable { mutableStateOf(initialMode ?: MatchMode.DOUBLES) }
    var kind by rememberSaveable { mutableStateOf(if (preselect != null) MatchKind.CHALLENGE else MatchKind.RANKED) }
    var court by rememberSaveable { mutableStateOf(1) }
    var bestOf by rememberSaveable { mutableStateOf(3) }
    // Slots: A1, A2, B1, B2 (singles uses A1 and B1 only).
    val slots = remember { mutableStateListOf<String?>(null, null, null, null) }
    LaunchedEffect(preselect) { if (preselect != null && preselect !in slots) slots[0] = preselect }
    // Free slots held by members deleted since they were picked.
    LaunchedEffect(data) { slots.indices.forEach { if (slots[it]?.let(data::player) == null) slots[it] = null } }

    val usedSlots = if (mode == MatchMode.SINGLES) listOf(0, 2) else listOf(0, 1, 2, 3)
    val ready = usedSlots.all { slots[it] != null }
    fun toggle(id: String) {
        val at = slots.indexOf(id)
        if (at >= 0) { slots[at] = null; return }
        usedSlots.firstOrNull { slots[it] == null }?.let { slots[it] = id }
    }
    val teamA = usedSlots.filter { it < 2 }.mapNotNull { slots[it] }
    val teamB = usedSlots.filter { it >= 2 }.mapNotNull { slots[it] }

    Column(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Text("Tạo trận đấu", style = DmType.headlineXl, color = OnSurface)
                Text("Chọn thể thức, sân và người chơi", style = DmType.bodyMd, color = TextMuted)
            }
            if (live != null) {
                item {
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
            }
            item {
                Label("Thể thức")
                Spacer(Modifier.height(6.dp))
                Segmented(MatchMode.entries, mode, { "${it.label} ${it.code}" }, {
                    mode = it
                    if (it == MatchMode.SINGLES) { slots[1] = null; slots[3] = null }
                }, Modifier.fillMaxWidth())
                Spacer(Modifier.height(12.dp))
                Label("Loại trận")
                Spacer(Modifier.height(6.dp))
                Segmented(MatchKind.entries, kind, { it.label }, { kind = it }, Modifier.fillMaxWidth())
                Spacer(Modifier.height(12.dp))
                Label("Số set")
                Spacer(Modifier.height(6.dp))
                Segmented(listOf(1, 3, 5), bestOf, { if (it == 1) "1 set" else "Bo$it" }, { bestOf = it }, Modifier.fillMaxWidth())
                Text(
                    (if (bestOf == 1) "1 set duy nhất" else "Best of $bestOf · thắng ${bestOf / 2 + 1} set") +
                        if (kind.rated) " · tính điểm Elo" else " · giao hữu, không tính Elo",
                    style = DmType.bodySm, color = TextMuted, modifier = Modifier.padding(top = 6.dp),
                )
                Spacer(Modifier.height(12.dp))
                Label("Sân số")
                Spacer(Modifier.height(6.dp))
                Segmented((1..6).toList(), court, { "%02d".format(it) }, { court = it }, Modifier.fillMaxWidth())
            }
            item {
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
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Label("Chọn người chơi", modifier = Modifier.weight(1f))
                    TextButton(onClick = {
                        val pool = data.players.map { it.id }.shuffled()
                        usedSlots.forEachIndexed { i, s -> slots[s] = pool.getOrNull(i) }
                    }) {
                        Icon(Icons.Outlined.Shuffle, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Ngẫu nhiên", style = DmType.telemetry)
                    }
                }
            }
            items(data.players.sortedByDescending { it.rating(mode) }, key = { it.id }) { p ->
                val at = slots.indexOf(p.id)
                val color = when { at < 0 -> Stroke; at < 2 -> Volt; else -> Cyan }
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                        .background(if (at >= 0) color.copy(alpha = 0.08f) else SurfaceLow)
                        .border(1.dp, color.copy(alpha = if (at >= 0) 0.6f else 1f), RoundedCornerShape(12.dp))
                        .clickable { toggle(p.id) }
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
        }
        // Pinned so it stays reachable however long the roster is.
        Box(Modifier.fillMaxWidth().background(Canvas).padding(horizontal = 16.dp, vertical = 10.dp)) {
            Button(
                onClick = {
                    onStart(MatchConfig(mode, kind, court, teamA, teamB, bestOf))
                    for (i in slots.indices) slots[i] = null
                },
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

