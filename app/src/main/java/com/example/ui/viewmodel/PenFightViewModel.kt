package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import com.example.game.result.InMemoryWalletPersistence
import com.example.game.result.RewardClaimManager
import com.example.game.result.RewardClaimOutcome
import com.example.game.result.WalletPersistence
import com.example.settings.AppSettings
import com.example.settings.InMemorySettingsPersistence
import com.example.settings.SettingsPersistence
import com.example.settings.SettingsRepository
import com.example.shop.PenCatalog
import com.example.shop.WalletDeductionOutcome
import com.example.shop.WalletTransactionGateway
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class AppLanguage {
    ENGLISH,
    BANGLA
}

enum class GameMode {
    VS_CPU,
    TWO_PLAYER
}

enum class CpuDifficulty(
    val cpuNameEn: String,
    val cpuNameBn: String
) {
    EASY(cpuNameEn = "Rookie CPU", cpuNameBn = "নবীন সিপিইউ"),
    MEDIUM(cpuNameEn = "Desk Rival CPU", cpuNameBn = "ডেস্ক প্রতিদ্বন্দ্বী"),
    HARD(cpuNameEn = "Master Pen CPU", cpuNameBn = "মাস্টার পেন সিপিইউ");

    fun autoCpuName(language: AppLanguage): String = when (language) {
        AppLanguage.ENGLISH -> cpuNameEn
        AppLanguage.BANGLA -> cpuNameBn
    }
}

data class MatchConfig(
    val mode: GameMode,
    val player1Name: String,
    val player2Name: String,
    val cpuDifficulty: CpuDifficulty? = null,
    val equippedPenId: String = PenCatalog.CLASSIC_BALL_PEN_ID,
    val player2PenId: String? = null
)

data class PenFightUiState(
    val settings: AppSettings = AppSettings(),
    val settingsLoadedFromDisk: Boolean = false,
    // Player profile & locally persisted wallet state
    val playerName: String = "Desk Champ",
    val coinBalance: Int = WalletPersistence.DEFAULT_INITIAL_COINS,
    // Mode Selection Bottom Sheet state
    val isModeSheetOpen: Boolean = false,
    val selectedMode: GameMode = GameMode.VS_CPU,
    val selectedDifficulty: CpuDifficulty = CpuDifficulty.MEDIUM,
    val player1Input: String = "",
    val player2Input: String = "",
    val showTwoPlayerValidation: Boolean = false,
    // Active configured matchup + session nonce for Play Again resets
    val activeMatchConfig: MatchConfig? = null,
    val matchSessionNonce: Int = 0
) {
    val language: AppLanguage
        get() = settings.language

    val showCanvasGrid: Boolean
        get() = settings.showCanvasGrid

    val reduceMotion: Boolean
        get() = settings.reduceMotion

    val vibrationEnabled: Boolean
        get() = settings.vibrationEnabled

    val tutorialCompleted: Boolean
        get() = settings.tutorialCompleted

    val autoCpuName: String
        get() = selectedDifficulty.autoCpuName(language)

    val isPlayer1InputValid: Boolean
        get() = player1Input.trim().isNotEmpty()

    val isPlayer2InputValid: Boolean
        get() = player2Input.trim().isNotEmpty()

    val canStartSelectedMode: Boolean
        get() = when (selectedMode) {
            GameMode.VS_CPU -> true
            GameMode.TWO_PLAYER -> isPlayer1InputValid && isPlayer2InputValid
        }
}

