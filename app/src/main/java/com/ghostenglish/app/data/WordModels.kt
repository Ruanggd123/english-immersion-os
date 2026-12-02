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

data class LearningStats(
    val masteredTotal: Int,
    val totalWords: Int,
    val levelMastered: Int,
    val levelTotal: Int,
    val todayCount: Int,
    val xp: Int
)
