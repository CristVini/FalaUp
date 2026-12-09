package com.example.data.energy

import android.os.SystemClock
import com.example.data.GamificationRules
import com.falaup.economy.contract.EconomyClock
import com.falaup.economy.contract.EnergyFailureReason
import com.falaup.economy.contract.MissionTier
import com.falaup.economy.contract.TimeSnapshot
import com.falaup.economy.policies.PolicyDefaults

class AndroidEconomyClock : EconomyClock {
    override fun wallTimeMs(): Long = System.currentTimeMillis()
    override fun monotonicMs(): Long = SystemClock.elapsedRealtime()
}

data class EnergyWalletUiState(
    val balance: Int = PolicyDefaults.V1.initialCapacity,
    val maxCapacity: Int = PolicyDefaults.V1.initialCapacity,
    val level: Int = 1,
    val nextRechargeAtMs: Long? = null,
    val lastRechargeAtMs: Long? = null,
    val adsWatchedToday: Int = 0,
    val maxAdsPerDay: Int = PolicyDefaults.V1.maxRewardedAdsPerDay,
    val remainingAdsToday: Int = PolicyDefaults.V1.maxRewardedAdsPerDay,
    val effectiveAdGain: Int = 0,
    val isFull: Boolean = true,
    val isDailyChallengeFreeAvailable: Boolean = true,
    val rechargeIntervalSeconds: Long = PolicyDefaults.V1.rechargeIntervalSeconds,
    val policyVersion: Int = PolicyDefaults.V1.policyVersion,
    val isMaxPlayerLevel: Boolean = false
) {
    fun remainingSecondsToNext(nowWallMs: Long): Long {
        if (isFull) return 0L
        val target = nextRechargeAtMs ?: return 0L
        val diffMs = (target - nowWallMs).coerceAtLeast(0L)
        return (diffMs + 999L) / 1000L
    }

    fun nextLevelMaxCapacity(): Int? {
        if (level >= GamificationRules.maxLevel) return null
        return PolicyDefaults.V1.maxEnergyForLevel(level + 1)
    }
}

data class LevelUpEnergyOutcome(
    val previousLevel: Int,
    val newLevel: Int,
    val previousMaxCapacity: Int,
    val newMaxCapacity: Int,
    val balanceBefore: Int,
    val restoredBalance: Int,
    val wasAlreadyProcessed: Boolean = false
)

sealed interface AdRewardApplyOutcome {
    data class Applied(
        val energyAdded: Int,
        val newBalance: Int,
        val maxCapacity: Int,
        val remainingAdsToday: Int,
        val wasIdempotentReplay: Boolean
    ) : AdRewardApplyOutcome

    data class Rejected(
        val reason: EnergyFailureReason,
        val messagePt: String
    ) : AdRewardApplyOutcome
}

sealed interface TechnicalRefundOutcome {
    data class Refunded(
        val amountRestored: Int,
        val newBalance: Int,
        val maxCapacity: Int
    ) : TechnicalRefundOutcome

    data class NotEligible(
        val reasonPt: String
    ) : TechnicalRefundOutcome
}

sealed interface EnergyFeedbackEvent {
    data class NaturalRecharge(val unitsGained: Int, val newBalance: Int, val maxCapacity: Int) : EnergyFeedbackEvent
    data class RewardedAdGranted(val unitsGained: Int, val newBalance: Int, val maxCapacity: Int) : EnergyFeedbackEvent
    data class TechnicalRefundGranted(val unitsRestored: Int, val newBalance: Int, val maxCapacity: Int) : EnergyFeedbackEvent
    data class InfoNotice(val messagePt: String) : EnergyFeedbackEvent
}

data class MissionCostDisplay(
    val cost: Int,
    val tier: MissionTier,
    val isFreeDailyAttempt: Boolean,
    val isResumeFree: Boolean
)
