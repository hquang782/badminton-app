package com.devminton.club.data

data class MatchConfig(
    val mode: MatchMode,
    val kind: MatchKind,
    val court: Int,
    val teamA: List<String>,
    val teamB: List<String>,
    /** Odd number of games; the first to win a majority takes the match. */
    val bestOf: Int = 3,
) {
    val gamesToWin: Int get() = bestOf / 2 + 1
    fun team(t: Int) = if (t == 0) teamA else teamB
    fun involves(playerId: String) = playerId in teamA || playerId in teamB
}

/**
 * Immutable state of a live best-of-N match using BWF rally-point rules:
 * 21 points, win by 2, capped at 30; the server serves from the right court
 * on an even score and from the left on an odd score; in doubles the serving
 * pair swaps courts only when they win a rally on their own serve.
 */
data class ScoreState(
    val config: MatchConfig,
    val completed: List<GameScore> = emptyList(),
    val a: Int = 0,
    val b: Int = 0,
    val servingTeam: Int = 0,
    /** Index (within its team) of the player standing in the right service court. */
    val rightIndex: List<Int> = listOf(0, 0),
    val rallies: Int = 0,
    val lastRallyTeam: Int? = null,
    val run: Int = 0,
    val bestRun: Int = 0,
    val startedAt: Long = System.currentTimeMillis(),
) {
    val gamesWon: List<Int> get() = listOf(completed.count { it.winner == 0 }, completed.count { it.winner == 1 })
    val finished: Boolean get() = gamesWon.any { it >= config.gamesToWin }
    val matchWinner: Int? get() = gamesWon.indexOfFirst { it >= config.gamesToWin }.takeIf { it >= 0 }
    val gameNumber: Int get() = completed.size + 1
    val isDecider: Boolean get() = config.bestOf > 1 && gameNumber == config.bestOf
    fun isMatchPoint(team: Int) = isGamePoint(team) && gamesWon[team] == config.gamesToWin - 1
    fun score(team: Int) = if (team == 0) a else b

    /** True if the team stands in the right court for the current rally (serving side parity). */
    val serveFromRight: Boolean get() = score(servingTeam) % 2 == 0

    fun playerAt(team: Int, right: Boolean): String {
        val players = config.team(team)
        if (players.size == 1) return players[0]
        return players[if (right) rightIndex[team] else 1 - rightIndex[team]]
    }

    val server: String get() = playerAt(servingTeam, serveFromRight)
    val receiver: String get() = playerAt(1 - servingTeam, serveFromRight)

    fun isGamePoint(team: Int): Boolean {
        val mine = score(team); val other = score(1 - team)
        return !finished && (mine == 29 || (mine >= 20 && mine > other))
    }

    /** Interval at 11 in any game; in the deciding game players also change ends. */
    val atInterval: Boolean get() = (a == 11 && b < 11 && lastRallyTeam == 0) || (b == 11 && a < 11 && lastRallyTeam == 1)

    fun point(team: Int): ScoreState {
        if (finished) return this
        val na = a + if (team == 0) 1 else 0
        val nb = b + if (team == 1) 1 else 0
        val newRun = if (lastRallyTeam == team) run + 1 else 1
        val positions = if (team == servingTeam && config.mode == MatchMode.DOUBLES)
            rightIndex.mapIndexed { i, r -> if (i == team) 1 - r else r } else rightIndex
        val next = copy(
            a = na, b = nb, servingTeam = team, rightIndex = positions,
            rallies = rallies + 1, lastRallyTeam = team,
            run = newRun, bestRun = maxOf(bestRun, newRun),
        )
        return if (gameOver(na, nb)) next.copy(
            completed = completed + GameScore(na, nb), a = 0, b = 0,
            lastRallyTeam = null, run = 0,
        ) else next
    }

    fun toggleServe(): ScoreState = copy(servingTeam = 1 - servingTeam)

    private fun gameOver(x: Int, y: Int) = (maxOf(x, y) >= 21 && kotlin.math.abs(x - y) >= 2) || maxOf(x, y) == 30

    fun toRecord(id: String, endedAt: Long) = MatchRecord(
        id = id, mode = config.mode, kind = config.kind, court = config.court,
        teamA = config.teamA, teamB = config.teamB, games = completed,
        startedAt = startedAt, endedAt = endedAt,
    )
}
