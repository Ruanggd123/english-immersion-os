package com.ghostenglish.app.data

import android.content.Context
import android.content.SharedPreferences
import java.time.LocalDate

object PrefsManager {
    private const val PREF_NAME = "ghost_english_prefs"

    private const val KEY_OVERLAY_ENABLED = "overlay_enabled"
    private const val KEY_OVERLAY_ALPHA = "overlay_alpha"
    private const val KEY_OVERLAY_POSITION = "overlay_position"
    private const val KEY_OVERLAY_PILL = "overlay_pill"
    private const val KEY_MYSTERY_MODE = "mystery_mode"
    private const val KEY_INTERVAL_SECONDS = "interval_seconds"
    private const val KEY_ACTIVE_LEVEL = "active_level"
    private const val KEY_QUIZ_ENABLED = "quiz_enabled"
    private const val KEY_QUIZ_INTERVAL_HOURS = "quiz_interval_hours"
    private const val KEY_AUDIO_LOOP = "audio_loop_running"
    private const val KEY_CURRENT_WORD_ID = "current_word_id"
    private const val KEY_XP = "xp"
    private const val KEY_TODAY_COUNT = "today_count"
    private const val KEY_TODAY_DATE = "today_date"
    private const val KEY_PROGRESS_MAP = "progress_map_json"
    private const val KEY_DAILY_GOAL = "daily_goal"
    private const val KEY_STREAK_DAYS = "streak_days"
    private const val KEY_LAST_ACTIVE_DATE = "last_active_date"
    private const val KEY_HIGHEST_NOTIFIED_STAGE = "highest_notified_stage"
    private const val KEY_BLIND_AUDIO_CARD = "blind_audio_card_mode"
    private const val KEY_CUSTOM_POS_ENABLED = "custom_pos_enabled"
    private const val KEY_CUSTOM_POS_X = "custom_pos_x"
    private const val KEY_CUSTOM_POS_Y = "custom_pos_y"

    const val POS_TOP = 0
    const val POS_CENTER = 1
    const val POS_BOTTOM = 2

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    fun isOverlayEnabled(context: Context): Boolean = prefs(context).getBoolean(KEY_OVERLAY_ENABLED, false)
    fun setOverlayEnabled(context: Context, enabled: Boolean) = prefs(context).edit().putBoolean(KEY_OVERLAY_ENABLED, enabled).apply()

    fun getOverlayAlpha(context: Context): Float = prefs(context).getFloat(KEY_OVERLAY_ALPHA, 0.42f).coerceIn(0.15f, 0.90f)
    fun setOverlayAlpha(context: Context, alpha: Float) = prefs(context).edit().putFloat(KEY_OVERLAY_ALPHA, alpha.coerceIn(0.15f, 0.90f)).apply()

    fun getOverlayPosition(context: Context): Int = prefs(context).getInt(KEY_OVERLAY_POSITION, POS_TOP)
    fun setOverlayPosition(context: Context, pos: Int) = prefs(context).edit().putInt(KEY_OVERLAY_POSITION, pos).apply()

    fun isOverlayPillStyle(context: Context): Boolean = prefs(context).getBoolean(KEY_OVERLAY_PILL, true)
    fun setOverlayPillStyle(context: Context, pill: Boolean) = prefs(context).edit().putBoolean(KEY_OVERLAY_PILL, pill).apply()

    fun isMysteryMode(context: Context): Boolean = prefs(context).getBoolean(KEY_MYSTERY_MODE, false)
    fun setMysteryMode(context: Context, mystery: Boolean) = prefs(context).edit().putBoolean(KEY_MYSTERY_MODE, mystery).apply()

    fun getIntervalSeconds(context: Context): Int = prefs(context).getInt(KEY_INTERVAL_SECONDS, 90)
    fun setIntervalSeconds(context: Context, sec: Int) = prefs(context).edit().putInt(KEY_INTERVAL_SECONDS, sec).apply()

    fun getActiveLevel(context: Context): String = prefs(context).getString(KEY_ACTIVE_LEVEL, "A1") ?: "A1"
    fun setActiveLevel(context: Context, level: String) = prefs(context).edit().putString(KEY_ACTIVE_LEVEL, level).apply()

    fun isQuizEnabled(context: Context): Boolean = prefs(context).getBoolean(KEY_QUIZ_ENABLED, true)
    fun setQuizEnabled(context: Context, enabled: Boolean) = prefs(context).edit().putBoolean(KEY_QUIZ_ENABLED, enabled).apply()

    fun getQuizIntervalHours(context: Context): Int = prefs(context).getInt(KEY_QUIZ_INTERVAL_HOURS, 2)
    fun setQuizIntervalHours(context: Context, hours: Int) = prefs(context).edit().putInt(KEY_QUIZ_INTERVAL_HOURS, hours).apply()

