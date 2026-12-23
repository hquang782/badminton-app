package com.devminton.club.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import com.devminton.club.ui.theme.Accent
import com.devminton.club.ui.theme.CourtOrange
import com.devminton.club.ui.theme.DmType
import com.devminton.club.ui.theme.OnSurface
import com.devminton.club.ui.theme.Stroke
import com.devminton.club.ui.theme.SurfaceHigh
import com.devminton.club.ui.theme.TextMuted
import com.devminton.club.ui.theme.Volt
import kotlin.math.roundToInt

private fun Color.hex() = "%06X".format(toArgb() and 0xFFFFFF)

@Composable
fun AccentDialog(current: Accent, onPick: (Accent) -> Unit, onDismiss: () -> Unit) {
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
