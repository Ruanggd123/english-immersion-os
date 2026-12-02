package com.ghostenglish.app.data

data class WordItem(
    val id: String = "",
    val en: String = "",
    val pt: String = "",
    val phonetic: String = "",
    val level: String = "A1",
    val block: Int = 1,
    val category: String = "",
    val distractors: List<String> = emptyList()
)

data class WordProgress(
    val stage: Int = 0,
    val mastered: Boolean = false,
    val seenCount: Int = 0,
    val lastSeen: Long = 0L
)

data class MilestoneStage(
    val stageNumber: Int,
    val code: String,
    val title: String,
    val subtitle: String,
    val realWorldUnlock: String,
    val recommendedModeTip: String,
    val targetWords: Int,
    val startWords: Int,
    val linkedLevel: String
)

data class LearningStats(
    val masteredTotal: Int,
    val totalWords: Int,
    val levelMastered: Int,
    val levelTotal: Int,
    val todayCount: Int,
    val xp: Int,
    val dailyGoal: Int,
    val streakDays: Int,
    val currentStage: MilestoneStage,
    val nextStageTarget: Int,
    val overallPercent: Int,
    val stagePercent: Int
)