    fun isAudioLoopRunning(context: Context): Boolean = prefs(context).getBoolean(KEY_AUDIO_LOOP, false)
    fun setAudioLoopRunning(context: Context, running: Boolean) = prefs(context).edit().putBoolean(KEY_AUDIO_LOOP, running).apply()

    fun getCurrentWordId(context: Context): String? = prefs(context).getString(KEY_CURRENT_WORD_ID, null)
    fun setCurrentWordId(context: Context, id: String) = prefs(context).edit().putString(KEY_CURRENT_WORD_ID, id).apply()

    fun getXp(context: Context): Int = prefs(context).getInt(KEY_XP, 0)
    fun addXp(context: Context, delta: Int) {
        val next = (getXp(context) + delta).coerceAtLeast(0)
        prefs(context).edit().putInt(KEY_XP, next).apply()
    }

    fun getDailyGoal(context: Context): Int = prefs(context).getInt(KEY_DAILY_GOAL, 10).coerceIn(5, 200)
    fun setDailyGoal(context: Context, goal: Int) = prefs(context).edit().putInt(KEY_DAILY_GOAL, goal.coerceIn(5, 200)).apply()

    fun getStreakDays(context: Context): Int {
        val lastActive = prefs(context).getString(KEY_LAST_ACTIVE_DATE, "") ?: ""
        val storedStreak = prefs(context).getInt(KEY_STREAK_DAYS, 1).coerceAtLeast(1)
        if (lastActive.isEmpty()) return 1
        val today = LocalDate.now()
        val yesterday = today.minusDays(1)
        return when (lastActive) {
            today.toString(), yesterday.toString() -> storedStreak
            else -> 1
        }
    }

    fun getHighestNotifiedStage(context: Context): Int = prefs(context).getInt(KEY_HIGHEST_NOTIFIED_STAGE, 0)
    fun setHighestNotifiedStage(context: Context, stage: Int) = prefs(context).edit().putInt(KEY_HIGHEST_NOTIFIED_STAGE, stage).apply()

    fun isBlindAudioCardMode(context: Context): Boolean = prefs(context).getBoolean(KEY_BLIND_AUDIO_CARD, false)
    fun setBlindAudioCardMode(context: Context, blind: Boolean) = prefs(context).edit().putBoolean(KEY_BLIND_AUDIO_CARD, blind).apply()

    fun isCustomPosEnabled(context: Context): Boolean = prefs(context).getBoolean(KEY_CUSTOM_POS_ENABLED, false)
    fun getCustomPosX(context: Context): Int = prefs(context).getInt(KEY_CUSTOM_POS_X, 40)
    fun getCustomPosY(context: Context): Int = prefs(context).getInt(KEY_CUSTOM_POS_Y, 120)
    fun setCustomPos(context: Context, x: Int, y: Int) {
        prefs(context).edit()
            .putBoolean(KEY_CUSTOM_POS_ENABLED, true)
            .putInt(KEY_CUSTOM_POS_X, x)
            .putInt(KEY_CUSTOM_POS_Y, y)
            .apply()
    }
    fun clearCustomPos(context: Context) {
        prefs(context).edit().putBoolean(KEY_CUSTOM_POS_ENABLED, false).apply()
    }

    fun getTodayCount(context: Context): Int {
        val today = LocalDate.now().toString()
        val storedDate = prefs(context).getString(KEY_TODAY_DATE, "")
        return if (storedDate == today) prefs(context).getInt(KEY_TODAY_COUNT, 0) else 0
    }

    fun incrementTodayCount(context: Context) {
        val today = LocalDate.now()
        val todayStr = today.toString()
        val yesterdayStr = today.minusDays(1).toString()
        val current = getTodayCount(context)

        val lastActive = prefs(context).getString(KEY_LAST_ACTIVE_DATE, "") ?: ""
        val currentStreak = prefs(context).getInt(KEY_STREAK_DAYS, 0)
        val newStreak = when (lastActive) {
            todayStr -> currentStreak.coerceAtLeast(1)
            yesterdayStr -> currentStreak + 1
            else -> 1
        }

        prefs(context).edit()
            .putString(KEY_TODAY_DATE, todayStr)
            .putInt(KEY_TODAY_COUNT, current + 1)
            .putString(KEY_LAST_ACTIVE_DATE, todayStr)
            .putInt(KEY_STREAK_DAYS, newStreak)
            .apply()
    }

    fun getProgressMapJson(context: Context): String = prefs(context).getString(KEY_PROGRESS_MAP, "{}") ?: "{}"
    fun setProgressMapJson(context: Context, json: String) = prefs(context).edit().putString(KEY_PROGRESS_MAP, json).apply()
}
