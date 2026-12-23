package com.devminton.club.ui.account

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.GroupAdd
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.devminton.club.AccountViewModel
import com.devminton.club.data.Player
import com.devminton.club.data.cloud.ClubInfo
import com.devminton.club.data.cloud.UserProfile
import com.devminton.club.ui.components.AccentDialog
import com.devminton.club.ui.components.Avatar
import com.devminton.club.ui.components.DmCard
import com.devminton.club.ui.components.MonoChip
import com.devminton.club.ui.components.ProfileDialog
import com.devminton.club.ui.components.SectionHeader
import com.devminton.club.ui.onboarding.ClubActions
import com.devminton.club.ui.theme.Accent
import com.devminton.club.ui.theme.AccentWash
import com.devminton.club.ui.theme.DmType
import com.devminton.club.ui.theme.Loss
import com.devminton.club.ui.theme.OnSurface
import com.devminton.club.ui.theme.Stroke
import com.devminton.club.ui.theme.SurfaceHigh
import com.devminton.club.ui.theme.SurfaceLow
import com.devminton.club.ui.theme.TextMuted
import com.devminton.club.ui.theme.Volt
import kotlinx.coroutines.launch

private class Confirm(val title: String, val text: String, val action: String, val run: () -> Unit)

/** My own account: profile, clubs, and settings of this phone. */
@Composable
fun AccountScreen(
    vm: AccountViewModel,
    /** The club that is open and me in it. */
    current: ClubInfo,
    me: Player?,
    matchInProgress: Boolean,
    accent: Accent,
    onAccent: (Accent) -> Unit,
    onBack: () -> Unit,
) {
    val profile by vm.profile.collectAsStateWithLifecycle()
    val clubs by vm.clubs.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val uid by vm.uid.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var editing by remember { mutableStateOf(false) }
    var picking by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf<Confirm?>(null) }
    fun toast(msg: String) = Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
    /** Runs [action] unless a match is being scored, which switching away would throw out. */
    fun whenIdle(action: () -> Unit) = if (matchInProgress) toast("Hãy kết thúc hoặc hủy trận đang đấu trước") else action()

    val oldDataExporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch {
            runCatching { vm.exportOldData(uri) }.onSuccess { toast("Đã xuất dữ liệu cũ") }.onFailure { toast("Không xuất được file: ${it.message}") }
        }
    }

    Column(
        Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Quay lại", tint = OnSurface) }
            Text("Tài khoản", style = DmType.headlineSm, color = OnSurface)
        }
        DmCard(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Avatar(me, size = 56.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(profile?.name.orEmpty(), style = DmType.bodyLg, color = OnSurface)
                    listOf(profile?.nickname, profile?.style, profile?.racket).filterNot { it.isNullOrBlank() }.forEach {
                        Text(it!!, style = DmType.bodySm, color = TextMuted)
                    }
                }
                IconButton(onClick = { editing = true }) { Icon(Icons.Outlined.Edit, "Sửa thông tin", tint = OnSurface) }
            }
        }

        SectionHeader(Icons.Outlined.Groups, "CLB của tôi")
        clubs.sortedBy { it.name }.forEach { club ->
            val isOpen = club.id == current.id
            DmCard(
                Modifier.fillMaxWidth(),
                border = if (isOpen) Volt.copy(alpha = 0.5f) else Stroke,
                background = if (isOpen) AccentWash else SurfaceLow,
                onClick = if (isOpen) null else ({ whenIdle { vm.selectClub(club.id) } }),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(club.name, style = DmType.bodyLg, color = OnSurface)
                        Text(if (isOpen) "Đang mở · ${club.memberIds.size} thành viên" else "Chạm để chuyển sang", style = DmType.bodySm, color = TextMuted)
                    }
                    if (club.ownerId == uid) MonoChip("Chủ CLB")
                    else if (isOpen) TextButton(enabled = !busy, onClick = {
                        whenIdle {
                            confirm = Confirm(
                                "Rời ${club.name}?",
                                "Trận cũ vẫn được giữ, nhưng nếu vào lại thì Elo bắt đầu từ 1500.", "Rời CLB",
                            ) { vm.leaveClub(club) }
                        }
                    }) { Text("Rời CLB", color = Loss) }
                }
            }
        }

        SectionHeader(Icons.Outlined.GroupAdd, "Thêm CLB khác")
        ClubActions(vm, ::whenIdle)

        Spacer(Modifier.height(8.dp))
        TextButton(onClick = { picking = true }) { Text("Màu chủ đạo", color = OnSurface) }
        if (vm.hasOldData) TextButton(onClick = { oldDataExporter.launch("devminton-du-lieu-cu.json") }) { Text("Xuất dữ liệu cũ trên máy này", color = OnSurface) }
        TextButton(enabled = !busy, onClick = {
            whenIdle {
                vm.signOut(force = false) {
                    confirm = Confirm(
                        "Còn dữ liệu chưa đồng bộ",
                        "Trận hoặc số cầu vừa lưu chưa lên máy chủ. Nếu đăng xuất, chúng chỉ được gửi khi bạn đăng nhập lại trên máy này.",
                        "Vẫn đăng xuất",
                    ) { vm.signOut(force = true) {} }
                }
            }
        }) { Text("Đăng xuất", color = Loss) }
    }

    if (editing) ProfileDialog(profile ?: UserProfile(""), onDismiss = { editing = false }, onSave = { vm.saveProfile(it); editing = false })
    if (picking) AccentDialog(accent, onPick = onAccent, onDismiss = { picking = false })
    confirm?.let { c ->
        AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text(c.title, style = DmType.headlineSm) },
            text = { Text(c.text) },
            confirmButton = { TextButton(onClick = { confirm = null; c.run() }) { Text(c.action, color = Loss) } },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text("Hủy") } },
            containerColor = SurfaceHigh,
        )
    }
}
