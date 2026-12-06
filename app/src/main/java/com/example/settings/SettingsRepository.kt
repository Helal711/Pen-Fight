package com.example.settings

import android.content.Context
import com.example.ui.viewmodel.AppLanguage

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
 * Single source-of-truth local application settings model covering audio, vibration,
 * language, accessibility, arena grid, and first-run tutorial completion.
 */
data class AppSettings(
    val audio: AudioSettings = AudioSettings(),
    val vibrationEnabled: Boolean = true,
    val language: AppLanguage = AppLanguage.ENGLISH,
    val reduceMotion: Boolean = false,
    val showCanvasGrid: Boolean = true,
    val tutorialCompleted: Boolean = false
) {
    fun sanitized(): AppSettings = copy(audio = audio.sanitized())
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
            tutorialCompleted = tutorialCompleted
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
    }
}

/**
 * Single centralized repository managing all locally persisted settings to avoid duplicate stores.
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
}
