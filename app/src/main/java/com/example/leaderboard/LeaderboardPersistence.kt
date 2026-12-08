package com.example.leaderboard

import android.content.Context
import com.example.game.PlayerSlot
import com.example.ui.viewmodel.CpuDifficulty
import com.example.ui.viewmodel.GameMode
import org.json.JSONArray
import org.json.JSONObject

/**
 * Offline persistence contract for locally recorded Pen Fight match history
 * and separate lifetime aggregate statistics.
 */
interface LeaderboardPersistence {
    fun loadRecords(): List<RecordedMatchEntry>
    fun saveRecords(records: List<RecordedMatchEntry>)
    fun loadLifetimeStats(): LeaderboardLifetimeStats? = null
    fun saveLifetimeStats(stats: LeaderboardLifetimeStats) = Unit
    fun clear()
}

/**
 * In-memory persistence implementation used as default and for pure JVM unit testing.
 * Mirrors SharedPreferences history trimming via [maxStoredRecords] so pruning behavior
 * is deterministically testable without Android framework dependencies.
 */
class InMemoryLeaderboardPersistence(
    initialRecords: List<RecordedMatchEntry> = emptyList(),
    initialLifetimeStats: LeaderboardLifetimeStats? = null,
    private val maxStoredRecords: Int = SharedPreferencesLeaderboardPersistence.MAX_STORED_RECORDS
) : LeaderboardPersistence {
    private var stored: List<RecordedMatchEntry> = initialRecords.takeLast(maxStoredRecords)
    private var storedLifetime: LeaderboardLifetimeStats? = initialLifetimeStats

    override fun loadRecords(): List<RecordedMatchEntry> = stored.toList()

    override fun saveRecords(records: List<RecordedMatchEntry>) {
        stored = if (maxStoredRecords > 0 && records.size > maxStoredRecords) {
            records.takeLast(maxStoredRecords)
        } else {
            records.toList()
        }
    }

    override fun loadLifetimeStats(): LeaderboardLifetimeStats? = storedLifetime

    override fun saveLifetimeStats(stats: LeaderboardLifetimeStats) {
        storedLifetime = stats
    }

    override fun clear() {
        stored = emptyList()
        storedLifetime = null
    }
}

/**
 * Device-local SharedPreferences persistence storing:
 * 1) Capped recent match history (up to 500 entries) for rolling Weekly filtering.
 * 2) Authoritative Lifetime Aggregate Statistics + recorded match IDs so All-Time totals
 *    never decrease when older history rows roll off the 500-entry window.
 *
 * Remains 100% backward-compatible with earlier installs that only stored `recorded_matches_json`.
 */
