package com.devminton.club.ui.members

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.devminton.club.LiveUi
import com.devminton.club.MainViewModel
import com.devminton.club.data.BackupFile
import com.devminton.club.data.ClubData
import com.devminton.club.data.dayKey
import com.devminton.club.ui.theme.CourtOrange
import com.devminton.club.ui.theme.DmType
import com.devminton.club.ui.theme.OnSurface
import com.devminton.club.ui.theme.SurfaceHigh
import com.devminton.club.ui.theme.TextMuted
import kotlinx.coroutines.launch

/** "12 thành viên, 89 trận (kèm Elo), số cầu 5 ngày": everything a backup carries. */
private fun ClubData.summary() = "${players.size} thành viên, ${matches.size} trận (kèm Elo), số cầu ${shuttlesByDay.size} ngày"

class BackupActions(val export: () -> Unit, val import: () -> Unit)

/**
 * Export/import of the whole club as a JSON file through the system file picker, so another
 * phone can take over the data (there is no server). Import asks for confirmation first.
 */
@Composable
fun backupActions(vm: MainViewModel, data: ClubData, live: LiveUi?): BackupActions {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pending by remember { mutableStateOf<BackupFile?>(null) }
    fun toast(msg: String) = Toast.makeText(context, msg, Toast.LENGTH_LONG).show()

    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch {
            runCatching { vm.exportTo(uri) }
                .onSuccess { toast("Đã xuất ${data.summary()}") }
                .onFailure { toast("Không xuất được file: ${it.message}") }
        }
    }
    // Any type: chat apps often save .json files without a JSON mime type.
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            runCatching { vm.readBackup(uri) }
                .onSuccess { pending = it }
                .onFailure { toast((it as? IllegalArgumentException)?.message ?: "Không đọc được file") }
        }
    }

    pending?.let { file ->
        AlertDialog(
            onDismissRequest = { pending = null },
            containerColor = SurfaceHigh,
            title = { Text("Nhập dữ liệu từ file?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "File có ${file.data.summary()}" +
                            if (file.exportedAt > 0) ", xuất lúc %1\$tH:%1\$tM %1\$td/%1\$tm/%1\$tY.".format(file.exportedAt) else ".",
                        style = DmType.bodyMd, fontWeight = FontWeight.SemiBold, color = OnSurface,
                    )
                    Text(
                        "Toàn bộ dữ liệu trên máy này (${data.summary()}) sẽ bị thay thế. " +
                            "Nên xuất dữ liệu hiện tại ra file trước để dự phòng.",
                        style = DmType.bodyMd, color = TextMuted,
                    )
                    if (live != null) Text("Trận đang đấu chưa lưu sẽ bị hủy.", style = DmType.bodyMd, color = CourtOrange)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.importBackup(file)
                    pending = null
                    toast("Đã nhập ${file.data.summary()}")
                }) { Text("Nhập & thay thế", color = CourtOrange) }
            },
            dismissButton = { TextButton(onClick = { pending = null }) { Text("Hủy") } },
        )
    }

    return remember(exporter, importer) {
        BackupActions(
            export = { exporter.launch("devminton-${dayKey()}.json") },
            import = { importer.launch(arrayOf("*/*")) },
        )
    }
}
