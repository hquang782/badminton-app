package com.devminton.club.data

import kotlin.random.Random

/** Demo club so the app has something to show on first launch. */
object SampleData {
    private val roster = listOf(
        Triple("Nguyễn Tuấn Anh", "Tuấn Smash", 1880),
        Triple("Trần Hoàng Nam", "Nam Wall", 1800),
        Triple("Lê Minh Đức", "Đức Net", 1760),
        Triple("Phạm Quốc Huy", "Huy Drop", 1680),
        Triple("Vũ Hải Đăng", "Đăng Jump", 1640),
        Triple("Đặng Lan Anh", "Lan Speed", 1600),
        Triple("Trần Văn Trọng", "Trọng Lob", 1560),
        Triple("Bùi Phương Thảo", "Thảo Clear", 1520),
        Triple("Hoàng Tiến Dũng", "Dũng Drive", 1500),
        Triple("Ngô Bảo Long", "Long Cut", 1460),
        Triple("Đỗ Minh Trí", "Trí Serve", 1420),
        Triple("Phan Anh Khoa", "Khoa Rookie", 1380),
    )
    private val styles = listOf("Chủ công / Smash & Net play", "Phòng thủ phản công", "Kiểm soát lưới", "Toàn diện")
    private val rackets = listOf("Yonex Astrox 100ZZ", "Lining Axforce 80", "Victor Thruster K", "Yonex Nanoflare 800")

    fun build(now: Long = System.currentTimeMillis()): ClubData {
        val rnd = Random(2025)
        val day = 24 * 60 * 60_000L
        // Players start near their skill so the demo ladder spans several tiers.
        val players = roster.mapIndexed { i, (name, nick, skill) ->
            val start = Elo.START + (skill - Elo.START) * 3 / 4
            Player(
                id = "p$i", name = name, nickname = nick,
                elo = start, eloSingles = start, eloDoubles = start,
                style = styles[i % styles.size], racket = rackets[i % rackets.size],
                joinedAt = now - 120 * day,
            )
        }
        val skill = roster.mapIndexed { i, t -> "p$i" to t.third.toDouble() }.toMap()
        var data = ClubData(players = players)

        // ~80 matches over the last 40 days, a handful of them today.
        val times = (0 until 80).map { k ->
            if (k >= 74) now - (80 - k) * 40 * 60_000L
            else now - 40 * day + (k * 40 * day / 74) + rnd.nextLong(3 * 3600_000L)
        }.sorted()

        times.forEachIndexed { k, end ->
            val mode = if (rnd.nextInt(3) == 0) MatchMode.SINGLES else MatchMode.DOUBLES
            val picked = players.map { it.id }.shuffled(rnd).take(if (mode == MatchMode.SINGLES) 2 else 4)
            val (a, b) = if (mode == MatchMode.SINGLES) listOf(picked[0]) to listOf(picked[1])
            else picked.take(2) to picked.drop(2)
            val pA = Elo.expected(a.map { skill[it]!! }.average(), b.map { skill[it]!! }.average())
            val games = simulateGames(rnd, pA)
            val kind = when (rnd.nextInt(6)) { 0 -> MatchKind.FRIENDLY; 1 -> MatchKind.CHALLENGE; else -> MatchKind.RANKED }
            val duration = (games.size * 14 + rnd.nextInt(10)) * 60_000L
            data = data.withMatch(
                MatchRecord(
                    id = "seed$k", mode = mode, kind = kind, court = 1 + rnd.nextInt(4),
                    teamA = a, teamB = b, games = games,
                    startedAt = end - duration, endedAt = end,
                )
            )
        }
        // A couple of shuttles per match, plus warm-up.
        return data.copy(shuttlesByDay = data.matches.groupBy { dayKey(it.endedAt) }.mapValues { (_, ms) -> ms.size * 2 + 2 })
    }

    private fun simulateGames(rnd: Random, pA: Double): List<GameScore> {
        val games = mutableListOf<GameScore>()
        while (games.count { it.winner == 0 } < 2 && games.count { it.winner == 1 } < 2) {
            val aWins = rnd.nextDouble() < pA
            val loser = if (rnd.nextInt(5) == 0) 20 else 8 + rnd.nextInt(12)
            val win = if (loser >= 20) loser + 2 else 21
            games += if (aWins) GameScore(win, loser) else GameScore(loser, win)
        }
        return games
    }
}