class SharedPreferencesLeaderboardPersistence(
    context: Context
) : LeaderboardPersistence {

    private val prefs = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )

    override fun loadRecords(): List<RecordedMatchEntry> {
        val raw = prefs.getString(KEY_MATCH_RECORDS_JSON, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val matchId = obj.optString(FIELD_MATCH_ID, "").trim()
                    if (matchId.isEmpty()) continue
                    val modeName = obj.optString(FIELD_MODE, GameMode.VS_CPU.name)
                    val mode = GameMode.entries.firstOrNull { it.name == modeName } ?: GameMode.VS_CPU
                    val diffName = obj.optString(FIELD_CPU_DIFFICULTY, "")
                    val difficulty = CpuDifficulty.entries.firstOrNull { it.name == diffName }
                    val winnerName = obj.optString(FIELD_WINNER_SLOT, PlayerSlot.PLAYER_1.name)
                    val winnerSlot = PlayerSlot.entries.firstOrNull { it.name == winnerName }
                        ?: PlayerSlot.PLAYER_1

                    add(
                        RecordedMatchEntry(
                            matchId = matchId,
                            timestampMillis = obj.optLong(FIELD_TIMESTAMP, 0L),
                            mode = mode,
                            cpuDifficulty = difficulty,
                            player1Name = obj.optString(FIELD_P1_NAME, com.example.settings.PlayerNameValidator.DEFAULT_PLAYER_NAME),
                            player2Name = obj.optString(FIELD_P2_NAME, "Rival"),
                            winnerSlot = winnerSlot,
                            player1Score = obj.optInt(FIELD_P1_SCORE, 0).coerceAtLeast(0),
                            player2Score = obj.optInt(FIELD_P2_SCORE, 0).coerceAtLeast(0)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    override fun saveRecords(records: List<RecordedMatchEntry>) {
        val trimmed = if (records.size > MAX_STORED_RECORDS) {
            records.takeLast(MAX_STORED_RECORDS)
        } else {
            records
        }
        val array = JSONArray()
        trimmed.forEach { entry ->
            val obj = JSONObject().apply {
                put(FIELD_MATCH_ID, entry.matchId)
                put(FIELD_TIMESTAMP, entry.timestampMillis)
                put(FIELD_MODE, entry.mode.name)
                put(FIELD_CPU_DIFFICULTY, entry.cpuDifficulty?.name ?: "")
                put(FIELD_P1_NAME, entry.player1Name)
                put(FIELD_P2_NAME, entry.player2Name)
                put(FIELD_WINNER_SLOT, entry.winnerSlot.name)
                put(FIELD_P1_SCORE, entry.player1Score)
                put(FIELD_P2_SCORE, entry.player2Score)
            }
            array.put(obj)
        }
        prefs.edit()
            .putString(KEY_MATCH_RECORDS_JSON, array.toString())
            .apply()
    }

    override fun loadLifetimeStats(): LeaderboardLifetimeStats? {
        val raw = prefs.getString(KEY_LIFETIME_STATS_JSON, null) ?: return null
        return runCatching {
            val root = JSONObject(raw)

            val cpuStats = linkedMapOf<String, CpuTierAggregate>()
            val cpuArray = root.optJSONArray(FIELD_CPU_TIERS)
            if (cpuArray != null) {
                for (i in 0 until cpuArray.length()) {
                    val obj = cpuArray.optJSONObject(i) ?: continue
                    val key = obj.optString(FIELD_KEY, "").trim()
                    if (key.isEmpty()) continue
                    cpuStats[key] = CpuTierAggregate(
                        key = key,
                        displayName = obj.optString(FIELD_DISPLAY_NAME, key),
                        wins = obj.optInt(FIELD_WINS, 0).coerceAtLeast(0),
                        losses = obj.optInt(FIELD_LOSSES, 0).coerceAtLeast(0)
                    )
                }
            }

            val twoPlayerStats = linkedMapOf<String, TwoPlayerAggregate>()
            val twoPlayerArray = root.optJSONArray(FIELD_TWO_PLAYER_STANDINGS)
            if (twoPlayerArray != null) {
                for (i in 0 until twoPlayerArray.length()) {
                    val obj = twoPlayerArray.optJSONObject(i) ?: continue
                    val name = obj.optString(FIELD_DISPLAY_NAME, "").trim()
                    if (name.isEmpty()) continue
                    twoPlayerStats[name] = TwoPlayerAggregate(
                        playerName = name,
                        wins = obj.optInt(FIELD_WINS, 0).coerceAtLeast(0),
                        losses = obj.optInt(FIELD_LOSSES, 0).coerceAtLeast(0)
                    )
                }
            }

            val recordedIds = prefs.getStringSet(KEY_RECORDED_MATCH_IDS, emptySet())
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() }
                ?.toSet()
                ?: emptySet()

            LeaderboardLifetimeStats(
                humanVsCpuWins = root.optInt(FIELD_HUMAN_WINS, 0).coerceAtLeast(0),
                humanVsCpuLosses = root.optInt(FIELD_HUMAN_LOSSES, 0).coerceAtLeast(0),
                latestHumanPlayerName = root.optString(FIELD_LATEST_HUMAN_NAME, ""),
                cpuTierStats = cpuStats.toMap(),
                twoPlayerTotalMatches = root.optInt(FIELD_TWO_PLAYER_TOTAL, 0).coerceAtLeast(0),
                twoPlayerStandings = twoPlayerStats.toMap(),
                recordedMatchIds = recordedIds
            )
        }.getOrNull()
    }

    override fun saveLifetimeStats(stats: LeaderboardLifetimeStats) {
        val cpuArray = JSONArray()
        stats.cpuTierStats.values.forEach { tier ->
            cpuArray.put(
                JSONObject().apply {
                    put(FIELD_KEY, tier.key)
                    put(FIELD_DISPLAY_NAME, tier.displayName)
                    put(FIELD_WINS, tier.wins)
                    put(FIELD_LOSSES, tier.losses)
                }
            )
        }

        val twoPlayerArray = JSONArray()
        stats.twoPlayerStandings.values.forEach { standing ->
            twoPlayerArray.put(
                JSONObject().apply {
                    put(FIELD_DISPLAY_NAME, standing.playerName)
                    put(FIELD_WINS, standing.wins)
                    put(FIELD_LOSSES, standing.losses)
                }
            )
        }

        val root = JSONObject().apply {
            put(FIELD_HUMAN_WINS, stats.humanVsCpuWins)
            put(FIELD_HUMAN_LOSSES, stats.humanVsCpuLosses)
            put(FIELD_LATEST_HUMAN_NAME, stats.latestHumanPlayerName)
            put(FIELD_CPU_TIERS, cpuArray)
            put(FIELD_TWO_PLAYER_TOTAL, stats.twoPlayerTotalMatches)
            put(FIELD_TWO_PLAYER_STANDINGS, twoPlayerArray)
        }

        prefs.edit()
            .putString(KEY_LIFETIME_STATS_JSON, root.toString())
            .putStringSet(KEY_RECORDED_MATCH_IDS, stats.recordedMatchIds.toSet())
            .apply()
    }

    override fun clear() {
        prefs.edit()
            .remove(KEY_MATCH_RECORDS_JSON)
            .remove(KEY_LIFETIME_STATS_JSON)
            .remove(KEY_RECORDED_MATCH_IDS)
            .apply()
    }

    companion object {
        const val MAX_STORED_RECORDS = 500
        private const val PREFS_NAME = "pen_fight_leaderboard_prefs"
        private const val KEY_MATCH_RECORDS_JSON = "recorded_matches_json"
        private const val KEY_LIFETIME_STATS_JSON = "lifetime_stats_json"
        private const val KEY_RECORDED_MATCH_IDS = "recorded_match_ids"

        private const val FIELD_MATCH_ID = "matchId"
        private const val FIELD_TIMESTAMP = "timestampMillis"
        private const val FIELD_MODE = "mode"
        private const val FIELD_CPU_DIFFICULTY = "cpuDifficulty"
        private const val FIELD_P1_NAME = "player1Name"
        private const val FIELD_P2_NAME = "player2Name"
        private const val FIELD_WINNER_SLOT = "winnerSlot"
        private const val FIELD_P1_SCORE = "player1Score"
        private const val FIELD_P2_SCORE = "player2Score"

        private const val FIELD_HUMAN_WINS = "humanVsCpuWins"
        private const val FIELD_HUMAN_LOSSES = "humanVsCpuLosses"
        private const val FIELD_LATEST_HUMAN_NAME = "latestHumanPlayerName"
        private const val FIELD_CPU_TIERS = "cpuTierStats"
        private const val FIELD_TWO_PLAYER_TOTAL = "twoPlayerTotalMatches"
        private const val FIELD_TWO_PLAYER_STANDINGS = "twoPlayerStandings"
        private const val FIELD_KEY = "key"
        private const val FIELD_DISPLAY_NAME = "displayName"
        private const val FIELD_WINS = "wins"
        private const val FIELD_LOSSES = "losses"
    }
}
