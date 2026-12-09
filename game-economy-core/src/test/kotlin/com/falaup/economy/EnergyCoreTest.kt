package com.falaup.economy

import com.falaup.economy.contract.ActivityType
import com.falaup.economy.contract.EconomyClock
import com.falaup.economy.contract.EnergyFailureReason
import com.falaup.economy.contract.EnergyResult
import com.falaup.economy.contract.MissionTier
import com.falaup.economy.contract.TimeSnapshot
import com.falaup.economy.energy.EnergyEngine
import com.falaup.economy.energy.EnergyTransactionType
import com.falaup.economy.energy.EnergyWallet
import com.falaup.economy.policies.EnergyPolicyJson
import com.falaup.economy.policies.PolicyDefaults
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private class FakeEconomyClock(
    var wallMs: Long = 1_700_000_000_000L,
    var monoMs: Long? = 100_000L
) : EconomyClock {
    override fun wallTimeMs(): Long = wallMs
    override fun monotonicMs(): Long? = monoMs

    fun advanceMinutes(minutes: Long) {
        val delta = minutes * 60_000L
        wallMs += delta
        monoMs = monoMs?.plus(delta)
    }

    fun advanceSeconds(seconds: Long) {
        val delta = seconds * 1_000L
        wallMs += delta
        monoMs = monoMs?.plus(delta)
    }
}

class EnergyCoreTest {

    private val engine = EnergyEngine(PolicyDefaults.V1)
    private val minMs = 60_000L

    @Test
    fun `1 max capacity scales accurately for levels 1 through 8`() {
        val expected = mapOf(1 to 5, 2 to 6, 3 to 7, 4 to 8, 5 to 9, 6 to 10, 7 to 11, 8 to 12)
        expected.forEach { (level, cap) ->
            assertEquals("Level $level max energy", cap, engine.policy.maxEnergyForLevel(level))
        }
    }

    @Test
    fun `2 standard mission consumes 1 energy`() {
        val clock = FakeEconomyClock()
        val initial = engine.createInitialWallet(level = 1, snapshot = clock.snapshot()).wallet

        val res = engine.consumeForActivity(
            wallet = initial,
            activity = ActivityType.MISSION_STANDARD,
            idempotencyKey = "start:s1",
            sessionId = "s1",
            snapshot = clock.snapshot()
        ) as EnergyResult.Success

        assertEquals(4, res.value.wallet.balance)
        assertEquals(-1, res.value.effectiveDelta)
        assertEquals(EnergyTransactionType.MISSION_CONSUMPTION, res.value.transactions.single().type)
    }

    @Test
    fun `3 mission tier costs support 1, 2, and 3 energy`() {
        assertEquals(1, engine.policy.costForTier(MissionTier.STANDARD))
        assertEquals(2, engine.policy.costForTier(MissionTier.ADVANCED))
        assertEquals(3, engine.policy.costForTier(MissionTier.CHAPTER_BOSS))

        val clock = FakeEconomyClock()
        val w = engine.createInitialWallet(level = 4, snapshot = clock.snapshot()).wallet // 8/8
        val adv = engine.consumeForActivity(w, ActivityType.MISSION_ADVANCED, "k1", "s1", clock.snapshot()) as EnergyResult.Success
        assertEquals(6, adv.value.wallet.balance)
        val boss = engine.consumeForActivity(adv.value.wallet, ActivityType.MISSION_CHAPTER_BOSS, "k2", "s2", clock.snapshot()) as EnergyResult.Success
        assertEquals(3, boss.value.wallet.balance)
    }

    @Test
    fun `4 5 6 7 8 9 free activities and first daily attempt consume zero energy`() {
        val clock = FakeEconomyClock()
        val wallet = engine.createInitialWallet(level = 1, snapshot = clock.snapshot()).wallet
            .let {
                (engine.consumeForActivity(it, ActivityType.MISSION_STANDARD, "prep", "s0", clock.snapshot()) as EnergyResult.Success).value.wallet
            } // 4/5

        val freeActivities = listOf(
            ActivityType.RESUME_SESSION,
            ActivityType.REVIEW_VOCABULARY,
            ActivityType.PRACTICE_SAVED_PHRASES,
            ActivityType.REPLAY_AUDIO,
            ActivityType.DAILY_CHALLENGE_FIRST_ATTEMPT
        )

        var current = wallet
        freeActivities.forEachIndexed { idx, act ->
            val r = engine.consumeForActivity(
                wallet = current,
                activity = act,
                idempotencyKey = "free_$idx",
                sessionId = "sess_$idx",
                snapshot = clock.snapshot(),
                recordZeroCostTransaction = (act == ActivityType.DAILY_CHALLENGE_FIRST_ATTEMPT)
            ) as EnergyResult.Success
            assertEquals(4, r.value.wallet.balance)
            assertEquals(0, r.value.effectiveDelta)
            current = r.value.wallet
        }

        // Standard mission flagged as daily first attempt also costs 0
        val dailyStandard = engine.consumeForActivity(
            wallet = current,
            activity = ActivityType.MISSION_STANDARD,
            idempotencyKey = "daily_first",
            sessionId = "s_daily",
            snapshot = clock.snapshot(),
            isDailyFirstAttemptFreeEligible = true,
            recordZeroCostTransaction = true
        ) as EnergyResult.Success
        assertEquals(4, dailyStandard.value.wallet.balance)
        assertEquals(1, dailyStandard.value.transactions.size)
        assertEquals(0, dailyStandard.value.transactions.single().delta)
    }

