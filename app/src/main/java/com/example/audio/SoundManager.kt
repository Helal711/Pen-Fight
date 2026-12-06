package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.SoundPool
import androidx.compose.runtime.staticCompositionLocalOf
import com.example.settings.AudioSettings

/**
 * Local sound effect catalog mapped to bundled Android res/raw/ asset names.
 */
enum class SoundEffect(val rawResourceName: String) {
    BUTTON_TAP("sfx_button_tap"),
    PEN_FLICK("sfx_pen_flick"),
    PEN_COLLISION("sfx_pen_collision"),
    PEN_FALLING("sfx_pen_falling"),
    ROUND_VICTORY("sfx_round_victory"),
    MATCH_VICTORY("sfx_match_victory"),
    COIN_COLLECT("sfx_coin_collect"),
    PEN_UNLOCK("sfx_pen_unlock"),
    SCHOOL_BELL("sfx_school_bell")
}

interface GameSoundPlayer {
    fun playSfx(effect: SoundEffect)
    fun applySettings(settings: AudioSettings)
    fun onAppForegrounded()
    fun onAppBackgrounded()
    fun missingRawAssets(): List<String>
    fun release()
}

object NoOpSoundPlayer : GameSoundPlayer {
    override fun playSfx(effect: SoundEffect) = Unit
    override fun applySettings(settings: AudioSettings) = Unit
    override fun onAppForegrounded() = Unit
    override fun onAppBackgrounded() = Unit
    override fun missingRawAssets(): List<String> = emptyList()
    override fun release() = Unit
}

val LocalSoundPlayer = staticCompositionLocalOf<GameSoundPlayer> { NoOpSoundPlayer }

/**
 * Local Android audio engine backed by SoundPool (SFX) and MediaPlayer (looping BGM).
 *
 * Automatically detects and loads bundled files from `app/src/main/res/raw/` without
 * crashing if studio audio assets are not yet present, and accurately reports any missing
 * raw assets via [missingRawAssets].
 */
class SoundManager(
    context: Context,
    initialSettings: AudioSettings = AudioSettings()
) : GameSoundPlayer {

    private val appContext = context.applicationContext
    private val lock = Any()

    private var settings: AudioSettings = initialSettings.sanitized()
    private var isForegrounded: Boolean = true
    private var isReleased: Boolean = false

    private val soundPool: SoundPool
    private val soundIdByEffect = mutableMapOf<SoundEffect, Int>()
    private val loadedSoundIds = mutableSetOf<Int>()
    private val missingAssets = mutableListOf<String>()

    private var bgmResId: Int = 0
    private var musicPlayer: MediaPlayer? = null

    init {
        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        soundPool = SoundPool.Builder()
            .setMaxStreams(MAX_SFX_STREAMS)
            .setAudioAttributes(attributes)
            .build()

        soundPool.setOnLoadCompleteListener { _, sampleId, status ->
            synchronized(lock) {
                if (status == 0 && !isReleased) {
                    loadedSoundIds.add(sampleId)
                }
            }
        }

        // Resolve local SFX assets in res/raw/
        SoundEffect.entries.forEach { effect ->
            val resId = resolveRawResourceId(effect.rawResourceName)
            if (resId != 0) {
                val sampleId = soundPool.load(appContext, resId, 1)
                soundIdByEffect[effect] = sampleId
            } else {
                missingAssets.add("res/raw/${effect.rawResourceName}.wav")
            }
        }

        // Resolve optional looping background music asset in res/raw/
        bgmResId = resolveRawResourceId(BGM_RAW_RESOURCE_NAME)
        if (bgmResId == 0) {
            missingAssets.add("res/raw/$BGM_RAW_RESOURCE_NAME.ogg")
        } else if (settings.musicEnabled) {
            ensureMusicStartedLocked()
        }
    }

    override fun playSfx(effect: SoundEffect) {
        synchronized(lock) {
            if (isReleased || !isForegrounded || !settings.sfxEnabled) return
            val volume = settings.sfxVolume.coerceIn(0f, 1f)
            if (volume <= 0.001f) return
            val sampleId = soundIdByEffect[effect] ?: return
            if (sampleId !in loadedSoundIds) return
            soundPool.play(sampleId, volume, volume, 1, 0, 1.0f)
        }
    }

    override fun applySettings(settings: AudioSettings) {
        synchronized(lock) {
            if (isReleased) return
            this.settings = settings.sanitized()
            val musicVol = this.settings.musicVolume.coerceIn(0f, 1f)

            if (!this.settings.musicEnabled || musicVol <= 0.001f) {
                pauseMusicLocked()
            } else if (isForegrounded && bgmResId != 0) {
                ensureMusicStartedLocked()
                musicPlayer?.setVolume(musicVol, musicVol)
            } else {
                musicPlayer?.setVolume(musicVol, musicVol)
            }
        }
    }

    override fun onAppForegrounded() {
        synchronized(lock) {
            if (isReleased) return
            isForegrounded = true
            soundPool.autoResume()
            if (settings.musicEnabled && settings.musicVolume > 0.001f && bgmResId != 0) {
                ensureMusicStartedLocked()
            }
        }
    }

    override fun onAppBackgrounded() {
        synchronized(lock) {
            if (isReleased) return
            isForegrounded = false
            soundPool.autoPause()
            pauseMusicLocked()
        }
    }

    override fun missingRawAssets(): List<String> = synchronized(lock) {
        missingAssets.toList()
    }

    override fun release() {
        synchronized(lock) {
            if (isReleased) return
            isReleased = true
            releaseMusicLocked()
            loadedSoundIds.clear()
            soundIdByEffect.clear()
            soundPool.release()
        }
    }

    private fun resolveRawResourceId(rawName: String): Int {
        return appContext.resources.getIdentifier(rawName, "raw", appContext.packageName)
    }

    private fun ensureMusicStartedLocked() {
        if (bgmResId == 0 || isReleased) return
        val existing = musicPlayer
        if (existing != null) {
            val vol = settings.musicVolume.coerceIn(0f, 1f)
            existing.setVolume(vol, vol)
            if (!existing.isPlaying) {
                runCatching { existing.start() }
            }
            return
        }

        // Create at most one MediaPlayer instance to avoid duplicate looping players
        val created = runCatching { MediaPlayer.create(appContext, bgmResId) }.getOrNull() ?: return
        created.isLooping = true
        val vol = settings.musicVolume.coerceIn(0f, 1f)
        created.setVolume(vol, vol)
        musicPlayer = created
        runCatching { created.start() }
    }

    private fun pauseMusicLocked() {
        val existing = musicPlayer ?: return
        if (existing.isPlaying) {
            runCatching { existing.pause() }
        }
    }

    private fun releaseMusicLocked() {
        val existing = musicPlayer ?: return
        runCatching {
            if (existing.isPlaying) existing.stop()
            existing.release()
        }
        musicPlayer = null
    }

    companion object {
        const val BGM_RAW_RESOURCE_NAME = "bgm_classroom_desk"
        private const val MAX_SFX_STREAMS = 6
    }
}
