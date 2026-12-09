package com.example

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.ProgressRepository
import com.example.data.local.FalaUpDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class EnergyMigrationTest {

    @Test
    fun `migration 1 to 4 preserves profile and backfills full energy for real XP level`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "energy_mig_v1_v4.db"
        val dbFile: File = context.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()
        if (dbFile.exists()) dbFile.delete()

        val raw = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
        raw.execSQL(
            """
            CREATE TABLE user_profile (
                id INTEGER NOT NULL PRIMARY KEY,
                displayName TEXT NOT NULL,
                preferredLevel TEXT NOT NULL,
                dailyGoalSessions INTEGER NOT NULL,
                accent TEXT NOT NULL,
                speechRate REAL NOT NULL,
                autoPlayAudio INTEGER NOT NULL,
                themePreference TEXT NOT NULL,
                xpTotal INTEGER NOT NULL,
                currentStreak INTEGER NOT NULL,
                longestStreak INTEGER NOT NULL,
                lastPracticeDate TEXT NOT NULL,
                todaySessionsCount INTEGER NOT NULL,
                todayDate TEXT NOT NULL,
                totalSessionsCompleted INTEGER NOT NULL,
                unlockedBadgesCsv TEXT NOT NULL,
                completedScenarioIdsCsv TEXT NOT NULL
            )
            """.trimIndent()
        )
        raw.execSQL(
            """
            CREATE TABLE session_records (
                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                scenarioId TEXT NOT NULL,
                scenarioTitlePt TEXT NOT NULL,
                category TEXT NOT NULL,
                level TEXT NOT NULL,
                overallScore INTEGER NOT NULL,
                fluencyScore INTEGER NOT NULL,
                grammarScore INTEGER NOT NULL,
                vocabularyScore INTEGER NOT NULL,
                naturalnessScore INTEGER NOT NULL,
                xpEarned INTEGER NOT NULL,
                missionsCompletedCount INTEGER NOT NULL,
                totalMissions INTEGER NOT NULL,
                turnCount INTEGER NOT NULL,
                summaryPt TEXT NOT NULL,
                encouragementPt TEXT NOT NULL,
                correctionsJson TEXT NOT NULL,
                usefulPhrasesJson TEXT NOT NULL,
                completedMissionTitlesJson TEXT NOT NULL,
                isSampleAi INTEGER NOT NULL,
                createdAtMs INTEGER NOT NULL
            )
            """.trimIndent()
        )
        raw.execSQL(
            """
            CREATE TABLE saved_phrases (
                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                englishText TEXT NOT NULL,
                portugueseText TEXT NOT NULL,
                notePt TEXT NOT NULL,
                category TEXT NOT NULL,
                sourceScenarioTitlePt TEXT NOT NULL,
                mastered INTEGER NOT NULL,
                practiceCount INTEGER NOT NULL,
                createdAtMs INTEGER NOT NULL
            )
            """.trimIndent()
        )
        // 450 XP -> Level 4 -> Max Energy 8
        raw.execSQL(
            """
            INSERT INTO user_profile VALUES (
                1, 'Marcos', 'B1', 2, 'US', 1.0, 1, 'DARK', 450, 5, 8, '2026-12-08', 1, '2026-12-08', 4, 'FIRST_CONVERSATION', 'travel_airport'
            )
            """.trimIndent()
        )
        raw.version = 1
        raw.close()

        val roomDb = Room.databaseBuilder(context, FalaUpDatabase::class.java, dbName)
            .addMigrations(
                FalaUpDatabase.MIGRATION_1_2,
                FalaUpDatabase.MIGRATION_2_3,
                FalaUpDatabase.MIGRATION_3_4
            )
            .allowMainThreadQueries()
            .build()

        try {
            val profile = roomDb.dao().getProfileOnce()!!
            assertEquals("Marcos", profile.displayName)
            assertEquals("HEROES", profile.universe)
            assertEquals(450, profile.xpTotal)

            val wallet = roomDb.dao().getEnergyWalletOnce()
            assertNotNull(wallet)
            assertEquals(4, wallet!!.level)
            assertEquals(8, wallet.maxCapacity)
            assertEquals(8, wallet.balance)
            assertNull(wallet.nextRechargeAtMs)

            val ledger = roomDb.dao().getAllEnergyLedger()
            assertEquals(1, ledger.size)
            assertEquals("INITIAL_GRANT", ledger[0].txType)
            assertEquals(8, ledger[0].delta)
        } finally {
            roomDb.close()
            dbFile.delete()
        }
    }

    @Test
    fun `migration 2 to 4 preserves universe, history, and backfills level 3 energy (7 of 7)`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "energy_mig_v2_v4.db"
        val dbFile: File = context.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()
        if (dbFile.exists()) dbFile.delete()

        val raw = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
        raw.execSQL(
            """
            CREATE TABLE user_profile (
                id INTEGER NOT NULL PRIMARY KEY,
                displayName TEXT NOT NULL,
                preferredLevel TEXT NOT NULL,
                dailyGoalSessions INTEGER NOT NULL,
                accent TEXT NOT NULL,
                speechRate REAL NOT NULL,
                autoPlayAudio INTEGER NOT NULL,
                themePreference TEXT NOT NULL,
                universe TEXT NOT NULL,
                hasChosenUniverse INTEGER NOT NULL,
                xpTotal INTEGER NOT NULL,
                currentStreak INTEGER NOT NULL,
                longestStreak INTEGER NOT NULL,
                lastPracticeDate TEXT NOT NULL,
                todaySessionsCount INTEGER NOT NULL,
                todayDate TEXT NOT NULL,
                totalSessionsCompleted INTEGER NOT NULL,
                unlockedBadgesCsv TEXT NOT NULL,
                completedScenarioIdsCsv TEXT NOT NULL
            )
            """.trimIndent()
        )
        raw.execSQL(
            """
            CREATE TABLE session_records (
                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                scenarioId TEXT NOT NULL,
                scenarioTitlePt TEXT NOT NULL,
                category TEXT NOT NULL,
                level TEXT NOT NULL,
                overallScore INTEGER NOT NULL,
                fluencyScore INTEGER NOT NULL,
                grammarScore INTEGER NOT NULL,
                vocabularyScore INTEGER NOT NULL,
                naturalnessScore INTEGER NOT NULL,
                xpEarned INTEGER NOT NULL,
                missionsCompletedCount INTEGER NOT NULL,
                totalMissions INTEGER NOT NULL,
                turnCount INTEGER NOT NULL,
                summaryPt TEXT NOT NULL,
                encouragementPt TEXT NOT NULL,
                correctionsJson TEXT NOT NULL,
                usefulPhrasesJson TEXT NOT NULL,
                completedMissionTitlesJson TEXT NOT NULL,
                isSampleAi INTEGER NOT NULL,
                createdAtMs INTEGER NOT NULL
            )
            """.trimIndent()
        )
        raw.execSQL(
            """
            CREATE TABLE saved_phrases (
                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                englishText TEXT NOT NULL,
                portugueseText TEXT NOT NULL,
                notePt TEXT NOT NULL,
                category TEXT NOT NULL,
                sourceScenarioTitlePt TEXT NOT NULL,
                mastered INTEGER NOT NULL,
                practiceCount INTEGER NOT NULL,
                createdAtMs INTEGER NOT NULL
            )
            """.trimIndent()
        )
        // 250 XP -> Level 3 -> Max Energy 7
        raw.execSQL(
            """
            INSERT INTO user_profile VALUES (
                1, 'Julia', 'A1_A2', 2, 'UK', 0.9, 1, 'LIGHT', 'SPACE', 1, 250, 3, 5, '2026-12-08', 1, '2026-12-08', 2, 'FIRST_CONVERSATION', 'daily_coffee_shop'
            )
            """.trimIndent()
        )
        raw.version = 2
        raw.close()

        val roomDb = Room.databaseBuilder(context, FalaUpDatabase::class.java, dbName)
            .addMigrations(FalaUpDatabase.MIGRATION_2_3, FalaUpDatabase.MIGRATION_3_4)
            .allowMainThreadQueries()
            .build()

        try {
            val profile = roomDb.dao().getProfileOnce()!!
            assertEquals("SPACE", profile.universe)
            assertEquals(250, profile.xpTotal)

            val wallet = roomDb.dao().getEnergyWalletOnce()!!
            assertEquals(3, wallet.level)
            assertEquals(7, wallet.maxCapacity)
            assertEquals(7, wallet.balance)
        } finally {
            roomDb.close()
            dbFile.delete()
        }
    }

    @Test
    fun `migration 3 to 4 preserves v3 dialogue tables and backfills level 8 max capacity (12 of 12)`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "energy_mig_v3_v4.db"
        val dbFile: File = context.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()
        if (dbFile.exists()) dbFile.delete()

        val raw = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
        raw.execSQL(
            """
            CREATE TABLE user_profile (
                id INTEGER NOT NULL PRIMARY KEY,
                displayName TEXT NOT NULL,
                preferredLevel TEXT NOT NULL,
                dailyGoalSessions INTEGER NOT NULL,
                accent TEXT NOT NULL,
                speechRate REAL NOT NULL,
                autoPlayAudio INTEGER NOT NULL,
                themePreference TEXT NOT NULL,
                universe TEXT NOT NULL,
                hasChosenUniverse INTEGER NOT NULL,
                xpTotal INTEGER NOT NULL,
                currentStreak INTEGER NOT NULL,
                longestStreak INTEGER NOT NULL,
                lastPracticeDate TEXT NOT NULL,
                todaySessionsCount INTEGER NOT NULL,
                todayDate TEXT NOT NULL,
                totalSessionsCompleted INTEGER NOT NULL,
                unlockedBadgesCsv TEXT NOT NULL,
                completedScenarioIdsCsv TEXT NOT NULL
            )
            """.trimIndent()
        )
        raw.execSQL(
            """
            CREATE TABLE session_records (
                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                scenarioId TEXT NOT NULL,
                scenarioTitlePt TEXT NOT NULL,
                category TEXT NOT NULL,
                level TEXT NOT NULL,
                overallScore INTEGER NOT NULL,
                fluencyScore INTEGER NOT NULL,
                grammarScore INTEGER NOT NULL,
                vocabularyScore INTEGER NOT NULL,
                naturalnessScore INTEGER NOT NULL,
                xpEarned INTEGER NOT NULL,
                missionsCompletedCount INTEGER NOT NULL,
                totalMissions INTEGER NOT NULL,
                turnCount INTEGER NOT NULL,
                summaryPt TEXT NOT NULL,
                encouragementPt TEXT NOT NULL,
                correctionsJson TEXT NOT NULL,
                usefulPhrasesJson TEXT NOT NULL,
                completedMissionTitlesJson TEXT NOT NULL,
                isSampleAi INTEGER NOT NULL,
                createdAtMs INTEGER NOT NULL,
                sessionUuid TEXT NOT NULL DEFAULT '',
                engineVersion TEXT NOT NULL DEFAULT '',
                scenarioVersion INTEGER NOT NULL DEFAULT 1,
                autonomyPercent INTEGER NOT NULL DEFAULT -1,
                comprehensionPercent INTEGER NOT NULL DEFAULT -1,
                practicedVocabJson TEXT NOT NULL DEFAULT '[]',
                isIncomplete INTEGER NOT NULL DEFAULT 0,
                isLegacySimulated INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
        raw.execSQL(
            """
            CREATE TABLE saved_phrases (
                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                englishText TEXT NOT NULL,
                portugueseText TEXT NOT NULL,
                notePt TEXT NOT NULL,
                category TEXT NOT NULL,
                sourceScenarioTitlePt TEXT NOT NULL,
                mastered INTEGER NOT NULL,
                practiceCount INTEGER NOT NULL,
                createdAtMs INTEGER NOT NULL
            )
            """.trimIndent()
        )
        raw.execSQL(
            """
            CREATE TABLE dialogue_sessions (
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
        raw.execSQL(
            """
            CREATE TABLE dialogue_turns (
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
        raw.execSQL(
            "CREATE UNIQUE INDEX index_dialogue_turns_sessionId_turnId ON dialogue_turns (sessionId, turnId)"
        )
        raw.execSQL(
            """
            CREATE TABLE learning_evidence (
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
        raw.execSQL(
            """
            CREATE TABLE review_schedule (
                itemKey TEXT NOT NULL PRIMARY KEY,
                itemType TEXT NOT NULL,
                stage INTEGER NOT NULL,
                nextReviewEpochDay INTEGER NOT NULL,
                lastOutcome TEXT NOT NULL,
                updatedAtMs INTEGER NOT NULL
            )
            """.trimIndent()
        )
        raw.execSQL(
            """
            CREATE TABLE reward_ledger (
                rewardKey TEXT NOT NULL PRIMARY KEY,
                sessionId TEXT NOT NULL,
                xpAwarded INTEGER NOT NULL,
                createdAtMs INTEGER NOT NULL
            )
            """.trimIndent()
        )
        // 2150 XP -> Level 8 -> Max Energy 12
        raw.execSQL(
            """
            INSERT INTO user_profile VALUES (
                1, 'Lucas', 'B2', 3, 'US', 1.0, 1, 'SYSTEM', 'RPG', 1, 2150, 10, 14, '2026-12-08', 2, '2026-12-08', 22, 'FIRST_CONVERSATION,STREAK_7', 'daily_coffee_shop'
            )
            """.trimIndent()
        )
        raw.execSQL(
            "INSERT INTO reward_ledger VALUES ('session:old-1', 'old-1', 75, 1700000000000)"
        )
        raw.execSQL(
            """
            INSERT INTO dialogue_sessions VALUES (
                'draft-legacy-1', 'daily_coffee_shop', 1, '1', 10, '{}', '[]', 'ACTIVE', 2, 0, 'US', 1.0, 1700000000000, 1700000005000
            )
            """.trimIndent()
        )
        raw.version = 3
        raw.close()

        val roomDb = Room.databaseBuilder(context, FalaUpDatabase::class.java, dbName)
            .addMigrations(FalaUpDatabase.MIGRATION_3_4)
            .allowMainThreadQueries()
            .build()

        try {
            val wallet = roomDb.dao().getEnergyWalletOnce()!!
            assertEquals(8, wallet.level)
            assertEquals(12, wallet.maxCapacity)
            assertEquals(12, wallet.balance)
            assertEquals(1L, wallet.revision)
            assertEquals(1, wallet.policyVersion)

            assertNotNull(roomDb.dao().findRewardByKey("session:old-1"))
            assertNotNull(roomDb.dao().getDialogueSession("draft-legacy-1"))

            val ledger = roomDb.dao().getAllEnergyLedger()
            assertEquals(1, ledger.size)
            assertEquals("migration_3_4_initial_grant", ledger[0].idempotencyKey)
            assertEquals(12, ledger[0].balanceAfter)
        } finally {
            roomDb.close()
            dbFile.delete()
        }
    }

    @Test
    fun `fresh install v4 initializes default profile and 5 of 5 energy wallet`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, FalaUpDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val progressRepo = ProgressRepository(db)
            progressRepo.ensureProfileInitialized()

            val profile = db.dao().getProfileOnce()!!
            assertEquals(0, profile.xpTotal)

            val wallet = db.dao().getEnergyWalletOnce()!!
            assertEquals(1, wallet.level)
            assertEquals(5, wallet.maxCapacity)
            assertEquals(5, wallet.balance)

            val ledger = db.dao().getAllEnergyLedger()
            assertEquals(1, ledger.size)
            assertEquals("INITIAL_GRANT", ledger[0].txType)
            assertTrue(db.dao().observeSessions().first().isEmpty())
        } finally {
            db.close()
        }
    }
}
