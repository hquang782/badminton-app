package com.devminton.club.ui.members

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.devminton.club.data.ClubData
import com.devminton.club.data.Elo
import com.devminton.club.data.Player
import com.devminton.club.data.statsFor
import com.devminton.club.ui.components.Avatar
import com.devminton.club.ui.components.DmCard
import com.devminton.club.ui.components.FormStrip
import com.devminton.club.ui.components.MonoChip
import com.devminton.club.ui.components.tierColor
import com.devminton.club.ui.theme.Accent
import com.devminton.club.ui.theme.CourtOrange
import com.devminton.club.ui.theme.DmType
import com.devminton.club.ui.theme.OnSurface
import com.devminton.club.ui.theme.OnVolt
import com.devminton.club.ui.theme.Stroke
import com.devminton.club.ui.theme.SurfaceHigh
import com.devminton.club.ui.theme.TextMuted
import com.devminton.club.ui.theme.Volt
import kotlin.math.roundToInt

@Composable
fun MembersScreen(
    data: ClubData,
    onPlayer: (String) -> Unit,
    onAdd: (name: String, nickname: String, style: String, racket: String) -> Unit,
    /** Null in release builds, which ship without demo data. */
    onResetSample: (() -> Unit)?,
    onClearAll: () -> Unit,
    onExport: () -> Unit,
    onImport: () -> Unit,
    accent: Accent,
    onAccent: (Accent) -> Unit,
    /** Profile pane shown beside the list on wide screens: (selected id, select another member). */
    detail: (@Composable (String, (String) -> Unit) -> Unit)? = null,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var adding by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var picking by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf<Pair<String, () -> Unit>?>(null) }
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
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Thành viên", style = DmType.headlineXl, color = OnSurface)
                            Text("${data.players.size} tay vợt trong CLB", style = DmType.bodyMd, color = TextMuted)
                        }
                        Box {
                            IconButton(onClick = { menu = true }) { Icon(Icons.Outlined.MoreVert, "Tùy chọn", tint = OnSurface) }
                            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                                DropdownMenuItem(text = { Text("Màu chủ đạo") }, onClick = { menu = false; picking = true })
                                DropdownMenuItem(
                                    text = { Text("Xuất dữ liệu ra file") },
                                    leadingIcon = { Icon(Icons.Outlined.FileUpload, null) },
                                    onClick = { menu = false; onExport() },
                                )
                                DropdownMenuItem(
                                    text = { Text("Nhập dữ liệu từ file") },
                                    leadingIcon = { Icon(Icons.Outlined.FileDownload, null) },
                                    onClick = { menu = false; onImport() },
                                )
                                if (onResetSample != null) DropdownMenuItem(text = { Text("Khôi phục dữ liệu mẫu") }, onClick = {
                                    menu = false; confirm = "Thay toàn bộ dữ liệu bằng dữ liệu mẫu?" to onResetSample
                                })
                                DropdownMenuItem(text = { Text("Xóa toàn bộ dữ liệu", color = CourtOrange) }, onClick = {
                                    menu = false; confirm = "Xóa tất cả thành viên và trận đấu? Không thể hoàn tác." to onClearAll
                                })
                            }
                        }
                    }
                }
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
            ExtendedFloatingActionButton(
                onClick = { adding = true },
                containerColor = Volt, contentColor = OnVolt,
                icon = { Icon(Icons.Outlined.PersonAdd, null) },
                text = { Text("Thêm thành viên", style = DmType.telemetry) },
                modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
            )
        }
        if (wide && detail != null) {
            VerticalDivider(color = Stroke)
            Box(Modifier.weight(0.62f).fillMaxHeight()) {
                if (current != null) detail(current) { selected = it }
            }
        }
    }

    if (picking) AccentDialog(accent, onPick = onAccent, onDismiss = { picking = false })
    if (adding) MemberDialog(null, onDismiss = { adding = false }, onSave = { a, b, c, d -> onAdd(a, b, c, d); adding = false })
    confirm?.let { (msg, action) ->
        AlertDialog(
            onDismissRequest = { confirm = null },
            text = { Text(msg) },
            confirmButton = { TextButton(onClick = { action(); confirm = null }) { Text("Đồng ý", color = CourtOrange) } },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text("Hủy") } },
            containerColor = SurfaceHigh,
        )
    }
}

