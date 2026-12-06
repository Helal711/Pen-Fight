package com.example.leaderboard

import com.example.game.PlayerSlot
import com.example.ui.viewmodel.CpuDifficulty
import com.example.ui.viewmodel.GameMode

enum class LeaderboardTab {
    WEEKLY,
    ALL_TIME
}

/**
 * Persisted local record of a single completed match on this device.
 * Deduplicated strictly by [matchId].
 */
data class RecordedMatchEntry(
    val matchId: String,
    val timestampMillis: Long,
    val mode: GameMode,
    val cpuDifficulty: CpuDifficulty?,
    val player1Name: String,
    val player2Name: String,
    val winnerSlot: PlayerSlot,
    val player1Score: Int,
    val player2Score: Int
) {
    val isVsCpuHumanWin: Boolean
        get() = mode == GameMode.VS_CPU && winnerSlot == PlayerSlot.PLAYER_1

    val isVsCpuHumanLoss: Boolean
        get() = mode == GameMode.VS_CPU && winnerSlot == PlayerSlot.PLAYER_2

    val winnerName: String
        get() = if (winnerSlot == PlayerSlot.PLAYER_1) player1Name else player2Name
}

/**
 * Persistent lifetime aggregate totals for a local CPU difficulty tier.
 */
data class CpuTierAggregate(
    val key: String,
    val displayName: String,
    val wins: Int = 0,
    val losses: Int = 0
)

/**
 * Persistent lifetime aggregate totals for a local 2-Player pass-and-play participant.
 */
data class TwoPlayerAggregate(
    val playerName: String,
    val wins: Int = 0,
    val losses: Int = 0
)

/**
 * Authoritative persistent lifetime statistics stored separately from the capped
 * 500-match recent history so All-Time totals never decrease when old history rows prune,
 * and duplicate match IDs can never inflate stats even after pruning.
 */
data class LeaderboardLifetimeStats(
    val humanVsCpuWins: Int = 0,
    val humanVsCpuLosses: Int = 0,
    val latestHumanPlayerName: String = "",
    val cpuTierStats: Map<String, CpuTierAggregate> = emptyMap(),
    val twoPlayerTotalMatches: Int = 0,
    val twoPlayerStandings: Map<String, TwoPlayerAggregate> = emptyMap(),
    val recordedMatchIds: Set<String> = emptySet()
) {
    val totalVsCpuMatches: Int
        get() = humanVsCpuWins + humanVsCpuLosses

    fun hasRecorded(matchId: String): Boolean = matchId in recordedMatchIds

    /**
     * Deterministically folds a single newly completed match into lifetime aggregates.
     * No-op if [entry.matchId] is blank or has already been recorded.
     */
    fun applyMatch(entry: RecordedMatchEntry): LeaderboardLifetimeStats {
        val cleanId = entry.matchId.trim()
        if (cleanId.isEmpty() || cleanId in recordedMatchIds) return this

        val updatedIds = recordedMatchIds + cleanId
        return when (entry.mode) {
            GameMode.VS_CPU -> {
                val nextHumanWins = humanVsCpuWins + if (entry.isVsCpuHumanWin) 1 else 0
                val nextHumanLosses = humanVsCpuLosses + if (entry.isVsCpuHumanLoss) 1 else 0
                val nextHumanName = entry.player1Name.trim().ifBlank { latestHumanPlayerName }

                val cpuKey = entry.cpuDifficulty?.name ?: entry.player2Name.trim().ifBlank { "CPU" }
                val cpuName = entry.player2Name.trim().ifBlank { cpuKey }
                val existingCpu = cpuTierStats[cpuKey] ?: CpuTierAggregate(key = cpuKey, displayName = cpuName)
                val updatedCpu = existingCpu.copy(
                    displayName = cpuName,
                    wins = existingCpu.wins + if (entry.winnerSlot == PlayerSlot.PLAYER_2) 1 else 0,
                    losses = existingCpu.losses + if (entry.winnerSlot == PlayerSlot.PLAYER_1) 1 else 0
                )

                copy(
                    humanVsCpuWins = nextHumanWins,
                    humanVsCpuLosses = nextHumanLosses,
                    latestHumanPlayerName = nextHumanName,
                    cpuTierStats = cpuTierStats + (cpuKey to updatedCpu),
                    recordedMatchIds = updatedIds
                )
            }

            GameMode.TWO_PLAYER -> {
                val p1 = entry.player1Name.trim().ifBlank { "Player 1" }
                val p2 = entry.player2Name.trim().ifBlank { "Player 2" }
                val p1Existing = twoPlayerStandings[p1] ?: TwoPlayerAggregate(playerName = p1)
                val p2Existing = twoPlayerStandings[p2] ?: TwoPlayerAggregate(playerName = p2)

                val updatedStandings = twoPlayerStandings.toMutableMap()
                if (entry.winnerSlot == PlayerSlot.PLAYER_1) {
                    updatedStandings[p1] = p1Existing.copy(wins = p1Existing.wins + 1)
                    if (p2 == p1) {
                        updatedStandings[p1] = updatedStandings[p1]!!.copy(
                            losses = updatedStandings[p1]!!.losses + 1
                        )
                    } else {
                        updatedStandings[p2] = p2Existing.copy(losses = p2Existing.losses + 1)
                    }
                } else {
                    updatedStandings[p2] = p2Existing.copy(wins = p2Existing.wins + 1)
                    if (p1 == p2) {
                        updatedStandings[p2] = updatedStandings[p2]!!.copy(
                            losses = updatedStandings[p2]!!.losses + 1
                        )
                    } else {
                        updatedStandings[p1] = p1Existing.copy(losses = p1Existing.losses + 1)
                    }
                }

                copy(
                    twoPlayerTotalMatches = twoPlayerTotalMatches + 1,
                    twoPlayerStandings = updatedStandings.toMap(),
                    recordedMatchIds = updatedIds
                )
            }
        }
    }

    companion object {
        fun fromLegacyRecords(records: List<RecordedMatchEntry>): LeaderboardLifetimeStats {
            var acc = LeaderboardLifetimeStats()
            records.forEach { entry ->
                acc = acc.applyMatch(entry)
            }
            return acc
        }
    }
}

