package com.devminton.club.ui.live

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.BoxWithConstraints
import com.devminton.club.ui.components.isWide
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.SportsScore
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.devminton.club.LiveUi
import com.devminton.club.data.ClubData
import com.devminton.club.data.Elo
import com.devminton.club.data.MatchMode
import com.devminton.club.data.ScoreState
import com.devminton.club.data.isSweep
import com.devminton.club.ui.components.Label
import com.devminton.club.ui.components.MonoChip
import com.devminton.club.ui.theme.Canvas
import com.devminton.club.ui.theme.CourtOrange
import com.devminton.club.ui.theme.Cyan
import com.devminton.club.ui.theme.DmType
import com.devminton.club.ui.theme.OnSurface
import com.devminton.club.ui.theme.OnVolt
import com.devminton.club.ui.theme.PeachContainer
import com.devminton.club.ui.theme.Stroke
import com.devminton.club.ui.theme.SurfaceContainer
import com.devminton.club.ui.theme.SurfaceHigh
import com.devminton.club.ui.theme.SurfaceLow
import com.devminton.club.ui.theme.SurfaceLowest
import com.devminton.club.ui.theme.TextMuted
import com.devminton.club.ui.theme.Volt
import kotlinx.coroutines.delay

@Composable
fun LiveMatchScreen(
    data: ClubData,
    live: LiveUi,
    onPoint: (Int) -> Unit,
    onUndo: () -> Unit,
    onToggleServe: () -> Unit,
    onSwapSides: () -> Unit,
    onCancel: () -> Unit,
    onFinish: () -> Unit,
    onBack: () -> Unit,
) {
    val s = live.state
    var confirmCancel by remember { mutableStateOf(false) }
    var timeout by remember { mutableIntStateOf(0) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { now = System.currentTimeMillis(); delay(1000) } }
    LaunchedEffect(timeout > 0) { while (timeout > 0) { delay(1000); timeout-- } }
    BackHandler(onBack = onBack)

    val order = if (live.sidesSwapped) listOf(1, 0) else listOf(0, 1)
    val tools: @Composable RowScope.() -> Unit = {
        ToolButton(Icons.Outlined.SwapVert, "Đổi sân", Modifier.weight(1f), onSwapSides)
        ToolButton(Icons.Outlined.SwapHoriz, "Đổi giao", Modifier.weight(1f), onToggleServe, enabled = !s.finished)
        ToolButton(Icons.Outlined.Timer, "Hội ý 60s", Modifier.weight(1f), { timeout = 60 }, enabled = !s.finished)
    }
    val infos: @Composable RowScope.() -> Unit = {
        InfoTile("Thời gian trận", formatElapsed(now - s.startedAt), OnSurface, Modifier.weight(1f))
        InfoTile("Chuỗi điểm dài nhất", "${s.bestRun} pts", Volt, Modifier.weight(1f))
        InfoTile("Tổng rally", "${s.rallies}", Cyan, Modifier.weight(1f))
    }

    Column(Modifier.fillMaxSize().background(Canvas)) {
        TopBar(s, onBack) { confirmCancel = true }
        if (isWide()) {
            // Courtside tablet: teams side by side, as they stand on court.
            Column(Modifier.weight(1f).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SetStrip(s)
                if (s.atInterval) Banner(if (s.isDecider) "Nghỉ 60 giây · ĐỔI SÂN (hiệp quyết định)" else "Nghỉ giữa hiệp 60 giây (11 điểm)")
                if (timeout > 0) Banner("Hội ý: còn ${timeout}s", Cyan)
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    order.forEach { team ->
                        TeamPanel(
                            data, s, team,
                            canUndo = live.undoTeam == team,
                            onPoint = { onPoint(team) }, onUndo = onUndo,
                            modifier = Modifier.weight(1f).fillMaxHeight(), large = true,
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (!s.finished) Box(Modifier.weight(1f)) { CourtDiagram(data, s) }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), content = infos)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), content = tools)
                    }
                }
            }
        } else Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SetStrip(s)
            if (s.atInterval) Banner(if (s.isDecider) "Nghỉ 60 giây · ĐỔI SÂN (hiệp quyết định)" else "Nghỉ giữa hiệp 60 giây (11 điểm)")
            if (timeout > 0) Banner("Hội ý: còn ${timeout}s", Cyan)
            order.forEach { team ->
                TeamPanel(
                    data, s, team,
                    canUndo = live.undoTeam == team,
                    onPoint = { onPoint(team) }, onUndo = onUndo,
                )
            }
            if (!s.finished) CourtDiagram(data, s)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), content = infos)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), content = tools)
            Spacer(Modifier.height(4.dp))
        }
        FinishBar(data, s, onFinish)
    }

    if (confirmCancel) {
        AlertDialog(
            onDismissRequest = { confirmCancel = false },
            title = { Text("Hủy trận đấu?") },
            text = { Text("Tỉ số hiện tại sẽ bị xóa và không được lưu.") },
            confirmButton = { TextButton(onClick = { confirmCancel = false; onCancel() }) { Text("Hủy trận", color = CourtOrange) } },
            dismissButton = { TextButton(onClick = { confirmCancel = false }) { Text("Tiếp tục đấu") } },
            containerColor = SurfaceHigh,
        )
    }
}