    @Test
    fun `10 and 11 blocks insufficient energy and never allows negative balance`() {
        val clock = FakeEconomyClock()
        val emptyWallet = EnergyWallet(
            balance = 0,
            maxCapacity = 5,
            level = 1,
            nextRechargeAtMs = clock.wallMs + 20 * minMs,
            lastRechargeAtMs = clock.wallMs - 10 * minMs,
            lastClockWallMs = clock.wallMs,
            lastClockMonoMs = clock.monoMs
        )

        val res = engine.consumeForActivity(
            wallet = emptyWallet,
            activity = ActivityType.MISSION_STANDARD,
            idempotencyKey = "deny_1",
            sessionId = "s_deny",
            snapshot = clock.snapshot()
        )
        assertTrue(res is EnergyResult.Failure)
        assertEquals(EnergyFailureReason.INSUFFICIENT_ENERGY, (res as EnergyResult.Failure).reason)

        // Spending 2 when balance is 1 also fails cleanly without negative balance
        val oneWallet = emptyWallet.copy(balance = 1)
        val resAdv = engine.consumeForActivity(
            wallet = oneWallet,
            activity = ActivityType.MISSION_ADVANCED,
            idempotencyKey = "deny_2",
            sessionId = "s_deny2",
            snapshot = clock.snapshot()
        )
        assertTrue(resAdv is EnergyResult.Failure)
        assertEquals(EnergyFailureReason.INSUFFICIENT_ENERGY, (resAdv as EnergyResult.Failure).reason)
    }

    @Test
    fun `12 exact natural recharge after 30 minutes`() {
        val clock = FakeEconomyClock()
        val full = engine.createInitialWallet(1, clock.snapshot()).wallet
        val spent = (engine.consumeForActivity(full, ActivityType.MISSION_STANDARD, "s1", "s1", clock.snapshot()) as EnergyResult.Success).value.wallet
        assertEquals(4, spent.balance)
        assertEquals(clock.wallMs + 30 * minMs, spent.nextRechargeAtMs)

        clock.advanceMinutes(30)
        val recharged = engine.applyNaturalRecharge(spent, clock.snapshot())
        assertEquals(5, recharged.wallet.balance)
        assertEquals(1, recharged.effectiveDelta)
        assertNull(recharged.wallet.nextRechargeAtMs)
    }

    @Test
    fun `13 partial recharge preserves remaining time after 1h45m offline (prompt example)`() {
        val clock = FakeEconomyClock()
        val startMs = clock.wallMs
        val wallet = EnergyWallet(
            balance = 2,
            maxCapacity = 8,
            level = 4,
            lastRechargeAtMs = startMs,
            nextRechargeAtMs = startMs + 30 * minMs,
            lastClockWallMs = startMs,
            lastClockMonoMs = clock.monoMs
        )

        clock.advanceMinutes(105) // 1h45m
        val projection = engine.rechargeEngine.project(wallet, clock.snapshot())
        assertEquals(3, projection.gainedUnits)
        assertEquals(5, projection.newBalance)
        assertEquals(15 * 60L, projection.remainingSecondsToNext)

        val updated = engine.applyNaturalRecharge(wallet, clock.snapshot())
        assertEquals(5, updated.wallet.balance)
        assertEquals(startMs + 120 * minMs, updated.wallet.nextRechargeAtMs)
    }

    @Test
    fun `14 15 16 multiple units recharge, stops at max, never overflows`() {
        val clock = FakeEconomyClock()
        val startMs = clock.wallMs
        val wallet = EnergyWallet(
            balance = 0,
            maxCapacity = 8,
            level = 4,
            lastRechargeAtMs = startMs,
            nextRechargeAtMs = startMs + 30 * minMs,
            lastClockWallMs = startMs,
            lastClockMonoMs = clock.monoMs
        )

        clock.advanceMinutes(120) // 2h -> 4 units
        val step1 = engine.applyNaturalRecharge(wallet, clock.snapshot())
        assertEquals(4, step1.wallet.balance)
        assertNotNull(step1.wallet.nextRechargeAtMs)

        clock.advanceMinutes(600) // 10h -> clamped to 8/8, timer cleared
        val step2 = engine.applyNaturalRecharge(step1.wallet, clock.snapshot())
        assertEquals(8, step2.wallet.balance)
        assertEquals(4, step2.effectiveDelta)
        assertNull(step2.wallet.nextRechargeAtMs)
        assertNull(step2.wallet.lastRechargeAtMs)
    }

