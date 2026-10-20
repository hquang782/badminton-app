package com.devminton.club.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.devminton.club.data.Elo
import com.devminton.club.data.Player
import com.devminton.club.data.Tier
import com.devminton.club.ui.theme.Accent
import com.devminton.club.ui.theme.CourtOrange
import com.devminton.club.ui.theme.Cyan
import com.devminton.club.ui.theme.DmType
import com.devminton.club.ui.theme.Loss
import com.devminton.club.ui.theme.OnSurface
import com.devminton.club.ui.theme.Peach
import com.devminton.club.ui.theme.SpaceGrotesk
import com.devminton.club.ui.theme.Stroke
import com.devminton.club.ui.theme.SurfaceContainer
import com.devminton.club.ui.theme.SurfaceHigh
import com.devminton.club.ui.theme.SurfaceLow
import com.devminton.club.ui.theme.TextMuted
import com.devminton.club.ui.theme.Volt
import com.devminton.club.ui.theme.Win
import java.util.concurrent.TimeUnit

/** Layer-1 card: surface with a razor-thin stroke and optional left accent bar. */
@Composable
fun DmCard(
    modifier: Modifier = Modifier,
    accent: Color? = null,
    border: Color = Stroke,
    background: Color = SurfaceLow,
    onClick: (() -> Unit)? = null,
    contentPadding: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier
            .clip(shape)
            .background(background)
            .drawBehind { if (accent != null) drawRect(accent, size = Size(4.dp.toPx(), size.height)) }
            .border(1.dp, border, shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(start = contentPadding + if (accent != null) 4.dp else 0.dp, end = contentPadding, top = contentPadding, bottom = contentPadding),
        content = content,
    )
}

/** Monospaced pill used for telemetry tags (court ids, match kinds, tiers). */
@Composable
fun MonoChip(text: String, color: Color = Volt, filled: Boolean = false, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(),
        style = DmType.badge,
        color = if (filled) (if (color.luminance() > 0.5f) OnSurface else Color.White) else color,
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(if (filled) color else color.copy(alpha = 0.12f))
            .border(1.dp, color.copy(alpha = 0.45f), RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp),
    )
}

@Composable
fun Label(text: String, color: Color = TextMuted, modifier: Modifier = Modifier) {
    Text(text.uppercase(), style = DmType.telemetry, color = color, modifier = modifier)
}

@Composable
fun SectionHeader(icon: ImageVector, title: String, trailing: @Composable RowScope.() -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().padding(top = 24.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = Volt, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(10.dp))
        Text(title, style = DmType.headlineSm, color = OnSurface, modifier = Modifier.weight(1f))
        trailing()
    }
}

@Composable
@ReadOnlyComposable
fun tierColor(tier: Tier): Color = when (tier) {
    Tier.DIAMOND -> Volt
    Tier.PLATINUM -> Cyan
    Tier.GOLD -> Color(0xFFCA8A04)
    Tier.SILVER -> Color(0xFF64748B)
    Tier.BRONZE -> Peach
}

private val avatarPalette = listOf(Accent.RED.primary, Cyan, Peach, Color(0xFFA855F7), Color(0xFF10B981), Color(0xFFEAB308))

fun initials(name: String) = name.trim().split(" ").filter { it.isNotEmpty() }.takeLast(2)
    .joinToString("") { it.first().uppercase() }

/** Initials avatar with a ring tinted by the player's tier. */
@Composable
fun Avatar(player: Player?, size: Dp = 44.dp, ring: Color? = null) {
    val name = player?.name ?: "?"
    val base = avatarPalette[(name.hashCode() and 0x7fffffff) % avatarPalette.size]
    val ringColor = ring ?: player?.let { tierColor(Elo.tier(it.elo)) } ?: Stroke
    Box(
        Modifier
            .size(size)
            .border(2.dp, ringColor, CircleShape)
            .padding(3.dp)
            .clip(CircleShape)
            .background(Brush.linearGradient(listOf(base.copy(alpha = 0.35f), SurfaceHigh))),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            initials(name),
            fontFamily = SpaceGrotesk,
            fontWeight = FontWeight.Bold,
            fontSize = (size.value * 0.36f).sp,
            color = OnSurface,
        )
    }
}

