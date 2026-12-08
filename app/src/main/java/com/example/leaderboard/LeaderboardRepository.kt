package com.example.leaderboard

import com.example.game.PlayerSlot
import com.example.game.result.MatchResult
import com.example.settings.PlayerNameValidator
import com.example.ui.viewmodel.GameMode

/**
 * Pure, offline local leaderboard repository managing:
 * - Capped recent match history (default 500 entries) for rolling 7-day Weekly filtering.
 * - Separate persistent Lifetime Aggregate Statistics for All-Time totals, ensuring
 *   lifetime wins/losses NEVER decrease when old history rows roll off the 500-entry window.
 * - Strict duplicate [matchId] protection across both recent history and pruned lifetime history.
 * - Automatic backward-compatible migration for installs with pre-existing match records.
 */
class LeaderboardRepository(
    private var persistence: LeaderboardPersistence = InMemoryLeaderboardPersistence(),
    private val clockMillis: () -> Long = { System.currentTimeMillis() },
    private val maxHistorySize: Int = SharedPreferencesLeaderboardPersistence.MAX_STORED_RECORDS
) {
    private val lock = Any()
    private var cachedRecords: MutableList<RecordedMatchEntry> = mutableListOf()
    private var lifetimeStats: LeaderboardLifetimeStats = LeaderboardLifetimeStats()

    init {
        loadAndReconcileFrom(persistence)
    }

    fun attachPersistence(newPersistence: LeaderboardPersistence) {
        synchronized(lock) {
            val pendingMemoryRecords = cachedRecords.toList()
            persistence = newPersistence
            loadAndReconcileFrom(newPersistence, extraRecordsToMerge = pendingMemoryRecords)
        }
    }

    fun getAllRecords(): List<RecordedMatchEntry> = synchronized(lock) {
        cachedRecords.toList()
    }

    fun getLifetimeStats(): LeaderboardLifetimeStats = synchronized(lock) {
        lifetimeStats
    }

    /**
     * Records a completed MatchResult once per unique matchId.
     * Returns true if newly recorded, false if already recorded (duplicate protection).
     */
    fun recordMatchResult(
        result: MatchResult,
        timestampMillis: Long = clockMillis()
    ): Boolean {
        val entry = RecordedMatchEntry(
            matchId = result.matchId,
            timestampMillis = timestampMillis,
            mode = result.mode,
            cpuDifficulty = result.cpuDifficulty,
            player1Name = result.player1Name.ifBlank { DEFAULT_PLAYER_NAME },
            player2Name = result.player2Name.ifBlank { DEFAULT_OPPONENT_NAME },
            winnerSlot = result.winnerSlot,
            player1Score = result.player1Score,
            player2Score = result.player2Score
        )
        return recordEntry(entry)
    }

    fun recordEntry(entry: RecordedMatchEntry): Boolean = synchronized(lock) {
        val cleanId = entry.matchId.trim()
        if (cleanId.isEmpty()) return false
        if (lifetimeStats.hasRecorded(cleanId) || cachedRecords.any { it.matchId == cleanId }) {
            return false
        }

        val normalizedEntry = if (cleanId == entry.matchId) entry else entry.copy(matchId = cleanId)
        lifetimeStats = lifetimeStats.applyMatch(normalizedEntry)

        cachedRecords.add(normalizedEntry)
        if (maxHistorySize > 0 && cachedRecords.size > maxHistorySize) {
            cachedRecords = cachedRecords.takeLast(maxHistorySize).toMutableList()
        }

        persistence.saveLifetimeStats(lifetimeStats)
        persistence.saveRecords(cachedRecords)
        true
    }

    fun buildUiState(
        tab: LeaderboardTab,
        currentPlayerName: String = DEFAULT_PLAYER_NAME,
        nowMillis: Long = clockMillis()
    ): LeaderboardUiState = synchronized(lock) {
        val safePlayerName = currentPlayerName.ifBlank { DEFAULT_PLAYER_NAME }
        val allTimeHumanWins = lifetimeStats.humanVsCpuWins
        val allTimeHumanLosses = lifetimeStats.humanVsCpuLosses

        when (tab) {
            LeaderboardTab.ALL_TIME -> {
                val rankedRows = buildVsCpuRankingsFromLifetime(
                    stats = lifetimeStats,
                    fallbackPlayerName = safePlayerName
                )
                val twoPlayerSummary = buildTwoPlayerSummaryFromLifetime(lifetimeStats)
                LeaderboardUiState(
                    selectedTab = LeaderboardTab.ALL_TIME,
                    rankedRows = rankedRows,
                    currentPlayerWins = allTimeHumanWins,
                    currentPlayerLosses = allTimeHumanLosses,
                    currentPlayerAllTimeWins = allTimeHumanWins,
                    currentPlayerAllTimeLosses = allTimeHumanLosses,
                    totalVsCpuMatchesInTab = lifetimeStats.totalVsCpuMatches,
                    twoPlayerSummary = twoPlayerSummary
                )
            }

            LeaderboardTab.WEEKLY -> {
                val cutoff = nowMillis - WEEKLY_WINDOW_MILLIS
                val windowRecords = cachedRecords.filter { it.timestampMillis >= cutoff }
                val tabVsCpu = windowRecords.filter { it.mode == GameMode.VS_CPU }
                val tabHumanWins = tabVsCpu.count { it.isVsCpuHumanWin }
                val tabHumanLosses = tabVsCpu.count { it.isVsCpuHumanLoss }

                val rankedRows = buildVsCpuRankingsFromRecords(
                    vsCpuRecords = tabVsCpu,
                    currentPlayerName = safePlayerName
                )
                val tabTwoPlayer = windowRecords.filter { it.mode == GameMode.TWO_PLAYER }
                val twoPlayerSummary = buildTwoPlayerSummaryFromRecords(tabTwoPlayer)

                LeaderboardUiState(
                    selectedTab = LeaderboardTab.WEEKLY,
                    rankedRows = rankedRows,
                    currentPlayerWins = tabHumanWins,
                    currentPlayerLosses = tabHumanLosses,
                    currentPlayerAllTimeWins = allTimeHumanWins,
                    currentPlayerAllTimeLosses = allTimeHumanLosses,
                    totalVsCpuMatchesInTab = tabVsCpu.size,
                    twoPlayerSummary = twoPlayerSummary
                )
            }
        }
    }

    private fun loadAndReconcileFrom(
        targetPersistence: LeaderboardPersistence,
        extraRecordsToMerge: List<RecordedMatchEntry> = emptyList()
    ) {
        val loadedRecords = targetPersistence.loadRecords().distinctBy { it.matchId }
        val loadedLifetime = targetPersistence.loadLifetimeStats()

        var reconciledLifetime = loadedLifetime
            ?: LeaderboardLifetimeStats.fromLegacyRecords(loadedRecords)

        // Ensure any records present in history or pending in memory are folded once by matchId
        val combinedRecords = (loadedRecords + extraRecordsToMerge).distinctBy { it.matchId }
        var lifetimeChanged = (loadedLifetime == null && loadedRecords.isNotEmpty())
        combinedRecords.forEach { entry ->
            if (!reconciledLifetime.hasRecorded(entry.matchId)) {
                reconciledLifetime = reconciledLifetime.applyMatch(entry)
                lifetimeChanged = true
            }
        }

        val trimmedRecords = if (maxHistorySize > 0 && combinedRecords.size > maxHistorySize) {
            combinedRecords.takeLast(maxHistorySize)
        } else {
            combinedRecords
        }

        cachedRecords = trimmedRecords.toMutableList()
        lifetimeStats = reconciledLifetime

        if (lifetimeChanged) {
            targetPersistence.saveLifetimeStats(lifetimeStats)
        }
        if (trimmedRecords.size != loadedRecords.size || extraRecordsToMerge.isNotEmpty()) {
            targetPersistence.saveRecords(cachedRecords)
        }
    }

    private fun buildVsCpuRankingsFromLifetime(
        stats: LeaderboardLifetimeStats,
        fallbackPlayerName: String
    ): List<LeaderboardRowEntry> {
        if (stats.totalVsCpuMatches == 0) return emptyList()

        val displayPlayerName = fallbackPlayerName.ifBlank {
            stats.latestHumanPlayerName.ifBlank { DEFAULT_PLAYER_NAME }
        }
        val unranked = mutableListOf<LeaderboardRowEntry>()
        unranked.add(
            LeaderboardRowEntry(
                rank = 0,
                id = CURRENT_PLAYER_ID,
                displayName = displayPlayerName,
                wins = stats.humanVsCpuWins,
                losses = stats.humanVsCpuLosses,
                isCurrentPlayer = true,
                isLocalCpuRecord = false
            )
        )

        stats.cpuTierStats.values.forEach { tier ->
            unranked.add(
                LeaderboardRowEntry(
                    rank = 0,
                    id = "local_cpu_${tier.key}",
                    displayName = tier.displayName.ifBlank { tier.key },
                    wins = tier.wins,
                    losses = tier.losses,
                    isCurrentPlayer = false,
                    isLocalCpuRecord = true
                )
            )
        }

        return sortAndAssignRanks(unranked)
    }

    private fun buildVsCpuRankingsFromRecords(
        vsCpuRecords: List<RecordedMatchEntry>,
        currentPlayerName: String
    ): List<LeaderboardRowEntry> {
        if (vsCpuRecords.isEmpty()) return emptyList()

        val humanWins = vsCpuRecords.count { it.isVsCpuHumanWin }
        val humanLosses = vsCpuRecords.count { it.isVsCpuHumanLoss }
        val latestHumanName = currentPlayerName.ifBlank {
            vsCpuRecords.lastOrNull()?.player1Name?.ifBlank { DEFAULT_PLAYER_NAME }
                ?: DEFAULT_PLAYER_NAME
        }

        val unranked = mutableListOf<LeaderboardRowEntry>()
        unranked.add(
            LeaderboardRowEntry(
                rank = 0,
                id = CURRENT_PLAYER_ID,
                displayName = latestHumanName,
                wins = humanWins,
                losses = humanLosses,
                isCurrentPlayer = true,
                isLocalCpuRecord = false
            )
        )

        // Group local CPU tier records strictly from actual matches played on this device
        val cpuBuckets = linkedMapOf<String, MutableList<RecordedMatchEntry>>()
        vsCpuRecords.forEach { record ->
            val key = record.cpuDifficulty?.name ?: record.player2Name
            cpuBuckets.getOrPut(key) { mutableListOf() }.add(record)
        }

        cpuBuckets.forEach { (key, matches) ->
            val cpuWins = matches.count { it.winnerSlot == PlayerSlot.PLAYER_2 }
            val cpuLosses = matches.count { it.winnerSlot == PlayerSlot.PLAYER_1 }
            val cpuDisplayName = matches.last().player2Name.ifBlank { key }
            unranked.add(
                LeaderboardRowEntry(
                    rank = 0,
                    id = "local_cpu_$key",
                    displayName = cpuDisplayName,
                    wins = cpuWins,
                    losses = cpuLosses,
                    isCurrentPlayer = false,
                    isLocalCpuRecord = true
                )
            )
        }

        return sortAndAssignRanks(unranked)
    }

    private fun sortAndAssignRanks(unranked: List<LeaderboardRowEntry>): List<LeaderboardRowEntry> =
        unranked
            .sortedWith(
                compareByDescending<LeaderboardRowEntry> { it.wins }
                    .thenByDescending { it.winRatePercent }
                    .thenByDescending { it.matchesPlayed }
                    .thenByDescending { it.isCurrentPlayer }
                    .thenBy { it.displayName.lowercase() }
            )
            .mapIndexed { index, row -> row.copy(rank = index + 1) }

    private fun buildTwoPlayerSummaryFromLifetime(
        stats: LeaderboardLifetimeStats
    ): TwoPlayerLocalSummary {
        if (stats.twoPlayerTotalMatches == 0) return TwoPlayerLocalSummary()

        val standings = stats.twoPlayerStandings.values
            .map { agg ->
                TwoPlayerStanding(
                    playerName = agg.playerName,
                    wins = agg.wins,
                    losses = agg.losses
                )
            }
            .sortedWith(
                compareByDescending<TwoPlayerStanding> { it.wins }
                    .thenBy { it.losses }
                    .thenBy { it.playerName.lowercase() }
            )

        return TwoPlayerLocalSummary(
            totalMatches = stats.twoPlayerTotalMatches,
            standings = standings
        )
    }

    private fun buildTwoPlayerSummaryFromRecords(
        twoPlayerRecords: List<RecordedMatchEntry>
    ): TwoPlayerLocalSummary {
        if (twoPlayerRecords.isEmpty()) return TwoPlayerLocalSummary()

        val winsByName = linkedMapOf<String, Int>()
        val lossesByName = linkedMapOf<String, Int>()

        twoPlayerRecords.forEach { match ->
            val p1 = match.player1Name.trim().ifBlank { "Player 1" }
            val p2 = match.player2Name.trim().ifBlank { "Player 2" }
            if (match.winnerSlot == PlayerSlot.PLAYER_1) {
                winsByName[p1] = (winsByName[p1] ?: 0) + 1
                lossesByName[p2] = (lossesByName[p2] ?: 0) + 1
                winsByName.putIfAbsent(p2, winsByName[p2] ?: 0)
                lossesByName.putIfAbsent(p1, lossesByName[p1] ?: 0)
            } else {
                winsByName[p2] = (winsByName[p2] ?: 0) + 1
                lossesByName[p1] = (lossesByName[p1] ?: 0) + 1
                winsByName.putIfAbsent(p1, winsByName[p1] ?: 0)
                lossesByName.putIfAbsent(p2, lossesByName[p2] ?: 0)
            }
        }

        val allNames = (winsByName.keys + lossesByName.keys).distinct()
        val standings = allNames
            .map { name ->
                TwoPlayerStanding(
                    playerName = name,
                    wins = winsByName[name] ?: 0,
                    losses = lossesByName[name] ?: 0
                )
            }
            .sortedWith(
                compareByDescending<TwoPlayerStanding> { it.wins }
                    .thenBy { it.losses }
                    .thenBy { it.playerName.lowercase() }
            )

        return TwoPlayerLocalSummary(
            totalMatches = twoPlayerRecords.size,
            standings = standings
        )
    }

    companion object {
        const val WEEKLY_WINDOW_MILLIS: Long = 7L * 24L * 60L * 60L * 1000L
        const val CURRENT_PLAYER_ID: String = "local_current_player"
        private const val DEFAULT_PLAYER_NAME = PlayerNameValidator.DEFAULT_PLAYER_NAME
        private const val DEFAULT_OPPONENT_NAME = "CPU Rival"
    }
}