@Composable
private fun TopBar(s: ScoreState, onBack: () -> Unit, onCancel: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Quay lại", tint = OnSurface) }
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Ghi điểm trực tiếp", style = DmType.headlineSm, color = OnSurface, maxLines = 1)
                Spacer(Modifier.width(6.dp))
                Box(Modifier.size(8.dp).clip(CircleShape).background(if (s.finished) TextMuted else Volt))
            }
            Text(
                "SÂN %02d · %s · %s".format(s.config.court, s.config.kind.label, s.config.mode.code),
                style = DmType.badge, color = Cyan,
            )
        }
        OutlinedButton(
            onClick = onCancel,
            border = BorderStroke(1.dp, Stroke),
            shape = RoundedCornerShape(50),
            contentPadding = PaddingValues(horizontal = 12.dp),
        ) {
            Icon(Icons.Outlined.Close, null, tint = TextMuted, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("Hủy", style = DmType.telemetry, color = TextMuted)
        }
    }
}

@Composable
private fun SetStrip(s: ScoreState) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        val label = when {
            s.finished -> "KẾT THÚC"
            s.isDecider -> "SET ${s.gameNumber} · QUYẾT ĐỊNH"
            else -> "SET ${s.gameNumber}"
        }
        Row(
            Modifier.clip(RoundedCornerShape(8.dp))
                .background(if (s.isDecider && !s.finished) PeachContainer else SurfaceContainer)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (s.isDecider && !s.finished) Icon(Icons.Outlined.Flag, null, tint = CourtOrange, modifier = Modifier.size(14.dp))
            Text(label, style = DmType.badge, color = if (s.isDecider && !s.finished) CourtOrange else OnSurface)
        }
        Text("Set ${s.gamesWon[0]} - ${s.gamesWon[1]}", style = DmType.telemetry, color = TextMuted, modifier = Modifier.weight(1f))
        s.completed.forEachIndexed { i, g ->
            Column(
                Modifier.clip(RoundedCornerShape(6.dp)).background(SurfaceContainer).padding(horizontal = 8.dp, vertical = 4.dp),
            ) {
                Text("S${i + 1}", style = DmType.badge, color = TextMuted)
                Text("${g.a}-${g.b}", style = DmType.telemetry, color = if (g.winner == 0) Volt else Cyan)
            }
        }
    }
}

@Composable
private fun Banner(text: String, color: Color = CourtOrange) {
    Text(
        text, style = DmType.telemetry, color = Canvas, textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(color).padding(10.dp),
    )
}

