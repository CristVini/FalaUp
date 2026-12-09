package com.example.data.energy

import androidx.room.withTransaction
import com.example.data.GamificationRules
import com.example.data.local.EnergyDailyClaimEntity
import com.example.data.local.EnergyLedgerEntity
import com.example.data.local.EnergySessionUsageEntity
import com.example.data.local.EnergyWalletEntity
import com.example.data.local.FalaUpDatabase
import com.example.data.local.UserProfileEntity
import com.falaup.economy.contract.ActivityType
import com.falaup.economy.contract.EconomyClock
import com.falaup.economy.contract.EnergyFailureReason
import com.falaup.economy.contract.EnergyResult
import com.falaup.economy.contract.MissionTier
import com.falaup.economy.contract.TimeSnapshot
import com.falaup.economy.energy.EnergyEngine
import com.falaup.economy.energy.EnergyMutationResult
import com.falaup.economy.energy.EnergyTransaction
import com.falaup.economy.energy.EnergyWallet
import com.falaup.economy.policies.EnergyPolicy
import com.falaup.economy.policies.PolicyDefaults
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf

/**
 * Room-backed transactional repository for FalaUp's Energy System V1.
 *
 * Delegates all economy math and invariants to the pure Kotlin [EnergyEngine]
 * while keeping Room SQLite writes atomic inside [FalaUpDatabase.withTransaction].
 */
