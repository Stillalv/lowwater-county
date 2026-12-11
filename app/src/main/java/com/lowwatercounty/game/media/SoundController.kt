package com.lowwatercounty.game.media

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.SoundPool
import android.os.Handler
import android.os.Looper
import com.lowwatercounty.game.data.UserPrefs
import com.lowwatercounty.game.sim.BgmTrack
import com.lowwatercounty.game.sim.GameState
import com.lowwatercounty.game.sim.LocationId
import com.lowwatercounty.game.sim.SfxCue
import com.lowwatercounty.game.sim.WeatherType

class SoundController(
    context: Context,
    private val prefs: UserPrefs
) {
    private val appContext = context.applicationContext
    private val handler = Handler(Looper.getMainLooper())
    private var bgmPlayer: MediaPlayer? = null
    private var currentBgmTrack: BgmTrack? = null
    private var ambientPlayer: MediaPlayer? = null
    private var currentAmbientLocation: LocationId? = null
    private var isForegrounded = false
    private var fadeRunnable: Runnable? = null

    private val soundPool: SoundPool = SoundPool.Builder()
        .setMaxStreams(6)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        )
        .build()

    private val loadedSfx = mutableMapOf<SfxCue, Int>()

    init {
        for (cue in SfxCue.entries) {
            try {
                appContext.assets.openFd(cue.asset).use { afd ->
                    loadedSfx[cue] = soundPool.load(afd, 1)
                }
            } catch (_: Exception) {
                // Keep gameplay silent-safe if audio hardware rejects a decode.
            }
        }
    }

    fun onResumeTitle() {
        isForegrounded = true
        releaseAmbient()
        updateBgm(BgmTrack.TITLE)
    }

    fun onResumeGameplay(state: GameState) {
        isForegrounded = true
        updateBgm(bgmTrackForState(state))
        updateAmbient(state.location)
    }

    fun onResume(location: LocationId) {
        isForegrounded = true
        updateAmbient(location)
    }

    fun onPause() {
        isForegrounded = false
        releaseBgm()
        releaseAmbient()
    }

    fun syncAudio(isInTitleOrLoading: Boolean, state: GameState, isLoading: Boolean = false) {
        if (!isForegrounded) return
        if (isLoading) {
            // Let the warm game-start stinger breathe cleanly during loading transition
            releaseAmbient()
            releaseBgm()
            return
        }
        if (isInTitleOrLoading) {
            releaseAmbient()
            updateBgm(BgmTrack.TITLE)
        } else {
            updateBgm(bgmTrackForState(state))
            updateAmbient(state.location)
        }
    }

    fun updateBgm(track: BgmTrack?) {
        if (!isForegrounded || !prefs.musicEnabled || track == null) {
            releaseBgm()
            refreshAmbientDucking()
            return
        }
        if (currentBgmTrack == track && bgmPlayer?.isPlaying == true) {
            refreshAmbientDucking()
            return
        }
        releaseBgm()
        try {
            val mp = MediaPlayer()
            appContext.assets.openFd(track.asset).use { afd ->
                mp.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
            }
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            mp.isLooping = true
            mp.setVolume(0.02f, 0.02f)
            mp.prepare()
            mp.start()
            bgmPlayer = mp
            currentBgmTrack = track
            startBgmFadeIn(mp, targetVolume = if (track == BgmTrack.TITLE) 0.44f else 0.34f)
            refreshAmbientDucking()
        } catch (_: Exception) {
            releaseBgm()
        }
    }

    fun updateAmbient(location: LocationId) {
        if (!isForegrounded || !prefs.ambientEnabled) {
            releaseAmbient()
            return
        }
        val vol = ambientVolume()
        if (currentAmbientLocation == location && ambientPlayer?.isPlaying == true) {
            try {
                ambientPlayer?.setVolume(vol, vol)
            } catch (_: Exception) {
            }
            return
        }
        releaseAmbient()
        try {
            val mp = MediaPlayer()
            appContext.assets.openFd(location.ambientAsset).use { afd ->
                mp.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
            }
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            mp.isLooping = true
            mp.setVolume(vol, vol)
            mp.prepare()
            mp.start()
            ambientPlayer = mp
            currentAmbientLocation = location
        } catch (_: Exception) {
            releaseAmbient()
        }
    }

    fun playSfx(cue: SfxCue?) {
        if (cue == null || !prefs.sfxEnabled || !isForegrounded) return
        val id = loadedSfx[cue] ?: return
        val vol = if (cue == SfxCue.GAME_START) 0.80f else 0.65f
        soundPool.play(id, vol, vol, 1, 0, 1.0f)
    }

    fun release() {
        releaseBgm()
        releaseAmbient()
        soundPool.release()
    }

    private fun ambientVolume(): Float =
        if (prefs.musicEnabled && currentBgmTrack != null) 0.14f else 0.22f

    private fun refreshAmbientDucking() {
        val vol = ambientVolume()
        try {
            ambientPlayer?.setVolume(vol, vol)
        } catch (_: Exception) {
        }
    }

    private fun startBgmFadeIn(player: MediaPlayer, targetVolume: Float) {
        fadeRunnable?.let { handler.removeCallbacks(it) }
        var step = 0
        val steps = 10
        val r = object : Runnable {
            override fun run() {
                if (bgmPlayer !== player) return
                step++
                val v = (targetVolume * (step.toFloat() / steps.toFloat())).coerceAtMost(targetVolume)
                try {
                    player.setVolume(v, v)
                } catch (_: Exception) {
                    return
                }
                if (step < steps) {
                    handler.postDelayed(this, 60L)
                }
            }
        }
        fadeRunnable = r
        handler.postDelayed(r, 60L)
    }

    private fun releaseBgm() {
        fadeRunnable?.let { handler.removeCallbacks(it) }
        fadeRunnable = null
        try {
            bgmPlayer?.stop()
        } catch (_: Exception) {
        }
        try {
            bgmPlayer?.release()
        } catch (_: Exception) {
        }
        bgmPlayer = null
        currentBgmTrack = null
    }

    private fun releaseAmbient() {
        try {
            ambientPlayer?.stop()
        } catch (_: Exception) {
        }
        try {
            ambientPlayer?.release()
        } catch (_: Exception) {
        }
        ambientPlayer = null
        currentAmbientLocation = null
    }

    companion object {
        fun bgmTrackForState(state: GameState): BgmTrack =
            if (state.weather == WeatherType.RAIN || state.minuteOfDay >= 17 * 60 || state.minuteOfDay < 7 * 60) {
                BgmTrack.VALLEY_NIGHT
            } else {
                BgmTrack.VALLEY_DAY
            }
    }
}
