package com.example

import android.content.Context
import androidx.room.Room
import androidx.room.withTransaction
import androidx.test.core.app.ApplicationProvider
import com.example.ads.FakeAdOutcome
import com.example.ads.FakeRewardedAdProvider
import com.example.ads.RewardedAdProviderFactory
import com.example.ads.RewardedAdState
import com.example.ads.UnavailableRewardedAdProvider
import com.example.data.GamificationRules
import com.example.data.ProgressRepository
import com.example.data.ScenarioCatalog
import com.example.data.dialogue.AssetScenarioPackLoader
import com.example.data.dialogue.DialogueSessionRepository
import com.example.data.dialogue.StartMissionResult
import com.example.data.energy.AdRewardApplyOutcome
import com.example.data.energy.EnergyRepository
import com.example.data.energy.TechnicalRefundOutcome
import com.example.data.local.FalaUpDatabase
import com.example.data.local.SavedPhraseEntity
import com.example.data.local.UserProfileEntity
import com.example.model.AppUniverse
import com.example.model.ScenarioCategory
import com.example.model.VoiceAccent
import com.falaup.dialogue.contract.InputSource
import com.falaup.dialogue.contract.SessionStatus
import com.falaup.dialogue.contract.TurnInput
import com.falaup.dialogue.runtime.RuleBasedDialogueEngine
import com.falaup.economy.contract.EconomyClock
import com.falaup.economy.contract.EnergyFailureReason
import com.falaup.economy.contract.MissionTier
import com.falaup.economy.energy.EnergyEngine
import com.falaup.economy.policies.PolicyDefaults
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class EnergyIntegrationTest {

    private class FakeEconomyClock(
        var wallMs: Long = 1_796_700_000_000L, // 2026-12-08T... UTC
        var monoMs: Long? = 100_000L
    ) : EconomyClock {
        override fun wallTimeMs(): Long = wallMs
        override fun monotonicMs(): Long? = monoMs
        fun advanceBy(deltaMs: Long) {
            wallMs += deltaMs
            monoMs = monoMs?.plus(deltaMs)
        }
    }

    private lateinit var context: Context
    private lateinit var db: FalaUpDatabase
    private lateinit var clock: FakeEconomyClock
    private lateinit var energyRepo: EnergyRepository
    private lateinit var progressRepo: ProgressRepository
    private lateinit var packLoader: AssetScenarioPackLoader
    private lateinit var engine: RuleBasedDialogueEngine
    private lateinit var sessionRepo: DialogueSessionRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, FalaUpDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        clock = FakeEconomyClock()
        energyRepo = EnergyRepository(db, EnergyEngine(PolicyDefaults.V1), clock)
        progressRepo = ProgressRepository(db, energyRepo)
        packLoader = AssetScenarioPackLoader(context.assets)
        engine = RuleBasedDialogueEngine(packLoader.loadFeedbackRegistry())
        sessionRepo = DialogueSessionRepository(db, engine, energyRepo)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `briefing evaluation does not debit energy and distinguishes standard, daily free, and resume`() = runTest {
        progressRepo.ensureProfileInitialized()
        val beforeBalance = db.dao().getEnergyWalletOnce()!!.balance
        assertEquals(5, beforeBalance)

        val stdCost = energyRepo.evaluateMissionCost(
            tier = MissionTier.STANDARD,
            isDailyChallenge = false,
            hasResumableDraft = false,
            nowMs = clock.wallTimeMs()
        )
        assertEquals(1, stdCost.cost)
        assertFalse(stdCost.isFreeDailyAttempt)
        assertFalse(stdCost.isResumeFree)

        val dailyFree = energyRepo.evaluateMissionCost(
            tier = MissionTier.STANDARD,
            isDailyChallenge = true,
            hasResumableDraft = false,
            nowMs = clock.wallTimeMs()
        )
        assertEquals(0, dailyFree.cost)
        assertTrue(dailyFree.isFreeDailyAttempt)

        val resumeFree = energyRepo.evaluateMissionCost(
            tier = MissionTier.STANDARD,
            isDailyChallenge = false,
            hasResumableDraft = true,
            nowMs = clock.wallTimeMs()
        )
        assertEquals(0, resumeFree.cost)
        assertTrue(resumeFree.isResumeFree)

        // Wallet untouched after repeated evaluations
        assertEquals(5, db.dao().getEnergyWalletOnce()!!.balance)
    }

    @Test
    fun `session start debits atomically, blocks when insufficient, and resume is free`() = runTest {
        progressRepo.ensureProfileInitialized()
        val compiled = packLoader.loadScenario("daily_coffee_shop")

        // Drain 5 energy over 5 standard starts
        repeat(5) { idx ->
            val res = sessionRepo.startNewSessionWithEnergy(
                compiled = compiled,
                accent = VoiceAccent.US,
                speechRate = 1.0f,
                isDailyChallenge = false,
                seed = 10L + idx,
                sessionId = "s-$idx",
                nowMs = clock.wallTimeMs()
            )
            assertTrue(res is StartMissionResult.Started)
            assertEquals(1, (res as StartMissionResult.Started).energyCharged)
        }
        assertEquals(0, db.dao().getEnergyWalletOnce()!!.balance)

        // 6th attempt fails cleanly with InsufficientEnergy and does NOT create dialogue_sessions row
        val blocked = sessionRepo.startNewSessionWithEnergy(
            compiled = compiled,
            accent = VoiceAccent.US,
            speechRate = 1.0f,
            isDailyChallenge = false,
            seed = 99L,
            sessionId = "s-blocked",
            nowMs = clock.wallTimeMs()
        )
        assertTrue(blocked is StartMissionResult.InsufficientEnergy)
        assertEquals(1, (blocked as StartMissionResult.InsufficientEnergy).requiredCost)
        assertEquals(0, blocked.currentBalance)
        assertNull(db.dao().getDialogueSession("s-blocked"))

        // Resuming an existing draft when balance == 0 succeeds at zero energy cost
        val resumed = sessionRepo.resumeSession("s-4", compiled)
        assertNotNull(resumed)
        assertEquals("s-4", resumed!!.sessionId)
        assertEquals(0, db.dao().getEnergyWalletOnce()!!.balance)

        // Incompatible or missing sessionId returns null cleanly without silently charging a new session
        assertNull(sessionRepo.resumeSession("non-existent-draft", compiled))
        assertEquals(0, db.dao().getEnergyWalletOnce()!!.balance)
    }

    @Test
    fun `pre-creation pack error leaves energy untouched`() = runTest {
        progressRepo.ensureProfileInitialized()
        val before = db.dao().getEnergyWalletOnce()!!.balance

        val failedLoad = runCatching { packLoader.loadScenario("does_not_exist_scenario") }
        assertTrue(failedLoad.isFailure)
        assertEquals(before, db.dao().getEnergyWalletOnce()!!.balance)
    }

    @Test
    fun `conversation errors, incomplete completion, and abandonment never refund energy`() = runTest {
        progressRepo.ensureProfileInitialized()
        val compiled = packLoader.loadScenario("daily_coffee_shop")
        val scenario = ScenarioCatalog.all.first { it.id == "daily_coffee_shop" }

        val started = sessionRepo.startNewSessionWithEnergy(
            compiled = compiled,
            accent = VoiceAccent.US,
            speechRate = 1.0f,
            isDailyChallenge = false,
            seed = 42L,
            sessionId = "err-sess",
            nowMs = clock.wallTimeMs()
        ) as StartMissionResult.Started
        assertEquals(4, db.dao().getEnergyWalletOnce()!!.balance)

        // Unrecognized / grammar error turn -> zero energy impact
        sessionRepo.executeTurnAtomically(
            sessionId = started.session.sessionId,
            compiled = compiled,
            input = TurnInput("t1", "I want order coffee yesterday.", InputSource.TYPED),
            nowMs = clock.wallTimeMs() + 1000
        )
        assertEquals(4, db.dao().getEnergyWalletOnce()!!.balance)

        // Voluntary abandonment does NOT refund
        sessionRepo.abandonSession(started.session.sessionId, clock.wallTimeMs() + 2000)
        assertEquals(SessionStatus.ABANDONED.name, db.dao().getDialogueSession("err-sess")!!.status)
        assertEquals(4, db.dao().getEnergyWalletOnce()!!.balance)

        // Incomplete completion does NOT refund
        val incStart = sessionRepo.startNewSessionWithEnergy(
            compiled = compiled,
            accent = VoiceAccent.US,
            speechRate = 1.0f,
            isDailyChallenge = false,
            seed = 43L,
            sessionId = "inc-sess",
            nowMs = clock.wallTimeMs() + 3000
        ) as StartMissionResult.Started
        assertEquals(3, db.dao().getEnergyWalletOnce()!!.balance)
        val incOutcome = sessionRepo.completeSessionIdempotently("inc-sess", scenario, compiled, clock.wallTimeMs() + 4000)
        assertTrue(incOutcome.record.isIncomplete)
        assertEquals(3, db.dao().getEnergyWalletOnce()!!.balance)
    }

    @Test
    fun `technical refund works strictly once per paid session and rejects free daily attempts`() = runTest {
        progressRepo.ensureProfileInitialized()
        val compiled = packLoader.loadScenario("daily_coffee_shop")

        // Paid session -> refund succeeds once, second call rejected
        sessionRepo.startNewSessionWithEnergy(
            compiled = compiled,
            accent = VoiceAccent.US,
            speechRate = 1.0f,
            isDailyChallenge = false,
            seed = 1L,
            sessionId = "paid-crash",
            nowMs = clock.wallTimeMs()
        )
        assertEquals(4, db.dao().getEnergyWalletOnce()!!.balance)

        val refund1 = energyRepo.refundSessionTechnicalFailure("paid-crash", "corrupted_snapshot")
        assertTrue(refund1 is TechnicalRefundOutcome.Refunded)
        assertEquals(5, (refund1 as TechnicalRefundOutcome.Refunded).newBalance)

        val refund2 = energyRepo.refundSessionTechnicalFailure("paid-crash", "corrupted_snapshot_retry")
        assertTrue(refund2 is TechnicalRefundOutcome.NotEligible)
        assertEquals(5, db.dao().getEnergyWalletOnce()!!.balance)

        // Free daily attempt -> never refundable
        sessionRepo.startNewSessionWithEnergy(
            compiled = compiled,
            accent = VoiceAccent.US,
            speechRate = 1.0f,
            isDailyChallenge = true,
            seed = 2L,
            sessionId = "free-daily-crash",
            nowMs = clock.wallTimeMs() + 1000
        )
        val freeRefund = energyRepo.refundSessionTechnicalFailure("free-daily-crash", "corrupted_snapshot")
        assertTrue(freeRefund is TechnicalRefundOutcome.NotEligible)
    }

    @Test
    fun `natural recharge recovers 1 per 30min offline, preserves remainder, caps at max, and guards clock jump`() = runTest {
        // Level 4 player (450 XP -> max 8), drain down to 2/8
        db.dao().upsertProfile(UserProfileEntity(xpTotal = 450))
        energyRepo.ensureWalletInitialized()
        val compiled = packLoader.loadScenario("daily_coffee_shop")

        repeat(6) { idx ->
            sessionRepo.startNewSessionWithEnergy(
                compiled = compiled,
                accent = VoiceAccent.US,
                speechRate = 1.0f,
                isDailyChallenge = false,
                seed = 50L + idx,
                sessionId = "drain-$idx",
                nowMs = clock.wallTimeMs()
            )
        }
        val drained = db.dao().getEnergyWalletOnce()!!
        assertEquals(2, drained.balance)
        assertEquals(8, drained.maxCapacity)
        assertNotNull(drained.nextRechargeAtMs)

        // Advance 1h45m (105 min = 3 * 30m + 15m left)
        clock.advanceBy(105 * 60_000L)
        val gained = energyRepo.refreshNaturalRecharge()
        assertEquals(3, gained)

        val after105 = db.dao().getEnergyWalletOnce()!!
        assertEquals(5, after105.balance)
        val uiState = energyRepo.walletUiFlow.first()
        assertEquals(5, uiState.balance)
        assertEquals(15 * 60L, uiState.remainingSecondsToNext(clock.wallTimeMs()))

        // Simulate backward wall clock jump (device clock set back) -> never negative or broken
        clock.wallMs -= 60 * 60_000L
        clock.monoMs = clock.monoMs?.plus(5 * 60_000L) // monotonic moved +5m while wall moved -60m
        val afterBackward = energyRepo.refreshNaturalRecharge()
        assertEquals(0, afterBackward)
        assertEquals(5, db.dao().getEnergyWalletOnce()!!.balance)

        // Advance 3 hours -> reaches cap 8/8 and clears nextRechargeAtMs
        clock.advanceBy(180 * 60_000L)
        val gainedToMax = energyRepo.refreshNaturalRecharge()
        assertEquals(3, gainedToMax)
        val fullWallet = db.dao().getEnergyWalletOnce()!!
        assertEquals(8, fullWallet.balance)
        assertNull(fullWallet.nextRechargeAtMs)
    }

    @Test
    fun `level up during session completion restores full energy atomically, handles multi-level jump, and never duplicates`() = runTest {
        // Start near level 2 (90 XP -> Lv 1 cap 5). Completing daily coffee shop gives 75+ XP -> 165 XP (Lv 2 cap 6),
        // or set XP to 90 and award large scenario/daily+missions to jump Lv1 -> Lv3 (250 XP) directly!
        // Specifically: 190 XP (Lv2 cap 6) + >=60 XP crosses 250 XP (Lv3 cap 7); even better: 80 XP -> 80 + 135 = 215 (Lv2) or 95 XP + 155 XP = 250 -> Lv1 -> Lv3!
        // Let's drain wallet at Lv1 (5 -> 1 left), with xpTotal = 190 (Wait: let's set xpTotal = 90 at Lv1, wait wallet starts at 5).
        // Test multi-level jump: start with xpTotal = 95 -> wait that's Lv1; to jump 1 -> 3 needs +155 XP.
        // Instead use level 1 profile (xp=95), complete a high XP scenario (e.g. B2 work_salary_negotiation baseXp=70 + 30 missions + 25 daily = 125 XP -> 220 XP Lv2;
        // or xp=200 Lv2 cap 6 -> wait work_salary_negotiation + 250? Let's check: Lv1=0..99, Lv2=100..249 -> distance is 150? No, Lv1->Lv2->Lv3 needs >=151 XP from 99 -> wait 99 + 151 = 250!).
        // Even better: B2 scenario work_salary_negotiation (70 base + 30 missions + 25 daily + streak >=2 6 XP) = 131 XP;
        // Look at GamificationRules.levelXpFloors: 0 (Lv1), 100 (Lv2), 250 (Lv3). Distance Lv2->Lv3 is 150, Lv1->Lv2 is 100.
        //Wait: 95 + 131 = 226. What about Lv2->Lv3? At xp=95, we only jump 1 level. What if we complete work_salary_negotiation when xp=240? No that's Lv2->Lv3.
        // How can single reward jump 2 levels? What if xpTotal=0, wait legacy `recordCompletedSession` or any large XP, OR `completeSessionIdempotently`? Wait max single session XP is 70 + 40 + 25 + 20 = 155!
        // Check: if xpTotal = 98 (Level 1), +155 XP (when streak>=7 and 4 missions or baseXp=70 + 30 + 25 + 20 = 145 -> 243; or 99 + 145 = 244). Wait: what if `progressRepo.recordCompletedSession` has scenario with baseXp=160 or `EnergyRepository.applyLevelUpInCurrentTransaction` directly? Let's test BOTH:
        // (1) Real dialogue session completion leveling Lv1 -> Lv2 inside same transaction, with replay idempotency.
        // (2) Multi-level jump (e.g. Lv1 -> Lv4) via `applyLevelUpInCurrentTransaction` inside `db.withTransaction`.
        db.dao().upsertProfile(UserProfileEntity(xpTotal = 50, currentStreak = 2, lastPracticeDate = GamificationRules.yesterdayKey(clock.wallTimeMs())))
        energyRepo.ensureWalletInitialized()

        val compiled = packLoader.loadScenario("daily_coffee_shop")
        val catalogScenario = ScenarioCatalog.all.first { it.id == "daily_coffee_shop" }

        // Spend 3 energy so balance = 2/5
        repeat(3) { i ->
            sessionRepo.startNewSessionWithEnergy(
                compiled = compiled,
                accent = VoiceAccent.US,
                speechRate = 1.0f,
                isDailyChallenge = false,
                seed = 1L + i,
                sessionId = "spend-$i",
                nowMs = clock.wallTimeMs()
            )
        }
        assertEquals(2, db.dao().getEnergyWalletOnce()!!.balance)

        // Start daily free session (balance stays 2/5)
        sessionRepo.startNewSessionWithEnergy(
            compiled = compiled,
            accent = VoiceAccent.US,
            speechRate = 1.0f,
            isDailyChallenge = true,
            seed = 42L,
            sessionId = "lvl-sess",
            nowMs = clock.wallTimeMs()
        )
        sessionRepo.executeTurnAtomically("lvl-sess", compiled, TurnInput("t1", "I'd like a large latte with oat milk.", InputSource.TYPED), clock.wallTimeMs() + 1000)
        sessionRepo.executeTurnAtomically("lvl-sess", compiled, TurnInput("t2", "To go, please.", InputSource.TYPED), clock.wallTimeMs() + 2000)
        sessionRepo.executeTurnAtomically("lvl-sess", compiled, TurnInput("t3", "By card.", InputSource.TYPED), clock.wallTimeMs() + 3000)
        sessionRepo.executeTurnAtomically("lvl-sess", compiled, TurnInput("t4", "Yes, thank you.", InputSource.TYPED), clock.wallTimeMs() + 4000)

        val comp1 = sessionRepo.completeSessionIdempotently("lvl-sess", catalogScenario, compiled, clock.wallTimeMs() + 5000)
        val lvlOutcome = comp1.levelUpOutcome!!
        assertEquals(1, lvlOutcome.previousLevel)
        assertEquals(2, lvlOutcome.newLevel)
        assertEquals(6, lvlOutcome.newMaxCapacity)
        assertEquals(6, lvlOutcome.restoredBalance)
        assertFalse(lvlOutcome.wasAlreadyProcessed)

        val walletAfterLv2 = db.dao().getEnergyWalletOnce()!!
        assertEquals(2, walletAfterLv2.level)
        assertEquals(6, walletAfterLv2.maxCapacity)
        assertEquals(6, walletAfterLv2.balance)
        assertNull(walletAfterLv2.nextRechargeAtMs)

        // Spend 2 energy -> 4/6, then replay completeSessionIdempotently -> MUST NOT re-grant LevelUp recharge!
        sessionRepo.startNewSessionWithEnergy(compiled, VoiceAccent.US, 1.0f, false, seed = 70L, sessionId = "after-1", nowMs = clock.wallTimeMs() + 6000)
        sessionRepo.startNewSessionWithEnergy(compiled, VoiceAccent.US, 1.0f, false, seed = 71L, sessionId = "after-2", nowMs = clock.wallTimeMs() + 7000)
        assertEquals(4, db.dao().getEnergyWalletOnce()!!.balance)

        val compReplay = sessionRepo.completeSessionIdempotently("lvl-sess", catalogScenario, compiled, clock.wallTimeMs() + 8000)
        assertTrue(compReplay.wasAlreadyAwarded)
        assertNull(compReplay.levelUpOutcome)
        assertEquals(4, db.dao().getEnergyWalletOnce()!!.balance)

        // Verify universe switch preserves wallet & history
        progressRepo.updateUniverse(AppUniverse.SPACE, markChosen = true)
        progressRepo.updateUniverse(AppUniverse.RPG, markChosen = true)
        val walletAfterUniverse = db.dao().getEnergyWalletOnce()!!
        assertEquals(4, walletAfterUniverse.balance)
        assertEquals(6, walletAfterUniverse.maxCapacity)

        // Multi-level jump test inside transaction (Lv2 -> Lv5, final capacity = 9, full restore)
        val multiOutcome = db.withTransaction {
            db.dao().upsertProfile(db.dao().getProfileOnce()!!.copy(xpTotal = 710))
            energyRepo.applyLevelUpInCurrentTransaction(
                levelBefore = 2,
                levelAfter = 5,
                idempotencyKey = "multi_jump_2_5",
                reason = "multi_level_test",
                nowSnapshot = clock.snapshot()
            )
        }
        assertNotNull(multiOutcome)
        assertEquals(5, multiOutcome!!.newLevel)
        assertEquals(9, multiOutcome.newMaxCapacity)
        assertEquals(9, multiOutcome.restoredBalance)
        val walletLv5 = db.dao().getEnergyWalletOnce()!!
        assertEquals(9, walletLv5.balance)
        assertEquals(9, walletLv5.maxCapacity)
    }

    @Test
    fun `phrase mastery (+5 XP) triggers atomic level up and restores full energy idempotently`() = runTest {
        // 96 XP (Lv1 cap 5), spend down to 2/5, master 1 phrase (+5 XP -> 101 XP = Lv2 cap 6)
        db.dao().upsertProfile(UserProfileEntity(xpTotal = 96))
        energyRepo.ensureWalletInitialized()
        val compiled = packLoader.loadScenario("daily_coffee_shop")
        repeat(3) { i ->
            sessionRepo.startNewSessionWithEnergy(compiled, VoiceAccent.US, 1.0f, false, seed = 80L + i, sessionId = "p-spend-$i", nowMs = clock.wallTimeMs())
        }
        assertEquals(2, db.dao().getEnergyWalletOnce()!!.balance)

        val phraseId = db.dao().insertPhrase(
            SavedPhraseEntity(
                englishText = "Could I have a receipt?",
                portugueseText = "Pode me dar o recibo?",
                notePt = "Educado",
                category = ScenarioCategory.TRAVEL.name,
                sourceScenarioTitlePt = "Cafeteria",
                mastered = false,
                practiceCount = 0
            )
        )

        val outcome1 = progressRepo.setPhraseMastered(phraseId, mastered = true, awardXp = true, nowMs = clock.wallTimeMs())
        assertEquals(5, outcome1.xpAwarded)
        assertEquals(101, db.dao().getProfileOnce()!!.xpTotal)
        assertNotNull(outcome1.levelUpOutcome)
        assertEquals(6, outcome1.levelUpOutcome!!.restoredBalance)
        assertEquals(6, db.dao().getEnergyWalletOnce()!!.balance)
        assertEquals(6, db.dao().getEnergyWalletOnce()!!.maxCapacity)

        // Toggle off & back on -> idempotent reward_ledger blocks duplicate XP & duplicate LevelUp
        sessionRepo.startNewSessionWithEnergy(compiled, VoiceAccent.US, 1.0f, false, seed = 88L, sessionId = "p-after", nowMs = clock.wallTimeMs() + 1000)
        assertEquals(5, db.dao().getEnergyWalletOnce()!!.balance)

        progressRepo.setPhraseMastered(phraseId, mastered = false, awardXp = false, nowMs = clock.wallTimeMs() + 2000)
        val outcome2 = progressRepo.setPhraseMastered(phraseId, mastered = true, awardXp = true, nowMs = clock.wallTimeMs() + 3000)
        assertEquals(0, outcome2.xpAwarded)
        assertNull(outcome2.levelUpOutcome)
        assertEquals(101, db.dao().getProfileOnce()!!.xpTotal)
        assertEquals(5, db.dao().getEnergyWalletOnce()!!.balance)
    }

    @Test
    fun `daily challenge 1st attempt is free, 2nd attempt same day costs 1, next day resets`() = runTest {
        progressRepo.ensureProfileInitialized()
        val compiled = packLoader.loadScenario("daily_coffee_shop")

        // 1st attempt today: costs 0 (wallet stays 5/5)
        val first = sessionRepo.startNewSessionWithEnergy(
            compiled, VoiceAccent.US, 1.0f, isDailyChallenge = true, seed = 1L, sessionId = "dc-1", nowMs = clock.wallTimeMs()
        ) as StartMissionResult.Started
        assertEquals(0, first.energyCharged)
        assertTrue(first.isFreeDailyAttempt)
        assertEquals(5, db.dao().getEnergyWalletOnce()!!.balance)

        // 2nd attempt same day: costs 1 (wallet drops to 4/5)
        val second = sessionRepo.startNewSessionWithEnergy(
            compiled, VoiceAccent.US, 1.0f, isDailyChallenge = true, seed = 2L, sessionId = "dc-2", nowMs = clock.wallTimeMs() + 60_000L
        ) as StartMissionResult.Started
        assertEquals(1, second.energyCharged)
        assertFalse(second.isFreeDailyAttempt)
        assertEquals(4, db.dao().getEnergyWalletOnce()!!.balance)

        // Advance 24h -> next calendar day -> daily free attempt resets!
        clock.advanceBy(24 * 60 * 60_000L)
        energyRepo.refreshNaturalRecharge() // back to 5/5
        val nextDayFirst = sessionRepo.startNewSessionWithEnergy(
            compiled, VoiceAccent.US, 1.0f, isDailyChallenge = true, seed = 3L, sessionId = "dc-day2", nowMs = clock.wallTimeMs()
        ) as StartMissionResult.Started
        assertEquals(0, nextDayFirst.energyCharged)
        assertTrue(nextDayFirst.isFreeDailyAttempt)
        assertEquals(5, db.dao().getEnergyWalletOnce()!!.balance)
    }

    @Test
    fun `rewarded ad caps gain at maxCapacity, preserves natural recharge remainder, enforces 5 per day, and validates provider states`() = runTest {
        // Level 4 (max 8). Drain down to 0/8.
        db.dao().upsertProfile(UserProfileEntity(xpTotal = 450))
        energyRepo.ensureWalletInitialized()
        val compiled = packLoader.loadScenario("daily_coffee_shop")
        repeat(8) { i ->
            sessionRepo.startNewSessionWithEnergy(compiled, VoiceAccent.US, 1.0f, false, seed = 100L + i, sessionId = "ad-d-$i", nowMs = clock.wallTimeMs())
        }
        assertEquals(0, db.dao().getEnergyWalletOnce()!!.balance)

        // Advance 10 min into natural 30-min cycle (20 min remaining)
        clock.advanceBy(10 * 60_000L)

        // Ad #1: 0/8 -> 3/8 (+3), preserves 20 min natural recharge remainder!
        val ad1 = energyRepo.applyRewardedAdGrant("ad-1") as AdRewardApplyOutcome.Applied
        assertEquals(3, ad1.energyAdded)
        assertEquals(3, ad1.newBalance)
        assertEquals(4, ad1.remainingAdsToday)
        val uiAfterAd1 = energyRepo.walletUiFlow.first()
        assertEquals(20 * 60L, uiAfterAd1.remainingSecondsToNext(clock.wallTimeMs()))

        // Idempotent replay of ad-1 does NOT add energy or consume quota
        val ad1Replay = energyRepo.applyRewardedAdGrant("ad-1") as AdRewardApplyOutcome.Applied
        assertTrue(ad1Replay.wasIdempotentReplay)
        assertEquals(3, db.dao().getEnergyWalletOnce()!!.balance)

        // Ad #2: 3/8 -> 6/8 (+3)
        val ad2 = energyRepo.applyRewardedAdGrant("ad-2") as AdRewardApplyOutcome.Applied
        assertEquals(3, ad2.energyAdded)
        assertEquals(6, ad2.newBalance)

        // Spend 0, wait? Now at 6/8 -> Ad #3 caps gain at +2 -> 8/8!
        val ad3 = energyRepo.applyRewardedAdGrant("ad-3") as AdRewardApplyOutcome.Applied
        assertEquals(2, ad3.energyAdded)
        assertEquals(8, ad3.newBalance)
        assertNull(db.dao().getEnergyWalletOnce()!!.nextRechargeAtMs)

        // Full wallet rejects further ads WITHOUT consuming daily quota
        val adFullRejected = energyRepo.applyRewardedAdGrant("ad-full") as AdRewardApplyOutcome.Rejected
        assertEquals(EnergyFailureReason.WALLET_ALREADY_FULL, adFullRejected.reason)

        // Spend down 4 times so wallet = 4/8, watch ads #4 and #5, then #6 must fail daily limit
        repeat(4) { i ->
            sessionRepo.startNewSessionWithEnergy(compiled, VoiceAccent.US, 1.0f, false, seed = 200L + i, sessionId = "ad-sp-$i", nowMs = clock.wallTimeMs())
        }
        val ad4 = energyRepo.applyRewardedAdGrant("ad-4") as AdRewardApplyOutcome.Applied
        assertEquals(1, ad4.remainingAdsToday)
        assertEquals(7, ad4.newBalance)

        // Drain 1 more -> 6/8 so #5 isn't rejected for full, it completes quota (5/5)
        sessionRepo.startNewSessionWithEnergy(compiled, VoiceAccent.US, 1.0f, false, seed = 299L, sessionId = "ad-sp-x", nowMs = clock.wallTimeMs())
        val ad5 = energyRepo.applyRewardedAdGrant("ad-5") as AdRewardApplyOutcome.Applied
        assertEquals(0, ad5.remainingAdsToday)

        // Spend 1 so wallet is not full -> 6th ad MUST be rejected for DAILY_AD_LIMIT_REACHED
        sessionRepo.startNewSessionWithEnergy(compiled, VoiceAccent.US, 1.0f, false, seed = 300L, sessionId = "ad-sp-y", nowMs = clock.wallTimeMs())
        val ad6 = energyRepo.applyRewardedAdGrant("ad-6") as AdRewardApplyOutcome.Rejected
        assertEquals(EnergyFailureReason.DAILY_AD_LIMIT_REACHED, ad6.reason)

        // Provider contract check: debug uses FakeRewardedAdProvider; cancelled/failed/unavailable never produce Completed
        val debugProvider = RewardedAdProviderFactory.create()
        assertTrue(debugProvider.isDebugSimulated)
        val fake = FakeRewardedAdProvider(loadDelayMs = 0L, watchDelayMs = 0L, nextOutcome = FakeAdOutcome.CANCELLED)
        fake.showAd()
        assertTrue(fake.state.value is RewardedAdState.Cancelled)
        fake.nextOutcome = FakeAdOutcome.FAILED
        fake.showAd()
        assertTrue(fake.state.value is RewardedAdState.Failed)
        val prodProvider = UnavailableRewardedAdProvider()
        assertFalse(prodProvider.isDebugSimulated)
        prodProvider.loadAd()
        assertTrue(prodProvider.state.value is RewardedAdState.Unavailable)
    }

    @Test
    fun `concurrent mission starts never produce negative balance or double spend`() = runTest {
        progressRepo.ensureProfileInitialized()
        val compiled = packLoader.loadScenario("daily_coffee_shop")

        // Drain 3 -> balance = 2/5
        repeat(3) { i ->
            sessionRepo.startNewSessionWithEnergy(compiled, VoiceAccent.US, 1.0f, false, seed = 310L + i, sessionId = "pre-$i", nowMs = clock.wallTimeMs())
        }
        assertEquals(2, db.dao().getEnergyWalletOnce()!!.balance)

        // Race 5 concurrent standard mission starts against balance = 2
        val results = (1..5).map { idx ->
            async(Dispatchers.IO) {
                sessionRepo.startNewSessionWithEnergy(
                    compiled = compiled,
                    accent = VoiceAccent.US,
                    speechRate = 1.0f,
                    isDailyChallenge = false,
                    seed = 400L + idx,
                    sessionId = "race-$idx",
                    nowMs = clock.wallTimeMs()
                )
            }
        }.awaitAll()

        val startedCount = results.count { it is StartMissionResult.Started }
        val insufficientCount = results.count { it is StartMissionResult.InsufficientEnergy }
        assertEquals(2, startedCount)
        assertEquals(3, insufficientCount)

        val finalWallet = db.dao().getEnergyWalletOnce()!!
        assertEquals(0, finalWallet.balance)

        // Ledger sum must equal final balance (zero negative or phantom debits)
        val ledgerSum = db.dao().getAllEnergyLedger().sumOf { it.delta }
        assertEquals(finalWallet.balance, ledgerSum)
    }

    @Test
    fun `transaction rollback reverts both wallet update and energy ledger entries`() = runTest {
        progressRepo.ensureProfileInitialized()
        val beforeWallet = db.dao().getEnergyWalletOnce()!!
        val beforeLedgerCount = db.dao().getAllEnergyLedger().size

        val compiled = packLoader.loadScenario("daily_coffee_shop")
        val failed = runCatching {
            db.withTransaction {
                val res = energyRepo.consumeMissionEnergyInCurrentTransaction(
                    sessionId = "rollback-sess",
                    scenarioId = compiled.id,
                    tier = MissionTier.STANDARD,
                    isDailyChallenge = false,
                    nowSnapshot = clock.snapshot()
                )
                assertTrue(res is com.falaup.economy.contract.EnergyResult.Success)
                error("Simulated crash before SQLite commit")
            }
        }
        assertTrue(failed.isFailure)

        val afterWallet = db.dao().getEnergyWalletOnce()!!
        val afterLedger = db.dao().getAllEnergyLedger()
        assertEquals(beforeWallet.balance, afterWallet.balance)
        assertEquals(beforeWallet.revision, afterWallet.revision)
        assertEquals(beforeLedgerCount, afterLedger.size)
        assertNull(db.dao().getEnergySessionUsage("rollback-sess"))
    }
}