class EnergyRepository(
    private val db: FalaUpDatabase,
    private val engine: EnergyEngine = EnergyEngine(PolicyDefaults.V1),
    private val clock: EconomyClock = AndroidEconomyClock()
) {
    private val dao = db.dao()
    val policy: EnergyPolicy get() = engine.policy

    private val currentDateKey: String
        get() = GamificationRules.todayKey(clock.wallTimeMs())

    @OptIn(ExperimentalCoroutinesApi::class)
    val walletUiFlow: Flow<EnergyWalletUiState> = combine(
        dao.observeEnergyWallet(),
        dao.observeProfile()
    ) { walletEntity, profileEntity ->
        walletEntity to profileEntity
    }.flatMapLatest { (walletEntity, profileEntity) ->
        val dateKey = currentDateKey
        combine(
            dao.observeDailyClaim(adQuotaClaimKey(dateKey)),
            dao.observeDailyClaim(dailyFreeClaimKey(dateKey))
        ) { adClaim, dailyFreeClaim ->
            val profileXp = profileEntity?.xpTotal ?: 0
            val realLevel = GamificationRules.computeLevel(profileXp).level
            val realCapacity = policy.maxEnergyForLevel(realLevel)

            val snapshot = clock.snapshot()
            val domainWallet = if (walletEntity != null) {
                walletEntity.toDomain(
                    adsWatchedToday = adClaim?.count ?: 0,
                    adsDateKey = dateKey
                ).let { w ->
                    // Ensure derived capacity mirrors official XP level
                    if (w.level != realLevel || w.maxCapacity != realCapacity) {
                        w.copy(level = realLevel, maxCapacity = realCapacity)
                    } else w
                }
            } else {
                EnergyWallet(
                    balance = realCapacity,
                    maxCapacity = realCapacity,
                    level = realLevel,
                    nextRechargeAtMs = null,
                    lastRechargeAtMs = null,
                    lastClockWallMs = snapshot.wallTimeMs,
                    lastClockMonoMs = snapshot.monotonicMs,
                    adsWatchedToday = adClaim?.count ?: 0,
                    adsDateKey = dateKey,
                    policyVersion = policy.policyVersion,
                    revision = 1L
                )
            }

            val projected = engine.rechargeEngine.project(domainWallet, snapshot)
            val quota = engine.rewardPolicy.evaluateQuota(
                currentBalance = projected.newBalance,
                maxCapacity = domainWallet.maxCapacity,
                adsWatchedOnDate = adClaim?.count ?: 0,
                storedDateKey = adClaim?.claimDate ?: dateKey,
                currentDateKey = dateKey
            )

            EnergyWalletUiState(
                balance = projected.newBalance,
                maxCapacity = domainWallet.maxCapacity,
                level = domainWallet.level,
                nextRechargeAtMs = projected.nextRechargeAtMs,
                lastRechargeAtMs = projected.lastRechargeAtMs,
                adsWatchedToday = quota.adsWatchedToday,
                maxAdsPerDay = quota.maxAdsPerDay,
                remainingAdsToday = quota.remainingAdsToday,
                effectiveAdGain = quota.effectiveEnergyGain,
                isFull = projected.isFull,
                isDailyChallengeFreeAvailable = dailyFreeClaim == null,
                rechargeIntervalSeconds = policy.rechargeIntervalSeconds,
                policyVersion = policy.policyVersion,
                isMaxPlayerLevel = domainWallet.level >= GamificationRules.maxLevel
            )
        }
    }

    val ledgerFlow = dao.observeEnergyLedger()

    suspend fun ensureWalletInitialized(nowSnapshot: TimeSnapshot = clock.snapshot()) {
        db.withTransaction {
            ensureWalletInitializedInCurrentTransaction(nowSnapshot)
        }
    }

    suspend fun refreshNaturalRecharge(nowSnapshot: TimeSnapshot = clock.snapshot()): Int {
        return db.withTransaction {
            val wallet = ensureWalletInitializedInCurrentTransaction(nowSnapshot)
            val result = engine.applyNaturalRecharge(wallet, nowSnapshot)
            if (result.wallet.revision != wallet.revision || result.transactions.isNotEmpty()) {
                persistMutationInCurrentTransaction(wallet, result, nowSnapshot.wallTimeMs)
            }
            result.effectiveDelta
        }
    }

    suspend fun evaluateMissionCost(
        tier: MissionTier = MissionTier.STANDARD,
        isDailyChallenge: Boolean,
        hasResumableDraft: Boolean,
        nowMs: Long = clock.wallTimeMs()
    ): MissionCostDisplay {
        if (hasResumableDraft) {
            return MissionCostDisplay(
                cost = 0,
                tier = tier,
                isFreeDailyAttempt = false,
                isResumeFree = true
            )
        }
        val dateKey = GamificationRules.todayKey(nowMs)
        val freeAvailable = isDailyChallenge && dao.getDailyClaim(dailyFreeClaimKey(dateKey)) == null
        val cost = policy.costForTier(tier, isDailyFirstAttemptFreeEligible = freeAvailable)
        return MissionCostDisplay(
            cost = cost,
            tier = tier,
            isFreeDailyAttempt = freeAvailable,
            isResumeFree = false
        )
    }

    /**
     * Must ONLY be called from inside an active [FalaUpDatabase.withTransaction] block.
     * Ensures energy_wallet row exists and matches the current profile's XP level.
     */
    internal suspend fun ensureWalletInitializedInCurrentTransaction(
        nowSnapshot: TimeSnapshot = clock.snapshot()
    ): EnergyWallet {
        val profile = dao.getProfileOnce() ?: UserProfileEntity().also { dao.upsertProfile(it) }
        val realLevel = GamificationRules.computeLevel(profile.xpTotal).level
        val realCapacity = policy.maxEnergyForLevel(realLevel)
        val dateKey = GamificationRules.todayKey(nowSnapshot.wallTimeMs)
        val adClaim = dao.getDailyClaim(adQuotaClaimKey(dateKey))

        val existing = dao.getEnergyWalletOnce()
        if (existing != null) {
            return existing.toDomain(
                adsWatchedToday = adClaim?.count ?: 0,
                adsDateKey = dateKey
            )
        }

        val initialResult = engine.createInitialWallet(
            level = realLevel,
            snapshot = nowSnapshot,
            idempotencyKey = "initial_wallet_grant",
            reason = "initial_wallet"
        )
        val entity = initialResult.wallet.toEntity(updatedAtMs = nowSnapshot.wallTimeMs).copy(
            maxCapacity = realCapacity,
            balance = realCapacity,
            level = realLevel
        )
        val insertedRow = dao.insertEnergyWalletIgnore(entity)
        if (insertedRow != -1L) {
            persistLedgerTransactionsInCurrentTransaction(initialResult.transactions)
            return initialResult.wallet
        }
        // Row raced into existence; re-read inside tx
        return dao.getEnergyWalletOnce()!!.toDomain(
            adsWatchedToday = adClaim?.count ?: 0,
            adsDateKey = dateKey
        )
    }

    /**
     * Atomically consumes mission energy inside an already-open Room transaction,
     * after scenario compilation & initial session state have succeeded.
     */
    internal suspend fun consumeMissionEnergyInCurrentTransaction(
        sessionId: String,
        scenarioId: String,
        tier: MissionTier,
        isDailyChallenge: Boolean,
        nowSnapshot: TimeSnapshot
    ): EnergyResult<EnergySessionUsageEntity> {
        val wallet = ensureWalletInitializedInCurrentTransaction(nowSnapshot)
        val idempotencyKey = "session_start:$sessionId"

        val existingUsage = dao.getEnergySessionUsage(sessionId)
        if (existingUsage != null) {
            return EnergyResult.Success(existingUsage)
        }

        val dateKey = GamificationRules.todayKey(nowSnapshot.wallTimeMs)
        val dailyClaimKey = dailyFreeClaimKey(dateKey)
        val freeDailyEligible = isDailyChallenge && dao.getDailyClaim(dailyClaimKey) == null

        val activity = when (tier) {
            MissionTier.STANDARD -> ActivityType.MISSION_STANDARD
            MissionTier.ADVANCED -> ActivityType.MISSION_ADVANCED
            MissionTier.CHAPTER_BOSS -> ActivityType.MISSION_CHAPTER_BOSS
        }

        val existingTxKeys = dao.findEnergyLedgerByKey(idempotencyKey)?.let { setOf(it.idempotencyKey) }.orEmpty()
        val consumeRes = engine.consumeForActivity(
            wallet = wallet,
            activity = activity,
            idempotencyKey = idempotencyKey,
            sessionId = sessionId,
            snapshot = nowSnapshot,
            isDailyFirstAttemptFreeEligible = freeDailyEligible,
            recordZeroCostTransaction = true,
            existingIdempotencyKeys = existingTxKeys
        )

        return when (consumeRes) {
            is EnergyResult.Failure -> consumeRes
            is EnergyResult.Success -> {
                val mutation = consumeRes.value
                if (mutation.wallet.revision != wallet.revision || mutation.transactions.isNotEmpty()) {
                    persistMutationInCurrentTransaction(wallet, mutation, nowSnapshot.wallTimeMs)
                }
                if (freeDailyEligible) {
                    dao.upsertDailyClaim(
                        EnergyDailyClaimEntity(
                            claimKey = dailyClaimKey,
                            claimDate = dateKey,
                            claimType = CLAIM_TYPE_DAILY_FREE,
                            count = 1,
                            updatedAtMs = nowSnapshot.wallTimeMs
                        )
                    )
                }
                val charged = if (freeDailyEligible) 0 else policy.costForTier(tier, false)
                val usage = EnergySessionUsageEntity(
                    sessionId = sessionId,
                    scenarioId = scenarioId,
                    tier = tier.name,
                    energyCharged = charged,
                    isFreeDailyAttempt = freeDailyEligible,
                    refunded = false,
                    createdAtMs = nowSnapshot.wallTimeMs,
                    refundedAtMs = null
                )
                dao.insertEnergySessionUsageIgnore(usage)
                EnergyResult.Success(usage)
            }
        }
    }

    /**
     * Atomically updates energy capacity and restores full balance when XP causes a level-up.
     * MUST be called inside the SAME [FalaUpDatabase.withTransaction] that commits XP and [RewardLedgerEntity].
     */
    internal suspend fun applyLevelUpInCurrentTransaction(
        levelBefore: Int,
        levelAfter: Int,
        idempotencyKey: String,
        reason: String,
        nowSnapshot: TimeSnapshot = clock.snapshot()
    ): LevelUpEnergyOutcome? {
        if (levelAfter <= levelBefore) return null
        val wallet = ensureWalletInitializedInCurrentTransaction(nowSnapshot)
        val existingLedger = dao.findEnergyLedgerByKey(idempotencyKey)
        if (existingLedger != null) {
            return LevelUpEnergyOutcome(
                previousLevel = levelBefore,
                newLevel = levelAfter,
                previousMaxCapacity = policy.maxEnergyForLevel(levelBefore),
                newMaxCapacity = policy.maxEnergyForLevel(levelAfter),
                balanceBefore = existingLedger.balanceBefore,
                restoredBalance = existingLedger.balanceAfter,
                wasAlreadyProcessed = true
            )
        }

        val result = engine.applyLevelUp(
            wallet = wallet,
            targetLevel = levelAfter,
            idempotencyKey = idempotencyKey,
            reason = reason,
            snapshot = nowSnapshot
        )
        return when (result) {
            is EnergyResult.Failure -> null
            is EnergyResult.Success -> {
                val mutation = result.value
                if (mutation.wallet.revision != wallet.revision || mutation.transactions.isNotEmpty()) {
                    persistMutationInCurrentTransaction(wallet, mutation, nowSnapshot.wallTimeMs)
                }
                LevelUpEnergyOutcome(
                    previousLevel = levelBefore,
                    newLevel = levelAfter,
                    previousMaxCapacity = policy.maxEnergyForLevel(levelBefore),
                    newMaxCapacity = mutation.wallet.maxCapacity,
                    balanceBefore = wallet.balance,
                    restoredBalance = mutation.wallet.balance,
                    wasAlreadyProcessed = mutation.wasIdempotentReplay
                )
            }
        }
    }

    suspend fun applyRewardedAdGrant(
        rewardId: String,
        nowSnapshot: TimeSnapshot = clock.snapshot()
    ): AdRewardApplyOutcome = db.withTransaction {
        val wallet = ensureWalletInitializedInCurrentTransaction(nowSnapshot)
        val dateKey = GamificationRules.todayKey(nowSnapshot.wallTimeMs)
        val idempotencyKey = "ad_reward:$rewardId"
        val existing = dao.findEnergyLedgerByKey(idempotencyKey)
        if (existing != null) {
            val currentClaim = dao.getDailyClaim(adQuotaClaimKey(dateKey))?.count ?: 0
            val rem = (policy.maxRewardedAdsPerDay - currentClaim).coerceAtLeast(0)
            return@withTransaction AdRewardApplyOutcome.Applied(
                energyAdded = existing.delta,
                newBalance = wallet.balance,
                maxCapacity = wallet.maxCapacity,
                remainingAdsToday = rem,
                wasIdempotentReplay = true
            )
        }

        val adResult = engine.applyRewardedAd(
            wallet = wallet,
            rewardId = rewardId,
            dateKey = dateKey,
            idempotencyKey = idempotencyKey,
            snapshot = nowSnapshot
        )

        when (adResult) {
            is EnergyResult.Failure -> {
                val msgPt = when (adResult.reason) {
                    EnergyFailureReason.WALLET_ALREADY_FULL -> "Sua energia já está cheia."
                    EnergyFailureReason.DAILY_AD_LIMIT_REACHED -> "Limite diário de ${policy.maxRewardedAdsPerDay} anúncios atingido."
                    else -> adResult.message
                }
                AdRewardApplyOutcome.Rejected(adResult.reason, msgPt)
            }
            is EnergyResult.Success -> {
                val mutation = adResult.value
                persistMutationInCurrentTransaction(wallet, mutation, nowSnapshot.wallTimeMs)
                dao.upsertDailyClaim(
                    EnergyDailyClaimEntity(
                        claimKey = adQuotaClaimKey(dateKey),
                        claimDate = dateKey,
                        claimType = CLAIM_TYPE_REWARDED_AD,
                        count = mutation.wallet.adsWatchedToday,
                        updatedAtMs = nowSnapshot.wallTimeMs
                    )
                )
                val remaining = (policy.maxRewardedAdsPerDay - mutation.wallet.adsWatchedToday).coerceAtLeast(0)
                AdRewardApplyOutcome.Applied(
                    energyAdded = mutation.effectiveDelta,
                    newBalance = mutation.wallet.balance,
                    maxCapacity = mutation.wallet.maxCapacity,
                    remainingAdsToday = remaining,
                    wasIdempotentReplay = false
                )
            }
        }
    }

    /**
     * Controlled, idempotent refund ONLY for unrecoverable post-creation technical failures.
     * Refuses duplicate refunds, free sessions, or non-existent sessions.
     */
    suspend fun refundSessionTechnicalFailure(
        sessionId: String,
        reason: String,
        nowSnapshot: TimeSnapshot = clock.snapshot()
    ): TechnicalRefundOutcome = db.withTransaction {
        val usage = dao.getEnergySessionUsage(sessionId)
            ?: return@withTransaction TechnicalRefundOutcome.NotEligible("Sessão não possui registro de consumo.")
        if (usage.energyCharged <= 0 || usage.isFreeDailyAttempt) {
            return@withTransaction TechnicalRefundOutcome.NotEligible("Sessão gratuita não requer estorno.")
        }
        val refundKey = "tech_refund:$sessionId"
        if (usage.refunded || dao.findEnergyLedgerByKey(refundKey) != null) {
            return@withTransaction TechnicalRefundOutcome.NotEligible("Estorno técnico já aplicado para esta sessão.")
        }

        val marked = dao.markEnergySessionRefunded(sessionId, nowSnapshot.wallTimeMs)
        if (marked != 1) {
            return@withTransaction TechnicalRefundOutcome.NotEligible("Estorno técnico já processado.")
        }

        val wallet = ensureWalletInitializedInCurrentTransaction(nowSnapshot)
        val refundRes = engine.applyTechnicalRefund(
            wallet = wallet,
            sessionId = sessionId,
            amount = usage.energyCharged,
            idempotencyKey = refundKey,
            reason = reason,
            snapshot = nowSnapshot
        )
        when (refundRes) {
            is EnergyResult.Failure -> TechnicalRefundOutcome.NotEligible(refundRes.message)
            is EnergyResult.Success -> {
                val mutation = refundRes.value
                persistMutationInCurrentTransaction(wallet, mutation, nowSnapshot.wallTimeMs)
                TechnicalRefundOutcome.Refunded(
                    amountRestored = mutation.effectiveDelta,
                    newBalance = mutation.wallet.balance,
                    maxCapacity = mutation.wallet.maxCapacity
                )
            }
        }
    }

    private suspend fun persistMutationInCurrentTransaction(
        previousWallet: EnergyWallet,
        mutation: EnergyMutationResult,
        updatedAtMs: Long
    ) {
        val next = mutation.wallet
        val rowsUpdated = dao.updateEnergyWalletOptimistic(
            expectedRevision = previousWallet.revision,
            newRevision = next.revision,
            balance = next.balance,
            maxCapacity = next.maxCapacity,
            level = next.level,
            nextRechargeAtMs = next.nextRechargeAtMs,
            lastRechargeAtMs = next.lastRechargeAtMs,
            lastClockWallMs = next.lastClockWallMs,
            lastClockMonoMs = next.lastClockMonoMs,
            policyVersion = next.policyVersion,
            updatedAtMs = updatedAtMs
        )
        if (rowsUpdated != 1) {
            error("Conflito de concorrência ao atualizar carteira de energia (rev=${previousWallet.revision}).")
        }
        persistLedgerTransactionsInCurrentTransaction(mutation.transactions)
    }

    private suspend fun persistLedgerTransactionsInCurrentTransaction(txs: List<EnergyTransaction>) {
        for (tx in txs) {
            dao.insertEnergyLedgerIgnore(
                EnergyLedgerEntity(
                    idempotencyKey = tx.idempotencyKey,
                    txType = tx.type.name,
                    delta = tx.delta,
                    balanceBefore = tx.balanceBefore,
                    balanceAfter = tx.balanceAfter,
                    capacityAtTx = tx.capacityAtTx,
                    sessionId = tx.sessionId,
                    rewardId = tx.rewardId,
                    reason = tx.reason,
                    policyVersion = tx.policyVersion,
                    createdAtMs = tx.createdAtMs
                )
            )
        }
    }

    private fun EnergyWalletEntity.toDomain(
        adsWatchedToday: Int,
        adsDateKey: String
    ): EnergyWallet = EnergyWallet(
        balance = balance,
        maxCapacity = maxCapacity,
        level = level,
        nextRechargeAtMs = nextRechargeAtMs,
        lastRechargeAtMs = lastRechargeAtMs,
        lastClockWallMs = lastClockWallMs,
        lastClockMonoMs = lastClockMonoMs,
        adsWatchedToday = adsWatchedToday,
        adsDateKey = adsDateKey,
        policyVersion = policyVersion,
        revision = revision
    )

    private fun EnergyWallet.toEntity(updatedAtMs: Long): EnergyWalletEntity = EnergyWalletEntity(
        id = 1,
        balance = balance,
        maxCapacity = maxCapacity,
        level = level,
        nextRechargeAtMs = nextRechargeAtMs,
        lastRechargeAtMs = lastRechargeAtMs,
        lastClockWallMs = lastClockWallMs,
        lastClockMonoMs = lastClockMonoMs,
        policyVersion = policyVersion,
        revision = revision,
        updatedAtMs = updatedAtMs
    )

    companion object {
        const val CLAIM_TYPE_DAILY_FREE = "DAILY_FREE"
        const val CLAIM_TYPE_REWARDED_AD = "REWARDED_AD"

        fun dailyFreeClaimKey(dateKey: String): String = "daily_free:$dateKey"
        fun adQuotaClaimKey(dateKey: String): String = "ad_quota:$dateKey"
    }
}
