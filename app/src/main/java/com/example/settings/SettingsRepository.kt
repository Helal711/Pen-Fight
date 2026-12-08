package com.example.settings

import android.content.Context
import com.example.game.LevelProgression
import com.example.ui.viewmodel.AppLanguage

/**
 * Validation & normalization rules for the editable player display name.
 * Supports English and Bengali (and general Unicode) characters, trims outer whitespace,
 * rejects empty/blank names, and enforces the 16-character maximum limit.
 */
object PlayerNameValidator {
    const val DEFAULT_PLAYER_NAME = "Player 1"
    const val MAX_LENGTH = 16

    fun normalizeOrNull(raw: String): String? {
        val trimmed = raw.trim().replace(Regex("\\s+"), " ")
        if (trimmed.isEmpty()) return null
        return trimmed.take(MAX_LENGTH)
    }

    fun sanitizeOrDefault(raw: String?): String {
        if (raw == null) return DEFAULT_PLAYER_NAME
        return normalizeOrNull(raw) ?: DEFAULT_PLAYER_NAME
    }
}

/**
 * Separate local audio configuration for Background Music and Sound Effects.
 */
data class AudioSettings(
    val musicEnabled: Boolean = true,
    val musicVolume: Float = 0.55f,
    val sfxEnabled: Boolean = true,
    val sfxVolume: Float = 0.85f
) {
    fun sanitized(): AudioSettings = copy(
        musicVolume = musicVolume.coerceIn(0f, 1f),
        sfxVolume = sfxVolume.coerceIn(0f, 1f)
    )
}

/**
 * Single source-of-truth local application settings & progression model covering audio,
 * vibration, language, accessibility, arena grid, tutorial completion, editable player name,
 * and persistent level/score progression.
 */
data class AppSettings(
    val audio: AudioSettings = AudioSettings(),
    val vibrationEnabled: Boolean = true,
    val language: AppLanguage = AppLanguage.ENGLISH,
    val reduceMotion: Boolean = false,
    val showCanvasGrid: Boolean = true,
    val tutorialCompleted: Boolean = false,
    val playerName: String = PlayerNameValidator.DEFAULT_PLAYER_NAME,
    val currentLevel: Int = LevelProgression.INITIAL_LEVEL,
    val highestLevelReached: Int = LevelProgression.INITIAL_LEVEL,
    val totalPointsEarned: Int = 0
) {
    fun sanitized(): AppSettings {
        val safeLevel = currentLevel.coerceAtLeast(LevelProgression.INITIAL_LEVEL)
        val safeHighest = highestLevelReached.coerceAtLeast(safeLevel)
        return copy(
            audio = audio.sanitized(),
            playerName = PlayerNameValidator.sanitizeOrDefault(playerName),
            currentLevel = safeLevel,
            highestLevelReached = safeHighest,
            totalPointsEarned = totalPointsEarned.coerceAtLeast(0)
        )
    }
}

interface SettingsPersistence {
    fun loadSettings(): AppSettings
    fun saveSettings(settings: AppSettings)
}

class InMemorySettingsPersistence(
    initialSettings: AppSettings = AppSettings()
) : SettingsPersistence {
    private var stored: AppSettings = initialSettings.sanitized()

    override fun loadSettings(): AppSettings = stored

    override fun saveSettings(settings: AppSettings) {
        stored = settings.sanitized()
    }
}

