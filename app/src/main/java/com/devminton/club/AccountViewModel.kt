package com.devminton.club

import android.app.Application
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.devminton.club.data.cloud.ClubInfo
import com.devminton.club.data.cloud.JoinRequest
import com.devminton.club.data.cloud.Notice
import com.devminton.club.data.cloud.RootState
import com.devminton.club.data.cloud.UserMessage
import com.devminton.club.data.cloud.UserProfile
import com.devminton.club.data.cloud.cleanText
import com.devminton.club.data.cloud.normalizeCode
import com.devminton.club.data.cloud.rootState
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File

/** Decides which part of the app shows, and runs everything that needs the server's answer. */
class AccountViewModel(app: Application) : AndroidViewModel(app) {
    private val account = (app as DevmintonApp).account
    private val clubData = (app as DevmintonApp).club
    private val prefs = app.getSharedPreferences("settings", Application.MODE_PRIVATE)
    private val picks = MutableStateFlow(0)

    val uid: StateFlow<String?> = account.uid
    val requests: StateFlow<List<JoinRequest>> = clubData.requests
    val googleName: String get() = account.googleName

    // Reads the current values rather than the combined ones, which can mix two users for a moment.
    val root: StateFlow<RootState> = combine(account.authReady, account.uid, account.profile, account.clubs, picks) { _, _, _, _, _ ->
        rootState(account.authReady.value, account.uid.value, account.profile.value, account.clubs.value, pickedClub())
    }.stateIn(viewModelScope, SharingStarted.Eagerly, RootState.Loading)

    val profile: StateFlow<UserProfile?> = account.profile.mapState { it?.value }
    val clubs: StateFlow<List<ClubInfo>> = account.clubs.mapState { it?.value.orEmpty() }

    /** One request to the server at a time; buttons are disabled meanwhile, so a double tap does nothing. */
    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private val _messages = Channel<Notice>(Channel.UNLIMITED)
    val messages: Flow<Notice> = merge(_messages.receiveAsFlow(), account.notices, clubData.notices)

    /** Club found by its invite code, waiting for the user to confirm: (id, name). */
    private val _found = MutableStateFlow<Pair<String, String>?>(null)
    val found: StateFlow<Pair<String, String>?> = _found.asStateFlow()

    /** The club I'm leaving, so losing it isn't announced as news. */
    private var leaving: String? = null

    init {
        viewModelScope.launch {
            var shown: Pair<String?, ClubInfo>? = null
            combine(root, account.clubs) { root, _ -> root }.collect { root ->
                val club = (root as? RootState.InClub)?.let { r -> account.clubs.value?.value?.firstOrNull { it.id == r.clubId } }
                if (club != null && pickedClub() != club.id) pick(club.id)
                val before = shown
                val now = account.clubs.value
                if (before != null && before.first == uid.value && now?.fromServer == true && now.value.none { it.id == before.second.id }) {
                    if (leaving != before.second.id) _messages.trySend(Notice("Bạn không còn trong CLB ${before.second.name}"))
                    leaving = null
                    shown = null
                }
                if (club != null) shown = uid.value to club
                clubData.open(club, uid.value)
            }
        }
        viewModelScope.launch {
            combine(clubData.data, account.profile) { _, profile -> profile?.value }.collect { it?.let(clubData::syncMyProfile) }
        }
        viewModelScope.launch { account.uid.collectLatest { if (it != null) clubData.resendUnsent(it) } }
    }

    fun signIn(googleIdToken: suspend () -> String?) = run { googleIdToken()?.let { account.signIn(it) } }

    /** Asks [onUnsynced] first when leaving now would strand something saved offline. */
    fun signOut(force: Boolean, onUnsynced: () -> Unit) {
        if (_busy.value) return
        _busy.value = true
        viewModelScope.launch {
            try {
                if (!force && account.hasUnsyncedWrites()) onUnsynced() else account.signOut()
            } finally {
                _busy.value = false
            }
        }
    }

    fun saveProfile(profile: UserProfile) = account.saveProfile(profile)

    fun createClub(name: String) = run {
        val id = account.createClub(cleanText(name))
        openWhenListed(id)
    }

