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
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Flag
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.devminton.club.data.LiveMatch
import com.devminton.club.data.ClubData
import com.devminton.club.data.Elo
import com.devminton.club.data.MatchMode
import com.devminton.club.data.ScoreState
import com.devminton.club.data.isSweep
import com.devminton.club.ui.components.Avatar
import com.devminton.club.ui.components.MonoChip
import com.devminton.club.ui.components.isWide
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
import com.devminton.club.ui.theme.TextMuted
import com.devminton.club.ui.theme.Volt
import kotlinx.coroutines.delay

@Composable
fun LiveMatchScreen(
    data: ClubData,
    live: LiveMatch,
    onPoint: (Int) -> Unit,
    onUndo: () -> Unit,
    onToggleServe: () -> Unit,
    onSwapSides: () -> Unit,
    onSwapPartners: (Int) -> Unit,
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
    // Rallies outlast the screen timeout; once the match is over the phone may sleep again.
    val view = LocalView.current
    DisposableEffect(view, s.finished) {
        view.keepScreenOn = !s.finished
        onDispose { view.keepScreenOn = false }
    }

    // First entry is drawn on the far half of the court, second on the near half.
    val order = if (live.sidesSwapped) listOf(1, 0) else listOf(0, 1)
    val elapsed = formatElapsed(now - s.startedAt)
    val tools: @Composable RowScope.() -> Unit = {
        ToolButton(Icons.Outlined.SwapVert, "Đổi sân", Modifier.weight(1f), onSwapSides)
        ToolButton(Icons.Outlined.SwapHoriz, "Đổi giao", Modifier.weight(1f), onToggleServe, enabled = !s.finished)
        ToolButton(Icons.Outlined.Timer, "Hội ý 60s", Modifier.weight(1f), { timeout = 60 }, enabled = !s.finished)
    }
    val banners: @Composable () -> Unit = {
        if (s.atInterval) Banner(if (s.isDecider) "Nghỉ 60 giây · ĐỔI SÂN (hiệp quyết định)" else "Nghỉ giữa set 60 giây (${s.config.intervalAt} điểm)")
        if (timeout > 0) Banner("Hội ý: còn ${timeout}s", Cyan)
    }
    val court: @Composable (Modifier) -> Unit = { m ->
        Column(m, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            CourtBoard(data, s, order, onPoint, onSwapPartners, Modifier.weight(1f))
            if (!s.finished) Text(
                if (s.config.mode == MatchMode.DOUBLES) "Chạm nửa sân để +1 · Giữ để đổi vị trí đồng đội" else "Chạm nửa sân để +1",
                style = DmType.bodySm, color = TextMuted, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    Column(Modifier.fillMaxSize().background(Canvas)) {
        TopBar(s, onBack) { confirmCancel = true }
        if (isWide()) {
            // Courtside tablet: court on the left, controls on the right.
            Row(Modifier.weight(1f).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                court(Modifier.weight(1.2f).fillMaxHeight())
                Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatusStrip(s, elapsed)
                    banners()
                    Spacer(Modifier.weight(1f))
                    ScoreButtons(s, order, live.undoTeam != null, onPoint, onUndo, height = 96.dp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), content = tools)
                }
            }
        } else Column(
            Modifier.weight(1f).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            StatusStrip(s, elapsed)
            banners()
            court(Modifier.weight(1f))
            ScoreButtons(s, order, live.undoTeam != null, onPoint, onUndo)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), content = tools)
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
@ReadOnlyComposable
private fun teamColor(team: Int) = if (team == 0) Volt else Cyan

private fun teamName(team: Int) = if (team == 0) "A" else "B"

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

/** Set label, finished sets and match telemetry on one line. */
@Composable
private fun StatusStrip(s: ScoreState, elapsed: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        val label = when {
            s.finished -> "KẾT THÚC"
            s.isDecider -> "SET ${s.gameNumber} · QĐ · ${s.config.points}Đ"
            else -> "SET ${s.gameNumber} · ${s.config.points} ĐIỂM"
        }
        val decider = s.isDecider && !s.finished
        Row(
            Modifier.clip(RoundedCornerShape(8.dp))
                .background(if (decider) PeachContainer else SurfaceContainer)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (decider) Icon(Icons.Outlined.Flag, null, tint = CourtOrange, modifier = Modifier.size(14.dp))
            Text(label, style = DmType.badge, color = if (decider) CourtOrange else OnSurface)
        }
        s.completed.forEachIndexed { i, g ->
            Text(
                "S${i + 1} ${g.a}-${g.b}", style = DmType.badge, color = teamColor(g.winner),
                modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(SurfaceContainer).padding(horizontal = 6.dp, vertical = 6.dp),
            )
        }
        Spacer(Modifier.weight(1f))
        Column(horizontalAlignment = Alignment.End) {
            Text(elapsed, style = DmType.telemetry, color = OnSurface)
            Text("${s.rallies} rally · chuỗi ${s.bestRun}", style = DmType.badge, color = TextMuted, maxLines = 1)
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

/**
 * Top-down court: each half shows the team's score and both service courts with who stands
 * where, so the BWF serve/receive diagram is part of the scoreboard itself.
 */
@Composable
private fun CourtBoard(
    data: ClubData, s: ScoreState, order: List<Int>,
    onPoint: (Int) -> Unit, onSwapPartners: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    // Service court centres in root coordinates, for the serve arrow.
    val centers = remember { mutableStateMapOf<Pair<Int, Boolean>, Offset>() }
    var origin by remember { mutableStateOf(Offset.Zero) }
    val arrowColor = teamColor(s.servingTeam)
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier.fillMaxWidth().clip(shape).background(SurfaceLow).border(1.dp, Stroke, shape)
            .onGloballyPositioned { origin = it.positionInRoot() }
            .drawBehind {
                if (s.finished) return@drawBehind
                val from = centers[s.servingTeam to s.serveFromRight] ?: return@drawBehind
                val to = centers[1 - s.servingTeam to s.serveFromRight] ?: return@drawBehind
                drawLine(
                    arrowColor, from - origin, to - origin, strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 6.dp.toPx())),
                )
                drawCircle(arrowColor, 4.dp.toPx(), to - origin)
            }
            .padding(8.dp),
    ) {
        CourtHalf(data, s, order[0], far = true, onPoint, onSwapPartners, centers, Modifier.weight(1f))
        Net()
        CourtHalf(data, s, order[1], far = false, onPoint, onSwapPartners, centers, Modifier.weight(1f))
    }
}

@Composable
private fun Net() {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f).height(2.dp).background(OnSurface.copy(alpha = 0.55f)))
        Text("LƯỚI", style = DmType.badge, color = TextMuted, modifier = Modifier.padding(horizontal = 8.dp))
        Box(Modifier.weight(1f).height(2.dp).background(OnSurface.copy(alpha = 0.55f)))
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CourtHalf(
    data: ClubData, s: ScoreState, team: Int,
    /** Far half faces the viewer, so its right service court is on the screen's left. */
    far: Boolean,
    onPoint: (Int) -> Unit, onSwapPartners: (Int) -> Unit,
    centers: MutableMap<Pair<Int, Boolean>, Offset>,
    modifier: Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val color = teamColor(team)
    val doubles = s.config.mode == MatchMode.DOUBLES
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier.fillMaxWidth().clip(shape)
            .border(if (s.matchWinner == team) 2.dp else 1.dp, if (s.matchWinner == team) color else Stroke, shape)
            .combinedClickable(
                enabled = !s.finished,
                onClick = { haptic.performHapticFeedback(HapticFeedbackType.LongPress); onPoint(team) },
                onLongClick = if (doubles) ({
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress); onSwapPartners(team)
                }) else null,
            )
            .padding(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        // Score sits at the baseline end of the half, service courts next to the net.
        val courts: @Composable () -> Unit = {
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val sides = if (far) listOf(true, false) else listOf(false, true)
                sides.forEach { right -> ServiceCourt(data, s, team, right, centers, Modifier.weight(1f).fillMaxHeight()) }
            }
        }
        if (far) { ScoreHeader(data, s, team); courts() } else { courts(); ScoreHeader(data, s, team) }
    }
}

