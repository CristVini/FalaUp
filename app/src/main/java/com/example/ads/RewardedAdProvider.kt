package com.example.ads

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed interface RewardedAdState {
    data object Idle : RewardedAdState
    data object Loading : RewardedAdState
    data object Ready : RewardedAdState
    data object Showing : RewardedAdState
    data class Completed(
        val rewardId: String,
        val providerTag: String
    ) : RewardedAdState
    data object Cancelled : RewardedAdState
    data class Unavailable(val reasonPt: String) : RewardedAdState
    data class Failed(val reasonPt: String) : RewardedAdState
}

interface RewardedAdProvider {
    val state: StateFlow<RewardedAdState>
    val isDebugSimulated: Boolean

    suspend fun loadAd()
    suspend fun showAd()
    fun reset()
}

/**
 * Production V1 provider until a real ad network SDK is integrated in a later release.
 * Never grants simulated energy rewards.
 */
class UnavailableRewardedAdProvider(
    private val reasonPt: String = "Anúncios recompensados ainda não estão disponíveis nesta versão."
) : RewardedAdProvider {
    private val _state = MutableStateFlow<RewardedAdState>(RewardedAdState.Unavailable(reasonPt))
    override val state: StateFlow<RewardedAdState> = _state.asStateFlow()
    override val isDebugSimulated: Boolean = false

    override suspend fun loadAd() {
        _state.value = RewardedAdState.Unavailable(reasonPt)
    }

    override suspend fun showAd() {
        _state.value = RewardedAdState.Unavailable(reasonPt)
    }

    override fun reset() {
        _state.value = RewardedAdState.Unavailable(reasonPt)
    }
}