/** Add form when [editing] is null, otherwise edits that member's details. */
@Composable
fun MemberDialog(editing: Player?, onDismiss: () -> Unit, onSave: (String, String, String, String) -> Unit) {
    var name by remember { mutableStateOf(editing?.name.orEmpty()) }
    var nick by remember { mutableStateOf(editing?.nickname.orEmpty()) }
    var style by remember { mutableStateOf(editing?.style.orEmpty()) }
    var racket by remember { mutableStateOf(editing?.racket.orEmpty()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (editing == null) "Thêm thành viên" else "Sửa thông tin", style = DmType.headlineSm) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    Triple("Họ và tên *", name) { v: String -> name = v },
                    Triple("Biệt danh", nick) { v: String -> nick = v },
                    Triple("Lối chơi", style) { v: String -> style = v },
                    Triple("Vợt", racket) { v: String -> racket = v },
                ).forEach { (label, value, set) ->
                    OutlinedTextField(value, set, label = { Text(label) }, singleLine = true, colors = fieldColors(), modifier = Modifier.fillMaxWidth())
                }
                if (editing == null) Text("Elo khởi điểm: ${Elo.START}", style = DmType.badge, color = TextMuted)
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(name, nick, style, racket) }, enabled = name.isNotBlank()) { Text("Lưu", color = if (name.isNotBlank()) Volt else TextMuted) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Hủy") } },
        containerColor = SurfaceHigh,
    )
}

private fun Color.hex() = "%06X".format(toArgb() and 0xFFFFFF)

@Composable
private fun AccentDialog(current: Accent, onPick: (Accent) -> Unit, onDismiss: () -> Unit) {
    var draft by remember { mutableStateOf(current.primary) }
    var hex by remember { mutableStateOf(draft.hex()) }
    fun set(c: Color) { draft = c; hex = c.hex() }
    val accent = Accent(draft)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Màu chủ đạo", style = DmType.headlineSm) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Accent.presets.forEach { (label, a) ->
                        val selected = a.primary.hex() == draft.hex()
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                Modifier.size(36.dp).clip(CircleShape).background(a.primary)
                                    .border(2.dp, if (selected) OnSurface else Color.Transparent, CircleShape)
                                    .clickable { set(a.primary) },
                                contentAlignment = Alignment.Center,
                            ) { if (selected) Icon(Icons.Outlined.Check, label, tint = a.onPrimary) }
                            Spacer(Modifier.height(4.dp))
                            Text(label, style = DmType.badge, color = if (selected) OnSurface else TextMuted)
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)).background(draft),
                        contentAlignment = Alignment.Center,
                    ) { Text("Aa", style = DmType.headlineSm, color = accent.onPrimary) }
                    Spacer(Modifier.width(12.dp))
                    OutlinedTextField(
                        value = hex,
                        onValueChange = { v ->
                            hex = v.removePrefix("#").uppercase().filter { it in "0123456789ABCDEF" }.take(6)
                            if (hex.length == 6) draft = Color(0xFF000000 or hex.toLong(16))
                        },
                        prefix = { Text("#") },
                        label = { Text("Mã màu") },
                        singleLine = true,
                        colors = fieldColors(),
                        modifier = Modifier.weight(1f),
                    )
                }
                listOf(
                    Triple("R", draft.red, Color(0xFFFF5252)),
                    Triple("G", draft.green, Color(0xFF4ADE80)),
                    Triple("B", draft.blue, Color(0xFF60A5FA)),
                ).forEachIndexed { i, (label, value, tint) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(label, style = DmType.telemetry, color = tint, modifier = Modifier.width(20.dp))
                        Slider(
                            value = value,
                            onValueChange = { v ->
                                set(when (i) {
                                    0 -> draft.copy(red = v)
                                    1 -> draft.copy(green = v)
                                    else -> draft.copy(blue = v)
                                })
                            },
                            colors = SliderDefaults.colors(thumbColor = tint, activeTrackColor = tint, inactiveTrackColor = Stroke),
                            modifier = Modifier.weight(1f),
                        )
                        Text("${(value * 255).roundToInt()}", style = DmType.badge, color = TextMuted, modifier = Modifier.width(28.dp))
                    }
                }
                if (accent.lowContrast) {
                    Text("Màu này khá nhạt, chữ và icon sẽ khó đọc trên nền trắng.", style = DmType.badge, color = CourtOrange)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onPick(accent); onDismiss() }) { Text("Áp dụng", color = Volt) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Hủy") } },
        containerColor = SurfaceHigh,
    )
}

@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = Volt, unfocusedBorderColor = Stroke, cursorColor = Volt, focusedLabelColor = Volt,
)
