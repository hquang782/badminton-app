package com.devminton.club.ui.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.devminton.club.AccountViewModel
import com.devminton.club.data.cloud.MAX_TEXT
import com.devminton.club.data.cloud.UserProfile
import com.devminton.club.data.cloud.cleanText
import com.devminton.club.ui.components.DmCard
import com.devminton.club.ui.components.PrimaryButton
import com.devminton.club.ui.components.ProfileForm
import com.devminton.club.ui.components.fieldColors
import com.devminton.club.ui.theme.DmType
import com.devminton.club.ui.theme.OnSurface
import com.devminton.club.ui.theme.SurfaceHigh
import com.devminton.club.ui.theme.TextMuted
import com.devminton.club.ui.theme.Volt

/** First sign-in: who am I on the leaderboard? */
@Composable
fun ProfileSetupScreen(vm: AccountViewModel) {
    Page("Hồ sơ của bạn", "Thông tin này hiện trong mọi CLB bạn tham gia", vm) {
        ProfileForm(UserProfile(cleanText(vm.googleName))) { profile ->
            Spacer(Modifier.height(8.dp))
            PrimaryButton("Tiếp tục", enabled = profile != null, Modifier.fillMaxWidth()) { profile?.let(vm::saveProfile) }
        }
    }
}

/** Signed in without a club. */
@Composable
fun ClubGateScreen(vm: AccountViewModel) {
    val profile by vm.profile.collectAsStateWithLifecycle()
    Page("Chào ${profile?.name.orEmpty()}", "Tạo CLB của bạn hoặc tham gia CLB có sẵn", vm) { ClubActions(vm) }
}

@Composable
private fun Page(title: String, subtitle: String, vm: AccountViewModel, content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(title, style = DmType.headlineXl, color = OnSurface)
        Text(subtitle, style = DmType.bodyMd, color = TextMuted)
        content()
        TextButton(onClick = { vm.signOut(force = true) {} }) { Text("Đăng xuất", color = TextMuted) }
    }
}

/** Create a club, join one by code, and the requests still waiting for an answer. */
@Composable
fun ClubActions(vm: AccountViewModel, guard: (() -> Unit) -> Unit = { it() }) {
    val busy by vm.busy.collectAsStateWithLifecycle()
    val found by vm.found.collectAsStateWithLifecycle()
    val profile by vm.profile.collectAsStateWithLifecycle()
    var name by rememberSaveable { mutableStateOf("") }
    var code by rememberSaveable { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        profile?.pending.orEmpty().forEach { (id, club) ->
            DmCard(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(club, style = DmType.bodyLg, color = OnSurface)
                        Text("Đang chờ chủ CLB duyệt", style = DmType.bodySm, color = TextMuted)
                    }
                    TextButton(onClick = { vm.cancelRequest(id) }, enabled = !busy) { Text("Hủy", color = Volt) }
                }
            }
        }
        DmCard(Modifier.fillMaxWidth()) {
            Text("Tham gia CLB", style = DmType.headlineSm, color = OnSurface)
            Text("Nhập mã mời do thành viên CLB gửi cho bạn", style = DmType.bodySm, color = TextMuted)
            OutlinedTextField(
                code, { code = it.take(12) }, label = { Text("Mã mời") }, singleLine = true, colors = fieldColors(),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            )
            PrimaryButton("Tìm CLB", enabled = !busy && code.isNotBlank(), Modifier.fillMaxWidth()) { vm.findClub(code) }
        }
        DmCard(Modifier.fillMaxWidth()) {
            Text("Tạo CLB mới", style = DmType.headlineSm, color = OnSurface)
            Text("Bạn sẽ là chủ CLB và là người duyệt thành viên", style = DmType.bodySm, color = TextMuted)
            OutlinedTextField(
                name, { name = it.take(MAX_TEXT) }, label = { Text("Tên CLB") }, singleLine = true, colors = fieldColors(),
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            )
            PrimaryButton("Tạo CLB", enabled = !busy && name.isNotBlank(), Modifier.fillMaxWidth()) { guard { vm.createClub(name) } }
        }
    }

    found?.let { (_, club) ->
        AlertDialog(
            onDismissRequest = vm::forgetFound,
            title = { Text(club, style = DmType.headlineSm) },
            text = { Text("Gửi yêu cầu tham gia? Bạn sẽ vào CLB khi chủ CLB duyệt.") },
            confirmButton = { TextButton(onClick = { vm.requestJoin(); code = "" }, enabled = !busy) { Text("Gửi yêu cầu", color = Volt) } },
            dismissButton = { TextButton(onClick = vm::forgetFound) { Text("Hủy") } },
            containerColor = SurfaceHigh,
        )
    }
}
