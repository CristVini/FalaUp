package com.falaup.economy.rewards

import com.falaup.economy.policies.EnergyPolicy

data class RewardQuotaState(
    val dateKey: String,
    val adsWatchedToday: Int,
    val maxAdsPerDay: Int,
    val remainingAdsToday: Int,
    val effectiveEnergyGain: Int,
    val isWalletFull: Boolean,
    val canWatchRewardedAd: Boolean
)

class RewardPolicy(
    private val policy: EnergyPolicy
) {
    fun effectiveAdGain(currentBalance: Int, maxCapacity: Int): Int {
        val safeBalance = currentBalance.coerceAtLeast(0)
        val safeMax = maxCapacity.coerceAtLeast(1)
        if (!policy.allowOverflow && safeBalance >= safeMax) {
            return 0
        }
        return if (policy.allowOverflow) {
            policy.rewardedAdEnergy
        } else {
            minOf(policy.rewardedAdEnergy, safeMax - safeBalance).coerceAtLeast(0)
        }
    }

    fun evaluateQuota(
        currentBalance: Int,
        maxCapacity: Int,
        adsWatchedOnDate: Int,
        storedDateKey: String,
        currentDateKey: String
    ): RewardQuotaState {
        val adsToday = if (storedDateKey == currentDateKey) adsWatchedOnDate.coerceAtLeast(0) else 0
        val remainingAds = (policy.maxRewardedAdsPerDay - adsToday).coerceAtLeast(0)
        val gain = effectiveAdGain(currentBalance, maxCapacity)
        val full = !policy.allowOverflow && currentBalance >= maxCapacity
        return RewardQuotaState(
            dateKey = currentDateKey,
            adsWatchedToday = adsToday,
            maxAdsPerDay = policy.maxRewardedAdsPerDay,
            remainingAdsToday = remainingAds,
            effectiveEnergyGain = gain,
            isWalletFull = full,
            canWatchRewardedAd = !full && remainingAds > 0 && gain > 0
        )
    }
}
