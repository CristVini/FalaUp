package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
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
    val createdAtMs: Long = System.currentTimeMillis(),
    val sessionUuid: String = "",
    val engineVersion: String = "",
    val scenarioVersion: Int = 1,
    val autonomyPercent: Int = -1,
    val comprehensionPercent: Int = -1,
    val practicedVocabJson: String = "[]",
    val isIncomplete: Boolean = false,
    val isLegacySimulated: Boolean = false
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

@Entity(tableName = "dialogue_sessions")
data class DialogueSessionEntity(
    @PrimaryKey val sessionId: String,
    val scenarioId: String,
    val scenarioVersion: Int,
    val engineVersion: String,
    val seed: Long,
    val snapshotJson: String,
    val messagesJson: String,
    val status: String,
    val revision: Int,
    val isDailyChallenge: Boolean,
    val accent: String,
    val speechRate: Float,
    val createdAtMs: Long,
    val updatedAtMs: Long
)

@Entity(
    tableName = "dialogue_turns",
    indices = [
        Index(
            name = "index_dialogue_turns_sessionId_turnId",
            value = ["sessionId", "turnId"],
            unique = true
        )
    ]
)
data class DialogueTurnEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val sessionId: String,
    val turnId: String,
    val sequence: Int,
    val inputText: String,
    val inputSource: String,
    val outcome: String,
    val resultJson: String,
    val eventsJson: String,
    val createdAtMs: Long
)

@Entity(tableName = "learning_evidence")
data class LearningEvidenceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val sessionId: String,
    val turnId: String,
    val itemType: String,
    val itemKey: String,
    val practiceType: String,
    val autonomous: Boolean,
    val createdAtMs: Long
)

@Entity(tableName = "review_schedule")
data class ReviewScheduleEntity(
    @PrimaryKey val itemKey: String,
    val itemType: String,
    val stage: Int,
    val nextReviewEpochDay: Long,
    val lastOutcome: String,
    val updatedAtMs: Long
)

@Entity(tableName = "reward_ledger")
data class RewardLedgerEntity(
    @PrimaryKey val rewardKey: String,
    val sessionId: String,
    val xpAwarded: Int,
    val createdAtMs: Long
)

@Entity(tableName = "energy_wallet")
data class EnergyWalletEntity(
    @PrimaryKey val id: Int = 1,
    val balance: Int,
    val maxCapacity: Int,
    val level: Int,
    val nextRechargeAtMs: Long? = null,
    val lastRechargeAtMs: Long? = null,
    val lastClockWallMs: Long = 0L,
    val lastClockMonoMs: Long? = null,
    val policyVersion: Int = 1,
    val revision: Long = 1L,
    val updatedAtMs: Long = 0L
)

@Entity(
    tableName = "energy_ledger",
    indices = [
        Index(
            name = "index_energy_ledger_idempotencyKey",
            value = ["idempotencyKey"],
            unique = true
        )
    ]
)
data class EnergyLedgerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val idempotencyKey: String,
    val txType: String,
    val delta: Int,
    val balanceBefore: Int,
    val balanceAfter: Int,
    val capacityAtTx: Int,
    val sessionId: String? = null,
    val rewardId: String? = null,
    val reason: String,
    val policyVersion: Int = 1,
    val createdAtMs: Long
)

@Entity(tableName = "energy_session_usage")
data class EnergySessionUsageEntity(
    @PrimaryKey val sessionId: String,
    val scenarioId: String,
    val tier: String,
    val energyCharged: Int,
    val isFreeDailyAttempt: Boolean,
    val refunded: Boolean = false,
    val createdAtMs: Long,
    val refundedAtMs: Long? = null
)

@Entity(tableName = "energy_daily_claims")
data class EnergyDailyClaimEntity(
    @PrimaryKey val claimKey: String,
    val claimDate: String,
    val claimType: String,
    val count: Int,
    val updatedAtMs: Long
)

