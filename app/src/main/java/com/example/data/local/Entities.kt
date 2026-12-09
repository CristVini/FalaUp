package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "user_profile")
data class UserProfileEntity(
    @PrimaryKey val id: Int = 1,
    val displayName: String = "Estudante",
    val preferredLevel: String = "B1_B2",
    val dailyGoalSessions: Int = 2,
    val accent: String = "US",
    val speechRate: Float = 1.0f,
    val autoPlayAudio: Boolean = true,
    val themePreference: String = "LIGHT",
    val universe: String = "HEROES",
    val hasChosenUniverse: Boolean = false,
    val xpTotal: Int = 0,
    val currentStreak: Int = 0,
    val longestStreak: Int = 0,
    val lastPracticeDate: String = "",
    val todaySessionsCount: Int = 0,
    val todayDate: String = "",
    val totalSessionsCompleted: Int = 0,
    val unlockedBadgesCsv: String = "",
    val completedScenarioIdsCsv: String = ""
)

@Entity(tableName = "session_records")
data class SessionRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val scenarioId: String,
    val scenarioTitlePt: String,
    val category: String,
    val level: String,
    val overallScore: Int,
    val fluencyScore: Int,
    val grammarScore: Int,
    val vocabularyScore: Int,
    val naturalnessScore: Int,
    val xpEarned: Int,
    val missionsCompletedCount: Int,
    val totalMissions: Int,
    val turnCount: Int,
    val summaryPt: String,
    val encouragementPt: String,
    val correctionsJson: String,
    val usefulPhrasesJson: String,
    val completedMissionTitlesJson: String,
    val isSampleAi: Boolean,
    val createdAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "saved_phrases")
data class SavedPhraseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val englishText: String,
    val portugueseText: String,
    val notePt: String,
    val category: String,
    val sourceScenarioTitlePt: String,
    val mastered: Boolean = false,
    val practiceCount: Int = 0,
    val createdAtMs: Long = System.currentTimeMillis()
)