class SharedPreferencesSettingsPersistence(
    context: Context
) : SettingsPersistence {
    private val prefs = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )

    override fun loadSettings(): AppSettings {
        val musicEnabled = prefs.getBoolean(KEY_MUSIC_ENABLED, true)
        val musicVolume = prefs.getFloat(KEY_MUSIC_VOLUME, 0.55f).coerceIn(0f, 1f)
        val sfxEnabled = prefs.getBoolean(KEY_SFX_ENABLED, true)
        val sfxVolume = prefs.getFloat(KEY_SFX_VOLUME, 0.85f).coerceIn(0f, 1f)
        val vibrationEnabled = prefs.getBoolean(KEY_VIBRATION_ENABLED, true)
        val reduceMotion = prefs.getBoolean(KEY_REDUCE_MOTION, false)
        val showCanvasGrid = prefs.getBoolean(KEY_SHOW_CANVAS_GRID, true)
        val tutorialCompleted = prefs.getBoolean(KEY_TUTORIAL_COMPLETED, false)
        val languageName = prefs.getString(KEY_LANGUAGE, AppLanguage.ENGLISH.name)
        val language = AppLanguage.entries.firstOrNull { it.name == languageName } ?: AppLanguage.ENGLISH
        val playerName = PlayerNameValidator.sanitizeOrDefault(
            prefs.getString(KEY_PLAYER_NAME, PlayerNameValidator.DEFAULT_PLAYER_NAME)
        )
        val currentLevel = prefs.getInt(KEY_CURRENT_LEVEL, LevelProgression.INITIAL_LEVEL)
            .coerceAtLeast(LevelProgression.INITIAL_LEVEL)
        val highestLevel = prefs.getInt(KEY_HIGHEST_LEVEL, currentLevel)
            .coerceAtLeast(currentLevel)
        val totalPoints = prefs.getInt(KEY_TOTAL_POINTS_EARNED, 0).coerceAtLeast(0)

        return AppSettings(
            audio = AudioSettings(
                musicEnabled = musicEnabled,
                musicVolume = musicVolume,
                sfxEnabled = sfxEnabled,
                sfxVolume = sfxVolume
            ),
            vibrationEnabled = vibrationEnabled,
            language = language,
            reduceMotion = reduceMotion,
            showCanvasGrid = showCanvasGrid,
            tutorialCompleted = tutorialCompleted,
            playerName = playerName,
            currentLevel = currentLevel,
            highestLevelReached = highestLevel,
            totalPointsEarned = totalPoints
        ).sanitized()
    }

    override fun saveSettings(settings: AppSettings) {
        val safe = settings.sanitized()
        prefs.edit()
            .putBoolean(KEY_MUSIC_ENABLED, safe.audio.musicEnabled)
            .putFloat(KEY_MUSIC_VOLUME, safe.audio.musicVolume)
            .putBoolean(KEY_SFX_ENABLED, safe.audio.sfxEnabled)
            .putFloat(KEY_SFX_VOLUME, safe.audio.sfxVolume)
            .putBoolean(KEY_VIBRATION_ENABLED, safe.vibrationEnabled)
            .putString(KEY_LANGUAGE, safe.language.name)
            .putBoolean(KEY_REDUCE_MOTION, safe.reduceMotion)
            .putBoolean(KEY_SHOW_CANVAS_GRID, safe.showCanvasGrid)
            .putBoolean(KEY_TUTORIAL_COMPLETED, safe.tutorialCompleted)
            .putString(KEY_PLAYER_NAME, safe.playerName)
            .putInt(KEY_CURRENT_LEVEL, safe.currentLevel)
            .putInt(KEY_HIGHEST_LEVEL, safe.highestLevelReached)
            .putInt(KEY_TOTAL_POINTS_EARNED, safe.totalPointsEarned)
            .apply()
    }

    companion object {
        private const val PREFS_NAME = "pen_fight_settings_prefs"
        private const val KEY_MUSIC_ENABLED = "music_enabled"
        private const val KEY_MUSIC_VOLUME = "music_volume"
        private const val KEY_SFX_ENABLED = "sfx_enabled"
        private const val KEY_SFX_VOLUME = "sfx_volume"
        private const val KEY_VIBRATION_ENABLED = "vibration_enabled"
        private const val KEY_LANGUAGE = "app_language"
        private const val KEY_REDUCE_MOTION = "reduce_motion"
        private const val KEY_SHOW_CANVAS_GRID = "show_canvas_grid"
        private const val KEY_TUTORIAL_COMPLETED = "tutorial_completed"
        private const val KEY_PLAYER_NAME = "player_display_name"
        private const val KEY_CURRENT_LEVEL = "current_level"
        private const val KEY_HIGHEST_LEVEL = "highest_level_reached"
        private const val KEY_TOTAL_POINTS_EARNED = "total_points_earned"
    }
}

/**
 * Single centralized repository managing all locally persisted settings & progression to avoid duplicate stores.
 */
class SettingsRepository(
    private var persistence: SettingsPersistence = InMemorySettingsPersistence()
) {
    private var cached: AppSettings = persistence.loadSettings().sanitized()

    fun attachPersistence(newPersistence: SettingsPersistence): AppSettings {
        persistence = newPersistence
        cached = persistence.loadSettings().sanitized()
        return cached
    }

    fun getSettings(): AppSettings = cached

    fun update(transform: (AppSettings) -> AppSettings): AppSettings {
        val next = transform(cached).sanitized()
        cached = next
        persistence.saveSettings(next)
        return next
    }

    fun setMusicEnabled(enabled: Boolean): AppSettings =
        update { it.copy(audio = it.audio.copy(musicEnabled = enabled)) }

    fun setMusicVolume(volume: Float): AppSettings =
        update { it.copy(audio = it.audio.copy(musicVolume = volume.coerceIn(0f, 1f))) }

    fun setSfxEnabled(enabled: Boolean): AppSettings =
        update { it.copy(audio = it.audio.copy(sfxEnabled = enabled)) }

    fun setSfxVolume(volume: Float): AppSettings =
        update { it.copy(audio = it.audio.copy(sfxVolume = volume.coerceIn(0f, 1f))) }

    fun setVibrationEnabled(enabled: Boolean): AppSettings =
        update { it.copy(vibrationEnabled = enabled) }

    fun setLanguage(language: AppLanguage): AppSettings =
        update { it.copy(language = language) }

    fun setReduceMotion(enabled: Boolean): AppSettings =
        update { it.copy(reduceMotion = enabled) }

    fun setShowCanvasGrid(enabled: Boolean): AppSettings =
        update { it.copy(showCanvasGrid = enabled) }

    fun setTutorialCompleted(completed: Boolean): AppSettings =
        update { it.copy(tutorialCompleted = completed) }

    /**
     * Validates and persists a new player display name.
     * Returns null without modifying state when [rawName] is empty or whitespace-only.
     */
    fun setPlayerName(rawName: String): AppSettings? {
        val normalized = PlayerNameValidator.normalizeOrNull(rawName) ?: return null
        return update { it.copy(playerName = normalized) }
    }

    fun advanceToNextLevel(): AppSettings = update {
        val nextLevel = it.currentLevel + 1
        it.copy(
            currentLevel = nextLevel,
            highestLevelReached = maxOf(it.highestLevelReached, nextLevel)
        )
    }

    fun setCurrentLevel(level: Int): AppSettings = update {
        val safeLevel = level.coerceAtLeast(LevelProgression.INITIAL_LEVEL)
        it.copy(
            currentLevel = safeLevel,
            highestLevelReached = maxOf(it.highestLevelReached, safeLevel)
        )
    }

    fun addEarnedPoints(points: Int): AppSettings {
        val delta = points.coerceAtLeast(0)
        if (delta == 0) return cached
        return update { it.copy(totalPointsEarned = it.totalPointsEarned + delta) }
    }
}
