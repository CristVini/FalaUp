package com.example

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.ScenarioCatalog
import com.example.data.dialogue.AssetScenarioPackLoader
import com.example.data.dialogue.DialogueSessionRepository
import com.example.data.dialogue.PersistedTurnOutcome
import com.example.data.local.FalaUpDatabase
import com.example.model.VoiceAccent
import com.falaup.dialogue.contract.InputSource
import com.falaup.dialogue.contract.SessionStatus
import com.falaup.dialogue.contract.TurnErrorCode
import com.falaup.dialogue.contract.TurnInput
import com.falaup.dialogue.contract.TurnOutcome
import com.falaup.dialogue.runtime.RuleBasedDialogueEngine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DialoguePersistenceAndMigrationTest {

    @Test
    fun `asset pack loader compiles and verifies SHA-256 for all 16 bundled scenarios`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val loader = AssetScenarioPackLoader(context.assets)
        val manifest = loader.loadManifest()
        assertEquals(16, manifest.scenarios.size)

        val catalogIds = ScenarioCatalog.all.map { it.id }.toSet()
        assertEquals("Manifest IDs must match ScenarioCatalog", catalogIds, manifest.scenarios.keys)

        for (id in manifest.scenarios.keys) {
            val compiled = loader.loadScenario(id)
            assertEquals(id, compiled.id)
            assertEquals(manifest.scenarios.getValue(id).sha256, compiled.sha256)
        }
    }

    @Test
    fun `migration 2 to 3 preserves legacy rows, flags isLegacySimulated, and creates v3 tables`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_v2_v3_test.db"
        val dbFile: File = context.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()
        if (dbFile.exists()) dbFile.delete()

        // Create authentic Room v2 SQLite schema directly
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
        raw.execSQL(
            """
            INSERT INTO user_profile VALUES (
                1, 'Ana', 'A1_A2', 2, 'US', 1.0, 1, 'LIGHT', 'RPG', 1, 250, 4, 7, '2026-12-07', 1, '2026-12-07', 3, 'FIRST_STEP', 'daily_coffee_shop'
            )
            """.trimIndent()
        )
        raw.execSQL(
            """
            INSERT INTO session_records VALUES (
                1, 'daily_coffee_shop', 'Pedido na cafeteria', 'DAILY', 'A1_A2', 88, 85, 86, 90, 91, 90, 3, 3, 5,
                'Resumo antigo', 'Bom trabalho', '[]', '[]', '["Pedir bebida"]', 1, 1700000000000
            )
            """.trimIndent()
        )
        raw.execSQL(
            """
            INSERT INTO saved_phrases VALUES (
                1, 'I would like a latte.', 'Eu gostaria de um latte.', 'Educado', 'DAILY', 'Pedido na cafeteria', 0, 1, 1700000000000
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
            val profile = roomDb.dao().getProfileOnce()
            assertNotNull(profile)
            assertEquals("Ana", profile!!.displayName)
            assertEquals("RPG", profile.universe)
            assertEquals(250, profile.xpTotal)

            val records = roomDb.dao().observeSessions().first()
            assertEquals(1, records.size)
            assertTrue("Legacy isSampleAi=1 must be tagged isLegacySimulated=true", records[0].isLegacySimulated)
            assertEquals(-1, records[0].autonomyPercent)

            assertEquals(1, roomDb.dao().getPhraseCount())
            assertTrue(roomDb.dao().getAllReviewScheduleItems().isEmpty())
            assertEquals(0, roomDb.dao().countDialogueTurns("any"))
        } finally {
            roomDb.close()
            dbFile.delete()
        }
    }

    @Test
    fun `repository guarantees turn idempotency, conflict rejection, resume, reward ledger, and incomplete XP`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val loader = AssetScenarioPackLoader(context.assets)
        val compiled = loader.loadScenario("daily_coffee_shop")
        val catalogScenario = ScenarioCatalog.all.first { it.id == "daily_coffee_shop" }
        val engine = RuleBasedDialogueEngine(loader.loadFeedbackRegistry())

        val db = Room.inMemoryDatabaseBuilder(context, FalaUpDatabase::class.java)
            .allowMainThreadQueries()
            .build()

        try {
            val repo = DialogueSessionRepository(db, engine)
            val fixedNow = 1_796_700_000_000L

            // 1. Start session & execute a turn
            val started = repo.startNewSession(
                compiled = compiled,
                accent = VoiceAccent.US,
                speechRate = 1.0f,
                isDailyChallenge = true,
                seed = 42L,
                sessionId = "sess-1",
                nowMs = fixedNow
            )
            assertEquals(1, started.revision)

            val firstTurn = TurnInput("turn-a", "I'd like a large latte with oat milk.", InputSource.TYPED)
            val applied1 = repo.executeTurnAtomically("sess-1", compiled, firstTurn, fixedNow + 1000)
                as PersistedTurnOutcome.Applied
            assertFalse(applied1.wasIdempotentReplay)
            assertEquals(1, db.dao().countDialogueTurns("sess-1"))
            assertTrue(db.dao().getLearningEvidenceForSession("sess-1").isNotEmpty())
            assertTrue(db.dao().getAllReviewScheduleItems().isNotEmpty())

            // 2. Exact idempotent retry -> no duplicate turn row, no double revision advance
            val replayed = repo.executeTurnAtomically("sess-1", compiled, firstTurn, fixedNow + 2000)
                as PersistedTurnOutcome.Applied
            assertTrue(replayed.wasIdempotentReplay)
            assertEquals(1, db.dao().countDialogueTurns("sess-1"))
            assertEquals(applied1.session.revision, replayed.session.revision)

            // 3. Same turnId with divergent text -> rejected conflict
            val conflict = repo.executeTurnAtomically(
                "sess-1",
                compiled,
                TurnInput("turn-a", "Actually a small tea.", InputSource.TYPED),
                fixedNow + 3000
            ) as PersistedTurnOutcome.Rejected
            assertEquals(TurnErrorCode.DUPLICATE_TURN_ID_CONFLICT, conflict.code)
            assertEquals(1, db.dao().countDialogueTurns("sess-1"))

            // 4. Resume active draft from SQLite snapshot
            val draft = repo.findActiveDraft("daily_coffee_shop")
            assertNotNull(draft)
            assertEquals("sess-1", draft!!.sessionId)
            val resumed = repo.resumeSession("sess-1", compiled)
            assertNotNull(resumed)
            assertEquals(applied1.session.engineState.nodeId, resumed!!.engineState.nodeId)

            // 5. Finish remaining required missions
            repo.executeTurnAtomically("sess-1", compiled, TurnInput("turn-b", "To go, please.", InputSource.TYPED), fixedNow + 4000)
            repo.executeTurnAtomically("sess-1", compiled, TurnInput("turn-c", "By card.", InputSource.TYPED), fixedNow + 5000)
            val finTurn = repo.executeTurnAtomically("sess-1", compiled, TurnInput("turn-d", "Yes, that's right.", InputSource.TYPED), fixedNow + 6000)
                as PersistedTurnOutcome.Applied
            assertEquals(TurnOutcome.FINISHED, finTurn.turnResult.outcome)

            // 6. Complete idempotently TWICE -> XP & history awarded strictly once
            val comp1 = repo.completeSessionIdempotently("sess-1", catalogScenario, compiled, fixedNow + 7000)
            assertFalse(comp1.wasAlreadyAwarded)
            assertFalse(comp1.record.isIncomplete)
            assertTrue(comp1.xpBreakdown.dailyChallengeBonusXp > 0)
            val xpAfterFirst = db.dao().getProfileOnce()!!.xpTotal

            val comp2 = repo.completeSessionIdempotently("sess-1", catalogScenario, compiled, fixedNow + 8000)
            assertTrue(comp2.wasAlreadyAwarded)
            assertEquals(xpAfterFirst, db.dao().getProfileOnce()!!.xpTotal)
            assertEquals(1, db.dao().observeSessions().first().size)

            // 7. Second daily challenge session on SAME day -> zero duplicate daily bonus
            repo.startNewSession(compiled, VoiceAccent.US, 1.0f, isDailyChallenge = true, seed = 99L, sessionId = "sess-2", nowMs = fixedNow + 10_000)
            repo.executeTurnAtomically("sess-2", compiled, TurnInput("s2-1", "A small tea with no milk.", InputSource.TYPED), fixedNow + 11_000)
            repo.executeTurnAtomically("sess-2", compiled, TurnInput("s2-2", "For here.", InputSource.TYPED), fixedNow + 12_000)
            repo.executeTurnAtomically("sess-2", compiled, TurnInput("s2-3", "In cash.", InputSource.TYPED), fixedNow + 13_000)
            repo.executeTurnAtomically("sess-2", compiled, TurnInput("s2-4", "Yes.", InputSource.TYPED), fixedNow + 14_000)
            val compSameDay = repo.completeSessionIdempotently("sess-2", catalogScenario, compiled, fixedNow + 15_000)
            assertEquals("Daily challenge bonus must be awarded at most once per day", 0, compSameDay.xpBreakdown.dailyChallengeBonusXp)

            // 8. Incomplete session -> flagged isIncomplete=true, baseXp=0, dailyBonus=0
            repo.startNewSession(compiled, VoiceAccent.US, 1.0f, isDailyChallenge = true, seed = 7L, sessionId = "sess-3", nowMs = fixedNow + 20_000)
            repo.executeTurnAtomically("sess-3", compiled, TurnInput("s3-1", "A tea, please.", InputSource.TYPED), fixedNow + 21_000)
            val compInc = repo.completeSessionIdempotently("sess-3", catalogScenario, compiled, fixedNow + 22_000)
            assertTrue(compInc.record.isIncomplete)
            assertEquals(0, compInc.xpBreakdown.baseXp)
            assertEquals(0, compInc.xpBreakdown.dailyChallengeBonusXp)
            assertEquals(SessionStatus.ABANDONED.name, db.dao().getDialogueSession("sess-3")!!.status)
        } finally {
            db.close()
        }
    }
}
