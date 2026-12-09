package com.falaup.economy.energy

import com.falaup.economy.contract.ActivityType
import com.falaup.economy.contract.EnergyFailureReason
import com.falaup.economy.contract.EnergyResult
import com.falaup.economy.contract.TimeSnapshot
import com.falaup.economy.policies.EnergyPolicy
import com.falaup.economy.policies.PolicyDefaults
import com.falaup.economy.recharge.RechargeEngine
import com.falaup.economy.rewards.RewardPolicy

class EnergyEngine(
    val policy: EnergyPolicy = PolicyDefaults.V1
) {
    val rechargeEngine: RechargeEngine = RechargeEngine(policy)
    val rewardPolicy: RewardPolicy = RewardPolicy(policy)

    fun createInitialWallet(
        level: Int,
        snapshot: TimeSnapshot,
        idempotencyKey: String = "initial_grant",
        reason: String = "initial_wallet"
    ): EnergyMutationResult {
        val safeLevel = level.coerceAtLeast(1)
        val maxCap = policy.maxEnergyForLevel(safeLevel)
        val wallet = EnergyWallet(
            balance = maxCap,
            maxCapacity = maxCap,
            level = safeLevel,
            nextRechargeAtMs = null,
            lastRechargeAtMs = null,
            lastClockWallMs = snapshot.wallTimeMs,
            lastClockMonoMs = snapshot.monotonicMs,
            adsWatchedToday = 0,
            adsDateKey = "",
            policyVersion = policy.policyVersion,
            revision = 1L
        )
        val tx = EnergyTransaction(
            idempotencyKey = idempotencyKey,
            type = EnergyTransactionType.INITIAL_GRANT,
            delta = maxCap,
            balanceBefore = 0,
            balanceAfter = maxCap,
            capacityAtTx = maxCap,
            reason = reason,
            policyVersion = policy.policyVersion,
            createdAtMs = snapshot.wallTimeMs
        )
        return EnergyMutationResult(
            wallet = wallet,
            transactions = listOf(tx),
            wasIdempotentReplay = false,
            effectiveDelta = maxCap,
            previousLevel = safeLevel,
            newLevel = safeLevel
        )
    }

    fun applyNaturalRecharge(
        wallet: EnergyWallet,
        snapshot: TimeSnapshot,
        existingIdempotencyKeys: Set<String> = emptySet()
    ): EnergyMutationResult {
        val projection = rechargeEngine.project(wallet, snapshot)
        val nextWallet = wallet.copy(
            balance = projection.newBalance,
            nextRechargeAtMs = projection.nextRechargeAtMs,
            lastRechargeAtMs = projection.lastRechargeAtMs,
            lastClockWallMs = projection.adjustedLastClockWallMs,
            lastClockMonoMs = projection.adjustedLastClockMonoMs,
            revision = if (projection.gainedUnits > 0 ||
                projection.nextRechargeAtMs != wallet.nextRechargeAtMs ||
                projection.lastRechargeAtMs != wallet.lastRechargeAtMs ||
                projection.clockAnomalyDetected
            ) {
                wallet.revision + 1L
            } else {
                wallet.revision
            }
        )
        val txs = if (projection.gainedUnits > 0) {
            val key = "natural_recharge:${wallet.revision}:${projection.lastRechargeAtMs ?: snapshot.wallTimeMs}"
            if (key in existingIdempotencyKeys) {
                emptyList()
            } else {
                listOf(
                    EnergyTransaction(
                        idempotencyKey = key,
                        type = EnergyTransactionType.NATURAL_RECHARGE,
                        delta = projection.gainedUnits,
                        balanceBefore = wallet.balance,
                        balanceAfter = projection.newBalance,
                        capacityAtTx = wallet.maxCapacity,
                        reason = "natural_recharge_interval",
                        policyVersion = policy.policyVersion,
                        createdAtMs = snapshot.wallTimeMs
                    )
                )
            }
        } else {
            emptyList()
        }
        return EnergyMutationResult(
            wallet = nextWallet,
            transactions = txs,
            wasIdempotentReplay = false,
            effectiveDelta = projection.gainedUnits,
            previousLevel = wallet.level,
            newLevel = wallet.level
        )
    }

    fun consumeForActivity(
        wallet: EnergyWallet,
        activity: ActivityType,
        idempotencyKey: String,
        sessionId: String?,
        snapshot: TimeSnapshot,
        isDailyFirstAttemptFreeEligible: Boolean = false,
        recordZeroCostTransaction: Boolean = false,
        existingIdempotencyKeys: Set<String> = emptySet()
    ): EnergyResult<EnergyMutationResult> {
        if (idempotencyKey.isBlank()) {
            return EnergyResult.Failure(
                reason = EnergyFailureReason.INVALID_OPERATION,
                message = "Idempotency key cannot be blank."
            )
        }
        if (idempotencyKey in existingIdempotencyKeys) {
            return EnergyResult.Success(
                EnergyMutationResult(
                    wallet = wallet,
                    transactions = emptyList(),
                    wasIdempotentReplay = true,
                    effectiveDelta = 0,
                    previousLevel = wallet.level,
                    newLevel = wallet.level
                )
            )
        }

        val recharged = applyNaturalRecharge(wallet, snapshot, existingIdempotencyKeys)
        val current = recharged.wallet
        val cost = policy.costForActivity(
            activity = activity,
            isDailyFirstAttemptFreeEligible = isDailyFirstAttemptFreeEligible
        )
        if (cost < 0) {
            return EnergyResult.Failure(
                reason = EnergyFailureReason.POLICY_VIOLATION,
                message = "Negative energy cost is not allowed."
            )
        }
        if (cost > 0 && current.balance < cost) {
            return EnergyResult.Failure(
                reason = EnergyFailureReason.INSUFFICIENT_ENERGY,
                message = "Energia insuficiente: precisa de $cost, saldo atual ${current.balance}."
            )
        }

        if (cost == 0) {
            val txs = if (recordZeroCostTransaction) {
                recharged.transactions + EnergyTransaction(
                    idempotencyKey = idempotencyKey,
                    type = EnergyTransactionType.MISSION_CONSUMPTION,
                    delta = 0,
                    balanceBefore = current.balance,
                    balanceAfter = current.balance,
                    capacityAtTx = current.maxCapacity,
                    sessionId = sessionId,
                    reason = if (isDailyFirstAttemptFreeEligible || activity == ActivityType.DAILY_CHALLENGE_FIRST_ATTEMPT) {
                        "daily_challenge_first_attempt"
                    } else {
                        "free_${activity.name.lowercase()}"
                    },
                    policyVersion = policy.policyVersion,
                    createdAtMs = snapshot.wallTimeMs
                )
            } else {
                recharged.transactions
            }
            return EnergyResult.Success(
                EnergyMutationResult(
                    wallet = current,
                    transactions = txs,
                    wasIdempotentReplay = false,
                    effectiveDelta = 0,
                    previousLevel = current.level,
                    newLevel = current.level
                )
            )
        }

        val newBalance = (current.balance - cost).coerceAtLeast(0)
        // Start recharge cycle if wallet was previously full (or timer wasn't running);
        // otherwise preserve the active partial recharge timer!
        val shouldStartTimer = current.nextRechargeAtMs == null || current.balance >= current.maxCapacity
        val newLastRechargeAtMs = if (shouldStartTimer) snapshot.wallTimeMs else current.lastRechargeAtMs
        val newNextRechargeAtMs = if (shouldStartTimer) {
            snapshot.wallTimeMs + policy.rechargeIntervalMs
        } else {
            current.nextRechargeAtMs
        }

        val updatedWallet = current.copy(
            balance = newBalance,
            lastRechargeAtMs = newLastRechargeAtMs,
            nextRechargeAtMs = newNextRechargeAtMs,
            lastClockWallMs = snapshot.wallTimeMs,
            lastClockMonoMs = snapshot.monotonicMs,
            revision = current.revision + 1L
        )
        val consumeTx = EnergyTransaction(
            idempotencyKey = idempotencyKey,
            type = EnergyTransactionType.MISSION_CONSUMPTION,
            delta = -cost,
            balanceBefore = current.balance,
            balanceAfter = newBalance,
            capacityAtTx = current.maxCapacity,
            sessionId = sessionId,
            reason = activity.name.lowercase(),
            policyVersion = policy.policyVersion,
            createdAtMs = snapshot.wallTimeMs
        )
        return EnergyResult.Success(
            EnergyMutationResult(
                wallet = updatedWallet,
                transactions = recharged.transactions + consumeTx,
                wasIdempotentReplay = false,
                effectiveDelta = -cost,
                previousLevel = current.level,
                newLevel = current.level
            )
        )
    }

    fun applyLevelUp(
        wallet: EnergyWallet,
        targetLevel: Int,
        idempotencyKey: String,
        reason: String,
        snapshot: TimeSnapshot,
        existingIdempotencyKeys: Set<String> = emptySet()
    ): EnergyResult<EnergyMutationResult> {
        if (idempotencyKey.isBlank()) {
            return EnergyResult.Failure(
                reason = EnergyFailureReason.INVALID_OPERATION,
                message = "Idempotency key cannot be blank."
            )
        }
        if (targetLevel < 1) {
            return EnergyResult.Failure(
                reason = EnergyFailureReason.INVALID_OPERATION,
                message = "Target level must be >= 1."
            )
        }
        if (idempotencyKey in existingIdempotencyKeys) {
            return EnergyResult.Success(
                EnergyMutationResult(
                    wallet = wallet,
                    transactions = emptyList(),
                    wasIdempotentReplay = true,
                    effectiveDelta = 0,
                    previousLevel = wallet.level,
                    newLevel = wallet.level
                )
            )
        }

        val recharged = applyNaturalRecharge(wallet, snapshot, existingIdempotencyKeys)
        val current = recharged.wallet

        if (targetLevel <= current.level) {
            return EnergyResult.Success(
                EnergyMutationResult(
                    wallet = current,
                    transactions = recharged.transactions,
                    wasIdempotentReplay = false,
                    effectiveDelta = recharged.effectiveDelta,
                    previousLevel = current.level,
                    newLevel = current.level
                )
            )
        }

        val newMaxCapacity = policy.maxEnergyForLevel(targetLevel)
        val restoredBalance = if (policy.restoreOnLevelUp) {
            maxOf(current.balance, newMaxCapacity)
        } else {
            current.balance.coerceAtMost(newMaxCapacity)
        }
        val delta = restoredBalance - current.balance
        val isNowFull = restoredBalance >= newMaxCapacity && !policy.allowOverflow
        val updatedWallet = current.copy(
            balance = restoredBalance,
            maxCapacity = newMaxCapacity,
            level = targetLevel,
            nextRechargeAtMs = if (isNowFull) null else current.nextRechargeAtMs,
            lastRechargeAtMs = if (isNowFull) null else current.lastRechargeAtMs,
            lastClockWallMs = snapshot.wallTimeMs,
            lastClockMonoMs = snapshot.monotonicMs,
            revision = current.revision + 1L
        )
        val levelTx = EnergyTransaction(
            idempotencyKey = idempotencyKey,
            type = EnergyTransactionType.LEVEL_UP_RECHARGE,
            delta = delta,
            balanceBefore = current.balance,
            balanceAfter = restoredBalance,
            capacityAtTx = newMaxCapacity,
            reason = reason,
            policyVersion = policy.policyVersion,
            createdAtMs = snapshot.wallTimeMs
        )
        return EnergyResult.Success(
            EnergyMutationResult(
                wallet = updatedWallet,
                transactions = recharged.transactions + levelTx,
                wasIdempotentReplay = false,
                effectiveDelta = delta,
                previousLevel = current.level,
                newLevel = targetLevel
            )
        )
    }

    fun applyRewardedAd(
        wallet: EnergyWallet,
        rewardId: String,
        dateKey: String,
        idempotencyKey: String,
        snapshot: TimeSnapshot,
        existingIdempotencyKeys: Set<String> = emptySet()
    ): EnergyResult<EnergyMutationResult> {
        if (rewardId.isBlank() || idempotencyKey.isBlank() || dateKey.isBlank()) {
            return EnergyResult.Failure(
                reason = EnergyFailureReason.INVALID_OPERATION,
                message = "rewardId, dateKey, and idempotencyKey must be non-blank."
            )
        }
        if (idempotencyKey in existingIdempotencyKeys) {
            return EnergyResult.Success(
                EnergyMutationResult(
                    wallet = wallet,
                    transactions = emptyList(),
                    wasIdempotentReplay = true,
                    effectiveDelta = 0,
                    previousLevel = wallet.level,
                    newLevel = wallet.level
                )
            )
        }

        val recharged = applyNaturalRecharge(wallet, snapshot, existingIdempotencyKeys)
        val current = recharged.wallet

        if (!policy.allowOverflow && current.balance >= current.maxCapacity) {
            return EnergyResult.Failure(
                reason = EnergyFailureReason.WALLET_ALREADY_FULL,
                message = "Energia já está cheia."
            )
        }

        val quota = rewardPolicy.evaluateQuota(
            currentBalance = current.balance,
            maxCapacity = current.maxCapacity,
            adsWatchedOnDate = current.adsWatchedToday,
            storedDateKey = current.adsDateKey,
            currentDateKey = dateKey
        )
        if (quota.remainingAdsToday <= 0) {
            return EnergyResult.Failure(
                reason = EnergyFailureReason.DAILY_AD_LIMIT_REACHED,
                message = "Limite diário de anúncios atingido."
            )
        }

        val gain = quota.effectiveEnergyGain
        if (gain <= 0) {
            return EnergyResult.Failure(
                reason = EnergyFailureReason.WALLET_ALREADY_FULL,
                message = "Sem espaço disponível para recarga."
            )
        }

        val newBalance = current.balance + gain
        val reachedFull = !policy.allowOverflow && newBalance >= current.maxCapacity
        // Crucial: when not reaching max capacity, preserve remaining natural recharge timer!
        val updatedWallet = current.copy(
            balance = newBalance,
            nextRechargeAtMs = if (reachedFull) null else current.nextRechargeAtMs,
            lastRechargeAtMs = if (reachedFull) null else current.lastRechargeAtMs,
            lastClockWallMs = snapshot.wallTimeMs,
            lastClockMonoMs = snapshot.monotonicMs,
            adsWatchedToday = quota.adsWatchedToday + 1,
            adsDateKey = dateKey,
            revision = current.revision + 1L
        )
        val adTx = EnergyTransaction(
            idempotencyKey = idempotencyKey,
            type = EnergyTransactionType.REWARDED_AD,
            delta = gain,
            balanceBefore = current.balance,
            balanceAfter = newBalance,
            capacityAtTx = current.maxCapacity,
            rewardId = rewardId,
            reason = "rewarded_ad",
            policyVersion = policy.policyVersion,
            createdAtMs = snapshot.wallTimeMs
        )
        return EnergyResult.Success(
            EnergyMutationResult(
                wallet = updatedWallet,
                transactions = recharged.transactions + adTx,
                wasIdempotentReplay = false,
                effectiveDelta = gain,
                previousLevel = current.level,
                newLevel = current.level
            )
        )
    }

    fun applyTechnicalRefund(
        wallet: EnergyWallet,
        sessionId: String,
        amount: Int,
        idempotencyKey: String,
        reason: String,
        snapshot: TimeSnapshot,
        existingIdempotencyKeys: Set<String> = emptySet()
    ): EnergyResult<EnergyMutationResult> {
        if (sessionId.isBlank() || idempotencyKey.isBlank()) {
            return EnergyResult.Failure(
                reason = EnergyFailureReason.INVALID_OPERATION,
                message = "sessionId and idempotencyKey must be non-blank."
            )
        }
        if (amount <= 0) {
            return EnergyResult.Failure(
                reason = EnergyFailureReason.INVALID_OPERATION,
                message = "Refund amount must be > 0."
            )
        }
        if (idempotencyKey in existingIdempotencyKeys) {
            return EnergyResult.Success(
                EnergyMutationResult(
                    wallet = wallet,
                    transactions = emptyList(),
                    wasIdempotentReplay = true,
                    effectiveDelta = 0,
                    previousLevel = wallet.level,
                    newLevel = wallet.level
                )
            )
        }

        val recharged = applyNaturalRecharge(wallet, snapshot, existingIdempotencyKeys)
        val current = recharged.wallet
        val uncapped = current.balance + amount
        val newBalance = if (policy.allowOverflow) uncapped else minOf(current.maxCapacity, uncapped)
        val effectiveDelta = (newBalance - current.balance).coerceAtLeast(0)
        val reachedFull = !policy.allowOverflow && newBalance >= current.maxCapacity

        val updatedWallet = current.copy(
            balance = newBalance,
            nextRechargeAtMs = if (reachedFull) null else current.nextRechargeAtMs,
            lastRechargeAtMs = if (reachedFull) null else current.lastRechargeAtMs,
            lastClockWallMs = snapshot.wallTimeMs,
            lastClockMonoMs = snapshot.monotonicMs,
            revision = current.revision + 1L
        )
        val refundTx = EnergyTransaction(
            idempotencyKey = idempotencyKey,
            type = EnergyTransactionType.TECHNICAL_REFUND,
            delta = effectiveDelta,
            balanceBefore = current.balance,
            balanceAfter = newBalance,
            capacityAtTx = current.maxCapacity,
            sessionId = sessionId,
            reason = reason.ifBlank { "technical_failure_refund" },
            policyVersion = policy.policyVersion,
            createdAtMs = snapshot.wallTimeMs
        )
        return EnergyResult.Success(
            EnergyMutationResult(
                wallet = updatedWallet,
                transactions = recharged.transactions + refundTx,
                wasIdempotentReplay = false,
                effectiveDelta = effectiveDelta,
                previousLevel = current.level,
                newLevel = current.level
            )
        )
    }
}