    @Test
    fun `17 recharge cycle restarts cleanly when spending from full`() {
        val clock = FakeEconomyClock()
        val full = engine.createInitialWallet(level = 2, snapshot = clock.snapshot()).wallet // 6/6
        assertNull(full.nextRechargeAtMs)

        clock.advanceMinutes(10)
        val afterSpend = (engine.consumeForActivity(full, ActivityType.MISSION_STANDARD, "k1", "s1", clock.snapshot()) as EnergyResult.Success).value.wallet
        assertEquals(5, afterSpend.balance)
        assertEquals(clock.wallMs, afterSpend.lastRechargeAtMs)
        assertEquals(clock.wallMs + 30 * minMs, afterSpend.nextRechargeAtMs)
    }

    @Test
    fun `18 19 20 21 level up restores full capacity, handles already-full and multi-level jumps, and is idempotent`() {
        val clock = FakeEconomyClock()
        // Case 18: 2/7 at level 3 -> level 4 => 8/8
        val lv3Wallet = EnergyWallet(
            balance = 2,
            maxCapacity = 7,
            level = 3,
            lastRechargeAtMs = clock.wallMs,
            nextRechargeAtMs = clock.wallMs + 30 * minMs,
            lastClockWallMs = clock.wallMs
        )
        val lv4 = (engine.applyLevelUp(lv3Wallet, targetLevel = 4, "lu:1", "session_1", clock.snapshot()) as EnergyResult.Success).value
        assertEquals(4, lv4.wallet.level)
        assertEquals(8, lv4.wallet.maxCapacity)
        assertEquals(8, lv4.wallet.balance)
        assertNull(lv4.wallet.nextRechargeAtMs)

        // Case 19: already full 5/5 at level 1 -> level 2 => 6/6
        val lv1Full = engine.createInitialWallet(1, clock.snapshot()).wallet
        val lv2 = (engine.applyLevelUp(lv1Full, targetLevel = 2, "lu:2", "vocab", clock.snapshot()) as EnergyResult.Success).value
        assertEquals(6, lv2.wallet.balance)
        assertEquals(6, lv2.wallet.maxCapacity)

        // Case 20: multi-level jump lv 2 -> lv 5 => 9/9
        val lv5 = (engine.applyLevelUp(lv2.wallet.copy(balance = 1), targetLevel = 5, "lu:multi", "big_xp", clock.snapshot()) as EnergyResult.Success).value
        assertEquals(5, lv5.wallet.level)
        assertEquals(9, lv5.wallet.maxCapacity)
        assertEquals(9, lv5.wallet.balance)

        // Case 21: idempotent replay with same key does not mutate or emit duplicate tx
        val replay = (engine.applyLevelUp(
            wallet = lv5.wallet,
            targetLevel = 6,
            idempotencyKey = "lu:multi",
            reason = "big_xp",
            snapshot = clock.snapshot(),
            existingIdempotencyKeys = setOf("lu:multi")
        ) as EnergyResult.Success).value
        assertTrue(replay.wasIdempotentReplay)
        assertTrue(replay.transactions.isEmpty())
        assertEquals(5, replay.wallet.level)
    }