    fun findClub(typed: String) = run {
        val code = normalizeCode(typed) ?: throw UserMessage("Mã mời gồm 6 chữ cái và số, hãy kiểm tra lại")
        val club = account.findClub(code) ?: throw UserMessage("Không có CLB nào dùng mã $code")
        if (clubs.value.any { it.id == club.first }) throw UserMessage("Bạn đã là thành viên của ${club.second}")
        if (club.first in profile.value?.pending.orEmpty()) throw UserMessage("Bạn đã xin vào ${club.second}, hãy chờ duyệt")
        _found.value = club
    }

    fun forgetFound() { _found.value = null }

    fun requestJoin() = run {
        val (id, name) = _found.value ?: return@run
        account.requestJoin(id, name)
        _found.value = null
        _messages.trySend(Notice("Đã gửi yêu cầu vào CLB $name"))
    }

    fun cancelRequest(clubId: String) = run { account.cancelRequest(clubId) }

    fun selectClub(id: String) = pick(id)

    fun answer(request: JoinRequest, approve: Boolean) = run {
        if (approve) clubData.approve(request) else clubData.reject(request.uid)
        _messages.trySend(Notice(if (approve) "Đã thêm ${request.profile.name} vào CLB" else "Đã từ chối ${request.profile.name}"))
    }

    fun removeMember(id: String) = run { clubData.removeMember(id) }

    /** Leaves the club that is open. */
    fun leaveClub(club: ClubInfo) = run {
        leaving = club.id
        try {
            clubData.removeMember(uid.value ?: return@run)
        } catch (e: Exception) {
            leaving = null
            throw e
        }
    }

    /** Data from before clubs moved to Firebase, kept until its owner has exported it. */
    private val oldData = File(app.filesDir, "club.json")
    val hasOldData: Boolean get() = oldData.exists()

    suspend fun exportOldData(uri: Uri) = withContext(Dispatchers.IO) {
        getApplication<Application>().contentResolver.openOutputStream(uri, "wt")!!.use { out -> oldData.inputStream().use { it.copyTo(out) } }
    }

    private suspend fun openWhenListed(id: String) {
        withTimeoutOrNull(5_000) { account.clubs.first { loaded -> loaded?.value.orEmpty().any { it.id == id } } }
        pick(id)
    }

    private fun pickedClub(): String? = uid.value?.let { prefs.getString("club_$it", null) }

    private fun pick(id: String) {
        prefs.edit().putString("club_${uid.value ?: return}", id).apply()
        picks.value++
    }

    private fun run(block: suspend () -> Unit) {
        if (_busy.value) return
        _busy.value = true
        viewModelScope.launch {
            try {
                if (!online()) throw UserMessage(NEEDS_NETWORK)
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                describe(e)?.let { _messages.trySend(Notice(it)) }
            } finally {
                _busy.value = false
            }
        }
    }

    /** What to tell the user, or null when they cancelled on purpose. */
    private fun describe(e: Exception): String? = when {
        e is UserMessage -> e.message
        e is GetCredentialCancellationException -> null
        e is NoCredentialException -> "Máy chưa có tài khoản Google nào, hãy thêm trong Cài đặt"
        e is GetCredentialException -> "Không đăng nhập được bằng Google, hãy thử lại"
        e is FirebaseNetworkException -> NEEDS_NETWORK
        e is FirebaseFirestoreException -> when (e.code) {
            FirebaseFirestoreException.Code.UNAVAILABLE, FirebaseFirestoreException.Code.DEADLINE_EXCEEDED -> NEEDS_NETWORK
            FirebaseFirestoreException.Code.PERMISSION_DENIED -> "Bạn không có quyền làm việc này"
            FirebaseFirestoreException.Code.NOT_FOUND -> "Yêu cầu đã được xử lý hoặc đã hủy"
            else -> SOMETHING_WRONG
        }
        else -> SOMETHING_WRONG
    }

    /** Checked up front because Firestore transactions take long to give up without a connection. */
    private fun online(): Boolean {
        if (BuildConfig.FIREBASE_EMULATOR) return true
        val net = getApplication<Application>().getSystemService(ConnectivityManager::class.java)
        return net.getNetworkCapabilities(net.activeNetwork)?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
    }

    private fun <T, R> StateFlow<T>.mapState(change: (T) -> R): StateFlow<R> =
        map(change).stateIn(viewModelScope, SharingStarted.Eagerly, change(value))

    private companion object {
        const val NEEDS_NETWORK = "Cần có mạng để thực hiện"
        const val SOMETHING_WRONG = "Có lỗi xảy ra, hãy thử lại"
    }
}
