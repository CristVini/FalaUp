package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        UserProfileEntity::class,
        SessionRecordEntity::class,
        SavedPhraseEntity::class,
        DialogueSessionEntity::class,
        DialogueTurnEntity::class,
        LearningEvidenceEntity::class,
        ReviewScheduleEntity::class,
        RewardLedgerEntity::class,
        EnergyWalletEntity::class,
        EnergyLedgerEntity::class,
        EnergySessionUsageEntity::class,
        EnergyDailyClaimEntity::class
    ],
    version = 4,
    exportSchema = false
)
abstract class FalaUpDatabase : RoomDatabase() {
    abstract fun dao(): FalaUpDao

    companion object {
        @Volatile
        private var instance: FalaUpDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE user_profile ADD COLUMN universe TEXT NOT NULL DEFAULT 'HEROES'")
                db.execSQL("ALTER TABLE user_profile ADD COLUMN hasChosenUniverse INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE session_records ADD COLUMN sessionUuid TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE session_records ADD COLUMN engineVersion TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE session_records ADD COLUMN scenarioVersion INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE session_records ADD COLUMN autonomyPercent INTEGER NOT NULL DEFAULT -1")
                db.execSQL("ALTER TABLE session_records ADD COLUMN comprehensionPercent INTEGER NOT NULL DEFAULT -1")
                db.execSQL("ALTER TABLE session_records ADD COLUMN practicedVocabJson TEXT NOT NULL DEFAULT '[]'")
                db.execSQL("ALTER TABLE session_records ADD COLUMN isIncomplete INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE session_records ADD COLUMN isLegacySimulated INTEGER NOT NULL DEFAULT 0")
                db.execSQL("UPDATE session_records SET isLegacySimulated = 1 WHERE isSampleAi = 1")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS dialogue_sessions (
                        sessionId TEXT NOT NULL PRIMARY KEY,
                        scenarioId TEXT NOT NULL,
                        scenarioVersion INTEGER NOT NULL,
                        engineVersion TEXT NOT NULL,
                        seed INTEGER NOT NULL,
                        snapshotJson TEXT NOT NULL,
                        messagesJson TEXT NOT NULL,
                        status TEXT NOT NULL,
                        revision INTEGER NOT NULL,
                        isDailyChallenge INTEGER NOT NULL,
                        accent TEXT NOT NULL,
                        speechRate REAL NOT NULL,
                        createdAtMs INTEGER NOT NULL,
                        updatedAtMs INTEGER NOT NULL
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS dialogue_turns (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        sessionId TEXT NOT NULL,
                        turnId TEXT NOT NULL,
                        sequence INTEGER NOT NULL,
                        inputText TEXT NOT NULL,
                        inputSource TEXT NOT NULL,
                        outcome TEXT NOT NULL,
                        resultJson TEXT NOT NULL,
                        eventsJson TEXT NOT NULL,
                        createdAtMs INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE UNIQUE INDEX IF NOT EXISTS index_dialogue_turns_sessionId_turnId
                    ON dialogue_turns (sessionId, turnId)
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS learning_evidence (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        sessionId TEXT NOT NULL,
                        turnId TEXT NOT NULL,
                        itemType TEXT NOT NULL,
                        itemKey TEXT NOT NULL,
                        practiceType TEXT NOT NULL,
                        autonomous INTEGER NOT NULL,
                        createdAtMs INTEGER NOT NULL
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS review_schedule (
                        itemKey TEXT NOT NULL PRIMARY KEY,
                        itemType TEXT NOT NULL,
                        stage INTEGER NOT NULL,
                        nextReviewEpochDay INTEGER NOT NULL,
                        lastOutcome TEXT NOT NULL,
                        updatedAtMs INTEGER NOT NULL
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS reward_ledger (
                        rewardKey TEXT NOT NULL PRIMARY KEY,
                        sessionId TEXT NOT NULL,
                        xpAwarded INTEGER NOT NULL,
                        createdAtMs INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS energy_wallet (
                        id INTEGER NOT NULL PRIMARY KEY,
                        balance INTEGER NOT NULL,
                        maxCapacity INTEGER NOT NULL,
                        level INTEGER NOT NULL,
                        nextRechargeAtMs INTEGER,
                        lastRechargeAtMs INTEGER,
                        lastClockWallMs INTEGER NOT NULL,
                        lastClockMonoMs INTEGER,
                        policyVersion INTEGER NOT NULL,
                        revision INTEGER NOT NULL,
                        updatedAtMs INTEGER NOT NULL
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS energy_ledger (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        idempotencyKey TEXT NOT NULL,
                        txType TEXT NOT NULL,
                        delta INTEGER NOT NULL,
                        balanceBefore INTEGER NOT NULL,
                        balanceAfter INTEGER NOT NULL,
                        capacityAtTx INTEGER NOT NULL,
                        sessionId TEXT,
                        rewardId TEXT,
                        reason TEXT NOT NULL,
                        policyVersion INTEGER NOT NULL,
                        createdAtMs INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE UNIQUE INDEX IF NOT EXISTS index_energy_ledger_idempotencyKey
                    ON energy_ledger (idempotencyKey)
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS energy_session_usage (
                        sessionId TEXT NOT NULL PRIMARY KEY,
                        scenarioId TEXT NOT NULL,
                        tier TEXT NOT NULL,
                        energyCharged INTEGER NOT NULL,
                        isFreeDailyAttempt INTEGER NOT NULL,
                        refunded INTEGER NOT NULL,
                        createdAtMs INTEGER NOT NULL,
                        refundedAtMs INTEGER
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS energy_daily_claims (
                        claimKey TEXT NOT NULL PRIMARY KEY,
                        claimDate TEXT NOT NULL,
                        claimType TEXT NOT NULL,
                        count INTEGER NOT NULL,
                        updatedAtMs INTEGER NOT NULL
                    )
                    """.trimIndent()
                )

                // Backfill existing player at full energy for their real XP level
                var existingXp: Int? = null
                db.query("SELECT xpTotal FROM user_profile WHERE id = 1 LIMIT 1").use { cursor ->
                    if (cursor.moveToFirst()) {
                        existingXp = cursor.getInt(0)
                    }
                }
                if (existingXp != null) {
                    val xp = existingXp!!
                    val level = when {
                        xp >= 1900 -> 8
                        xp >= 1400 -> 7
                        xp >= 1000 -> 6
                        xp >= 700 -> 5
                        xp >= 450 -> 4
                        xp >= 250 -> 3
                        xp >= 100 -> 2
                        else -> 1
                    }
                    val fullCapacity = 5 + (level - 1)
                    val nowMs = System.currentTimeMillis()
                    db.execSQL(
                        """
                        INSERT OR IGNORE INTO energy_wallet (
                            id, balance, maxCapacity, level, nextRechargeAtMs, lastRechargeAtMs,
                            lastClockWallMs, lastClockMonoMs, policyVersion, revision, updatedAtMs
                        ) VALUES (1, ?, ?, ?, NULL, NULL, ?, NULL, 1, 1, ?)
                        """.trimIndent(),
                        arrayOf<Any>(fullCapacity, fullCapacity, level, nowMs, nowMs)
                    )
                    db.execSQL(
                        """
                        INSERT OR IGNORE INTO energy_ledger (
                            idempotencyKey, txType, delta, balanceBefore, balanceAfter, capacityAtTx,
                            sessionId, rewardId, reason, policyVersion, createdAtMs
                        ) VALUES ('migration_3_4_initial_grant', 'INITIAL_GRANT', ?, 0, ?, ?, NULL, NULL, 'migration_3_4_backfill', 1, ?)
                        """.trimIndent(),
                        arrayOf<Any>(fullCapacity, fullCapacity, fullCapacity, nowMs)
                    )
                }
            }
        }

        fun getInstance(context: Context): FalaUpDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    FalaUpDatabase::class.java,
                    "falaup_local.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
