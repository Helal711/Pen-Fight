package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.SoundPool
import android.os.Build
import android.os.SystemClock
import androidx.compose.runtime.staticCompositionLocalOf
import com.example.R
import com.example.settings.AudioSettings

/**
 * Local sound effect catalog mapped to bundled Android res/raw/ asset names.
 */
enum class SoundEffect(
    val rawResourceName: String,
    val rawResId: Int,
    val cooldownMs: Long
) {
    BUTTON_TAP("sfx_button_tap", R.raw.sfx_button_tap, 35L),
    PEN_FLICK("sfx_pen_flick", R.raw.sfx_pen_flick, 60L),
    PEN_COLLISION("sfx_pen_collision", R.raw.sfx_pen_collision, 75L),
    PEN_STRONG_COLLISION("sfx_pen_strong_collision", R.raw.sfx_pen_strong_collision, 85L),
    DESK_BOUNDARY("sfx_desk_boundary", R.raw.sfx_desk_boundary, 95L),
    PEN_FALLING("sfx_pen_falling", R.raw.sfx_pen_falling, 120L),
    ROUND_VICTORY("sfx_round_victory", R.raw.sfx_round_victory, 150L),
    MATCH_VICTORY("sfx_match_victory", R.raw.sfx_match_victory, 200L),
    COIN_COLLECT("sfx_coin_collect", R.raw.sfx_coin_collect, 80L),
    PEN_UNLOCK("sfx_pen_unlock", R.raw.sfx_pen_unlock, 120L),
    SCHOOL_BELL("sfx_school_bell", R.raw.sfx_school_bell, 200L)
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
 * Features:
 * - Direct compile-time R.raw.* resource references (R8/ProGuard safe, zero missing assets).
 * - Per-effect cooldown throttling preventing overlapping collision/boundary audio stutter.
 * - Proper Android AudioManager audio focus handling (API 24–36) and lifecycle pause/release.
 * - Independent Music and SFX mute/volume controls respected across all game modes.
 */
class SoundManager(
    context: Context,
    initialSettings: AudioSettings = AudioSettings(),
    private val clockMs: () -> Long = { SystemClock.elapsedRealtime() }
) : GameSoundPlayer {

    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val lock = Any()

    private var settings: AudioSettings = initialSettings.sanitized()
    private var isForegrounded: Boolean = true
    private var isReleased: Boolean = false
    private var hasAudioFocus: Boolean = false

    private val soundPool: SoundPool
    private val soundIdByEffect = mutableMapOf<SoundEffect, Int>()
    private val loadedSoundIds = mutableSetOf<Int>()
    private val lastPlayedTimestampByEffect = mutableMapOf<SoundEffect, Long>()
    private val missingAssets = mutableListOf<String>()

    private var bgmResId: Int = 0
    private var musicPlayer: MediaPlayer? = null
    private var audioFocusRequest: AudioFocusRequest? = null

    private val audioFocusChangeListener = AudioManager.OnAudioFocusChangeListener { focusChange ->
        synchronized(lock) {
            if (isReleased) return@synchronized
            when (focusChange) {
                AudioManager.AUDIOFOCUS_LOSS,
                AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                    hasAudioFocus = false
                    pauseMusicLocked()
                }
                AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                    val duckedVol = (settings.musicVolume * 0.25f).coerceIn(0f, 1f)
                    musicPlayer?.setVolume(duckedVol, duckedVol)
                }
                AudioManager.AUDIOFOCUS_GAIN -> {
                    hasAudioFocus = true
                    if (isForegrounded && settings.musicEnabled && settings.musicVolume > 0.001f) {
                        ensureMusicStartedLocked()
                    }
                }
            }
        }
    }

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

        // Load bundled local SFX assets directly from R.raw.*
        SoundEffect.entries.forEach { effect ->
            val resId = resolveSoundEffectResId(effect)
            if (resId != 0) {
                val sampleId = runCatching { soundPool.load(appContext, resId, 1) }.getOrDefault(0)
                if (sampleId != 0) {
                    soundIdByEffect[effect] = sampleId
                } else {
                    missingAssets.add("res/raw/${effect.rawResourceName}.wav")
                }
            } else {
                missingAssets.add("res/raw/${effect.rawResourceName}.wav")
            }
        }

        // Resolve bundled classroom looping background music
        bgmResId = resolveBgmResId()
        if (bgmResId == 0) {
            missingAssets.add("res/raw/$BGM_RAW_RESOURCE_NAME.wav")
        } else if (settings.musicEnabled && settings.musicVolume > 0.001f) {
            requestAudioFocusLocked()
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

            val now = clockMs()
            val lastPlayed = lastPlayedTimestampByEffect[effect]
            if (lastPlayed != null && (now - lastPlayed) in 0 until effect.cooldownMs) {
                return
            }
            lastPlayedTimestampByEffect[effect] = now

            val priority = when (effect) {
                SoundEffect.MATCH_VICTORY, SoundEffect.ROUND_VICTORY, SoundEffect.PEN_STRONG_COLLISION -> 2
                else -> 1
            }
            soundPool.play(sampleId, volume, volume, priority, 0, 1.0f)
        }
    }

    override fun applySettings(settings: AudioSettings) {
        synchronized(lock) {
            if (isReleased) return
            this.settings = settings.sanitized()
            val musicVol = this.settings.musicVolume.coerceIn(0f, 1f)

            if (!this.settings.musicEnabled || musicVol <= 0.001f) {
                pauseMusicLocked()
                abandonAudioFocusLocked()
            } else if (isForegrounded && bgmResId != 0) {
                requestAudioFocusLocked()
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
                requestAudioFocusLocked()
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
            abandonAudioFocusLocked()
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
            abandonAudioFocusLocked()
            loadedSoundIds.clear()
            soundIdByEffect.clear()
            lastPlayedTimestampByEffect.clear()
            soundPool.release()
        }
    }

    private fun resolveSoundEffectResId(effect: SoundEffect): Int {
        if (effect.rawResId != 0) return effect.rawResId
        return appContext.resources.getIdentifier(effect.rawResourceName, "raw", appContext.packageName)
    }

    private fun resolveBgmResId(): Int {
        if (BGM_RAW_RES_ID != 0) return BGM_RAW_RES_ID
        return appContext.resources.getIdentifier(BGM_RAW_RESOURCE_NAME, "raw", appContext.packageName)
    }

    @Suppress("DEPRECATION")
    private fun requestAudioFocusLocked() {
        val manager = audioManager ?: return
        if (hasAudioFocus) return
        val result = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build()
            val req = audioFocusRequest ?: AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(attrs)
                .setWillPauseWhenDucked(false)
                .setOnAudioFocusChangeListener(audioFocusChangeListener)
                .build()
                .also { audioFocusRequest = it }
            runCatching { manager.requestAudioFocus(req) }.getOrDefault(AudioManager.AUDIOFOCUS_REQUEST_FAILED)
        } else {
            runCatching {
                manager.requestAudioFocus(
                    audioFocusChangeListener,
                    AudioManager.STREAM_MUSIC,
                    AudioManager.AUDIOFOCUS_GAIN
                )
            }.getOrDefault(AudioManager.AUDIOFOCUS_REQUEST_FAILED)
        }
        hasAudioFocus = result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
    }

    @Suppress("DEPRECATION")
    private fun abandonAudioFocusLocked() {
        val manager = audioManager ?: return
        if (!hasAudioFocus && audioFocusRequest == null) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            audioFocusRequest?.let { req ->
                runCatching { manager.abandonAudioFocusRequest(req) }
            }
        } else {
            runCatching { manager.abandonAudioFocus(audioFocusChangeListener) }
        }
        hasAudioFocus = false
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
        val BGM_RAW_RES_ID: Int = R.raw.bgm_classroom_desk
        private const val MAX_SFX_STREAMS = 8
    }
}
