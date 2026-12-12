package com.lowwatercounty.game.data

import android.content.Context
import android.provider.Settings
import com.lowwatercounty.game.sim.AppLang

class UserPrefs(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("lowwater_prefs", Context.MODE_PRIVATE)
    private val appContext = context.applicationContext

    var language: AppLang
        get() = AppLang.fromCode(prefs.getString(KEY_LANG, AppLang.ID.code))
        set(value) = prefs.edit().putString(KEY_LANG, value.code).apply()

    var reduceMotion: Boolean
        get() {
            if (!prefs.contains(KEY_REDUCE_MOTION)) {
                val scale = try {
                    Settings.Global.getFloat(appContext.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
                } catch (_: Exception) {
                    1f
                }
                return scale == 0f
            }
            return prefs.getBoolean(KEY_REDUCE_MOTION, false)
        }
        set(value) = prefs.edit().putBoolean(KEY_REDUCE_MOTION, value).apply()

    var sfxEnabled: Boolean
        get() = prefs.getBoolean(KEY_SFX, true)
        set(value) = prefs.edit().putBoolean(KEY_SFX, value).apply()

    var ambientEnabled: Boolean
        get() = prefs.getBoolean(KEY_AMBIENT, true)
        set(value) = prefs.edit().putBoolean(KEY_AMBIENT, value).apply()

    var musicEnabled: Boolean
        get() = prefs.getBoolean(KEY_MUSIC, true)
        set(value) = prefs.edit().putBoolean(KEY_MUSIC, value).apply()

    var musicVolume: Int
        get() = prefs.getInt(KEY_MUSIC_VOL, DEFAULT_MUSIC_VOL).coerceIn(0, 100)
        set(value) = prefs.edit().putInt(KEY_MUSIC_VOL, value.coerceIn(0, 100)).apply()

    var sfxVolume: Int
        get() = prefs.getInt(KEY_SFX_VOL, DEFAULT_SFX_VOL).coerceIn(0, 100)
        set(value) = prefs.edit().putInt(KEY_SFX_VOL, value.coerceIn(0, 100)).apply()

    var ambientVolume: Int
        get() = prefs.getInt(KEY_AMBIENT_VOL, DEFAULT_AMBIENT_VOL).coerceIn(0, 100)
        set(value) = prefs.edit().putInt(KEY_AMBIENT_VOL, value.coerceIn(0, 100)).apply()

    var lastPlayedSlot: Int
        get() = prefs.getInt(KEY_LAST_SLOT, 1).coerceIn(1, 3)
        set(value) = prefs.edit().putInt(KEY_LAST_SLOT, value.coerceIn(1, 3)).apply()

    var perfLoggingEnabled: Boolean
        get() = prefs.getBoolean(KEY_PERF_LOG, false)
        set(value) = prefs.edit().putBoolean(KEY_PERF_LOG, value).apply()

    var rateLimitRetryAfterMs: Long
        get() = prefs.getLong(KEY_RETRY_AFTER, 0L)
        set(value) = prefs.edit().putLong(KEY_RETRY_AFTER, value).apply()

    var pendingInstallVersionCode: Int
        get() = prefs.getInt(KEY_PENDING_VER, 0)
        set(value) = prefs.edit().putInt(KEY_PENDING_VER, value).apply()

    var pendingInstallReleaseNotes: String
        get() = prefs.getString(KEY_PENDING_NOTES, "") ?: ""
        set(value) = prefs.edit().putString(KEY_PENDING_NOTES, value).apply()

    var lastShownReleaseNotesVersionCode: Int
        get() = prefs.getInt(KEY_SHOWN_NOTES_VER, 0)
        set(value) = prefs.edit().putInt(KEY_SHOWN_NOTES_VER, value).apply()

    var pinnedGoalId: String?
        get() = prefs.getString(KEY_PINNED_GOAL, null)
        set(value) {
            if (value == null) prefs.edit().remove(KEY_PINNED_GOAL).apply()
            else prefs.edit().putString(KEY_PINNED_GOAL, value).apply()
        }

    var quickMinigames: Boolean
        get() = prefs.getBoolean(KEY_QUICK_MINIGAMES, false)
        set(value) = prefs.edit().putBoolean(KEY_QUICK_MINIGAMES, value).apply()

    companion object {
        private const val KEY_REDUCE_MOTION = "reduce_motion"
        private const val KEY_SFX = "sfx_enabled"
        private const val KEY_AMBIENT = "ambient_enabled"
        private const val KEY_MUSIC = "music_enabled"
        private const val KEY_MUSIC_VOL = "music_volume_pct"
        private const val KEY_SFX_VOL = "sfx_volume_pct"
        private const val KEY_AMBIENT_VOL = "ambient_volume_pct"
        const val DEFAULT_MUSIC_VOL = 80
        const val DEFAULT_SFX_VOL = 85
        const val DEFAULT_AMBIENT_VOL = 75
        private const val KEY_LAST_SLOT = "last_played_slot"
        private const val KEY_PERF_LOG = "perf_logging_enabled"
        private const val KEY_RETRY_AFTER = "rate_limit_retry_after_ms"
        private const val KEY_PENDING_VER = "pending_install_version_code"
        private const val KEY_PENDING_NOTES = "pending_install_release_notes"
        private const val KEY_SHOWN_NOTES_VER = "last_shown_release_notes_vc"
        private const val KEY_LANG = "app_language"
        private const val KEY_PINNED_GOAL = "pinned_goal_id"
        private const val KEY_QUICK_MINIGAMES = "quick_minigames"
    }
}