@Composable
private fun TeamPanel(
    data: ClubData, s: ScoreState, team: Int,
    canUndo: Boolean, onPoint: () -> Unit, onUndo: () -> Unit,
    modifier: Modifier = Modifier,
    /** Fill the given height and enlarge the score (side-by-side tablet layout). */
    large: Boolean = false,
) {
    val haptic = LocalHapticFeedback.current
    val color = if (team == 0) Volt else Cyan
    val serving = s.servingTeam == team && !s.finished
    val winner = s.matchWinner == team
    val ids = s.config.team(team)
    // Once the match is over the big number shows games won instead of the reset rally score.
    val score = if (s.finished) s.gamesWon[team] else s.score(team)
    val shape = RoundedCornerShape(16.dp)
    val sideNote = if (s.finished) "SỐ SET THẮNG" else if (s.servingTeam == team) {
        if (s.serveFromRight) "GIAO Ô PHẢI" else "GIAO Ô TRÁI"
    } else "NHẬN CẦU"
    val keyPlayer = if (s.servingTeam == team) s.server else s.receiver

    Column(
        modifier.fillMaxWidth()
            .then(if (serving || winner) Modifier.shadow(16.dp, shape, ambientColor = color, spotColor = color) else Modifier)
            .clip(shape)
            .background(SurfaceLow)
            .then(if (serving) Modifier.background(Brush.verticalGradient(listOf(color.copy(alpha = 0.10f), Color.Transparent))) else Modifier)
            .border(if (serving || winner) 2.dp else 1.dp, if (serving || winner) color else Stroke, shape)
            .clickable(enabled = !s.finished) {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onPoint()
            }
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Label("Đội ${if (team == 0) "A" else "B"} · $sideNote", color = color, modifier = Modifier.weight(1f))
            when {
                winner -> MonoChip("Thắng trận", color = color, filled = true)
                serving -> MonoChip("Đang giao cầu", color = color)
                !s.finished -> MonoChip("Đang nhận", color = TextMuted)
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(data.names(ids), style = DmType.headlineSm, color = OnSurface, maxLines = 1)
        if (!s.finished) {
            val p = data.player(keyPlayer)
            Text(
                "${if (s.servingTeam == team) "Người giao" else "Người nhận"}: ${p?.shortName} · Elo ${p?.rating(s.config.mode)}",
                style = DmType.telemetry, color = TextMuted,
            )
        }
        BoxWithConstraints(Modifier.fillMaxWidth().then(if (large) Modifier.weight(1f) else Modifier), contentAlignment = Alignment.Center) {
            // In the side-by-side layout the digits fill the panel's free height, whatever the tablet.
            val size = if (large) with(LocalDensity.current) { (maxHeight * 0.8f).coerceIn(88.dp, 200.dp).toSp() } else 88.sp
            AnimatedContent(
                targetState = score,
                transitionSpec = {
                    (slideInVertically(tween(180)) { if (targetState > initialState) it else -it } + fadeIn(tween(180)))
                        .togetherWith(slideOutVertically(tween(180)) { if (targetState > initialState) -it else it } + fadeOut(tween(180)))
                },
                label = "score",
            ) { value ->
                Text("$value", style = DmType.scoreDisplay, color = color, fontSize = size, lineHeight = size * 1.05f)
            }
            if (s.isGamePoint(team)) {
                MonoChip(
                    if (s.isMatchPoint(team)) "Match point" else "Game point", color = CourtOrange, filled = true,
                    modifier = Modifier.align(Alignment.TopEnd),
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                Modifier.weight(2.5f).height(56.dp).clip(RoundedCornerShape(12.dp))
                    .background(if (serving) color else SurfaceHigh)
                    .border(1.dp, if (serving) color else Stroke, RoundedCornerShape(12.dp))
                    .clickable(enabled = !s.finished) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onPoint()
                    },
                horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
            ) {
                val fg = if (serving) OnVolt else color
                Icon(Icons.Outlined.Add, null, tint = if (s.finished) TextMuted else fg)
                Spacer(Modifier.width(6.dp))
                Text("+1 ĐIỂM", style = DmType.headlineSm, fontWeight = FontWeight.Bold, color = if (s.finished) TextMuted else fg)
            }
            Column(
                Modifier.weight(1f).height(56.dp).clip(RoundedCornerShape(12.dp))
                    .background(SurfaceContainer).border(1.dp, Stroke, RoundedCornerShape(12.dp))
                    .clickable(enabled = canUndo, onClick = onUndo),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
            ) {
                val c = if (canUndo) OnSurface else TextMuted.copy(alpha = 0.4f)
                Icon(Icons.AutoMirrored.Outlined.Undo, null, tint = c, modifier = Modifier.size(18.dp))
                Text("-1 ĐIỂM", style = DmType.badge, color = c)
            }
        }
    }
}

/** Service court schematic for the serving side, per BWF parity rule. */
@Composable
private fun CourtDiagram(data: ClubData, s: ScoreState) {
    val color = if (s.servingTeam == 0) Volt else Cyan
    val doubles = s.config.mode == MatchMode.DOUBLES
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(SurfaceLow)
            .border(1.dp, Stroke, RoundedCornerShape(16.dp)).padding(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.GridView, null, tint = Volt, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Label("Sơ đồ giao / nhận (BWF)", color = OnSurface, modifier = Modifier.weight(1f))
            val sc = s.score(s.servingTeam)
            Text("$sc = ${if (sc % 2 == 0) "CHẴN (Phải)" else "LẺ (Trái)"}", style = DmType.telemetry, color = color)
        }
        Spacer(Modifier.height(10.dp))
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(SurfaceLowest)
                .border(1.dp, Stroke, RoundedCornerShape(12.dp)).padding(10.dp),
        ) {
            Text("- - - LƯỚI THI ĐẤU (NET) - - -", style = DmType.badge, color = TextMuted, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                // Viewed from behind the serving team: left court on the left.
                listOf(false, true).forEach { right ->
                    val id = s.playerAt(s.servingTeam, right)
                    val isServer = right == s.serveFromRight
                    val occupied = doubles || isServer
                    Column(
                        Modifier.weight(1f).clip(RoundedCornerShape(8.dp))
                            .background(if (isServer) color.copy(alpha = 0.15f) else SurfaceLow)
                            .border(if (isServer) 2.dp else 1.dp, if (isServer) color else Stroke, RoundedCornerShape(8.dp))
                            .padding(10.dp),
                    ) {
                        Label(if (right) "Ô phải (chẵn)" else "Ô trái (lẻ)", color = if (isServer) color else TextMuted)
                        Spacer(Modifier.height(10.dp))
                        Text(if (occupied) data.player(id)?.shortName ?: "" else "—", style = DmType.bodyLg, color = OnSurface, fontWeight = FontWeight.SemiBold)
                        Text(if (isServer) "Bên giao cầu" else if (occupied) "Đồng đội" else "", style = DmType.bodySm, color = if (isServer) color else TextMuted)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "Đối thủ: ${data.player(s.receiver)?.shortName} đứng ${if (s.serveFromRight) "ô phải" else "ô trái"} để nhận cầu",
                style = DmType.bodySm, color = TextMuted,
            )
        }
    }
}

@Composable
private fun InfoTile(label: String, value: String, color: Color, modifier: Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(12.dp)).background(SurfaceLow).border(1.dp, Stroke, RoundedCornerShape(12.dp)).padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(label.uppercase(), style = DmType.badge, color = TextMuted, textAlign = TextAlign.Center, minLines = 2)
        Text(value, style = DmType.headlineSm, color = color)
    }
}