/**
 * Ranked participant row for the offline VS CPU local leaderboard.
 * Only generated from actual locally completed matches — never seeded with fake online users.
 */
data class LeaderboardRowEntry(
    val rank: Int,
    val id: String,
    val displayName: String,
    val wins: Int,
    val losses: Int,
    val isCurrentPlayer: Boolean,
    val isLocalCpuRecord: Boolean
) {
    val matchesPlayed: Int
        get() = wins + losses

    val winRatePercent: Int
        get() = if (matchesPlayed == 0) 0 else ((wins * 100f) / matchesPlayed).toInt()
}

/**
 * Per-player local statistics aggregated solely from offline TWO_PLAYER pass-and-play matches.
 */
data class TwoPlayerStanding(
    val playerName: String,
    val wins: Int,
    val losses: Int
) {
    val matchesPlayed: Int
        get() = wins + losses
}

/**
 * Separate offline summary for TWO_PLAYER pass-and-play matches so local friends
 * are never misrepresented as online leaderboard competitors.
 */
data class TwoPlayerLocalSummary(
    val totalMatches: Int = 0,
    val standings: List<TwoPlayerStanding> = emptyList()
) {
    val hasMatches: Boolean
        get() = totalMatches > 0
}

/**
 * Complete UI state rendered by LeaderboardScreen for the selected Weekly or All-Time tab.
 */
data class LeaderboardUiState(
    val selectedTab: LeaderboardTab = LeaderboardTab.WEEKLY,
    val rankedRows: List<LeaderboardRowEntry> = emptyList(),
    val currentPlayerWins: Int = 0,
    val currentPlayerLosses: Int = 0,
    val currentPlayerAllTimeWins: Int = 0,
    val currentPlayerAllTimeLosses: Int = 0,
    val totalVsCpuMatchesInTab: Int = 0,
    val twoPlayerSummary: TwoPlayerLocalSummary = TwoPlayerLocalSummary()
) {
    val podiumEntries: List<LeaderboardRowEntry>
        get() = rankedRows.take(3)

    val isEmpty: Boolean
        get() = rankedRows.isEmpty() && !twoPlayerSummary.hasMatches
}