@Composable
fun EloDelta(delta: Int, style: TextStyle = DmType.telemetry, showIcon: Boolean = false) {
    val color = when {
        delta > 0 -> Win
        delta < 0 -> Loss
        else -> TextMuted
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (showIcon && delta != 0) {
            Icon(
                if (delta > 0) Icons.AutoMirrored.Filled.TrendingUp else Icons.AutoMirrored.Filled.TrendingDown,
                null, tint = color, modifier = Modifier.size(14.dp),
            )
            Spacer(Modifier.width(2.dp))
        }
        Text(if (delta > 0) "+$delta" else if (delta == 0) "±0" else "$delta", style = style, color = color)
    }
}

/** Segmented control matching the Stitch tab bars. */
@Composable
fun <T> Segmented(options: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier
            .clip(RoundedCornerShape(12.dp))
            .background(SurfaceLow)
            .border(1.dp, Stroke, RoundedCornerShape(12.dp))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        options.forEach { opt ->
            val active = opt == selected
            Box(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (active) Volt else Color.Transparent)
                    .clickable { onSelect(opt) }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label(opt), style = DmType.telemetry,
                    color = if (active) com.devminton.club.ui.theme.OnVolt else TextMuted,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
fun StatTile(label: String, value: String, modifier: Modifier = Modifier, valueColor: Color = OnSurface, sub: String? = null) {
    Surface(
        modifier = modifier,
        color = SurfaceContainer,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, Stroke),
    ) {
        Column(Modifier.padding(12.dp)) {
            Label(label)
            Spacer(Modifier.height(6.dp))
            Text(value, style = DmType.headlineSm, color = valueColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (sub != null) Text(sub, style = DmType.bodySm, color = TextMuted)
        }
    }
}

/** W/L squares for recent form, most recent last. */
@Composable
fun FormStrip(form: List<Boolean>, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        form.forEach { won ->
            Box(
                Modifier.size(22.dp).clip(RoundedCornerShape(4.dp))
                    .background(if (won) Win else Loss.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center,
            ) {
                Text(if (won) "W" else "L", style = DmType.badge, color = if (won) Color.White else Loss)
            }
        }
    }
}

/** Minimal Elo line chart. */
@Composable
fun Sparkline(points: List<Int>, modifier: Modifier = Modifier, color: Color = Volt) {
    Canvas(modifier) {
        if (points.size < 2) return@Canvas
        val min = points.min().toFloat(); val max = points.max().toFloat()
        val range = (max - min).coerceAtLeast(1f)
        val stepX = size.width / (points.size - 1)
        val pad = 6.dp.toPx()
        fun y(v: Int) = pad + (size.height - 2 * pad) * (1f - (v - min) / range)
        val line = Path().apply {
            points.forEachIndexed { i, v -> if (i == 0) moveTo(0f, y(v)) else lineTo(i * stepX, y(v)) }
        }
        val fill = Path().apply {
            addPath(line); lineTo(size.width, size.height); lineTo(0f, size.height); close()
        }
        drawPath(fill, Brush.verticalGradient(listOf(color.copy(alpha = 0.25f), Color.Transparent)))
        drawPath(line, color, style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round))
        drawCircle(color, 4.dp.toPx(), Offset(size.width, y(points.last())))
    }
}

fun relativeTime(time: Long, now: Long = System.currentTimeMillis()): String {
    val diff = now - time
    val min = TimeUnit.MILLISECONDS.toMinutes(diff)
    return when {
        min < 1 -> "vừa xong"
        min < 60 -> "$min phút trước"
        min < 24 * 60 -> "${min / 60} giờ trước"
        else -> "${min / (24 * 60)} ngày trước"
    }
}

fun percent(v: Float) = "%.1f%%".format(v * 100)
