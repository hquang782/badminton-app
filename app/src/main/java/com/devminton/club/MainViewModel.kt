package com.devminton.club

import android.app.Application
import android.net.Uri
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.devminton.club.data.Backup
import com.devminton.club.data.ClubData
import com.devminton.club.data.MatchConfig
import com.devminton.club.data.Player
import com.devminton.club.data.ScoreState
import com.devminton.club.ui.theme.Accent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

data class LiveUi(
    val state: ScoreState,
    /** Team whose last point can be taken back with "-1", if any. */
    val undoTeam: Int? = null,
    /** Display team B on top when true ("Đổi sân"). */
    val sidesSwapped: Boolean = false,
    /** The players as they were at the start: some may leave the club before the match ends. */
    val roster: List<Player> = emptyList(),
)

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

    init {
        // Another club or another user: the match being scored doesn't belong there.
        viewModelScope.launch { repo.openKey.drop(1).collect { cancelMatch() } }
    }

    private val history = ArrayDeque<Pair<ScoreState, Int>>()
    private val _live = MutableStateFlow<LiveUi?>(null)
    val live: StateFlow<LiveUi?> = _live.asStateFlow()

    fun startMatch(config: MatchConfig) {
        history.clear()
        val players = config.teamA + config.teamB
        _live.value = LiveUi(ScoreState(config), roster = data.value.players.filter { it.id in players })
    }

    fun point(team: Int) = _live.update { ui ->
        if (ui == null || ui.state.finished) return@update ui
        history.addLast(ui.state to team)
        ui.copy(state = ui.state.point(team), undoTeam = team)
    }

    fun undo() = _live.update { ui ->
        val (prev, _) = history.removeLastOrNull() ?: return@update ui
        ui?.copy(state = prev, undoTeam = history.lastOrNull()?.second)
    }

    fun toggleServe() = _live.update { ui ->
        if (ui == null) return@update null
        history.clear()
        ui.copy(state = ui.state.toggleServe(), undoTeam = null)
    }

    /** Swaps a pair's court positions; past states get the same correction so undo keeps working. */
    fun swapPartners(team: Int) = _live.update { ui ->
        if (ui == null || ui.state.finished) return@update ui
        val fixed = history.map { (st, t) -> st.swapPartners(team) to t }
        history.clear(); history.addAll(fixed)
        ui.copy(state = ui.state.swapPartners(team))
    }

    fun swapSides() = _live.update { it?.copy(sidesSwapped = !it.sidesSwapped) }

    /** Shuttles used on [day], a [dayKey]. */
    fun addShuttles(day: String, delta: Int) = repo.addShuttles(day, delta)

    fun cancelMatch() {
        history.clear()
        _live.value = null
    }

    /** Saves the finished match and applies Elo. */
    fun finishMatch() {
        val ui = _live.value ?: return
        if (!ui.state.finished) return
        repo.recordMatch(ui.state.toRecord(UUID.randomUUID().toString(), System.currentTimeMillis()), ui.roster)
        cancelMatch()
    }

    suspend fun exportTo(uri: Uri) = withContext(Dispatchers.IO) {
        val text = Backup.encode(data.value)
        getApplication<Application>().contentResolver.openOutputStream(uri, "wt")!!.use { it.write(text.toByteArray()) }
    }
}
