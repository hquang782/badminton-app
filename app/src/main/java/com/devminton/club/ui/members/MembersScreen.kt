package com.devminton.club.ui.members

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import com.devminton.club.ui.theme.SurfaceLow
import com.devminton.club.ui.theme.AccentWash
import com.devminton.club.ui.components.isWide
import androidx.compose.material3.VerticalDivider
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.devminton.club.data.ClubData
import com.devminton.club.data.Elo
import com.devminton.club.data.statsFor
import com.devminton.club.data.cloud.ClubInfo
import com.devminton.club.data.cloud.JoinRequest
import com.devminton.club.ui.components.fieldColors
import com.devminton.club.ui.components.Avatar
import com.devminton.club.ui.components.DmCard
import com.devminton.club.ui.components.FormStrip
import com.devminton.club.ui.components.MonoChip
import com.devminton.club.ui.components.tierColor
import com.devminton.club.ui.theme.DmType
import com.devminton.club.ui.theme.OnSurface
import com.devminton.club.ui.theme.Stroke
import com.devminton.club.ui.theme.TextMuted
import com.devminton.club.ui.theme.Volt

@Composable
fun MembersScreen(
    data: ClubData,
    onPlayer: (String) -> Unit,
    club: ClubInfo,
    /** Empty unless I own the club. */
    requests: List<JoinRequest>,
    busy: Boolean,
    onAnswer: (JoinRequest, approve: Boolean) -> Unit,
    onExport: () -> Unit,
    /** Profile pane shown beside the list on wide screens: (selected id, select another member). */
    detail: (@Composable (String, (String) -> Unit) -> Unit)? = null,
) {
    var query by rememberSaveable { mutableStateOf("") }
    val list = remember(data, query) {
        data.players.filter { query.isBlank() || it.name.contains(query, true) || it.nickname.contains(query, true) }
            .sortedBy { it.name.substringAfterLast(' ') }
    }
    val wide = isWide() && detail != null
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    // Falls back to the first member when nothing is picked yet or the pick was deleted.
    val current = selected?.takeIf { data.player(it) != null } ?: list.firstOrNull()?.id ?: data.players.firstOrNull()?.id

    Row(Modifier.fillMaxSize()) {
        Box(if (wide) Modifier.weight(0.38f).fillMaxHeight() else Modifier.fillMaxSize()) {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Thành viên", style = DmType.headlineXl, color = OnSurface)
                            Text("${data.players.size} tay vợt trong CLB", style = DmType.bodyMd, color = TextMuted)
                        }
                        IconButton(onClick = onExport) { Icon(Icons.Outlined.FileUpload, "Xuất dữ liệu ra file", tint = OnSurface) }
                    }
                }
                items(requests, key = { "request-${it.uid}" }) { r -> RequestCard(r, busy) { onAnswer(r, it) } }
                item { InviteCard(club) }
                item {
                    OutlinedTextField(
                        value = query, onValueChange = { query = it },
                        placeholder = { Text("Tìm theo tên hoặc biệt danh") },
                        leadingIcon = { Icon(Icons.Outlined.Search, null) },
                        singleLine = true, shape = RoundedCornerShape(12.dp),
                        colors = fieldColors(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                items(list, key = { it.id }) { p ->
                    val stats = remember(data, p.id) { data.statsFor(p.id) }
                    val tier = Elo.tier(p.elo)
                    val picked = wide && p.id == current
                    DmCard(
                        Modifier.fillMaxWidth(),
                        border = if (picked) Volt.copy(alpha = 0.5f) else Stroke,
                        background = if (picked) AccentWash else SurfaceLow,
                        onClick = { if (wide) selected = p.id else onPlayer(p.id) },
                        contentPadding = 12.dp,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Avatar(p, size = 48.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(p.name, style = DmType.bodyLg, color = OnSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    MonoChip(tier.label, color = tierColor(tier))
                                    Spacer(Modifier.width(6.dp))
                                    Text("${stats.wins}W-${stats.losses}L", style = DmType.badge, color = TextMuted)
                                }
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("${p.elo}", style = DmType.headlineSm, color = OnSurface)
                                FormStrip(stats.form.takeLast(3))
                            }
                        }
                    }
                }
            }
        }
        if (wide && detail != null) {
            VerticalDivider(color = Stroke)
            Box(Modifier.weight(0.62f).fillMaxHeight()) {
                if (current != null) detail(current) { selected = it }
            }
        }
    }
}
