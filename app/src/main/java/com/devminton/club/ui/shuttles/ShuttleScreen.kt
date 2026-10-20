package com.devminton.club.ui.shuttles

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.devminton.club.data.ClubData
import com.devminton.club.data.Period
import com.devminton.club.data.SHUTTLES_PER_TUBE
import com.devminton.club.data.ShuttleDayAt
import com.devminton.club.data.dayKey
import com.devminton.club.data.shuttleDays
import com.devminton.club.ui.components.Label
import com.devminton.club.ui.components.Segmented
import com.devminton.club.ui.components.StatTile
import com.devminton.club.ui.components.isWide
import com.devminton.club.ui.theme.DmType
import com.devminton.club.ui.theme.OnSurface
import com.devminton.club.ui.theme.Stroke
import com.devminton.club.ui.theme.SurfaceLow
import com.devminton.club.ui.theme.TextMuted
import com.devminton.club.ui.theme.Volt
import java.util.Calendar

/** One bar of the chart: a day (week/month view) or a calendar month (season view). */
private data class Bucket(val label: String, val title: String, val days: List<ShuttleDayAt>) {
    val total: Int get() = days.sumOf { it.usage.total }
    val matches: Int get() = days.sumOf { it.usage.matches }
}

/** Shuttle usage over a week, month or season: totals, a bar chart and the per-day list. */
@Composable
fun ShuttleScreen(data: ClubData, onBack: () -> Unit, onShuttles: (day: String, delta: Int) -> Unit) {
    var period by rememberSaveable { mutableStateOf(Period.WEEK) }
    val days = remember(data, period) { data.shuttleDays(period.startMillis()) }
    val buckets = remember(days, period) { bucketsOf(days, period) }
    // Days that used shuttles or had matches, so a forgotten count can still be filled in.
    val listed = remember(days) { days.filter { it.usage.total > 0 || it.usage.matches > 0 }.asReversed() }

    val summary: LazyListScope.() -> Unit = {
        item { Segmented(Period.entries, period, { it.label }, { period = it }, Modifier.fillMaxWidth()) }
        item { Summary(days) }
        item { UsageChart(buckets, if (period == Period.SEASON) "Số quả mỗi tháng" else "Số quả mỗi ngày") }
    }
    val dayList: LazyListScope.() -> Unit = {
        item { Label("Theo ngày", modifier = Modifier.padding(top = 8.dp)) }
        if (listed.isEmpty()) item {
            Text("Chưa có ngày nào ghi số cầu trong khoảng này.", style = DmType.bodyMd, color = TextMuted, modifier = Modifier.padding(vertical = 16.dp))
        }
        items(listed, key = { it.start }) { d -> DayRow(d) { onShuttles(dayKey(d.start), it) } }
    }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Quay lại", tint = OnSurface) }
            Column(Modifier.weight(1f)) {
                Text("Thống kê cầu", style = DmType.headlineSm, color = OnSurface)
                Text("Số quả cầu dùng mỗi buổi chơi", style = DmType.bodySm, color = TextMuted)
            }
        }
        val padding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp)
        val spacing = Arrangement.spacedBy(10.dp)
        if (isWide()) {
            Row(Modifier.weight(1f)) {
                LazyColumn(Modifier.weight(0.55f).fillMaxHeight(), contentPadding = padding, verticalArrangement = spacing, content = summary)
                VerticalDivider(color = Stroke)
                LazyColumn(Modifier.weight(0.45f).fillMaxHeight(), contentPadding = padding, verticalArrangement = spacing, content = dayList)
            }
        } else {
            LazyColumn(Modifier.weight(1f), contentPadding = padding, verticalArrangement = spacing) { summary(); dayList() }
        }
    }
}

@Composable
private fun Summary(days: List<ShuttleDayAt>) {
    val total = days.sumOf { it.usage.total }
    val playDays = days.count { it.usage.total > 0 }
    // Only days with a shuttle count, so days without one don't dilute the per-match average.
    val counted = days.filter { it.usage.total > 0 && it.usage.matches > 0 }
    val countedMatches = counted.sumOf { it.usage.matches }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatTile("Tổng", "$total quả", Modifier.weight(1f).fillMaxHeight(), sub = "≈ ${tubes(total.toFloat() / SHUTTLES_PER_TUBE)} ống")
            StatTile("Buổi chơi", "$playDays", Modifier.weight(1f).fillMaxHeight(), sub = "ngày có dùng cầu")
        }
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatTile("TB / buổi", if (playDays == 0) "—" else decimal(total.toFloat() / playDays), Modifier.weight(1f).fillMaxHeight(), sub = "quả")
            StatTile(
                "TB / trận", if (countedMatches == 0) "—" else decimal(counted.sumOf { it.usage.total }.toFloat() / countedMatches),
                Modifier.weight(1f).fillMaxHeight(), sub = "quả · $countedMatches trận",
            )
        }
    }
}