class PenFightViewModel(
    initialPersistence: WalletPersistence = InMemoryWalletPersistence(),
    initialSettingsPersistence: SettingsPersistence = InMemorySettingsPersistence()
) : ViewModel() {

    private val walletLock = Any()
    private var walletPersistence: WalletPersistence = initialPersistence
    private var claimManager = RewardClaimManager(initialPersistence)
    private var persistenceAttached = false

    val settingsRepository: SettingsRepository = SettingsRepository(initialSettingsPersistence)
    private var settingsPersistenceAttached = false

    private val _uiState = MutableStateFlow(
        PenFightUiState(
            settings = settingsRepository.getSettings(),
            coinBalance = claimManager.loadInitialBalance()
        )
    )
    val uiState: StateFlow<PenFightUiState> = _uiState.asStateFlow()

    val walletGateway: WalletTransactionGateway = object : WalletTransactionGateway {
        override fun currentBalance(): Int = synchronized(walletLock) {
            _uiState.value.coinBalance
        }

        override fun deductExactCoins(amount: Int): WalletDeductionOutcome =
            deductCoinsExact(amount)
    }

    /**
     * Attaches Android SharedPreferences wallet persistence once at startup.
     */
    fun attachPersistence(persistence: WalletPersistence) {
        synchronized(walletLock) {
            if (persistenceAttached) return
            persistenceAttached = true
            walletPersistence = persistence
            claimManager = RewardClaimManager(persistence)
            val persistedBalance = claimManager.loadInitialBalance()
            _uiState.update { it.copy(coinBalance = persistedBalance) }
        }
    }

    /**
     * Attaches Android SharedPreferences settings persistence once at startup so audio,
     * language, vibration, Reduce Motion, grid, and tutorial completion persist locally.
     */
    fun attachSettingsPersistence(persistence: SettingsPersistence) {
        if (settingsPersistenceAttached) return
        settingsPersistenceAttached = true
        val loaded = settingsRepository.attachPersistence(persistence)
        _uiState.update {
            it.copy(
                settings = loaded,
                settingsLoadedFromDisk = true
            )
        }
    }

    // Settings mutations (single centralized SettingsRepository)

    fun setMusicEnabled(enabled: Boolean) {
        val updated = settingsRepository.setMusicEnabled(enabled)
        _uiState.update { it.copy(settings = updated) }
    }

    fun setMusicVolume(volume: Float) {
        val updated = settingsRepository.setMusicVolume(volume)
        _uiState.update { it.copy(settings = updated) }
    }

    fun setSfxEnabled(enabled: Boolean) {
        val updated = settingsRepository.setSfxEnabled(enabled)
        _uiState.update { it.copy(settings = updated) }
    }

    fun setSfxVolume(volume: Float) {
        val updated = settingsRepository.setSfxVolume(volume)
        _uiState.update { it.copy(settings = updated) }
    }

    fun setVibrationEnabled(enabled: Boolean) {
        val updated = settingsRepository.setVibrationEnabled(enabled)
        _uiState.update { it.copy(settings = updated) }
    }

    fun setLanguage(language: AppLanguage) {
        val updated = settingsRepository.setLanguage(language)
        _uiState.update { it.copy(settings = updated) }
    }

    fun toggleLanguage() {
        val next = if (_uiState.value.language == AppLanguage.ENGLISH) {
            AppLanguage.BANGLA
        } else {
            AppLanguage.ENGLISH
        }
        setLanguage(next)
    }

    fun setShowCanvasGrid(enabled: Boolean) {
        val updated = settingsRepository.setShowCanvasGrid(enabled)
        _uiState.update { it.copy(settings = updated) }
    }

    fun toggleCanvasGrid() {
        setShowCanvasGrid(!_uiState.value.showCanvasGrid)
    }

    fun setReduceMotion(enabled: Boolean) {
        val updated = settingsRepository.setReduceMotion(enabled)
        _uiState.update { it.copy(settings = updated) }
    }

    fun markTutorialCompleted() {
        val updated = settingsRepository.setTutorialCompleted(true)
        _uiState.update { it.copy(settings = updated) }
    }

    fun openModeSheet() {
        _uiState.update {
            it.copy(
                isModeSheetOpen = true,
                showTwoPlayerValidation = false
            )
        }
    }

    fun dismissModeSheet() {
        _uiState.update {
            it.copy(
                isModeSheetOpen = false,
                showTwoPlayerValidation = false
            )
        }
    }

    fun selectGameMode(mode: GameMode) {
        _uiState.update {
            it.copy(
                selectedMode = mode,
                showTwoPlayerValidation = false
            )
        }
    }

    fun selectCpuDifficulty(difficulty: CpuDifficulty) {
        _uiState.update { it.copy(selectedDifficulty = difficulty) }
    }

    fun updatePlayer1Input(value: String) {
        val sanitized = value.take(MAX_PLAYER_NAME_LENGTH)
        _uiState.update { it.copy(player1Input = sanitized) }
    }

    fun updatePlayer2Input(value: String) {
        val sanitized = value.take(MAX_PLAYER_NAME_LENGTH)
        _uiState.update { it.copy(player2Input = sanitized) }
    }

    /**
     * Validates current mode configuration, stores the MatchConfig, bumps session nonce,
     * closes the sheet, and returns true only when navigation to the Arena Stage is allowed.
     */
    fun confirmAndStartMatch(
        equippedPenId: String = PenCatalog.CLASSIC_BALL_PEN_ID,
        player2PenId: String? = null
    ): Boolean {
        val current = _uiState.value
        return when (current.selectedMode) {
            GameMode.VS_CPU -> {
                val config = MatchConfig(
                    mode = GameMode.VS_CPU,
                    player1Name = current.playerName,
                    player2Name = current.autoCpuName,
                    cpuDifficulty = current.selectedDifficulty,
                    equippedPenId = equippedPenId,
                    player2PenId = player2PenId
                )
                _uiState.update {
                    it.copy(
                        activeMatchConfig = config,
                        matchSessionNonce = it.matchSessionNonce + 1,
                        isModeSheetOpen = false,
                        showTwoPlayerValidation = false
                    )
                }
                true
            }

            GameMode.TWO_PLAYER -> {
                val p1 = current.player1Input.trim()
                val p2 = current.player2Input.trim()
                if (p1.isEmpty() || p2.isEmpty()) {
                    _uiState.update { it.copy(showTwoPlayerValidation = true) }
                    false
                } else {
                    val config = MatchConfig(
                        mode = GameMode.TWO_PLAYER,
                        player1Name = p1,
                        player2Name = p2,
                        cpuDifficulty = null,
                        equippedPenId = equippedPenId,
                        player2PenId = player2PenId
                    )
                    _uiState.update {
                        it.copy(
                            activeMatchConfig = config,
                            matchSessionNonce = it.matchSessionNonce + 1,
                            isModeSheetOpen = false,
                            showTwoPlayerValidation = false
                        )
                    }
                    true
                }
            }
        }
    }

    /**
     * Reuses the existing MatchConfig (preserving game mode and CPU difficulty),
     * refreshes equippedPenId if provided, and bumps matchSessionNonce for a new match.
     */
    fun preparePlayAgainSession(equippedPenId: String? = null) {
        _uiState.update { state ->
            val updatedConfig = state.activeMatchConfig?.let { existing ->
                if (equippedPenId != null) existing.copy(equippedPenId = equippedPenId) else existing
            }
            state.copy(
                activeMatchConfig = updatedConfig,
                matchSessionNonce = state.matchSessionNonce + 1
            )
        }
    }

    /**
     * Atomically deducts exact virtual coins from the persisted wallet.
     * Rejects negative amounts and insufficient balances so the wallet can never go negative.
     */
    fun deductCoinsExact(amount: Int): WalletDeductionOutcome = synchronized(walletLock) {
        val current = _uiState.value.coinBalance.coerceAtLeast(0)
        if (amount < 0 || current < amount) {
            return@synchronized WalletDeductionOutcome(
                succeeded = false,
                previousBalance = current,
                remainingBalance = current
            )
        }
        val remaining = (current - amount).coerceAtLeast(0)
        if (amount > 0) {
            walletPersistence.saveCoinBalance(remaining)
            _uiState.update { it.copy(coinBalance = remaining) }
        }
        WalletDeductionOutcome(
            succeeded = true,
            previousBalance = current,
            remainingBalance = remaining
        )
    }

    /**
     * Claims a completed match reward once per unique matchId and persists the updated wallet balance.
     */
    fun claimMatchReward(
        matchId: String,
        rewardCoins: Int,
        isMatchCompleted: Boolean
    ): RewardClaimOutcome = synchronized(walletLock) {
        val currentBalance = _uiState.value.coinBalance
        val outcome = claimManager.tryClaim(
            matchId = matchId,
            rewardCoins = rewardCoins,
            currentBalance = currentBalance,
            isMatchCompleted = isMatchCompleted
        )
        if (outcome.wasClaimedNow && outcome.updatedBalance != currentBalance) {
            _uiState.update { it.copy(coinBalance = outcome.updatedBalance) }
        }
        outcome
    }

    fun isMatchRewardClaimed(matchId: String): Boolean = claimManager.isMatchClaimed(matchId)

    companion object {
        private const val MAX_PLAYER_NAME_LENGTH = 20
    }
}