@Composable
private fun ScoreHeader(data: ClubData, s: ScoreState, team: Int) {
    val color = teamColor(team)
    // Once the match is over the big number shows games won instead of the reset rally score.
    val score = if (s.finished) s.gamesWon[team] else s.score(team)
    val size = if (isWide()) 88.sp else 56.sp
    Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("ĐỘI ${teamName(team)}", style = DmType.badge, color = color)
                when {
                    s.matchWinner == team -> MonoChip("Thắng trận", color = color, filled = true)
                    s.isGamePoint(team) -> MonoChip(
                        if (s.isMatchPoint(team)) "Match point" else "Game point", color = CourtOrange, filled = true,
                    )
                    s.servingTeam == team && !s.finished -> MonoChip("Giao cầu", color = color)
                }
            }
            Text(
                data.names(s.config.team(team)), style = DmType.bodyLg, fontWeight = FontWeight.SemiBold,
                color = OnSurface, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            if (s.finished) Text("SỐ SET THẮNG", style = DmType.badge, color = TextMuted)
        }
        AnimatedContent(
            targetState = score,
            transitionSpec = {
                (slideInVertically(tween(180)) { if (targetState > initialState) it else -it } + fadeIn(tween(180)))
                    .togetherWith(slideOutVertically(tween(180)) { if (targetState > initialState) -it else it } + fadeOut(tween(180)))
            },
            label = "score",
        ) { value ->
            Text("$value", style = DmType.scoreDisplay, color = color, fontSize = size, lineHeight = size, maxLines = 1, softWrap = false)
        }
    }
}

