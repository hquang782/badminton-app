package com.devminton.club.ui.onboarding

import android.content.Context
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.devminton.club.AccountViewModel
import com.devminton.club.BuildConfig
import com.devminton.club.R
import com.devminton.club.data.cloud.ClubInfo
import com.devminton.club.ui.components.PrimaryButton
import com.devminton.club.ui.theme.DmType
import com.devminton.club.ui.theme.OnSurface
import com.devminton.club.ui.theme.TextMuted
import com.devminton.club.ui.theme.Volt
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import kotlinx.coroutines.delay

@Composable
fun LoginScreen(vm: AccountViewModel) {
    val busy by vm.busy.collectAsStateWithLifecycle()
    val context = LocalContext.current
    Centered {
        Image(painterResource(R.drawable.logo), null, Modifier.size(112.dp))
        Spacer(Modifier.height(16.dp))
        Text("Devminton", style = DmType.headlineXl, color = OnSurface)
        Text("Chấm trận, xếp hạng và quản lý CLB cầu lông", style = DmType.bodyMd, color = TextMuted, textAlign = TextAlign.Center)
        Spacer(Modifier.height(32.dp))
        PrimaryButton("Đăng nhập bằng Google", enabled = !busy, Modifier.fillMaxWidth()) { vm.signIn { googleIdToken(context) } }
        if (BuildConfig.FIREBASE_EMULATOR) listOf("A", "B").forEach { who ->
            // The auth emulator accepts unsigned tokens, so two users can be tried without real accounts.
            TextButton(onClick = { vm.signIn { """{"sub":"test-$who","email":"$who@test.local","email_verified":true,"name":"Thử $who"}""" } }, enabled = !busy) {
                Text("Đăng nhập thử $who", color = Volt)
            }
        }
    }
}

/** Shown while the first data arrives; explains itself when that takes long. */
@Composable
fun LoadingScreen(others: List<ClubInfo> = emptyList(), onOpen: (String) -> Unit = {}) {
    var slow by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { delay(8_000); slow = true }
    Centered {
        CircularProgressIndicator(color = Volt)
        if (slow) {
            Spacer(Modifier.height(16.dp))
            Text("Cần có mạng để tải dữ liệu", style = DmType.bodyMd, color = TextMuted)
            others.forEach { TextButton(onClick = { onOpen(it.id) }) { Text("Mở ${it.name}", color = Volt) } }
        }
    }
}

@Composable
private fun Centered(content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally,
    ) { content() }
}

private suspend fun googleIdToken(context: Context): String? {
    val option = GetSignInWithGoogleOption.Builder(context.getString(R.string.default_web_client_id)).build()
    val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
    val credential = CredentialManager.create(context).getCredential(context, request).credential
    if (credential !is CustomCredential || credential.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) return null
    return GoogleIdTokenCredential.createFrom(credential.data).idToken
}