@Composable
private fun ToolButton(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String, modifier: Modifier, onClick: () -> Unit, enabled: Boolean = true) {
    Row(
        modifier.height(52.dp).clip(RoundedCornerShape(12.dp)).background(SurfaceContainer)
            .border(1.dp, Stroke, RoundedCornerShape(12.dp)).clickable(enabled = enabled, onClick = onClick),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
    ) {
        val c = if (enabled) OnSurface else TextMuted.copy(alpha = 0.4f)
        Icon(icon, null, tint = c, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(text.uppercase(), style = DmType.badge, color = c)
    }
}

@Composable
private fun FinishBar(data: ClubData, s: ScoreState, onFinish: () -> Unit) {
    Column(Modifier.fillMaxWidth().background(Canvas).navigationBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp)) {
        if (s.finished && s.config.kind.rated) {
            val aWon = s.matchWinner == 0
            val delta = Elo.delta(
                s.config.teamA.map { data.player(it)!!.elo }, s.config.teamB.map { data.player(it)!!.elo },
                aWon, s.completed.isSweep,
            )
            Text(
                "Elo dự kiến: Đội A ${if (delta >= 0) "+" else ""}$delta · Đội B ${if (-delta >= 0) "+" else ""}${-delta}",
                style = DmType.telemetry, color = TextMuted, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
            )
        }
        Row(
            Modifier.fillMaxWidth().height(56.dp).clip(RoundedCornerShape(16.dp))
                .background(if (s.finished) Volt else SurfaceContainer)
                .clickable(enabled = s.finished, onClick = onFinish),
            horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Outlined.SportsScore, null, tint = if (s.finished) OnVolt else TextMuted)
            Spacer(Modifier.width(8.dp))
            Text(
                when {
                    !s.finished -> "Thắng 2 set để kết thúc"
                    s.config.kind.rated -> "KẾT THÚC & LƯU ELO"
                    else -> "KẾT THÚC & LƯU KẾT QUẢ"
                },
                style = DmType.headlineSm, color = if (s.finished) OnVolt else TextMuted,
            )
        }
    }
}

private fun formatElapsed(ms: Long): String {
    val sec = (ms / 1000).coerceAtLeast(0)
    return "%02d:%02d".format(sec / 60, sec % 60)
}