    @Test
    fun `22 23 24 25 26 rewarded ads grant capped energy, preserve natural timer, block full and daily limit`() {
        val clock = FakeEconomyClock()
        val startMs = clock.wallMs
        // Case 22: 0/8 + ad -> 3/8
        val empty = EnergyWallet(
            balance = 0,
            maxCapacity = 8,
            level = 4,
            lastRechargeAtMs = startMs,
            nextRechargeAtMs = startMs + 30 * minMs,
            lastClockWallMs = startMs
        )
        clock.advanceMinutes(12) // 18m remaining to natural recharge
        val expectedNextMs = startMs + 30 * minMs

        val ad1 = (engine.applyRewardedAd(empty, "r1", "2026-12-09", "ad:r1", clock.snapshot()) as EnergyResult.Success).value
        assertEquals(3, ad1.wallet.balance)
        assertEquals(3, ad1.effectiveDelta)
        assertEquals(1, ad1.wallet.adsWatchedToday)
        // Case 24: remaining natural recharge timer preserved!
        assertEquals(expectedNextMs, ad1.wallet.nextRechargeAtMs)

        // Case 23: 7/8 + ad -> +1 => 8/8, timer cleared
        val nearFull = ad1.wallet.copy(balance = 7)
        val ad2 = (engine.applyRewardedAd(nearFull, "r2", "2026-12-09", "ad:r2", clock.snapshot()) as EnergyResult.Success).value
        assertEquals(8, ad2.wallet.balance)
        assertEquals(1, ad2.effectiveDelta)
        assertNull(ad2.wallet.nextRechargeAtMs)

        // Case 25: full wallet blocked
        val blockedFull = engine.applyRewardedAd(ad2.wallet, "r3", "2026-12-09", "ad:r3", clock.snapshot())
        assertTrue(blockedFull is EnergyResult.Failure)
        assertEquals(EnergyFailureReason.WALLET_ALREADY_FULL, (blockedFull as EnergyResult.Failure).reason)

        // Case 26: daily limit 5 ads/day
        var w = ad2.wallet.copy(balance = 0, adsWatchedToday = 5, adsDateKey = "2026-12-09")
        val blockedLimit = engine.applyRewardedAd(w, "r6", "2026-12-09", "ad:r6", clock.snapshot())
        assertTrue(blockedLimit is EnergyResult.Failure)
        assertEquals(EnergyFailureReason.DAILY_AD_LIMIT_REACHED, (blockedLimit as EnergyResult.Failure).reason)

        // Next calendar day resets daily ad quota cleanly
        val nextDayAd = engine.applyRewardedAd(w, "r7", "2026-12-10", "ad:r7", clock.snapshot())
        assertTrue(nextDayAd is EnergyResult.Success)
        assertEquals(1, (nextDayAd as EnergyResult.Success).value.wallet.adsWatchedToday)
        assertEquals(3, nextDayAd.value.wallet.balance)
    }

    @Test
    fun `27 idempotency for debit, ad credit, technical refund, JSON codec, and backward clock protection`() {
        val clock = FakeEconomyClock()
        val initial = engine.createInitialWallet(level = 2, snapshot = clock.snapshot()).wallet // 6/6

        val keys = mutableSetOf<String>()
        val s1 = (engine.consumeForActivity(initial, ActivityType.MISSION_STANDARD, "start:s1", "s1", clock.snapshot(), existingIdempotencyKeys = keys) as EnergyResult.Success).value
        keys += s1.transactions.map { it.idempotencyKey }
        assertEquals(5, s1.wallet.balance)

        // Replay debit -> idempotent no-op
        val s1Replay = (engine.consumeForActivity(s1.wallet, ActivityType.MISSION_STANDARD, "start:s1", "s1", clock.snapshot(), existingIdempotencyKeys = keys) as EnergyResult.Success).value
        assertTrue(s1Replay.wasIdempotentReplay)
        assertEquals(5, s1Replay.wallet.balance)

        // Technical refund -> restores +1, idempotent on replay
        val refund = (engine.applyTechnicalRefund(s1.wallet, "s1", 1, "refund:s1", "crash_on_start", clock.snapshot(), keys) as EnergyResult.Success).value
        keys += refund.transactions.map { it.idempotencyKey }
        assertEquals(6, refund.wallet.balance)
        assertEquals(EnergyTransactionType.TECHNICAL_REFUND, refund.transactions.single().type)

        val refundReplay = (engine.applyTechnicalRefund(refund.wallet, "s1", 1, "refund:s1", "crash_on_start", clock.snapshot(), keys) as EnergyResult.Success).value
        assertTrue(refundReplay.wasIdempotentReplay)
        assertEquals(6, refundReplay.wallet.balance)

        // Backward wall-clock jump (user sets clock back 2 hours) with 20m remaining -> conservative re-anchor without corruption or negative countdown
        val wallAnchor = clock.wallMs
        val recharging = EnergyWallet(
            balance = 3,
            maxCapacity = 6,
            level = 2,
            lastRechargeAtMs = wallAnchor - 10 * minMs,
            nextRechargeAtMs = wallAnchor + 20 * minMs,
            lastClockWallMs = wallAnchor,
            lastClockMonoMs = null
        )
        val backwardsSnapshot = TimeSnapshot(wallTimeMs = wallAnchor - 120 * minMs, monotonicMs = null)
        val proj = engine.rechargeEngine.project(recharging, backwardsSnapshot)
        assertTrue(proj.clockAnomalyDetected)
        assertEquals(0, proj.gainedUnits)
        assertEquals(3, proj.newBalance)
        assertEquals(20 * 60L, proj.remainingSecondsToNext)

        // Policy JSON round-trip check
        val json = EnergyPolicyJson.toJson(PolicyDefaults.V1)
        val parsed = EnergyPolicyJson.fromJson(json)
        assertEquals(PolicyDefaults.V1, parsed)
    }
}
