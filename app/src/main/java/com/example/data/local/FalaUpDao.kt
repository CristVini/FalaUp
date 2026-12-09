package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface FalaUpDao {
    @Query("SELECT * FROM user_profile WHERE id = 1")
    fun observeProfile(): Flow<UserProfileEntity?>

    @Query("SELECT * FROM user_profile WHERE id = 1")
    suspend fun getProfileOnce(): UserProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: UserProfileEntity)

    @Query("SELECT * FROM session_records ORDER BY createdAtMs DESC")
    fun observeSessions(): Flow<List<SessionRecordEntity>>

    @Query("SELECT * FROM session_records WHERE sessionUuid = :sessionUuid LIMIT 1")
    suspend fun findSessionRecordByUuid(sessionUuid: String): SessionRecordEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: SessionRecordEntity): Long

    @Query("SELECT * FROM saved_phrases ORDER BY createdAtMs DESC")
    fun observePhrases(): Flow<List<SavedPhraseEntity>>

    @Query("SELECT COUNT(*) FROM saved_phrases")
    suspend fun getPhraseCount(): Int

    @Query("SELECT * FROM saved_phrases WHERE LOWER(englishText) = LOWER(:englishText) LIMIT 1")
    suspend fun findPhraseByEnglish(englishText: String): SavedPhraseEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPhrase(phrase: SavedPhraseEntity): Long

    @Query("UPDATE saved_phrases SET mastered = :mastered, practiceCount = practiceCount + 1 WHERE id = :id")
    suspend fun updatePhraseMastery(id: Long, mastered: Boolean)

    @Query("DELETE FROM saved_phrases WHERE id = :id")
    suspend fun deletePhraseById(id: Long)

    // ── Deterministic Dialogue Engine v3 tables ──────────────────────────────

    @Query("SELECT * FROM dialogue_sessions WHERE sessionId = :sessionId LIMIT 1")
    suspend fun getDialogueSession(sessionId: String): DialogueSessionEntity?

    @Query("SELECT * FROM dialogue_sessions WHERE scenarioId = :scenarioId AND status = 'ACTIVE' ORDER BY updatedAtMs DESC LIMIT 1")
    suspend fun findLatestActiveSession(scenarioId: String): DialogueSessionEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertDialogueSession(entity: DialogueSessionEntity)

    @Query(
        """
        UPDATE dialogue_sessions
        SET snapshotJson = :snapshotJson,
            messagesJson = :messagesJson,
            status = :status,
            revision = :newRevision,
            updatedAtMs = :updatedAtMs
        WHERE sessionId = :sessionId AND revision = :expectedRevision
        """
    )
    suspend fun updateDialogueSessionOptimistic(
        sessionId: String,
        expectedRevision: Int,
        newRevision: Int,
        snapshotJson: String,
        messagesJson: String,
        status: String,
        updatedAtMs: Long
    ): Int

    @Query("UPDATE dialogue_sessions SET status = :status, updatedAtMs = :updatedAtMs WHERE sessionId = :sessionId")
    suspend fun updateDialogueSessionStatus(sessionId: String, status: String, updatedAtMs: Long)

    @Query("SELECT * FROM dialogue_turns WHERE sessionId = :sessionId AND turnId = :turnId LIMIT 1")
    suspend fun findDialogueTurn(sessionId: String, turnId: String): DialogueTurnEntity?

    @Query("SELECT COUNT(*) FROM dialogue_turns WHERE sessionId = :sessionId")
    suspend fun countDialogueTurns(sessionId: String): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertDialogueTurn(turn: DialogueTurnEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLearningEvidence(items: List<LearningEvidenceEntity>)

    @Query("SELECT * FROM learning_evidence WHERE sessionId = :sessionId ORDER BY id ASC")
    suspend fun getLearningEvidenceForSession(sessionId: String): List<LearningEvidenceEntity>

    @Query("SELECT * FROM review_schedule WHERE itemKey = :itemKey LIMIT 1")
    suspend fun getReviewScheduleItem(itemKey: String): ReviewScheduleEntity?

    @Query("SELECT * FROM review_schedule ORDER BY nextReviewEpochDay ASC")
    suspend fun getAllReviewScheduleItems(): List<ReviewScheduleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertReviewScheduleItem(item: ReviewScheduleEntity)

    @Query("SELECT * FROM saved_phrases WHERE id = :id LIMIT 1")
    suspend fun getPhraseById(id: Long): SavedPhraseEntity?

    @Query("SELECT * FROM reward_ledger WHERE rewardKey = :rewardKey LIMIT 1")
    suspend fun findRewardByKey(rewardKey: String): RewardLedgerEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertRewardIgnore(reward: RewardLedgerEntity): Long

    // ── Energy System v1 tables ──────────────────────────────────────────────

    @Query("SELECT * FROM energy_wallet WHERE id = 1")
    fun observeEnergyWallet(): Flow<EnergyWalletEntity?>

    @Query("SELECT * FROM energy_wallet WHERE id = 1")
    suspend fun getEnergyWalletOnce(): EnergyWalletEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEnergyWallet(wallet: EnergyWalletEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertEnergyWalletIgnore(wallet: EnergyWalletEntity): Long

    @Query(
        """
        UPDATE energy_wallet
        SET balance = :balance,
            maxCapacity = :maxCapacity,
            level = :level,
            nextRechargeAtMs = :nextRechargeAtMs,
            lastRechargeAtMs = :lastRechargeAtMs,
            lastClockWallMs = :lastClockWallMs,
            lastClockMonoMs = :lastClockMonoMs,
            policyVersion = :policyVersion,
            revision = :newRevision,
            updatedAtMs = :updatedAtMs
        WHERE id = 1 AND revision = :expectedRevision
        """
    )
    suspend fun updateEnergyWalletOptimistic(
        expectedRevision: Long,
        newRevision: Long,
        balance: Int,
        maxCapacity: Int,
        level: Int,
        nextRechargeAtMs: Long?,
        lastRechargeAtMs: Long?,
        lastClockWallMs: Long,
        lastClockMonoMs: Long?,
        policyVersion: Int,
        updatedAtMs: Long
    ): Int

    @Query("SELECT * FROM energy_ledger WHERE idempotencyKey = :idempotencyKey LIMIT 1")
    suspend fun findEnergyLedgerByKey(idempotencyKey: String): EnergyLedgerEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertEnergyLedgerIgnore(entry: EnergyLedgerEntity): Long

    @Query("SELECT * FROM energy_ledger ORDER BY id DESC")
    fun observeEnergyLedger(): Flow<List<EnergyLedgerEntity>>

    @Query("SELECT * FROM energy_ledger ORDER BY id ASC")
    suspend fun getAllEnergyLedger(): List<EnergyLedgerEntity>

    @Query("SELECT * FROM energy_session_usage WHERE sessionId = :sessionId LIMIT 1")
    suspend fun getEnergySessionUsage(sessionId: String): EnergySessionUsageEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertEnergySessionUsageIgnore(usage: EnergySessionUsageEntity): Long

    @Query("UPDATE energy_session_usage SET refunded = 1, refundedAtMs = :refundedAtMs WHERE sessionId = :sessionId AND refunded = 0")
    suspend fun markEnergySessionRefunded(sessionId: String, refundedAtMs: Long): Int

    @Query("SELECT * FROM energy_daily_claims WHERE claimKey = :claimKey LIMIT 1")
    fun observeDailyClaim(claimKey: String): Flow<EnergyDailyClaimEntity?>

    @Query("SELECT * FROM energy_daily_claims WHERE claimKey = :claimKey LIMIT 1")
    suspend fun getDailyClaim(claimKey: String): EnergyDailyClaimEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDailyClaim(claim: EnergyDailyClaimEntity)
}

