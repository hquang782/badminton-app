package com.devminton.club.ui.members

import android.content.Intent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.devminton.club.data.cloud.ClubInfo
import com.devminton.club.data.cloud.JoinRequest
import com.devminton.club.ui.components.DmCard
import com.devminton.club.ui.components.PrimaryButton
import com.devminton.club.ui.theme.AccentWash
import com.devminton.club.ui.theme.DmType
import com.devminton.club.ui.theme.OnSurface
import com.devminton.club.ui.theme.TextMuted
import com.devminton.club.ui.theme.Volt

@Composable
fun InviteCard(club: ClubInfo) {
    val context = LocalContext.current
    DmCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Mã mời vào ${club.name}", style = DmType.bodySm, color = TextMuted)
                Text(club.code, style = DmType.headlineLg, color = Volt)
            }
            IconButton(onClick = {
                val send = Intent(Intent.ACTION_SEND).setType("text/plain")
                    .putExtra(Intent.EXTRA_TEXT, "Tham gia CLB ${club.name} trên Devminton bằng mã ${club.code}")
                context.startActivity(Intent.createChooser(send, null))
            }) { Icon(Icons.Outlined.Share, "Chia sẻ mã mời", tint = OnSurface) }
        }
    }
}

@Composable
fun RequestCard(request: JoinRequest, busy: Boolean, onAnswer: (approve: Boolean) -> Unit) {
    DmCard(Modifier.fillMaxWidth(), border = Volt.copy(alpha = 0.4f), background = AccentWash) {
        Text(request.profile.name, style = DmType.bodyLg, color = OnSurface)
        Text(
            listOf(request.profile.nickname, "muốn tham gia CLB").filter { it.isNotBlank() }.joinToString(" · "),
            style = DmType.bodySm, color = TextMuted,
        )
        Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            PrimaryButton("Duyệt", enabled = !busy) { onAnswer(true) }
            TextButton(onClick = { onAnswer(false) }, enabled = !busy) { Text("Từ chối", color = TextMuted) }
        }
    }
}
