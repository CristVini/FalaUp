package com.example.ads

object RewardedAdProviderFactory {
    fun create(): RewardedAdProvider = UnavailableRewardedAdProvider()
}