/** Single-series bars, one per bucket; tapping a bar shows its value above the plot. */
@Composable
private fun UsageChart(buckets: List<Bucket>, title: String) {
    var selected by remember(buckets) { mutableStateOf<Int?>(null) }
    val max = buckets.maxOfOrNull { it.total }?.coerceAtLeast(1) ?: 1
    val labelEvery = when { buckets.size <= 12 -> 1; else -> 7 }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(SurfaceLow)
            .border(1.dp, Stroke, RoundedCornerShape(16.dp)).padding(14.dp),
    ) {
        Text(title, style = DmType.bodyLg, fontWeight = FontWeight.Bold, color = OnSurface)
        val sel = selected?.let { buckets.getOrNull(it) }
        Text(
            if (sel == null) "Chạm vào cột để xem chi tiết"
            else "${sel.title}: ${sel.total} quả · ${sel.matches} trận",
            style = DmType.bodySm, color = if (sel == null) TextMuted else OnSurface,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(10.dp))
        Text("$max", style = DmType.badge, color = TextMuted)
        Box(Modifier.fillMaxWidth().height(1.dp).background(Stroke.copy(alpha = 0.6f)))
        Row(Modifier.fillMaxWidth().height(140.dp), horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.Bottom) {
            buckets.forEachIndexed { i, b ->
                // The hit target is the whole column, not just the bar, so short bars stay easy to tap.
                Box(
                    Modifier.weight(1f).fillMaxHeight().clickable { selected = if (selected == i) null else i },
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    val faded = selected != null && selected != i
                    Box(
                        Modifier.widthIn(max = 28.dp).fillMaxWidth()
                            .then(if (b.total == 0) Modifier.height(2.dp) else Modifier.fillMaxHeight(b.total.toFloat() / max))
                            .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                            .background(if (b.total == 0) Stroke else if (faded) Volt.copy(alpha = 0.3f) else Volt),
                    )
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(Stroke))
        Spacer(Modifier.height(4.dp))
        // Labels sit under their bar's center but may be wider than it (31 bars in the month view).
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val cell = maxWidth / buckets.size.coerceAtLeast(1)
            val shown = buckets.indices.filter { it % labelEvery == 0 }
                .let { if (buckets.lastIndex - (it.lastOrNull() ?: -labelEvery) >= labelEvery / 2 + 1) it + buckets.lastIndex else it }
            shown.forEach { i ->
                Text(
                    buckets[i].label, style = DmType.badge, color = TextMuted, maxLines = 1, softWrap = false,
                    modifier = Modifier.centeredAt(cell * i + cell / 2, maxWidth),
                )
            }
        }
    }
}

@Composable
private fun DayRow(day: ShuttleDayAt, onChange: (Int) -> Unit) {
    val u = day.usage
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(RoundedCornerShape(12.dp)).background(SurfaceLow)
            .border(1.dp, Stroke, RoundedCornerShape(12.dp)).padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.CalendarMonth, null, tint = TextMuted, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(dayTitle(day.start), style = DmType.bodyMd, fontWeight = FontWeight.SemiBold, color = OnSurface)
            Text("${u.matches} trận · ≈ ${tubes(u.tubes)} ống", style = DmType.bodySm, color = TextMuted)
        }
        IconButton(onClick = { onChange(-1) }, enabled = u.total > 0) { Icon(Icons.Outlined.Remove, "Bớt 1 quả") }
        Text("${u.total}", style = DmType.headlineSm, color = OnSurface, textAlign = TextAlign.Center, modifier = Modifier.width(36.dp))
        IconButton(onClick = { onChange(1) }) { Icon(Icons.Filled.Add, "Thêm 1 quả", tint = Volt) }
    }
}

/** Places the element centered on [x], kept inside [0, width]. */
private fun Modifier.centeredAt(x: Dp, width: Dp) = layout { measurable, constraints ->
    val p = measurable.measure(constraints.copy(minWidth = 0))
    layout(constraints.maxWidth, p.height) {
        p.place((x.roundToPx() - p.width / 2).coerceIn(0, (width.roundToPx() - p.width).coerceAtLeast(0)), 0)
    }
}

fun tubes(v: Float) = decimal(v)

private fun decimal(v: Float) = "%.1f".format(v).replace('.', ',')

private val weekdays = listOf("CN", "T2", "T3", "T4", "T5", "T6", "T7")

/** "T3, 20/10" */
private fun dayTitle(start: Long): String = Calendar.getInstance().run {
    timeInMillis = start
    "${weekdays[get(Calendar.DAY_OF_WEEK) - 1]}, %02d/%02d".format(get(Calendar.DAY_OF_MONTH), get(Calendar.MONTH) + 1)
}

private fun bucketsOf(days: List<ShuttleDayAt>, period: Period): List<Bucket> {
    val cal = Calendar.getInstance()
    if (period != Period.SEASON) return days.map { d ->
        cal.timeInMillis = d.start
        val label = if (period == Period.WEEK) weekdays[cal.get(Calendar.DAY_OF_WEEK) - 1] else "${cal.get(Calendar.DAY_OF_MONTH)}"
        Bucket(label, dayTitle(d.start), listOf(d))
    }
    return days.groupBy { cal.timeInMillis = it.start; cal.get(Calendar.MONTH) }
        .map { (month, ds) -> Bucket("T${month + 1}", "Tháng ${month + 1}", ds) }
}
