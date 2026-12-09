package com.lowwatercounty.game.media

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.SoundPool
import com.lowwatercounty.game.data.UserPrefs
import com.lowwatercounty.game.sim.LocationId
import com.lowwatercounty.game.sim.SfxCue

class SoundController(
    context: Context,
    private val prefs: UserPrefs
) {
    private val appContext = context.applicationContext
    private var ambientPlayer: MediaPlayer? = null
    private var currentAmbientLocation: LocationId? = null
    private var isForegrounded = false

    private val soundPool: SoundPool = SoundPool.Builder()
        .setMaxStreams(4)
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

    fun onResume(location: LocationId) {
        isForegrounded = true
        updateAmbient(location)
    }

    fun onPause() {
        isForegrounded = false
        releaseAmbient()
    }

    fun updateAmbient(location: LocationId) {
        if (!isForegrounded || !prefs.ambientEnabled) {
            releaseAmbient()
            return
        }
        if (currentAmbientLocation == location && ambientPlayer?.isPlaying == true) return
        releaseAmbient()
        try {
            val mp = MediaPlayer()
            appContext.assets.openFd(location.ambientAsset).use { afd ->
                mp.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
            }
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_AMBIENT)
                    .build()
            )
            mp.isLooping = true
            mp.setVolume(0.22f, 0.22f)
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
        soundPool.play(id, 0.65f, 0.65f, 1, 0, 1.0f)
    }

    fun release() {
        releaseAmbient()
        soundPool.release()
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
}
