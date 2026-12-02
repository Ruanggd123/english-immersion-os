package com.ghostenglish.app.data

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

object WordRepository {
    private val gson = Gson()
    @Volatile
    private var cachedWords: List<WordItem>? = null

    fun getAllWords(context: Context): List<WordItem> {
        cachedWords?.let { return it }
        synchronized(this) {
            cachedWords?.let { return it }
            val json = context.applicationContext.assets.open("words.json")
                .bufferedReader()
                .use { it.readText() }
            val type = object : TypeToken<List<WordItem>>() {}.type
            val parsed: List<WordItem> = gson.fromJson(json, type) ?: emptyList()
            cachedWords = parsed
            return parsed
        }
    }

    private fun loadProgressMap(context: Context): MutableMap<String, WordProgress> {
        val raw = PrefsManager.getProgressMapJson(context)
        val type = object : TypeToken<MutableMap<String, WordProgress>>() {}.type
        return try {
            gson.fromJson(raw, type) ?: mutableMapOf()
        } catch (_: Exception) {
            mutableMapOf()
        }
    }

    private fun saveProgressMap(context: Context, map: Map<String, WordProgress>) {
        PrefsManager.setProgressMapJson(context, gson.toJson(map))
    }

    private fun wordsForActiveLevel(context: Context): List<WordItem> {
        val all = getAllWords(context)
        val level = PrefsManager.getActiveLevel(context)
        if (level == "ALL") return all
        val filtered = all.filter { it.level.equals(level, ignoreCase = true) }
        return filtered.ifEmpty { all }
    }

    @Synchronized
    fun getCurrentWord(context: Context): WordItem {
        val all = getAllWords(context)
        if (all.isEmpty()) {
            return WordItem(id = "fallback", en = "Hello", pt = "Olá", phonetic = "rê-lôu", level = "A1")
        }
        val savedId = PrefsManager.getCurrentWordId(context)
        val level = PrefsManager.getActiveLevel(context)
        val match = all.find { it.id == savedId }
        if (match != null && (level == "ALL" || match.level.equals(level, ignoreCase = true))) {
            return match
        }
        return pickNextWord(context)
    }

    @Synchronized
    fun pickNextWord(context: Context): WordItem {
        val pool = wordsForActiveLevel(context)
        if (pool.isEmpty()) return getCurrentWord(context)
        val map = loadProgressMap(context)
        val currentId = PrefsManager.getCurrentWordId(context)

        val unmastered = pool.filter { item ->
            val p = map[item.id]
            (p == null || !p.mastered) && item.id != currentId
        }

        val candidates = if (unmastered.isNotEmpty()) unmastered else pool.filter { it.id != currentId }.ifEmpty { pool }

        val sorted = candidates.sortedWith(
            compareBy<WordItem> { map[it.id]?.seenCount ?: 0 }
                .thenBy { map[it.id]?.lastSeen ?: 0L }
                .thenBy { it.block }
        )
        val topSlice = sorted.take(5)
        val chosen = topSlice.random()

        val prev = map[chosen.id] ?: WordProgress()
        map[chosen.id] = prev.copy(seenCount = prev.seenCount + 1, lastSeen = System.currentTimeMillis())
        saveProgressMap(context, map)
        PrefsManager.setCurrentWordId(context, chosen.id)
        return chosen
    }

    @Synchronized
    fun markMastered(context: Context, wordId: String): WordItem {
        val all = getAllWords(context)
        val map = loadProgressMap(context)
        val previousMastered = all.count { map[it.id]?.mastered == true }

        val prev = map[wordId] ?: WordProgress()
        val wasAlreadyMastered = prev.mastered
        map[wordId] = prev.copy(
            stage = 3,
            mastered = true,
            seenCount = prev.seenCount + 1,
            lastSeen = System.currentTimeMillis()
        )
        saveProgressMap(context, map)
        if (!wasAlreadyMastered) {
            PrefsManager.addXp(context, 10)
            PrefsManager.incrementTodayCount(context)
            val newMastered = all.count { map[it.id]?.mastered == true }
            MilestoneManager.checkAndNotifyMilestoneUnlock(context, previousMastered, newMastered)
        } else {
            PrefsManager.addXp(context, 2)
        }
        return pickNextWord(context)
    }

    @Synchronized
    fun markWrong(context: Context, wordId: String) {
        val map = loadProgressMap(context)
        val prev = map[wordId] ?: WordProgress()
        map[wordId] = prev.copy(
            stage = 0,
            mastered = false,
            seenCount = prev.seenCount + 1,
            lastSeen = System.currentTimeMillis()
        )
        saveProgressMap(context, map)
    }

    @Synchronized
    fun pickQuizWord(context: Context): WordItem {
        val pool = wordsForActiveLevel(context)
        val map = loadProgressMap(context)
        val unmastered = pool.filter { (map[it.id]?.mastered != true) && it.distractors.size >= 2 }
        val candidates = unmastered.ifEmpty { pool.filter { it.distractors.size >= 2 } }.ifEmpty { pool }
        return candidates.take(15).random()
    }

    @Synchronized
    fun getStats(context: Context): LearningStats {
        val all = getAllWords(context)
        val levelPool = wordsForActiveLevel(context)
        val map = loadProgressMap(context)
        val masteredTotal = all.count { map[it.id]?.mastered == true }
        val levelMastered = levelPool.count { map[it.id]?.mastered == true }
        val totalSize = all.size.coerceAtLeast(1)
        val stage = MilestoneManager.getCurrentStage(masteredTotal)
        val stagePct = MilestoneManager.getStageProgressPercent(masteredTotal, stage)
        val overallPct = ((masteredTotal * 100f) / totalSize).toInt().coerceIn(0, 100)

        return LearningStats(
            masteredTotal = masteredTotal,
            totalWords = all.size,
            levelMastered = levelMastered,
            levelTotal = levelPool.size,
            todayCount = PrefsManager.getTodayCount(context),
            xp = PrefsManager.getXp(context),
            dailyGoal = PrefsManager.getDailyGoal(context),
            streakDays = PrefsManager.getStreakDays(context),
            currentStage = stage,
            nextStageTarget = stage.targetWords,
            overallPercent = overallPct,
            stagePercent = stagePct
        )
    }
}