/** One service court; [right] is from the team's own point of view (even score serves from the right). */
@Composable
private fun ServiceCourt(
    data: ClubData, s: ScoreState, team: Int, right: Boolean,
    centers: MutableMap<Pair<Int, Boolean>, Offset>,
    modifier: Modifier,
) {
    val color = teamColor(team)
    val doubles = s.config.mode == MatchMode.DOUBLES
    val inPlay = !s.finished && right == s.serveFromRight
    val serving = inPlay && s.servingTeam == team
    val receiving = inPlay && s.servingTeam != team
    // In singles the lone player stands in the court the current score dictates.
    val occupied = doubles || right == s.serveFromRight
    val shape = RoundedCornerShape(8.dp)
    Column(
        modifier.clip(shape)
            .background(if (serving) color.copy(alpha = 0.12f) else Color.Transparent)
            .border(
                when { serving -> 2.dp; receiving -> 1.5.dp; else -> 1.dp },
                when { serving -> color; receiving -> color.copy(alpha = 0.6f); else -> Stroke },
                shape,
            )
            .padding(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            if (right) "PHẢI·CHẴN" else "TRÁI·LẺ", style = DmType.badge, letterSpacing = 0.sp,
            color = if (inPlay) color else TextMuted, maxLines = 1, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
        )
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            if (occupied) {
                val p = data.player(s.playerAt(team, right))
                Column(
                    Modifier.clip(RoundedCornerShape(10.dp)).background(Canvas)
                        .onGloballyPositioned { centers[team to right] = it.boundsInRoot().center }
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Avatar(p, size = 32.dp, ring = if (inPlay) color else null)
                    Text(
                        p?.shortName ?: "Đã xóa", style = DmType.bodySm, fontWeight = FontWeight.SemiBold, color = OnSurface,
                        maxLines = 2, textAlign = TextAlign.Center,
                    )
                }
            } else {
                Box(Modifier.onGloballyPositioned { centers[team to right] = it.boundsInRoot().center })
                Text("—", style = DmType.bodySm, color = TextMuted)
            }
        }
        when {
            serving -> MonoChip("Giao", color = color, filled = true)
            receiving -> MonoChip("Nhận", color = color)
        }
    }
}

@Composable
private fun ScoreButtons(
    s: ScoreState, order: List<Int>, canUndo: Boolean,
    onPoint: (Int) -> Unit, onUndo: () -> Unit,
    height: androidx.compose.ui.unit.Dp = 56.dp,
) {
    val haptic = LocalHapticFeedback.current
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        @Composable
        fun PointButton(team: Int) {
            val color = teamColor(team)
            val serving = s.servingTeam == team && !s.finished
            val shape = RoundedCornerShape(12.dp)
            Row(
                Modifier.weight(1f).height(height).clip(shape)
                    .background(if (serving) color else SurfaceHigh)
                    .border(1.dp, if (s.finished) Stroke else color, shape)
                    .clickable(enabled = !s.finished) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onPoint(team)
                    },
                horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
            ) {
                val fg = when { s.finished -> TextMuted; serving -> if (team == 0) OnVolt else Color.White; else -> color }
                Icon(Icons.Outlined.Add, null, tint = fg, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(4.dp))
                Text("ĐỘI ${teamName(team)}", style = DmType.headlineSm, fontWeight = FontWeight.Bold, color = fg)
            }
        }
        PointButton(order[0])
        Column(
            Modifier.width(64.dp).height(height).clip(RoundedCornerShape(12.dp))
                .background(SurfaceContainer).border(1.dp, Stroke, RoundedCornerShape(12.dp))
                .clickable(enabled = canUndo, onClick = onUndo),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
        ) {
            val c = if (canUndo) OnSurface else TextMuted.copy(alpha = 0.4f)
            Icon(Icons.AutoMirrored.Outlined.Undo, null, tint = c, modifier = Modifier.size(18.dp))
            Text("-1", style = DmType.badge, color = c)
        }
        PointButton(order[1])
    }
}

@Composable
private fun ToolButton(icon: ImageVector, text: String, modifier: Modifier, onClick: () -> Unit, enabled: Boolean = true) {
    Row(
        modifier.height(44.dp).clip(RoundedCornerShape(12.dp)).background(SurfaceContainer)
            .border(1.dp, Stroke, RoundedCornerShape(12.dp)).clickable(enabled = enabled, onClick = onClick),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
    ) {
        val c = if (enabled) OnSurface else TextMuted.copy(alpha = 0.4f)
        Icon(icon, null, tint = c, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(text.uppercase(), style = DmType.badge, color = c, maxLines = 1)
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
                    !s.finished -> if (s.config.bestOf == 1) "Thắng set để kết thúc" else "Thắng ${s.config.gamesToWin} set để kết thúc"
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
