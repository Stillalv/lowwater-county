package com.lowwatercounty.game.media

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.SoundPool
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import com.lowwatercounty.game.data.UserPrefs
import com.lowwatercounty.game.sim.BgmTrack
import com.lowwatercounty.game.sim.GameState
import com.lowwatercounty.game.sim.LocationId
import com.lowwatercounty.game.sim.SfxCue
import com.lowwatercounty.game.sim.WeatherType
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors

enum class UiSfx {
    SELECT,
    TAB,
    CONFIRM,
    BACK,
    TOGGLE_ON,
    TOGGLE_OFF
}

class SoundController(
    context: Context,
    private val prefs: UserPrefs
) {
    private val appContext = context.applicationContext
    private val handler = Handler(Looper.getMainLooper())
    private val loadExecutor = Executors.newSingleThreadExecutor()

    private var bgmPlayer: MediaPlayer? = null
    private var currentBgmTrack: BgmTrack? = null
    private var bgmPrepared = false
    private var bgmGeneration = 0

    private var ambientPlayer: MediaPlayer? = null
    private var currentAmbientLocation: LocationId? = null
    private var ambientPrepared = false
    private var ambientGeneration = 0

    private var isForegrounded = false
    private var isReleased = false
    private var fadeRunnable: Runnable? = null

    // Cached volume & enable prefs so rapid button taps never touch SharedPreferences synchronously
    @Volatile private var cachedSfxEnabled: Boolean = prefs.sfxEnabled
    @Volatile private var cachedMusicEnabled: Boolean = prefs.musicEnabled
    @Volatile private var cachedAmbientEnabled: Boolean = prefs.ambientEnabled
    @Volatile private var cachedSfxVolPct: Int = prefs.sfxVolume
    @Volatile private var cachedMusicVolPct: Int = prefs.musicVolume
    @Volatile private var cachedAmbientVolPct: Int = prefs.ambientVolume

    private var lastUiSfxMs = 0L

    private val soundPool: SoundPool = SoundPool.Builder()
        .setMaxStreams(10)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        )
        .build()

    private val loadedSfx = ConcurrentHashMap<SfxCue, Int>()
    private val readySoundIds = ConcurrentHashMap.newKeySet<Int>()

    init {
        soundPool.setOnLoadCompleteListener { _, sampleId, status ->
            if (status == 0) {
                readySoundIds.add(sampleId)
            }
        }
        // Preload UI clicks immediately, then stream remaining SFX off the UI thread for zero startup jank!
        preloadCue(SfxCue.UI_CONFIRM)
        preloadCue(SfxCue.UI_BACK)
        loadExecutor.execute {
            for (cue in SfxCue.entries) {
                if (isReleased) break
                if (cue == SfxCue.UI_CONFIRM || cue == SfxCue.UI_BACK) continue
                preloadCue(cue)
            }
        }
    }

    private fun preloadCue(cue: SfxCue) {
        if (isReleased || loadedSfx.containsKey(cue)) return
        try {
            appContext.assets.openFd(cue.asset).use { afd ->
                val id = soundPool.load(afd, 1)
                if (id != 0) {
                    loadedSfx[cue] = id
                }
            }
        } catch (_: Exception) {
            // Keep gameplay silent-safe if audio hardware rejects a decode.
        }
    }

    fun refreshCachedPrefs() {
        cachedSfxEnabled = prefs.sfxEnabled
        cachedMusicEnabled = prefs.musicEnabled
        cachedAmbientEnabled = prefs.ambientEnabled
        cachedSfxVolPct = prefs.sfxVolume
        cachedMusicVolPct = prefs.musicVolume
        cachedAmbientVolPct = prefs.ambientVolume
    }

    fun applyVolumes() {
        refreshCachedPrefs()
        val track = currentBgmTrack
        if (cachedMusicEnabled && cachedMusicVolPct > 0 && track != null && bgmPrepared) {
            fadeRunnable?.let { handler.removeCallbacks(it) }
            fadeRunnable = null
            val v = effectiveMusicVolume(track)
            try {
                bgmPlayer?.setVolume(v, v)
            } catch (_: Exception) {
            }
        } else if (!cachedMusicEnabled || cachedMusicVolPct <= 0) {
            releaseBgm()
        }

        if (cachedAmbientEnabled && cachedAmbientVolPct > 0 && ambientPrepared) {
            val av = effectiveAmbientVolume()
            try {
                ambientPlayer?.setVolume(av, av)
            } catch (_: Exception) {
            }
        } else if (!cachedAmbientEnabled || cachedAmbientVolPct <= 0) {
            releaseAmbient()
        }
    }

    fun onResumeTitle() {
        refreshCachedPrefs()
        isForegrounded = true
        releaseAmbient()
        updateBgm(BgmTrack.TITLE)
    }

    fun onResumeGameplay(state: GameState) {
        refreshCachedPrefs()
        isForegrounded = true
        updateBgm(bgmTrackForState(state))
        updateAmbient(state.location)
    }

    fun onResume(location: LocationId) {
        refreshCachedPrefs()
        isForegrounded = true
        updateAmbient(location)
    }

    fun onPause() {
        isForegrounded = false
        releaseBgm()
        releaseAmbient()
    }

    fun syncAudio(isInTitleOrLoading: Boolean, state: GameState, isLoading: Boolean = false) {
        refreshCachedPrefs()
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
        refreshCachedPrefs()
        if (!isForegrounded || !cachedMusicEnabled || cachedMusicVolPct <= 0 || track == null) {
            releaseBgm()
            refreshAmbientDucking()
            return
        }
        if (currentBgmTrack == track && bgmPlayer != null) {
            if (bgmPrepared) {
                val target = effectiveMusicVolume(track)
                try {
                    bgmPlayer?.setVolume(target, target)
                    if (bgmPlayer?.isPlaying == false) bgmPlayer?.start()
                } catch (_: Exception) {
                }
            }
            refreshAmbientDucking()
            return
        }
        releaseBgm()
        val gen = ++bgmGeneration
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
            mp.setVolume(0.01f, 0.01f)
            mp.setOnPreparedListener { readyMp ->
                if (isReleased || !isForegrounded || gen != bgmGeneration || bgmPlayer !== readyMp) {
                    try {
                        readyMp.release()
                    } catch (_: Exception) {
                    }
                    return@setOnPreparedListener
                }
                bgmPrepared = true
                try {
                    readyMp.start()
                    startBgmFadeIn(readyMp, track)
                    refreshAmbientDucking()
                } catch (_: Exception) {
                    releaseBgm()
                }
            }
            mp.setOnErrorListener { _, _, _ ->
                if (gen == bgmGeneration) releaseBgm()
                true
            }
            bgmPlayer = mp
            currentBgmTrack = track
            bgmPrepared = false
            mp.prepareAsync()
        } catch (_: Exception) {
            releaseBgm()
        }
    }

    fun updateAmbient(location: LocationId) {
        refreshCachedPrefs()
        if (!isForegrounded || !cachedAmbientEnabled || cachedAmbientVolPct <= 0) {
            releaseAmbient()
            return
        }
        val vol = effectiveAmbientVolume()
        if (currentAmbientLocation == location && ambientPlayer != null) {
            if (ambientPrepared) {
                try {
                    ambientPlayer?.setVolume(vol, vol)
                    if (ambientPlayer?.isPlaying == false) ambientPlayer?.start()
                } catch (_: Exception) {
                }
            }
            return
        }
        releaseAmbient()
        val gen = ++ambientGeneration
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
            mp.setOnPreparedListener { readyMp ->
                if (isReleased || !isForegrounded || gen != ambientGeneration || ambientPlayer !== readyMp) {
                    try {
                        readyMp.release()
                    } catch (_: Exception) {
                    }
                    return@setOnPreparedListener
                }
                ambientPrepared = true
                val latestVol = effectiveAmbientVolume()
                try {
                    readyMp.setVolume(latestVol, latestVol)
                    readyMp.start()
                } catch (_: Exception) {
                    releaseAmbient()
                }
            }
            mp.setOnErrorListener { _, _, _ ->
                if (gen == ambientGeneration) releaseAmbient()
                true
            }
            ambientPlayer = mp
            currentAmbientLocation = location
            ambientPrepared = false
            mp.prepareAsync()
        } catch (_: Exception) {
            releaseAmbient()
        }
    }

    fun playUiSfx(kind: UiSfx) {
        if (!cachedSfxEnabled || cachedSfxVolPct <= 0 || !isForegrounded || isReleased) return
        val now = SystemClock.elapsedRealtime()
        if (lastUiSfxMs != 0L && now - lastUiSfxMs < UI_SFX_MIN_INTERVAL_MS) return
        lastUiSfxMs = now
        val (cue, volScale, rate) = when (kind) {
            UiSfx.SELECT -> Triple(SfxCue.UI_CONFIRM, 0.56f, 1.18f)
            UiSfx.TAB -> Triple(SfxCue.UI_CONFIRM, 0.68f, 1.08f)
            UiSfx.CONFIRM -> Triple(SfxCue.UI_CONFIRM, 0.80f, 1.00f)
            UiSfx.BACK -> Triple(SfxCue.UI_BACK, 0.78f, 1.00f)
            UiSfx.TOGGLE_ON -> Triple(SfxCue.UI_CONFIRM, 0.66f, 1.15f)
            UiSfx.TOGGLE_OFF -> Triple(SfxCue.UI_BACK, 0.60f, 1.08f)
        }
        playRaw(cue, volScale, rate)
    }

    fun playSfxPreview() {
        refreshCachedPrefs()
        if (!cachedSfxEnabled || cachedSfxVolPct <= 0 || !isForegrounded || isReleased) return
        lastUiSfxMs = 0L
        playRaw(SfxCue.UI_CONFIRM, 0.85f, 1.05f)
    }

    fun playSfx(cue: SfxCue?) {
        if (cue == null || !cachedSfxEnabled || cachedSfxVolPct <= 0 || !isForegrounded || isReleased) return
        val baseScale = when (cue) {
            SfxCue.GAME_START -> 1.00f
            SfxCue.UI_CONFIRM, SfxCue.UI_BACK -> 0.78f
            else -> 0.88f
        }
        playRaw(cue, baseScale, 1.0f)
    }

    private fun playRaw(cue: SfxCue, scale: Float, rate: Float) {
        val id = loadedSfx[cue] ?: return
        val vol = effectiveSfxVolume(scale)
        if (vol <= 0f) return
        try {
            soundPool.play(id, vol, vol, 1, 0, rate.coerceIn(0.5f, 2.0f))
        } catch (_: Exception) {
        }
    }

    fun release() {
        isReleased = true
        releaseBgm()
        releaseAmbient()
        loadExecutor.shutdownNow()
        try {
            soundPool.release()
        } catch (_: Exception) {
        }
    }

    internal fun effectiveMusicVolume(track: BgmTrack): Float {
        if (!cachedMusicEnabled) return 0f
        val base = if (track == BgmTrack.TITLE) 0.55f else 0.44f
        return (cachedMusicVolPct.coerceIn(0, 100) / 100f) * base
    }

    internal fun effectiveAmbientVolume(): Float {
        if (!cachedAmbientEnabled) return 0f
        val bgmActive = cachedMusicEnabled && cachedMusicVolPct > 0 && currentBgmTrack != null
        val base = if (bgmActive) 0.22f else 0.34f
        return (cachedAmbientVolPct.coerceIn(0, 100) / 100f) * base
    }

    internal fun effectiveSfxVolume(scale: Float = 1.0f): Float {
        if (!cachedSfxEnabled) return 0f
        return ((cachedSfxVolPct.coerceIn(0, 100) / 100f) * 0.90f * scale).coerceIn(0f, 1f)
    }

    private fun refreshAmbientDucking() {
        if (!ambientPrepared) return
        val vol = effectiveAmbientVolume()
        try {
            ambientPlayer?.setVolume(vol, vol)
        } catch (_: Exception) {
        }
    }

    private fun startBgmFadeIn(player: MediaPlayer, track: BgmTrack) {
        fadeRunnable?.let { handler.removeCallbacks(it) }
        var step = 0
        val steps = 8
        val r = object : Runnable {
            override fun run() {
                if (isReleased || bgmPlayer !== player || !bgmPrepared) return
                step++
                val target = effectiveMusicVolume(track)
                val v = (target * (step.toFloat() / steps.toFloat())).coerceAtMost(target)
                try {
                    player.setVolume(v, v)
                } catch (_: Exception) {
                    return
                }
                if (step < steps) {
                    handler.postDelayed(this, 55L)
                }
            }
        }
        fadeRunnable = r
        handler.postDelayed(r, 55L)
    }

    private fun releaseBgm() {
        bgmGeneration++
        bgmPrepared = false
        fadeRunnable?.let { handler.removeCallbacks(it) }
        fadeRunnable = null
        val mp = bgmPlayer
        bgmPlayer = null
        currentBgmTrack = null
        if (mp != null) {
            try {
                if (mp.isPlaying) mp.stop()
            } catch (_: Exception) {
            }
            try {
                mp.release()
            } catch (_: Exception) {
            }
        }
    }

    private fun releaseAmbient() {
        ambientGeneration++
        ambientPrepared = false
        val mp = ambientPlayer
        ambientPlayer = null
        currentAmbientLocation = null
        if (mp != null) {
            try {
                if (mp.isPlaying) mp.stop()
            } catch (_: Exception) {
            }
            try {
                mp.release()
            } catch (_: Exception) {
            }
        }
    }

    companion object {
        private const val UI_SFX_MIN_INTERVAL_MS = 45L

        fun bgmTrackForState(state: GameState): BgmTrack = when {
            state.location == LocationId.HARBOR_LOUNGE -> BgmTrack.HARBOR_LOUNGE
            state.weather == WeatherType.RAIN || state.minuteOfDay >= 17 * 60 || state.minuteOfDay < 7 * 60 ->
                BgmTrack.VALLEY_NIGHT
            else -> BgmTrack.VALLEY_DAY
        }
    }
}
