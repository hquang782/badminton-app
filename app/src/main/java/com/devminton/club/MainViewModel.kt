package com.devminton.club

import android.app.Application
import android.net.Uri
import android.util.Log
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.devminton.club.data.Backup
import com.devminton.club.data.ClubData
import com.devminton.club.data.LiveMatch
import com.devminton.club.data.LiveMatchStore
import com.devminton.club.data.MatchConfig
import com.devminton.club.data.ScoreState
import com.devminton.club.ui.theme.Accent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = (app as DevmintonApp).club
    val data: StateFlow<ClubData> = repo.data

    private val prefs = app.getSharedPreferences("settings", Application.MODE_PRIVATE)
    private val _accent = MutableStateFlow(
        if (prefs.contains("accent_argb")) Accent(Color(prefs.getInt("accent_argb", 0))) else Accent.RED
    )
    val accent: StateFlow<Accent> = _accent.asStateFlow()

    fun setAccent(accent: Accent) {
        _accent.value = accent
        prefs.edit().putInt("accent_argb", accent.primary.toArgb()).apply()
    }

    private val store = LiveMatchStore(File(app.filesDir, "live-match.json"))
    private val _live = MutableStateFlow<LiveMatch?>(null)
    val live: StateFlow<LiveMatch?> = _live.asStateFlow()

    init {
        // A match belongs to one club and user: bring back theirs, drop anyone else's.
        viewModelScope.launch {
            repo.openKey.collect { key ->
                _live.value = key?.let(store::load)
                if (key != null && _live.value == null) store.clear()
            }
        }
    }

    fun startMatch(config: MatchConfig) {
        val players = config.teamA + config.teamB
        show(LiveMatch(ScoreState(config), roster = data.value.players.filter { it.id in players }))
    }

    fun point(team: Int) = change { it.point(team) }
    fun undo() = change { it.undo() }
    fun toggleServe() = change { it.toggleServe() }
    fun swapPartners(team: Int) = change { it.swapPartners(team) }
    fun swapSides() = change { it.copy(sidesSwapped = !it.sidesSwapped) }

    private fun change(next: (LiveMatch) -> LiveMatch) { _live.value?.let { show(next(it)) } }

    private fun show(match: LiveMatch) {
        _live.value = match
        val key = repo.openKey.value ?: return
        // A full disk must not stop the scoring.
        runCatching { store.save(key, match) }.onFailure { Log.w("LiveMatch", "not saved", it) }
    }

    /** Shuttles used on [day], a [dayKey]. */
    fun addShuttles(day: String, delta: Int) = repo.addShuttles(day, delta)

    fun cancelMatch() {
        store.clear()
        _live.value = null
    }

    /** Saves the finished match and applies Elo. */
    fun finishMatch() {
        val match = _live.value ?: return
        if (!match.state.finished) return
        repo.recordMatch(match.state.toRecord(match.id, System.currentTimeMillis()), match.roster)
        cancelMatch()
    }

    suspend fun exportTo(uri: Uri) = withContext(Dispatchers.IO) {
        val text = Backup.encode(data.value)
        getApplication<Application>().contentResolver.openOutputStream(uri, "wt")!!.use { it.write(text.toByteArray()) }
    }
}
