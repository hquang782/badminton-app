package com.devminton.club.ui.members

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import com.devminton.club.MainViewModel
import com.devminton.club.data.ClubData
import com.devminton.club.data.dayKey
import kotlinx.coroutines.launch

/** "12 thành viên, 89 trận (kèm Elo), số cầu 5 ngày": everything a backup carries. */
private fun ClubData.summary() = "${players.size} thành viên, ${matches.size} trận (kèm Elo), số cầu ${shuttlesByDay.size} ngày"

/** Exports the open club as a JSON file through the system file picker. */
@Composable
fun rememberExporter(vm: MainViewModel, data: ClubData): () -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    fun toast(msg: String) = Toast.makeText(context, msg, Toast.LENGTH_LONG).show()

    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch {
            runCatching { vm.exportTo(uri) }
                .onSuccess { toast("Đã xuất ${data.summary()}") }
                .onFailure { toast("Không xuất được file: ${it.message}") }
        }
    }
    return { exporter.launch("devminton-${dayKey()}.json") }
}
