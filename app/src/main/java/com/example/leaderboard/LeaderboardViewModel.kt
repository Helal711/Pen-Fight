package com.example.leaderboard

import androidx.lifecycle.ViewModel
import com.example.game.result.MatchResult
import com.example.settings.PlayerNameValidator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * ViewModel exposing offline Weekly & All-Time leaderboard rankings and local 2-Player desk stats.
 */
class LeaderboardViewModel(
    initialPersistence: LeaderboardPersistence = InMemoryLeaderboardPersistence(),
    clockMillis: () -> Long = { System.currentTimeMillis() }
) : ViewModel() {

    private val repository = LeaderboardRepository(
        persistence = initialPersistence,
        clockMillis = clockMillis
    )
    private var persistenceAttached = false
    private var currentTab: LeaderboardTab = LeaderboardTab.WEEKLY
    private var activePlayerName: String = PlayerNameValidator.DEFAULT_PLAYER_NAME

    private val _uiState = MutableStateFlow(
        repository.buildUiState(tab = currentTab, currentPlayerName = activePlayerName)
    )
    val uiState: StateFlow<LeaderboardUiState> = _uiState.asStateFlow()

    fun attachPersistence(persistence: LeaderboardPersistence, playerName: String = activePlayerName) {
        if (persistenceAttached) return
        persistenceAttached = true
        activePlayerName = PlayerNameValidator.sanitizeOrDefault(playerName)
        repository.attachPersistence(persistence)
        refreshState()
    }

    /**
     * Reflects an edited player display name across Leaderboard tabs immediately
     * without resetting or erasing any recorded match statistics.
     */
    fun updatePlayerName(playerName: String) {
        val safeName = PlayerNameValidator.sanitizeOrDefault(playerName)
        if (activePlayerName == safeName) return
        activePlayerName = safeName
        refreshState()
    }

    fun selectTab(tab: LeaderboardTab) {
        if (currentTab == tab) return
        currentTab = tab
        refreshState()
    }

    fun recordCompletedMatch(result: MatchResult, timestampMillis: Long? = null): Boolean {
        val inserted = if (timestampMillis != null) {
            repository.recordMatchResult(result, timestampMillis)
        } else {
            repository.recordMatchResult(result)
        }
        if (inserted) {
            refreshState()
        }
        return inserted
    }

    fun refreshState() {
        _uiState.value = repository.buildUiState(
            tab = currentTab,
            currentPlayerName = activePlayerName
        )
    }
}
