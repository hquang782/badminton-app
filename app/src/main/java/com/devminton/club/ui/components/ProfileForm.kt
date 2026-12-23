package com.devminton.club.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.devminton.club.data.cloud.MAX_TEXT
import com.devminton.club.data.cloud.UserProfile
import com.devminton.club.data.cloud.cleanText
import com.devminton.club.ui.theme.DmType
import com.devminton.club.ui.theme.Stroke
import com.devminton.club.ui.theme.SurfaceHigh
import com.devminton.club.ui.theme.TextMuted
import com.devminton.club.ui.theme.Volt

/** Name, nickname, style and racket fields; [actions] gets the cleaned profile, or null while the name is blank. */
@Composable
fun ProfileForm(initial: UserProfile, actions: @Composable (UserProfile?) -> Unit) {
    var name by rememberSaveable { mutableStateOf(initial.name) }
    var nick by rememberSaveable { mutableStateOf(initial.nickname) }
    var style by rememberSaveable { mutableStateOf(initial.style) }
    var racket by rememberSaveable { mutableStateOf(initial.racket) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(
            Triple("Họ và tên *", name) { v: String -> name = v },
            Triple("Biệt danh", nick) { v: String -> nick = v },
            Triple("Lối chơi", style) { v: String -> style = v },
            Triple("Vợt", racket) { v: String -> racket = v },
        ).forEach { (label, value, set) ->
            OutlinedTextField(
                value, { set(it.take(MAX_TEXT)) }, label = { Text(label) }, singleLine = true,
                colors = fieldColors(), modifier = Modifier.fillMaxWidth(),
            )
        }
        actions(
            if (name.isBlank()) null
            else UserProfile(cleanText(name), cleanText(nick), cleanText(style), cleanText(racket)),
        )
    }
}

@Composable
fun ProfileDialog(initial: UserProfile, onDismiss: () -> Unit, onSave: (UserProfile) -> Unit) {
    var draft by remember { mutableStateOf<UserProfile?>(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Sửa thông tin", style = DmType.headlineSm) },
        text = { ProfileForm(initial) { draft = it } },
        confirmButton = {
            TextButton(onClick = { draft?.let(onSave) }, enabled = draft != null) { Text("Lưu", color = if (draft != null) Volt else TextMuted) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Hủy") } },
        containerColor = SurfaceHigh,
    )
}

@Composable
fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = Volt, unfocusedBorderColor = Stroke, cursorColor = Volt, focusedLabelColor = Volt,
)
